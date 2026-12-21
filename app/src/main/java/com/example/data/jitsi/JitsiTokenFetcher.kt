package com.example.data.jitsi

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap

data class JitsiIceServer(
    val urls: List<String>,
    val username: String = "",
    val credential: String = ""
) {
    val hasValidUrls: Boolean
        get() = urls.any { it.isNotBlank() }
}

data class JitsiMediaCredentials(
    val jwtToken: String = "",
    val serverUrlOverride: String = "",
    val iceServers: List<JitsiIceServer> = emptyList(),
    val ttlSeconds: Long = DEFAULT_TTL_SECONDS
) {
    companion object {
        const val DEFAULT_TTL_SECONDS = 3600L
    }
}

/**
 * Fetches and caches short-lived HS256 Jitsi JWT tokens and optional ephemeral Coturn TURN/STUN
 * ICE server credentials from the deployed Token Service (matching infrastructure/jitsi/jwt-issuer.ts)
 * using the user's verified Firebase ID token.
 *
 * Includes a thread-safe TTL cache and in-flight request deduplicator so a JWT pre-fetched when
 * the user taps a room is reused immediately (0ms) or awaited without duplicate HTTP requests
 * once VoiceRoomViewModel finishes mounting.
 */
object JitsiTokenFetcher {
    private const val TAG = "JitsiTokenFetcher"
    private const val CONNECT_TIMEOUT_MS = 5000
    private const val READ_TIMEOUT_MS = 5000
    private const val EXPIRY_SAFETY_MARGIN_MS = 60_000L
    private const val MIN_CACHE_TTL_MS = 60_000L
    private const val MAX_CACHE_TTL_MS = 30 * 60_000L

    private data class TokenCacheKey(
        val endpointUrl: String,
        val roomName: String,
        val role: String,
        val userId: String
    )

    private data class CachedCredentials(
        val credentials: JitsiMediaCredentials,
        val expiresAtMs: Long
    )

    private val credentialsCache = ConcurrentHashMap<TokenCacheKey, CachedCredentials>()
    private val inFlightRequests = ConcurrentHashMap<TokenCacheKey, CompletableDeferred<Result<JitsiMediaCredentials>>>()

    @Volatile
    internal var clockMs: () -> Long = { System.currentTimeMillis() }

    private fun buildCacheKey(
        endpointUrl: String,
        roomName: String,
        role: String,
        userId: String
    ): TokenCacheKey = TokenCacheKey(
        endpointUrl = endpointUrl.trim().lowercase(),
        roomName = roomName.trim().lowercase(),
        role = role.trim().lowercase(),
        userId = userId.trim()
    )

    private fun computeCacheExpiryMs(ttlSeconds: Long, nowMs: Long): Long {
        val rawMs = (ttlSeconds.coerceAtLeast(120L)) * 1000L
        val safeTtlMs = (rawMs - EXPIRY_SAFETY_MARGIN_MS).coerceIn(MIN_CACHE_TTL_MS, MAX_CACHE_TTL_MS)
        return nowMs + safeTtlMs
    }

    /**
     * Synchronous zero-suspend lookup for pre-fetched or static JWT credentials.
     * Returns non-null if a manual JWT is configured or a fresh pre-fetched dynamic token is cached.
     */
    fun getCachedMediaCredentials(
        config: JitsiServerConfig,
        roomName: String,
        role: String,
        userIdOverride: String? = null
    ): JitsiMediaCredentials? {
        val manualJwt = config.jwtToken.trim()
        if (manualJwt.isNotEmpty()) {
            return JitsiMediaCredentials(jwtToken = manualJwt)
        }
        val endpoint = config.tokenEndpointUrl.trim()
        if (endpoint.isEmpty()) {
            return null
        }
        val uid = userIdOverride?.trim().takeUnless { it.isNullOrEmpty() }
            ?: runCatching { Firebase.auth.currentUser?.uid }.getOrNull().orEmpty()
        if (uid.isEmpty()) return null

        val key = buildCacheKey(endpoint, roomName, role, uid)
        val cached = credentialsCache[key] ?: return null
        val now = clockMs()
        if (now < cached.expiresAtMs && cached.credentials.jwtToken.isNotBlank()) {
            return cached.credentials
        }
        credentialsCache.remove(key, cached)
        return null
    }

