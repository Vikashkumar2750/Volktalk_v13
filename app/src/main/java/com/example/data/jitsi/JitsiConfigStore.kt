package com.example.data.jitsi

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.config.RemoteConfigManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

private val Context.jitsiDataStore: DataStore<Preferences> by preferencesDataStore(name = "vdaa_jitsi_prefs")

data class JitsiServerConfig(
    val serverUrl: String = DEFAULT_COMMUNITY_URL,
    val jwtToken: String = "",
    val tokenEndpointUrl: String = "",
    val isSelfHosted: Boolean = RemoteConfigManager.DEFAULT_IS_SELF_HOSTED
) {
    val isSelfHostedVps: Boolean
        get() = isSelfHosted || isOwnServer(serverUrl)

    val isCommunityLive: Boolean
        get() = serverUrl.trimEnd('/') == DEFAULT_COMMUNITY_URL

    val isJitsiOrg: Boolean
        get() = serverUrl.trimEnd('/') == PUBLIC_SANDBOX_URL

    val hasDynamicTokenService: Boolean
        get() = tokenEndpointUrl.isNotBlank() && jwtToken.isBlank()

    companion object {
        // Open community Jitsi instance supporting instant WebRTC rooms without moderator login walls
        const val DEFAULT_COMMUNITY_URL = "https://meet.ffmuc.net"
        // Self-hosted docker-jitsi-meet VPS endpoint from Blueprint §8.1
        const val SELF_HOSTED_VPS_URL = "https://meet.voktalk.in"
        // Phones that saved the server before the move to voktalk.in
        private const val OLD_SELF_HOSTED_URL = "https://meet.voktalk.com"
        const val PUBLIC_SANDBOX_URL = "https://meet.jit.si"

        fun isOwnServer(url: String): Boolean =
            url.trimEnd('/').let { it == SELF_HOSTED_VPS_URL || it == OLD_SELF_HOSTED_URL }
    }
}

class JitsiConfigStore(context: Context) {
    private val appContext = context.applicationContext

    private object Keys {
        val SERVER_URL = stringPreferencesKey("jitsi_server_url")
        val JWT_TOKEN = stringPreferencesKey("jitsi_jwt_token")
        val TOKEN_ENDPOINT_URL = stringPreferencesKey("jitsi_token_endpoint_url")
    }

    val configFlow: Flow<JitsiServerConfig> = combine(
        appContext.jitsiDataStore.data,
        RemoteConfigManager.config
    ) { prefs, remoteCfg ->
        val rawUrl = prefs[Keys.SERVER_URL]?.trim()?.trimEnd('/').orEmpty()
        val jwt = prefs[Keys.JWT_TOKEN].orEmpty()
        val localTokenEndpoint = prefs[Keys.TOKEN_ENDPOINT_URL]?.trim()?.trimEnd('/').orEmpty()
        val tokenEndpoint = localTokenEndpoint.ifBlank { remoteCfg.jitsiTokenEndpoint }
        val hasAuth = jwt.isNotBlank() || tokenEndpoint.isNotBlank()
        val candidateUrl = rawUrl.ifBlank { remoteCfg.jitsiServerUrl }
        val resolvedUrl = RemoteConfigManager.resolveSafeJitsiServerUrl(candidateUrl, hasAuthCredentials = hasAuth)
        val resolvedSelfHosted = if (rawUrl.isBlank()) {
            remoteCfg.isSelfHosted
        } else {
            JitsiServerConfig.isOwnServer(resolvedUrl) ||
                (remoteCfg.isSelfHosted && resolvedUrl == remoteCfg.jitsiServerUrl)
        }
        JitsiServerConfig(
            serverUrl = resolvedUrl,
            jwtToken = jwt,
            tokenEndpointUrl = tokenEndpoint,
            isSelfHosted = resolvedSelfHosted
        ).also { resolved ->
            latestResolvedConfig = resolved
        }
    }

    companion object {
        @Volatile
        var latestResolvedConfig: JitsiServerConfig = JitsiServerConfig()
            internal set
    }

    suspend fun saveConfig(
        serverUrl: String,
        jwtToken: String,
        tokenEndpointUrl: String = ""
    ) {
        val normalizedServer = normalizeUrl(serverUrl)
        val normalizedTokenEndpoint = normalizeOptionalUrl(tokenEndpointUrl)
        appContext.jitsiDataStore.edit { prefs ->
            prefs[Keys.SERVER_URL] = normalizedServer
            prefs[Keys.JWT_TOKEN] = jwtToken.trim()
            prefs[Keys.TOKEN_ENDPOINT_URL] = normalizedTokenEndpoint
        }
    }

    private fun normalizeUrl(raw: String): String {
        val trimmed = raw.trim().trimEnd('/')
        if (trimmed.isBlank()) return JitsiServerConfig.DEFAULT_COMMUNITY_URL
        return if (trimmed.startsWith("https://") || trimmed.startsWith("http://")) {
            trimmed
        } else {
            "https://$trimmed"
        }
    }

    private fun normalizeOptionalUrl(raw: String): String {
        val trimmed = raw.trim().trimEnd('/')
        if (trimmed.isBlank()) return ""
        return if (trimmed.startsWith("https://") || trimmed.startsWith("http://")) {
            trimmed
        } else {
            "https://$trimmed"
        }
    }
}
