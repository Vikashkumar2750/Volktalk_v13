package com.example.data.jitsi

import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.URL
import java.util.concurrent.ConcurrentHashMap

/**
 * Resolves the voice server's DNS and wakes the token services before the user taps a room.
 * The Jitsi SDK opens its own sockets, so an HTTP request to the voice server from here would not
 * be reused; only the DNS lookup is shared. The token services are called from this process and may
 * be asleep on their host, so those get a real request.
 */
object JitsiConnectionWarmer {
    private const val TAG = "JitsiConnectionWarmer"
    private const val WARM_COOLDOWN_MS = 120_000L
    private const val CONNECT_TIMEOUT_MS = 3_000

    private val lastWarmedByOrigin = ConcurrentHashMap<String, Long>()

    fun warmEndpoints(
        scope: CoroutineScope,
        serverUrl: String,
        tokenEndpointUrl: String = "",
        voiceTokenEndpointUrl: String = ""
    ) {
        val serverHost = runCatching { URL(serverUrl.trim()).host }.getOrNull().orEmpty()
        if (serverHost.isNotBlank()) {
            scope.launch(Dispatchers.IO) { runCatching { InetAddress.getAllByName(serverHost) } }
        }
        val urls = listOf(tokenEndpointUrl, voiceTokenEndpointUrl)
            .map { it.trim() }
            .filter { it.startsWith("https://", ignoreCase = true) || it.startsWith("http://", ignoreCase = true) }
            .distinct()
        if (urls.isEmpty()) return

        urls.forEach { rawUrl ->
            scope.launch(Dispatchers.IO) {
                warmSingleEndpoint(rawUrl)
            }
        }
    }

    private fun warmSingleEndpoint(rawUrl: String) {
        try {
            val parsed = URL(rawUrl)
            val host = parsed.host.orEmpty()
            if (host.isBlank()) return
            val path = parsed.path?.takeIf { it.isNotBlank() } ?: "/"
            val portSuffix = if (parsed.port > 0) ":${parsed.port}" else ""
            val cacheKey = "${parsed.protocol}://$host:${if (parsed.port > 0) parsed.port else parsed.defaultPort}$path"
            val now = System.currentTimeMillis()
            val last = lastWarmedByOrigin[cacheKey] ?: 0L
            if (now - last < WARM_COOLDOWN_MS) return
            lastWarmedByOrigin[cacheKey] = now

            // 1. Prime system DNS cache
            runCatching { InetAddress.getAllByName(host) }

            // 2. Prime TCP + TLS session ticket cache via lightweight HEAD request
            val probePath = when {
                path.contains("/api/", ignoreCase = true) -> "/health"
                else -> "/"
            }
            val probeUrl = URL("${parsed.protocol}://$host$portSuffix$probePath")
            val conn = (probeUrl.openConnection() as? HttpURLConnection) ?: return
            try {
                conn.requestMethod = "HEAD"
                conn.connectTimeout = CONNECT_TIMEOUT_MS
                conn.readTimeout = CONNECT_TIMEOUT_MS
                conn.instanceFollowRedirects = false
                conn.useCaches = false
                conn.connect()
                conn.responseCode
            } finally {
                conn.disconnect()
            }
        } catch (e: Exception) {
            Log.d(TAG, "Warmup skipped for $rawUrl: ${e.message}")
        }
    }
}
