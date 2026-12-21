package com.example.data.config

import android.util.Log
import com.example.BuildConfig
import com.google.firebase.Firebase
import com.google.firebase.remoteconfig.remoteConfig
import com.google.firebase.remoteconfig.remoteConfigSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AppRemoteConfig(
    val jitsiServerUrl: String = RemoteConfigManager.DEFAULT_JITSI_SERVER_URL,
    val jitsiTokenEndpoint: String = RemoteConfigManager.DEFAULT_JITSI_TOKEN_ENDPOINT,
    val isSelfHosted: Boolean = RemoteConfigManager.DEFAULT_IS_SELF_HOSTED,
    val adsEnabled: Boolean = RemoteConfigManager.DEFAULT_ADS_ENABLED,
    val enableLiveKit: Boolean = RemoteConfigManager.DEFAULT_ENABLE_LIVEKIT,
    val enableAgora: Boolean = RemoteConfigManager.DEFAULT_ENABLE_AGORA,
    val forceVoiceProvider: String = RemoteConfigManager.DEFAULT_FORCE_VOICE_PROVIDER,
    val voiceTokenEndpoint: String = RemoteConfigManager.DEFAULT_VOICE_TOKEN_ENDPOINT,
    val lastFetchedAtMs: Long = 0L
) {
    fun toVoiceFailoverConfig(): com.example.data.voice.VoiceFailoverConfig =
        com.example.data.voice.VoiceFailoverConfig(
            enableLiveKit = enableLiveKit,
            enableAgora = enableAgora,
            forceVoiceProvider = forceVoiceProvider,
            voiceTokenEndpoint = voiceTokenEndpoint
        )
}

/**
 * Centralized Firebase Remote Config manager enabling zero-downtime migration from Phase 1
 * (free public Jitsi server with mandatory attribution) to Phase 2 (self-hosted Jitsi KVM VPS
 * + Railway JWT Token Service with white-label branding), remote ad control, and Phase 4
 * cascading voice provider kill-switches (`LiveKit -> Agora -> Jitsi`) without an app update.
 */
object RemoteConfigManager {
    private const val TAG = "VoktalkRemoteConfig"

    const val KEY_JITSI_SERVER_URL = "jitsi_server_url"
    const val KEY_JITSI_TOKEN_ENDPOINT = "jitsi_token_endpoint"
    const val KEY_IS_SELF_HOSTED = "is_self_hosted"
    const val KEY_ADS_ENABLED = "ads_enabled"
    const val KEY_ENABLE_LIVEKIT = "enable_livekit"
    const val KEY_ENABLE_AGORA = "enable_agora"
    const val KEY_FORCE_VOICE_PROVIDER = "force_voice_provider"
    const val KEY_VOICE_TOKEN_ENDPOINT = "voice_token_endpoint"

    const val DEFAULT_JITSI_SERVER_URL = "https://meet.ffmuc.net"
    const val DEFAULT_JITSI_TOKEN_ENDPOINT = ""
    const val DEFAULT_IS_SELF_HOSTED = false
    const val DEFAULT_ADS_ENABLED = false
    const val DEFAULT_ENABLE_LIVEKIT = true
    const val DEFAULT_ENABLE_AGORA = true
    const val DEFAULT_FORCE_VOICE_PROVIDER = ""
    const val DEFAULT_VOICE_TOKEN_ENDPOINT = ""

    /**
     * Ensures anonymous SDK clients never hit meet.jit.si's mandatory moderator OAuth login wall
     * (which blocks WebRTC audio silently in embedded views) unless explicit JWT credentials are supplied.
     * Self-hosted VPS URLs pushed via Remote Config pass through untouched.
     */
    fun resolveSafeJitsiServerUrl(rawUrl: String, hasAuthCredentials: Boolean = false): String {
        val trimmed = rawUrl.trim().trimEnd('/')
        if (trimmed.isBlank()) return DEFAULT_JITSI_SERVER_URL
        val normalized = if (trimmed.startsWith("https://") || trimmed.startsWith("http://")) {
            trimmed
        } else {
            "https://$trimmed"
        }
        return if (!hasAuthCredentials && normalized.equals("https://meet.jit.si", ignoreCase = true)) {
            DEFAULT_JITSI_SERVER_URL
        } else {
            normalized
        }
    }

