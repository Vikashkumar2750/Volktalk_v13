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
 * Lightweight background DNS + TLS/HTTP connection warmer for the configured Jitsi server
 * and optional dynamic JWT token service. Warming endpoints at shell startup and on Call-tab
 * entry eliminates cold DNS/TLS handshake stalls (~400-1500ms) when tapping Call or Answer.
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
        val cleanServer = serverUrl.trim()
        val urls = buildList {
            if (cleanServer.startsWith("https://", ignoreCase = true) || cleanServer.startsWith("http://", ignoreCase = true)) {
                add(cleanServer)
                val base = cleanServer.trimEnd('/')
                add("$base/config.js")
            }
            listOf(tokenEndpointUrl, voiceTokenEndpointUrl)
                .map { it.trim() }
                .filter { it.startsWith("https://", ignoreCase = true) || it.startsWith("http://", ignoreCase = true) }
                .forEach { add(it) }
        }.distinct()
        if (urls.isEmpty()) return

        scope.launch(Dispatchers.IO) {
            urls.forEach { rawUrl ->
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
                path.endsWith("/config.js", ignoreCase = true) -> "/config.js"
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
