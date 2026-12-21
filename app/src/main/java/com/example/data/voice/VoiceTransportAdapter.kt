package com.example.data.voice

import kotlinx.coroutines.flow.StateFlow

enum class VoiceProviderType(val wireValue: String, val displayLabel: String) {
    LIVEKIT("LIVEKIT", "LiveKit HD"),
    AGORA("AGORA", "Agora Ultra-Low Latency"),
    JITSI("JITSI", "Jitsi Unlimited");

    companion object {
        fun fromWire(raw: String?): VoiceProviderType = when (raw?.trim()?.uppercase()) {
            "LIVEKIT" -> LIVEKIT
            "AGORA" -> AGORA
            else -> JITSI
        }
    }
}

enum class VoiceSessionPhase {
    IDLE,
    CONNECTING,
    CONNECTED,
    RECONNECTING,
    FAILED
}

data class VoiceIceServer(
    val urls: List<String>,
    val username: String = "",
    val credential: String = ""
)

data class VoiceMediaCredentials(
    val provider: VoiceProviderType,
    val token: String = "",
    val serverUrl: String = "",
    val appId: String = "",
    val channelId: String = "",
    val participantIdentity: String = "",
    val participantNumericUid: Long = 0L,
    val ttlSeconds: Int = 600,
    val quotaRemainingMins: Int? = null,
    val iceServers: List<VoiceIceServer> = emptyList()
)

data class VoiceSessionState(
    val provider: VoiceProviderType = VoiceProviderType.JITSI,
    val phase: VoiceSessionPhase = VoiceSessionPhase.IDLE,
    val channelId: String = "",
    val isMuted: Boolean = true,
    val participantCount: Int = 1,
    val epoch: Long = 0L,
    val lastError: String? = null
)

data class VoiceFailoverConfig(
    val enableLiveKit: Boolean = true,
    val enableAgora: Boolean = true,
    val forceVoiceProvider: String = "",
    val voiceTokenEndpoint: String = ""
)

/**
 * Unified voice transport abstraction allowing the room UI and ViewModel to seamlessly
 * switch between LiveKit, Agora, and Jitsi without leaking SDK-specific types.
 */
interface VoiceTransportAdapter {
    val provider: VoiceProviderType
    val state: StateFlow<VoiceSessionState>
    val remoteSpeakingUids: StateFlow<Set<String>>

    fun connect(
        credentials: VoiceMediaCredentials,
        displayName: String,
        startMuted: Boolean
    )

    fun setMuted(muted: Boolean)

    fun setParticipantVolume(participantId: String, volume: Float)

    fun disconnect()
}
