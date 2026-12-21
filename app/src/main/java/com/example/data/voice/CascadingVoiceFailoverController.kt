package com.example.data.voice

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * 2-Layer Cascading Voice Failover Controller (`LiveKit -> Agora -> Jitsi`):
 *
 * - Layer 1 (Preventive): Evaluates Firebase Remote Config kill-switches (`enable_livekit`,
 *   `enable_agora`, `force_voice_provider`) and the Railway Quota Router (`POST /api/voice-token`).
 * - Layer 2 (Reactive): Monitors a 4.5-second connect timeout or HTTP 402/429/503 / SDK error
 *   and atomically advances to the next provider in the chain while triggering a room-level
 *   `(voiceProvider, voiceProviderEpoch)` lock update in Firestore so all room members move together.
 */
class CascadingVoiceFailoverController(
    private val connectTimeoutMs: Long = DEFAULT_CONNECT_TIMEOUT_MS
) {
    private val _activeProvider = MutableStateFlow(VoiceProviderType.JITSI)
    val activeProvider: StateFlow<VoiceProviderType> = _activeProvider.asStateFlow()

    private val _activeEpoch = MutableStateFlow(0L)
    val activeEpoch: StateFlow<Long> = _activeEpoch.asStateFlow()

    private val _failedProvidersInSession = MutableStateFlow<Set<VoiceProviderType>>(emptySet())
    val failedProvidersInSession: StateFlow<Set<VoiceProviderType>> = _failedProvidersInSession.asStateFlow()

    private val _failoverStatusNote = MutableStateFlow<String?>(null)
    val failoverStatusNote: StateFlow<String?> = _failoverStatusNote.asStateFlow()

    private var watchdogJob: Job? = null

    fun resetSession(initialProvider: VoiceProviderType = VoiceProviderType.JITSI, epoch: Long = 0L) {
        watchdogJob?.cancel()
        watchdogJob = null
        _failedProvidersInSession.value = emptySet()
        _activeProvider.value = initialProvider
        _activeEpoch.value = epoch
        _failoverStatusNote.value = null
    }

    /**
     * Resolves which provider should be attempted given Remote Config flags, the room's
     * locked provider, and any providers that already failed in this session.
     */
    fun resolveTargetProvider(
        config: VoiceFailoverConfig,
        roomLockedProvider: VoiceProviderType?,
        roomEpoch: Long
    ): VoiceProviderType {
        // 1. Emergency Remote Config force override wins immediately
        val forced = config.forceVoiceProvider.trim().uppercase()
        if (forced in setOf("LIVEKIT", "AGORA", "JITSI")) {
            return VoiceProviderType.fromWire(forced)
        }

        val failed = _failedProvidersInSession.value
        val hasVoiceRouter = config.voiceTokenEndpoint.isNotBlank()

        // 2. If room already locked a provider at epoch > 0 and it's allowed + healthy, match all peers
        if (roomEpoch > 0L && roomLockedProvider != null && roomLockedProvider !in failed) {
            if (isProviderEligible(roomLockedProvider, config, hasVoiceRouter)) {
                return roomLockedProvider
            }
        }

        // 3. Default cascading preference order: LiveKit -> Agora -> Jitsi
        val chain = orderedChain(config, hasVoiceRouter)
        return chain.firstOrNull { it !in failed } ?: VoiceProviderType.JITSI
    }

    /**
     * Starts a 4.5-second watchdog while a non-Jitsi provider is connecting. If the provider
     * fails to reach CONNECTED in time, automatically invokes [onFailoverToNext] with the next
     * provider in the cascade.
     */
    fun armConnectWatchdog(
        scope: CoroutineScope,
        attemptingProvider: VoiceProviderType,
        config: VoiceFailoverConfig,
        isConnectedCheck: () -> Boolean,
        onFailoverToNext: (nextProvider: VoiceProviderType, reason: String) -> Unit
    ) {
        watchdogJob?.cancel()
        if (attemptingProvider == VoiceProviderType.JITSI) return
        watchdogJob = scope.launch {
            delay(connectTimeoutMs)
            if (!isConnectedCheck()) {
                val next = recordFailureAndAdvance(
                    failedProvider = attemptingProvider,
                    config = config,
                    reason = "${attemptingProvider.displayLabel} connect timeout (${connectTimeoutMs}ms)"
                )
                onFailoverToNext(next, "${attemptingProvider.displayLabel} timed out — switching to ${next.displayLabel}")
            }
        }
    }

    fun disarmWatchdog() {
        watchdogJob?.cancel()
        watchdogJob = null
    }

    fun markConnected(provider: VoiceProviderType, epoch: Long) {
        disarmWatchdog()
        _activeProvider.value = provider
        if (epoch >= _activeEpoch.value) {
            _activeEpoch.value = epoch
        }
        _failoverStatusNote.value = null
    }

    fun recordFailureAndAdvance(
        failedProvider: VoiceProviderType,
        config: VoiceFailoverConfig,
        reason: String
    ): VoiceProviderType {
        disarmWatchdog()
        val updatedFailed = _failedProvidersInSession.value + failedProvider
        _failedProvidersInSession.value = updatedFailed
        val next = nextProviderInChain(
            current = failedProvider,
            config = config,
            failedProviders = updatedFailed,
            hasVoiceRouter = config.voiceTokenEndpoint.isNotBlank()
        )
        _activeProvider.value = next
        _failoverStatusNote.value = "Switched to ${next.displayLabel} ($reason)"
        return next
    }

    companion object {
        const val DEFAULT_CONNECT_TIMEOUT_MS = 4_500L

        fun isProviderEligible(
            provider: VoiceProviderType,
            config: VoiceFailoverConfig,
            hasVoiceRouter: Boolean
        ): Boolean = when (provider) {
            VoiceProviderType.LIVEKIT -> config.enableLiveKit && hasVoiceRouter
            VoiceProviderType.AGORA -> config.enableAgora && hasVoiceRouter
            VoiceProviderType.JITSI -> true
        }

        fun orderedChain(
            config: VoiceFailoverConfig,
            hasVoiceRouter: Boolean
        ): List<VoiceProviderType> = buildList {
            if (isProviderEligible(VoiceProviderType.LIVEKIT, config, hasVoiceRouter)) {
                add(VoiceProviderType.LIVEKIT)
            }
            if (isProviderEligible(VoiceProviderType.AGORA, config, hasVoiceRouter)) {
                add(VoiceProviderType.AGORA)
            }
            add(VoiceProviderType.JITSI)
        }

        fun nextProviderInChain(
            current: VoiceProviderType,
            config: VoiceFailoverConfig,
            failedProviders: Set<VoiceProviderType> = emptySet(),
            hasVoiceRouter: Boolean = config.voiceTokenEndpoint.isNotBlank()
        ): VoiceProviderType {
            val forced = config.forceVoiceProvider.trim().uppercase()
            if (forced in setOf("LIVEKIT", "AGORA", "JITSI")) {
                return VoiceProviderType.fromWire(forced)
            }
            val chain = orderedChain(config, hasVoiceRouter)
            val currentIdx = chain.indexOf(current)
            val candidates = if (currentIdx >= 0 && currentIdx + 1 < chain.size) {
                chain.subList(currentIdx + 1, chain.size)
            } else {
                chain
            }
            return candidates.firstOrNull { it !in failedProviders && it != current }
                ?: VoiceProviderType.JITSI
        }
    }
}
