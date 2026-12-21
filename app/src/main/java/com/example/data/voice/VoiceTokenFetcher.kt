package com.example.data.voice

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

sealed class VoiceTokenFetchResult {
    data class Success(val credentials: VoiceMediaCredentials) : VoiceTokenFetchResult()
    data class QuotaOrOutageFailure(
        val httpCode: Int,
        val message: String,
        val suggestedFallback: VoiceProviderType? = null
    ) : VoiceTokenFetchResult()
    data class AuthOrConfigFailure(val message: String) : VoiceTokenFetchResult()
}

/**
 * Fetches multi-provider voice credentials from the Railway/Vercel Quota Router (`POST /api/voice-token`)
 * and reports active session minutes to `POST /api/voice-usage`.
 */
object VoiceTokenFetcher {
    private const val TAG = "VoiceTokenFetcher"
    private const val CONNECT_TIMEOUT_MS = 4_000
    private const val READ_TIMEOUT_MS = 4_500

    suspend fun fetchVoiceCredentials(
        endpointUrl: String,
        roomId: String,
        channelId: String,
        displayName: String,
        role: String,
        preferredProvider: VoiceProviderType? = null,
        excludeProviders: Set<VoiceProviderType> = emptySet()
    ): VoiceTokenFetchResult = withContext(Dispatchers.IO) {
        val cleanUrl = endpointUrl.trim()
        if (cleanUrl.isBlank() || (!cleanUrl.startsWith("https://") && !cleanUrl.startsWith("http://"))) {
            return@withContext VoiceTokenFetchResult.AuthOrConfigFailure("Voice token endpoint is not configured.")
        }
        val user = Firebase.auth.currentUser
            ?: return@withContext VoiceTokenFetchResult.AuthOrConfigFailure("Sign in required for voice token.")

        val idToken = runCatching { user.getIdToken(false).await().token }.getOrNull().orEmpty()
        if (idToken.isBlank()) {
            return@withContext VoiceTokenFetchResult.AuthOrConfigFailure("Could not retrieve Firebase ID token.")
        }

        var conn: HttpURLConnection? = null
        try {
            val url = URL(cleanUrl)
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Authorization", "Bearer $idToken")
            }

            val payload = JSONObject().apply {
                put("roomId", roomId.take(80))
                put("roomName", channelId.take(80))
                put("displayName", displayName.ifBlank { "Voktalk_User" }.take(60))
                put("role", role.ifBlank { "listener" })
                if (preferredProvider != null) {
                    put("preferredProvider", preferredProvider.wireValue)
                }
                if (excludeProviders.isNotEmpty()) {
                    put("excludeProviders", JSONArray(excludeProviders.map { it.wireValue }))
                }
            }

            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(payload.toString())
            }

            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val bodyText = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()

            if (code in 200..299) {
                val json = JSONObject(bodyText)
                val provider = VoiceProviderType.fromWire(json.optString("provider", "JITSI"))
                val iceList = buildList {
                    val iceArr = json.optJSONArray("iceServers")
                    if (iceArr != null) {
                        for (i in 0 until iceArr.length()) {
                            val obj = iceArr.optJSONObject(i) ?: continue
                            val urlsArr = obj.optJSONArray("urls")
                            val urls = buildList {
                                if (urlsArr != null) {
                                    for (j in 0 until urlsArr.length()) {
                                        val u = urlsArr.optString(j)
                                        if (u.isNotBlank()) add(u)
                                    }
                                }
                            }
                            if (urls.isNotEmpty()) {
                                add(
                                    VoiceIceServer(
                                        urls = urls,
                                        username = obj.optString("username"),
                                        credential = obj.optString("credential")
                                    )
                                )
                            }
                        }
                    }
                }
                val quotaRemaining = if (json.has("quotaRemainingMins") && !json.isNull("quotaRemainingMins")) {
                    json.optInt("quotaRemainingMins")
                } else {
                    null
                }
                VoiceTokenFetchResult.Success(
                    VoiceMediaCredentials(
                        provider = provider,
                        token = json.optString("token"),
                        serverUrl = json.optString("serverUrl"),
                        appId = json.optString("appId"),
                        channelId = json.optString("channelId", channelId).ifBlank { channelId },
                        participantIdentity = json.optString("participantIdentity", user.uid),
                        participantNumericUid = json.optLong("numericUid", 0L),
                        ttlSeconds = json.optInt("ttlSeconds", 600),
                        quotaRemainingMins = quotaRemaining,
                        iceServers = iceList
                    )
                )
            } else if (code == 402 || code == 429 || code == 503 || code >= 500) {
                val errJson = runCatching { JSONObject(bodyText) }.getOrNull()
                val errMsg = errJson?.optString("error").orEmpty().ifBlank { "Voice router HTTP $code" }
                val fallback = errJson?.optString("fallbackProvider")?.takeIf { it.isNotBlank() }
                    ?.let { VoiceProviderType.fromWire(it) }
                VoiceTokenFetchResult.QuotaOrOutageFailure(code, errMsg, fallback)
            } else {
                val errMsg = runCatching { JSONObject(bodyText).optString("error") }.getOrNull()
                    ?.takeIf { it.isNotBlank() } ?: "Voice token rejected (HTTP $code)"
                VoiceTokenFetchResult.AuthOrConfigFailure(errMsg)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Voice token fetch exception: ${e.message}")
            VoiceTokenFetchResult.QuotaOrOutageFailure(0, e.message ?: "Network error contacting voice router")
        } finally {
            conn?.disconnect()
        }
    }

    suspend fun reportVoiceUsageMinutes(
        usageEndpointUrl: String,
        provider: VoiceProviderType,
        roomId: String,
        minutes: Double
    ) = withContext(Dispatchers.IO) {
        val cleanUrl = usageEndpointUrl.trim()
        if (cleanUrl.isBlank() || minutes <= 0.0) return@withContext
        val user = Firebase.auth.currentUser ?: return@withContext
        val idToken = runCatching { user.getIdToken(false).await().token }.getOrNull().orEmpty()
        if (idToken.isBlank()) return@withContext

        var conn: HttpURLConnection? = null
        try {
            conn = (URL(cleanUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 3_000
                readTimeout = 3_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Authorization", "Bearer $idToken")
            }
            val body = JSONObject().apply {
                put("provider", provider.wireValue)
                put("roomId", roomId.take(80))
                put("minutes", minutes)
            }
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(body.toString()) }
            conn.responseCode
        } catch (_: Exception) {
            // Usage telemetry is best-effort and never interrupts active audio
        } finally {
            conn?.disconnect()
        }
    }
}