    /**
     * Non-blocking pre-fetch entry point triggered on room tap before UI navigation completes.
     */
    fun prefetchMediaCredentials(
        scope: CoroutineScope,
        config: JitsiServerConfig,
        roomName: String,
        displayName: String,
        role: String
    ): Job = scope.launch(Dispatchers.IO) {
        if (!config.hasDynamicTokenService) return@launch
        resolveMediaCredentials(
            config = config,
            roomName = roomName,
            displayName = displayName,
            role = role,
            forceRefresh = false
        )
    }

    fun clearCache() {
        credentialsCache.clear()
        inFlightRequests.clear()
    }

    suspend fun resolveMediaCredentials(
        config: JitsiServerConfig,
        roomName: String,
        displayName: String,
        role: String,
        forceRefresh: Boolean = false
    ): Result<JitsiMediaCredentials> {
        val manualJwt = config.jwtToken.trim()
        if (manualJwt.isNotEmpty()) {
            return Result.success(JitsiMediaCredentials(jwtToken = manualJwt))
        }
        val endpoint = config.tokenEndpointUrl.trim()
        if (endpoint.isEmpty()) {
            return Result.success(JitsiMediaCredentials())
        }
        val currentUser = try {
            Firebase.auth.currentUser
        } catch (e: Exception) {
            return Result.failure(e)
        } ?: return Result.failure(IllegalStateException("Sign in with Google before requesting a Jitsi token."))

        return resolveWithCacheAndDeduplication(
            endpoint = endpoint,
            roomName = roomName,
            role = role,
            userId = currentUser.uid,
            forceRefresh = forceRefresh
        ) {
            val firebaseToken = currentUser.getIdToken(false).await()?.token
                ?: throw IllegalStateException("Sign in with Google before requesting a Jitsi token.")
            withContext(Dispatchers.IO) {
                requestMediaCredentialsOverHttp(
                    endpointUrl = endpoint,
                    firebaseIdToken = firebaseToken,
                    userId = currentUser.uid,
                    roomName = roomName,
                    displayName = displayName,
                    role = role
                )
            }
        }
    }

    internal suspend fun resolveWithCacheAndDeduplication(
        endpoint: String,
        roomName: String,
        role: String,
        userId: String,
        forceRefresh: Boolean = false,
        fetcher: suspend () -> JitsiMediaCredentials
    ): Result<JitsiMediaCredentials> {
        val key = buildCacheKey(endpoint, roomName, role, userId)
        val now = clockMs()
        if (!forceRefresh) {
            val cached = credentialsCache[key]
            if (cached != null && now < cached.expiresAtMs && cached.credentials.jwtToken.isNotBlank()) {
                return Result.success(cached.credentials)
            } else if (cached != null) {
                credentialsCache.remove(key, cached)
            }
            val existingInFlight = inFlightRequests[key]
            if (existingInFlight != null) {
                return existingInFlight.await()
            }
        } else {
            credentialsCache.remove(key)
        }

        val deferred = CompletableDeferred<Result<JitsiMediaCredentials>>()
        val previous = if (!forceRefresh) inFlightRequests.putIfAbsent(key, deferred) else null
        if (previous != null) {
            return previous.await()
        }
        if (forceRefresh) {
            inFlightRequests[key] = deferred
        }

        return try {
            val resolved = fetcher()
            if (resolved.jwtToken.isNotBlank()) {
                credentialsCache[key] = CachedCredentials(
                    credentials = resolved,
                    expiresAtMs = computeCacheExpiryMs(resolved.ttlSeconds, clockMs())
                )
            }
            val success = Result.success(resolved)
            deferred.complete(success)
            success
        } catch (e: CancellationException) {
            deferred.cancel(e)
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Failed to fetch dynamic Jitsi media credentials: ${e.message}")
            val failure = Result.failure<JitsiMediaCredentials>(e)
            deferred.complete(failure)
            failure
        } finally {
            inFlightRequests.remove(key, deferred)
        }
    }