    private val _config = MutableStateFlow(AppRemoteConfig())
    val config: StateFlow<AppRemoteConfig> = _config.asStateFlow()

    @Volatile
    private var initialized = false

    fun initializeAndFetch() {
        try {
            val remoteConfig = Firebase.remoteConfig
            if (!initialized) {
                val configSettings = remoteConfigSettings {
                    minimumFetchIntervalInSeconds = if (BuildConfig.DEBUG) 0L else 3600L
                }
                remoteConfig.setConfigSettingsAsync(configSettings)
                remoteConfig.setDefaultsAsync(
                    mapOf(
                        KEY_JITSI_SERVER_URL to DEFAULT_JITSI_SERVER_URL,
                        KEY_JITSI_TOKEN_ENDPOINT to DEFAULT_JITSI_TOKEN_ENDPOINT,
                        KEY_IS_SELF_HOSTED to DEFAULT_IS_SELF_HOSTED,
                        KEY_ADS_ENABLED to DEFAULT_ADS_ENABLED,
                        KEY_ENABLE_LIVEKIT to DEFAULT_ENABLE_LIVEKIT,
                        KEY_ENABLE_AGORA to DEFAULT_ENABLE_AGORA,
                        KEY_FORCE_VOICE_PROVIDER to DEFAULT_FORCE_VOICE_PROVIDER,
                        KEY_VOICE_TOKEN_ENDPOINT to DEFAULT_VOICE_TOKEN_ENDPOINT
                    )
                )
                initialized = true
                publishSnapshot(remoteConfig)
            }

            remoteConfig.fetchAndActivate()
                .addOnCompleteListener { task ->
                    if (task.isSuccessful) {
                        publishSnapshot(remoteConfig)
                        Log.i(
                            TAG,
                            "Remote Config activated: server=${_config.value.jitsiServerUrl}, " +
                                "tokenEndpointConfigured=${_config.value.jitsiTokenEndpoint.isNotBlank()}, " +
                                "voiceRouterConfigured=${_config.value.voiceTokenEndpoint.isNotBlank()}, " +
                                "livekit=${_config.value.enableLiveKit}, agora=${_config.value.enableAgora}, " +
                                "force=${_config.value.forceVoiceProvider}"
                        )
                    } else {
                        Log.w(TAG, "Remote Config fetch skipped/failed: ${task.exception?.message}")
                        publishSnapshot(remoteConfig)
                    }
                }
        } catch (e: Exception) {
            Log.w(TAG, "Remote Config unavailable; using safe defaults: ${e.message}")
        }
    }

    private fun publishSnapshot(remoteConfig: com.google.firebase.remoteconfig.FirebaseRemoteConfig) {
        val rawUrl = remoteConfig.getString(KEY_JITSI_SERVER_URL).trim().trimEnd('/')
        val tokenEndpoint = remoteConfig.getString(KEY_JITSI_TOKEN_ENDPOINT).trim().trimEnd('/')
        val selfHosted = remoteConfig.getBoolean(KEY_IS_SELF_HOSTED)
        val normalizedUrl = resolveSafeJitsiServerUrl(
            rawUrl,
            hasAuthCredentials = tokenEndpoint.isNotBlank() || selfHosted
        )
        val adsOn = remoteConfig.getBoolean(KEY_ADS_ENABLED)
        val enableLk = remoteConfig.getBoolean(KEY_ENABLE_LIVEKIT)
        val enableAg = remoteConfig.getBoolean(KEY_ENABLE_AGORA)
        val forceProvider = remoteConfig.getString(KEY_FORCE_VOICE_PROVIDER).trim().uppercase()
        val voiceEndpoint = remoteConfig.getString(KEY_VOICE_TOKEN_ENDPOINT).trim().trimEnd('/')
        _config.value = AppRemoteConfig(
            jitsiServerUrl = normalizedUrl,
            jitsiTokenEndpoint = tokenEndpoint,
            isSelfHosted = selfHosted,
            adsEnabled = adsOn,
            enableLiveKit = enableLk,
            enableAgora = enableAg,
            forceVoiceProvider = forceProvider,
            voiceTokenEndpoint = voiceEndpoint,
            lastFetchedAtMs = System.currentTimeMillis()
        )
    }
}