    suspend fun resolveJwtToken(
        config: JitsiServerConfig,
        roomName: String,
        displayName: String,
        role: String
    ): Result<String> = resolveMediaCredentials(config, roomName, displayName, role).map { it.jwtToken }

    internal fun requestJwtOverHttp(
        endpointUrl: String,
        firebaseIdToken: String,
        roomName: String,
        displayName: String,
        role: String,
        userId: String = ""
    ): String = requestMediaCredentialsOverHttp(
        endpointUrl = endpointUrl,
        firebaseIdToken = firebaseIdToken,
        userId = userId,
        roomName = roomName,
        displayName = displayName,
        role = role
    ).jwtToken

    internal fun requestMediaCredentialsOverHttp(
        endpointUrl: String,
        firebaseIdToken: String,
        userId: String,
        roomName: String,
        displayName: String,
        role: String
    ): JitsiMediaCredentials {
        val url = URL(endpointUrl)
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Authorization", "Bearer $firebaseIdToken")
        }
        return try {
            // Send both username and displayName plus userId so jwt-issuer.ts (Blueprint §8.2)
            // and custom Railway/Vercel/Supabase token services work seamlessly.
            val bodyJson = JSONObject().apply {
                if (userId.isNotBlank()) put("userId", userId)
                put("username", displayName)
                put("displayName", displayName)
                put("roomName", roomName)
                put("role", role)
            }.toString()

            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(bodyJson)
                writer.flush()
            }

            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val rawResponse = stream?.use { input ->
                BufferedReader(InputStreamReader(input, Charsets.UTF_8)).readText()
            }.orEmpty()

            if (code !in 200..299) {
                val parsedError = runCatching {
                    JSONObject(rawResponse).optString("error")
                }.getOrNull().orEmpty()
                throw IllegalStateException(
                    parsedError.ifBlank { "Token endpoint returned HTTP $code" }
                )
            }

            parseMediaCredentialsJson(rawResponse)
        } finally {
            conn.disconnect()
        }
    }

    internal fun parseMediaCredentialsJson(rawResponse: String): JitsiMediaCredentials {
        val json = JSONObject(rawResponse)
        val token = json.optString("token").trim()
            .ifEmpty { json.optString("jwt").trim() }
        if (token.isEmpty()) {
            throw IllegalStateException("Token service response missing 'token' field")
        }
        val serverUrl = json.optString("serverUrl").trim()
            .ifEmpty { json.optString("publicUrl").trim() }
        val ttlSeconds = json.optLong("ttlSeconds", 0L).takeIf { it > 0L }
            ?: json.optLong("expiresIn", 0L).takeIf { it > 0L }
            ?: JitsiMediaCredentials.DEFAULT_TTL_SECONDS
        val iceServers = mutableListOf<JitsiIceServer>()

        val iceArray = json.optJSONArray("iceServers")
        if (iceArray != null) {
            for (i in 0 until iceArray.length()) {
                val item = iceArray.optJSONObject(i) ?: continue
                parseIceServerObject(item)?.let { iceServers.add(it) }
            }
        }
        val turnObj = json.optJSONObject("turn")
        if (turnObj != null) {
            parseIceServerObject(turnObj)?.let { iceServers.add(it) }
        }
        return JitsiMediaCredentials(
            jwtToken = token,
            serverUrlOverride = serverUrl,
            iceServers = iceServers,
            ttlSeconds = ttlSeconds
        )
    }

    private fun parseIceServerObject(obj: JSONObject): JitsiIceServer? {
        val urls = mutableListOf<String>()
        val urlsAny = obj.opt("urls") ?: obj.opt("url")
        when (urlsAny) {
            is JSONArray -> {
                for (i in 0 until urlsAny.length()) {
                    val u = urlsAny.optString(i).trim()
                    if (u.isNotEmpty()) urls.add(u)
                }
            }
            is String -> {
                val u = urlsAny.trim()
                if (u.isNotEmpty()) urls.add(u)
            }
        }
        if (urls.isEmpty()) return null
        val username = obj.optString("username").trim()
        val credential = obj.optString("credential").trim()
            .ifEmpty { obj.optString("password").trim() }
        return JitsiIceServer(urls = urls, username = username, credential = credential)
    }
}
