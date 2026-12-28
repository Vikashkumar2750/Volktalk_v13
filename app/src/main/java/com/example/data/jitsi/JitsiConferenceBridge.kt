package com.example.data.jitsi

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import androidx.localbroadcastmanager.content.LocalBroadcastManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.jitsi.meet.sdk.BroadcastEvent
import org.jitsi.meet.sdk.BroadcastIntentHelper
import org.jitsi.meet.sdk.JitsiMeet
import org.jitsi.meet.sdk.JitsiMeetConferenceOptions
import org.jitsi.meet.sdk.JitsiMeetOngoingConferenceService
import org.jitsi.meet.sdk.JitsiMeetUserInfo
import org.jitsi.meet.sdk.JitsiMeetView
import com.example.data.audio.RemoteVoiceMixer
import com.example.data.audio.VdaaWebRtcAudioManager
import com.example.data.youtube.YouTubeRoomService
import org.json.JSONArray
import org.json.JSONObject
import java.net.URL

enum class JitsiSessionPhase {
    IDLE,
    CONNECTING,
    CONNECTED,
    TERMINATED,
    ERROR
}

enum class JitsiLogLevel {
    INFO,
    QUALITY,
    ERROR
}

data class JitsiDebugLogEntry(
    val id: String,
    val timestampMs: Long,
    val timestampLabel: String,
    val level: JitsiLogLevel,
    val eventName: String,
    val message: String
)

data class JitsiBridgeState(
    val phase: JitsiSessionPhase = JitsiSessionPhase.IDLE,
    val serverUrl: String = JitsiServerConfig.DEFAULT_COMMUNITY_URL,
    val roomName: String = "",
    val participantCount: Int = 1,
    val sdkAudioMuted: Boolean = true,
    val connectionQuality: String = "Standby",
    val lastError: String? = null,
    val statusDetail: String = "Standby",
    val isSilentPreconnect: Boolean = false,
    /** True once the server has answered and the conference handshake is under way. */
    val handshakeStarted: Boolean = false,
    val screenShareAllowed: Boolean = false,
    val isLocalScreenSharing: Boolean = false,
    val remoteScreenSharingActive: Boolean = false,
    val remoteScreenSharingUserId: String? = null,
    val remoteScreenSharingName: String? = null
)

data class PeerCallAcceptedSignal(
    val sessionId: String,
    val senderUid: String,
    val roomName: String,
    val receivedAtMs: Long = System.currentTimeMillis()
)

data class CallMediaAudioSync(
    val senderUid: String,
    val videoId: String,
    val playing: Boolean,
    val positionSeconds: Long,
    val title: String = "",
    val updatedAtEpochMs: Long = System.currentTimeMillis()
)

/**
 * Listener interface mirroring Jitsi Meet conference lifecycle callbacks for Compose screens
 * such as VoiceRoomScreen on top of jitsi-meet-sdk 11.x BroadcastEvents.
 */
interface JitsiMeetViewListener {
    fun onConferenceWillJoin(data: Map<String, Any?>) {}
    fun onConferenceJoined(data: Map<String, Any?>) {}
    fun onConferenceTerminated(data: Map<String, Any?>) {}
    fun onConferenceError(data: Map<String, Any?>) {}
    fun onParticipantJoined(data: Map<String, Any?>) {}
    fun onParticipantLeft(data: Map<String, Any?>) {}
    fun onParticipantsInfoChanged(data: Map<String, Any?>) {}
    fun onConnectionQualityChanged(data: Map<String, Any?>) {}
    fun onReadyToClose() {}
}

/**
 * Native Android Jitsi WebRTC bridge powered by org.jitsi.react:jitsi-meet-sdk.
 * Runs in audio-only mode while Vdaa Talk's custom Compose UI retains full control over
 * the 10 speaker seats, microphone precedence, and random 1-to-1 calling flow.
 */
class JitsiConferenceBridge(context: Context) {
    private val appContext = context.applicationContext
    private val broadcastManager = LocalBroadcastManager.getInstance(appContext)

    private val _state = MutableStateFlow(JitsiBridgeState())
    val state: StateFlow<JitsiBridgeState> = _state.asStateFlow()

    private val _participantVolumes = MutableStateFlow<Map<String, Float>>(emptyMap())
    val participantVolumes: StateFlow<Map<String, Float>> = _participantVolumes.asStateFlow()

    private val _remoteSpeakingUids = MutableStateFlow<Set<String>>(emptySet())
    val remoteSpeakingUids: StateFlow<Set<String>> = _remoteSpeakingUids.asStateFlow()

    private val _peerCallAccepted = MutableStateFlow<PeerCallAcceptedSignal?>(null)
    val peerCallAccepted: StateFlow<PeerCallAcceptedSignal?> = _peerCallAccepted.asStateFlow()

    private val _remoteCallMediaAudio = MutableStateFlow<CallMediaAudioSync?>(null)
    val remoteCallMediaAudio: StateFlow<CallMediaAudioSync?> = _remoteCallMediaAudio.asStateFlow()

    private val connectTiming = AudioConnectTiming()
    private val _lastConnectTiming = MutableStateFlow<AudioConnectTiming.Report?>(null)
    /** Stage-by-stage duration of the most recent successful connection. */
    val lastConnectTiming: StateFlow<AudioConnectTiming.Report?> = _lastConnectTiming.asStateFlow()

    /** Starts the connection clock at the user's tap, before any token or server work. */
    fun markConnectRequested(roomName: String) {
        connectTiming.start(roomName.trim(), SystemClock.elapsedRealtime())
    }

    /** App user id behind each Jitsi participant, learned from the messages that participant sends. */
    private val participantIdToUserId = mutableMapOf<String, String>()
    private val volumeDisplayNames = mutableMapOf<String, String>()
    private var localIdentityUserId: String = ""
    private var localIdentityRoom: String = ""
    private val volumeReapplyRunnable = Runnable { applyParticipantVolumes() }
    private val participantIdToDisplayName = mutableMapOf<String, String>()

    private var meetView: JitsiMeetView? = null
    private var meetViewOwnedByActivity = false
    private var receiverRegistered = false
    private var currentJoinedRoom: String? = null
    private var currentJoinedServer: String? = null
    private var currentJwtToken: String? = null
    private var currentIceServers: List<JitsiIceServer> = emptyList()
    private var pendingJoinOptions: JitsiMeetConferenceOptions? = null
    private var activeJoinOptions: JitsiMeetConferenceOptions? = null
    @Volatile
    private var desiredAudioMuted: Boolean = true
    @Volatile
    private var hasReceivedAudioMutedEvent: Boolean = false
    @Volatile
    private var joinedWithAudioPermission: Boolean = true
    @Volatile
    private var joinedWithScreenShareAllowed: Boolean = false
    @Volatile
    private var awaitingLocalScreenShareToggle: Boolean = false
    @Volatile
    private var pendingStartScreenShareOnConnect: Boolean = false
    /** While true the room is connected behind the preview screen: mic muted and playout silenced. */
    @Volatile
    private var silentPreconnectActive: Boolean = false
        set(value) {
            field = value
            VdaaWebRtcAudioManager.setPlayoutMuted(value)
        }
    @Volatile
    private var silentPreconnectClaimed: Boolean = false
    @Volatile
    private var noiseCancellationEnabled: Boolean = true
    @Volatile
    private var farFieldVoiceBoostEnabled: Boolean = true
    @Volatile
    private var joinedNoiseCancellation: Boolean = true
    @Volatile
    private var joinedFarFieldVoiceBoost: Boolean = true

    fun setAntiFanVoiceClarityEnabled(enabled: Boolean) {
        setAudioProcessingPreferences(
            noiseCancellationEnabled = enabled,
            farFieldVoiceBoostEnabled = farFieldVoiceBoostEnabled,
            reapplyIfLive = false
        )
    }

    fun setAudioProcessingPreferences(
        noiseCancellationEnabled: Boolean,
        farFieldVoiceBoostEnabled: Boolean,
        reapplyIfLive: Boolean = false
    ) {
        // Noise cancellation is permanently auto-enabled for crystal-clear calls & rooms.
        val effectiveNc = true
        this.noiseCancellationEnabled = effectiveNc
        this.farFieldVoiceBoostEnabled = farFieldVoiceBoostEnabled
        VdaaWebRtcAudioManager.updateFieldTrials(
            noiseCancellationEnabled = effectiveNc,
            farFieldVoiceBoostEnabled = farFieldVoiceBoostEnabled
        )
        val livePhase = _state.value.phase
        if (livePhase != JitsiSessionPhase.CONNECTED && livePhase != JitsiSessionPhase.CONNECTING) {
            return
        }
        val configBundle = buildAudioProcessingConfigBundle(
            noiseCancellationEnabled = noiseCancellationEnabled,
            farFieldVoiceBoostEnabled = farFieldVoiceBoostEnabled
        )
        val dispatchOverwrite = Runnable {
            try {
                broadcastManager.sendBroadcast(BroadcastIntentHelper.buildOverwriteConfigIntent(configBundle))
            } catch (_: Throwable) {
            }
        }
        if (Looper.myLooper() == Looper.getMainLooper()) {
            dispatchOverwrite.run()
        } else {
            mainHandler.post(dispatchOverwrite)
        }
        val changedSinceJoin = noiseCancellationEnabled != joinedNoiseCancellation ||
            farFieldVoiceBoostEnabled != joinedFarFieldVoiceBoost
        if (reapplyIfLive && livePhase == JitsiSessionPhase.CONNECTED && changedSinceJoin) {
            val activeRoom = currentJoinedRoom?.takeIf { it.isNotBlank() } ?: return
            val activeServer = currentJoinedServer?.takeIf { it.isNotBlank() } ?: _state.value.serverUrl
            val targetName = currentJoinedDisplayName.ifBlank { "Vdaa_Speaker" }
            joinAudioConferenceInternal(
                serverUrl = activeServer,
                roomName = activeRoom,
                displayName = targetName,
                jwtToken = currentJwtToken.orEmpty(),
                iceServers = currentIceServers,
                startMuted = desiredAudioMuted,
                isAutomaticRetry = false,
                silentPreconnect = silentPreconnectActive,
                hasAudioPermission = joinedWithAudioPermission,
                allowScreenShare = joinedWithScreenShareAllowed
            )
        }
    }

    private fun buildAudioConstraintsBundle(
        noiseCancellationEnabled: Boolean,
        farFieldVoiceBoostEnabled: Boolean
    ): Bundle {
        val audioConstraints = Bundle().apply {
            putBoolean("echoCancellation", true)
            putBoolean("noiseSuppression", true)
            putBoolean("autoGainControl", farFieldVoiceBoostEnabled)
            putBoolean("highpassFilter", true)
        }
        return Bundle().apply {
            putBundle("audio", audioConstraints)
        }
    }

    private fun buildAudioProcessingConfigBundle(
        noiseCancellationEnabled: Boolean,
        farFieldVoiceBoostEnabled: Boolean
    ): Bundle {
        val audioQualityConfig = Bundle().apply {
            putBoolean("stereo", false)
            putInt("opusMaxAverageBitrate", if (farFieldVoiceBoostEnabled) 48000 else 36000)
        }
        return Bundle().apply {
            putBoolean("disableNS", false)
            putBoolean("disableAEC", false)
            putBoolean("disableAGC", !farFieldVoiceBoostEnabled)
            putBoolean("disableHPF", false)
            putBoolean("disableAP", false)
            putBoolean("enableOpusDtx", false)
            putBoolean("enableOpusRed", true)
            putBundle("audioQuality", audioQualityConfig)
            putBundle(
                "constraints",
                buildAudioConstraintsBundle(true, farFieldVoiceBoostEnabled)
            )
        }
    }
    private var muteCorrectionAttempts: Int = 0
    private val mainHandler = Handler(Looper.getMainLooper())
    private var currentJoinedDisplayName: String = "Vdaa_Speaker"
    private var localJitsiParticipantId: String? = null
    private var localShareUserId: String = ""
    private var localShareDisplayName: String = ""
    private var screenShareReinforceRunnable: Runnable? = null
    private var connectRetryCount: Int = 0
    @Volatile
    private var lastJoinRequestedAtMs: Long = 0L
    @Volatile
    private var awaitingNewSessionAfterAbort: Boolean = false
    @Volatile
    private var currentConferenceWillJoinSeen: Boolean = false
    @Volatile
    private var intentionalLeaveInProgress: Boolean = false
    @Volatile
    private var engineWarmedUp: Boolean = false
    @Volatile
    private var lastWarmupAbortAtMs: Long = 0L
    @Volatile
    private var lastLeaveAtMs: Long = 0L
    private var pendingJoinDispatchRunnable: Runnable? = null
    private var connectionWatchdogRunnable: Runnable? = null
    private val pendingMuteVerifyRunnables = mutableListOf<Runnable>()
    private val pendingCallAcceptReinforceRunnables = mutableListOf<Runnable>()
    @Volatile
    private var pendingCallAcceptedSessionId: String = ""
    @Volatile
    private var pendingCallAcceptedUserId: String = ""
    private val remoteParticipantIds = mutableSetOf<String>()
    private val remoteSpeakingLastSeenMs = mutableMapOf<String, Long>()
    private val remoteSpeakingExpiryRunnable = Runnable { pruneStaleRemoteSpeakers() }
    private val listeners = linkedSetOf<JitsiMeetViewListener>()

    private fun clearRemoteSpeakingState() {
        mainHandler.removeCallbacks(remoteSpeakingExpiryRunnable)
        remoteSpeakingLastSeenMs.clear()
        _remoteSpeakingUids.value = emptySet()
    }

    private fun cancelScreenShareReinforcement() {
        screenShareReinforceRunnable?.let { mainHandler.removeCallbacks(it) }
        screenShareReinforceRunnable = null
    }

    private fun clearScreenShareTracking() {
        cancelScreenShareReinforcement()
        awaitingLocalScreenShareToggle = false
        pendingStartScreenShareOnConnect = false
        localJitsiParticipantId = null
        participantIdToDisplayName.clear()
        participantIdToUserId.clear()
        _remoteCallMediaAudio.value = null
    }

    private fun pruneStaleRemoteSpeakers() {
        val now = System.currentTimeMillis()
        val iterator = remoteSpeakingLastSeenMs.entries.iterator()
        var changed = false
        while (iterator.hasNext()) {
            val entry = iterator.next()
            if (now - entry.value >= REMOTE_SPEAKING_TTL_MS) {
                iterator.remove()
                changed = true
            }
        }
        if (changed) {
            _remoteSpeakingUids.value = remoteSpeakingLastSeenMs.keys.toSet()
        }
        if (remoteSpeakingLastSeenMs.isNotEmpty()) {
            mainHandler.removeCallbacks(remoteSpeakingExpiryRunnable)
            mainHandler.postDelayed(remoteSpeakingExpiryRunnable, 600L)
        }
    }

    private fun cancelPendingMuteVerifications() {
        pendingMuteVerifyRunnables.forEach { mainHandler.removeCallbacks(it) }
        pendingMuteVerifyRunnables.clear()
    }

    private fun clearCallAcceptedTracking() {
        pendingCallAcceptReinforceRunnables.forEach { mainHandler.removeCallbacks(it) }
        pendingCallAcceptReinforceRunnables.clear()
        pendingCallAcceptedSessionId = ""
        pendingCallAcceptedUserId = ""
        _peerCallAccepted.value = null
    }

    private fun cancelConnectionWatchdog() {
        connectionWatchdogRunnable?.let { mainHandler.removeCallbacks(it) }
        connectionWatchdogRunnable = null
    }

    private fun cancelPendingJoinDispatch() {
        pendingJoinDispatchRunnable?.let { mainHandler.removeCallbacks(it) }
        pendingJoinDispatchRunnable = null
    }

    private fun armConnectionWatchdog(expectedRoom: String, timeoutMs: Long = CONNECT_WATCHDOG_TIMEOUT_MS) {
        cancelConnectionWatchdog()
        val runnable = Runnable {
            if (currentJoinedRoom != expectedRoom || _state.value.phase != JitsiSessionPhase.CONNECTING) {
                return@Runnable
            }
            val activeServer = currentJoinedServer ?: _state.value.serverUrl
            val retryJwt = currentJwtToken.orEmpty()
            // Always retry on the EXACT same server so both 1-to-1 callers / room participants
            // never get split across different Jitsi servers.
            if (connectRetryCount < MAX_AUTO_RETRIES) {
                connectRetryCount += 1
                Log.w(TAG, "Jitsi join stalled for $expectedRoom — retrying on $activeServer (attempt ${connectRetryCount + 1})")
                val retryMuted = desiredAudioMuted
                val retryName = currentJoinedDisplayName
                try {
                    broadcastManager.sendBroadcast(BroadcastIntentHelper.buildHangUpIntent())
                    meetView?.abort()
                } catch (_: Exception) {
                }
                currentJoinedRoom = null
                joinAudioConferenceInternal(
                    serverUrl = activeServer,
                    roomName = expectedRoom,
                    displayName = retryName,
                    jwtToken = retryJwt,
                    iceServers = currentIceServers,
                    startMuted = retryMuted,
                    isAutomaticRetry = true,
                    silentPreconnect = silentPreconnectActive,
                    hasAudioPermission = joinedWithAudioPermission,
                    allowScreenShare = joinedWithScreenShareAllowed
                )
            } else {
                val msg = "Audio server timed out — tap Reconnect"
                Log.e(TAG, "Jitsi connection timed out for $expectedRoom on $activeServer")
                _state.value = _state.value.copy(
                    phase = JitsiSessionPhase.ERROR,
                    connectionQuality = "Error",
                    lastError = msg,
                    statusDetail = msg
                )
                val errPayload = mapOf("error" to msg, "source" to "CONNECT_TIMEOUT")
                listeners.toList().forEach { it.onConferenceError(errPayload) }
            }
        }
        connectionWatchdogRunnable = runnable
        mainHandler.postDelayed(runnable, timeoutMs)
    }

    internal fun isEventForDifferentRoom(eventData: Map<String, Any?>): Boolean {
        val expected = currentJoinedRoom?.trim()?.lowercase()?.takeIf { it.isNotBlank() } ?: return false
        val rawUrl = eventData["url"]?.toString()?.trim()?.lowercase().orEmpty()
        if (rawUrl.isBlank()) return false
        val slug = rawUrl.substringBefore('?').substringBefore('#').trimEnd('/').substringAfterLast('/')
        if (slug.isBlank()) return false
        return slug != expected
    }

    private fun shouldIgnoreStaleTermination(eventData: Map<String, Any?>): Boolean {
        if (isEventForDifferentRoom(eventData)) {
            Log.d(TAG, "Ignoring stale termination for previous room: url=${eventData["url"]} active=$currentJoinedRoom")
            return true
        }
        if (currentJoinedRoom != null &&
            _state.value.phase == JitsiSessionPhase.CONNECTING &&
            awaitingNewSessionAfterAbort &&
            !currentConferenceWillJoinSeen &&
            (System.currentTimeMillis() - lastJoinRequestedAtMs) < STALE_TERMINATION_GUARD_MS
        ) {
            Log.d(TAG, "Ignoring async termination from aborted prior session while joining $currentJoinedRoom")
            return true
        }
        return false
    }

    private fun dispatchSetAudioMutedBroadcast(muted: Boolean) {
        val dispatch = Runnable {
            try {
                val intent = BroadcastIntentHelper.buildSetAudioMutedIntent(muted)
                broadcastManager.sendBroadcast(intent)
            } catch (e: Exception) {
                Log.w(TAG, "Failed to send SET_AUDIO_MUTED broadcast: ${e.message}")
            }
        }
        if (Looper.myLooper() == Looper.getMainLooper()) {
            dispatch.run()
        } else {
            mainHandler.post(dispatch)
        }
    }

    private fun scheduleMuteReinforcement(delaysMs: List<Long>) {
        cancelPendingMuteVerifications()
        delaysMs.forEach { delayMs ->
            val runnable = Runnable {
                if (currentJoinedRoom == null && activeJoinOptions == null) return@Runnable
                val targetMuted = desiredAudioMuted
                // Re-dispatch if SDK hasn't yet confirmed AUDIO_MUTED_CHANGED or drifted from desired state
                if (!hasReceivedAudioMutedEvent || _state.value.sdkAudioMuted != targetMuted) {
                    dispatchSetAudioMutedBroadcast(targetMuted)
                }
            }
            pendingMuteVerifyRunnables.add(runnable)
            mainHandler.postDelayed(runnable, delayMs)
        }
    }

    fun addListener(listener: JitsiMeetViewListener) {
        listeners.add(listener)
        registerReceiverIfNeeded()
    }

    fun removeListener(listener: JitsiMeetViewListener) {
        listeners.remove(listener)
    }

    private val eventReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent == null) return
            val event = BroadcastEvent(intent)
            handleBroadcastEvent(event.type, event.data?.toMap() ?: emptyMap())
        }
    }

    internal fun handleBroadcastEvent(
        type: BroadcastEvent.Type?,
        eventData: Map<String, Any?> = emptyMap()
    ) {
        when (type) {
            BroadcastEvent.Type.CONFERENCE_WILL_JOIN -> {
                if (currentJoinedRoom == null && activeJoinOptions == null) {
                    return
                }
                if (isEventForDifferentRoom(eventData)) {
                    return
                }
                currentConferenceWillJoinSeen = true
                awaitingNewSessionAfterAbort = false
                connectTiming.markHandshake(SystemClock.elapsedRealtime())
                // Signaling has started cleanly — give the handshake ample grace so the watchdog never aborts mid-connect
                currentJoinedRoom?.let { armConnectionWatchdog(it, CONNECT_WILL_JOIN_GRACE_MS) }
                _state.value = _state.value.copy(
                    phase = JitsiSessionPhase.CONNECTING,
                    connectionQuality = "Connecting",
                    lastError = null,
                    statusDetail = "Connecting audio...",
                    isSilentPreconnect = silentPreconnectActive,
                    handshakeStarted = true
                )
                listeners.toList().forEach { it.onConferenceWillJoin(eventData) }
            }
            BroadcastEvent.Type.CONFERENCE_JOINED -> {
                if (currentJoinedRoom == null && activeJoinOptions == null) {
                    // User exited before join handshake finished; immediately abort the late join
                    try {
                        broadcastManager.sendBroadcast(BroadcastIntentHelper.buildSetAudioMutedIntent(true))
                        broadcastManager.sendBroadcast(BroadcastIntentHelper.buildHangUpIntent())
                        meetView?.abort()
                        JitsiMeetOngoingConferenceService.abort(appContext)
                    } catch (_: Throwable) {
                    }
                    return
                }
                if (isEventForDifferentRoom(eventData)) {
                    return
                }
                cancelConnectionWatchdog()
                connectRetryCount = 0
                currentConferenceWillJoinSeen = true
                awaitingNewSessionAfterAbort = false
                intentionalLeaveInProgress = false
                val quality = eventData["connectionQuality"]?.toString()?.takeIf { it.isNotBlank() } ?: "Good"
                muteCorrectionAttempts = 0
                _state.value = _state.value.copy(
                    phase = JitsiSessionPhase.CONNECTED,
                    connectionQuality = quality,
                    lastError = null,
                    statusDetail = "Voice audio live",
                    handshakeStarted = true
                )
                connectTiming.finish(SystemClock.elapsedRealtime())?.let { report ->
                    _lastConnectTiming.value = report
                    Log.i(TAG, "Audio connected: ${report.summary()}")
                }
                // Enforce authoritative desiredAudioMuted once conference joins and verify aggressively until SDK confirms
                dispatchSetAudioMutedBroadcast(desiredAudioMuted)
                scheduleMuteReinforcement(
                    if (!desiredAudioMuted) FAST_UNMUTE_VERIFY_DELAYS_MS else listOf(250L, 800L)
                )
                if (pendingCallAcceptedSessionId.isNotBlank() && pendingCallAcceptedUserId.isNotBlank()) {
                    sendCallAcceptedEndpointPayload(pendingCallAcceptedSessionId, pendingCallAcceptedUserId)
                }
                applyParticipantVolumes()
                listeners.toList().forEach { it.onConferenceJoined(eventData) }
                val participantsPayload = HashMap(eventData).apply {
                    put("participantCount", _state.value.participantCount)
                    put("source", "CONFERENCE_JOINED")
                }
                listeners.toList().forEach { it.onParticipantsInfoChanged(participantsPayload) }
                listeners.toList().forEach {
                    it.onConnectionQualityChanged(mapOf("quality" to quality, "source" to "CONFERENCE_JOINED"))
                }
                requestParticipantsInfo()
                if (_state.value.screenShareAllowed) {
                    ensureVideoReceptionEnabled()
                }
                if (pendingStartScreenShareOnConnect && _state.value.screenShareAllowed) {
                    pendingStartScreenShareOnConnect = false
                    val pendingUid = localShareUserId
                    val pendingName = localShareDisplayName
                    mainHandler.postDelayed({
                        if (_state.value.phase == JitsiSessionPhase.CONNECTED &&
                            _state.value.screenShareAllowed &&
                            !_state.value.isLocalScreenSharing
                        ) {
                            toggleScreenShare(enabled = true, userId = pendingUid, displayName = pendingName)
                        }
                    }, 350L)
                }
            }
            BroadcastEvent.Type.CONFERENCE_TERMINATED -> {
                if (shouldIgnoreStaleTermination(eventData)) {
                    return
                }
                val errorMsg = eventData["error"]?.toString()
                val droppedRoom = currentJoinedRoom
                val droppedServer = currentJoinedServer
                val droppedJwt = currentJwtToken.orEmpty()
                val droppedIce = currentIceServers
                val droppedMuted = desiredAudioMuted
                val droppedName = currentJoinedDisplayName
                val droppedSilent = silentPreconnectActive
                val droppedHasPerm = joinedWithAudioPermission
                val droppedAllowScreenShare = joinedWithScreenShareAllowed
                val wasIntentional = intentionalLeaveInProgress

                // If an active session dropped unexpectedly due to transient network/ICE error,
                // seamlessly auto-recover once on the exact same server instead of dropping the user.
                if (!wasIntentional &&
                    !droppedRoom.isNullOrBlank() &&
                    !droppedServer.isNullOrBlank() &&
                    !errorMsg.isNullOrBlank() &&
                    connectRetryCount < MAX_AUTO_RETRIES
                ) {
                    connectRetryCount += 1
                    Log.w(TAG, "Unexpected Jitsi drop ($errorMsg) for $droppedRoom — auto-reconnecting on $droppedServer")
                    currentJoinedRoom = null
                    joinAudioConferenceInternal(
                        serverUrl = droppedServer,
                        roomName = droppedRoom,
                        displayName = droppedName,
                        jwtToken = droppedJwt,
                        iceServers = droppedIce,
                        startMuted = droppedMuted,
                        isAutomaticRetry = true,
                        silentPreconnect = droppedSilent,
                        hasAudioPermission = droppedHasPerm,
                        allowScreenShare = droppedAllowScreenShare
                    )
                    return
                }

                cancelConnectionWatchdog()
                cancelPendingJoinDispatch()
                cancelPendingMuteVerifications()
                desiredAudioMuted = true
                hasReceivedAudioMutedEvent = false
                joinedWithScreenShareAllowed = false
                silentPreconnectActive = false
                silentPreconnectClaimed = false
                awaitingNewSessionAfterAbort = false
                currentConferenceWillJoinSeen = false
                intentionalLeaveInProgress = false
                muteCorrectionAttempts = 0
                currentJoinedRoom = null
                currentJoinedServer = null
                currentJwtToken = null
                currentIceServers = emptyList()
                activeJoinOptions = null
                remoteParticipantIds.clear()
                clearRemoteSpeakingState()
                clearScreenShareTracking()
                clearCallAcceptedTracking()
                val quality = if (errorMsg.isNullOrBlank()) "Ended" else "Error"
                _state.value = _state.value.copy(
                    phase = if (errorMsg.isNullOrBlank()) JitsiSessionPhase.TERMINATED else JitsiSessionPhase.ERROR,
                    participantCount = 1,
                    connectionQuality = quality,
                    lastError = errorMsg,
                    statusDetail = errorMsg?.take(90) ?: "Audio ended",
                    isSilentPreconnect = false,
                    screenShareAllowed = false,
                    isLocalScreenSharing = false,
                    remoteScreenSharingActive = false,
                    remoteScreenSharingUserId = null,
                    remoteScreenSharingName = null
                )
                listeners.toList().forEach { it.onConferenceTerminated(eventData) }
                if (!errorMsg.isNullOrBlank()) {
                    val errorPayload = HashMap(eventData).apply {
                        put("error", errorMsg)
                        put("source", "CONFERENCE_TERMINATED")
                    }
                    listeners.toList().forEach { it.onConferenceError(errorPayload) }
                    listeners.toList().forEach {
                        it.onConnectionQualityChanged(
                            mapOf("quality" to "Error", "error" to errorMsg, "source" to "CONFERENCE_TERMINATED")
                        )
                    }
                }
            }
            BroadcastEvent.Type.AUDIO_MUTED_CHANGED -> {
                val mutedRaw = eventData["muted"]
                val isMuted = when (mutedRaw) {
                    is Boolean -> mutedRaw
                    else -> when (mutedRaw?.toString()?.trim()?.lowercase()) {
                        "false", "0" -> false
                        "true", "1" -> true
                        else -> true
                    }
                }
                hasReceivedAudioMutedEvent = true
                _state.value = _state.value.copy(sdkAudioMuted = isMuted)
                // If SDK silently reverted mute state after connecting, immediately correct it to desiredAudioMuted
                if (_state.value.phase == JitsiSessionPhase.CONNECTED &&
                    isMuted != desiredAudioMuted &&
                    muteCorrectionAttempts < 6
                ) {
                    muteCorrectionAttempts += 1
                    scheduleMuteReinforcement(listOf(220L, 700L))
                }
            }
            BroadcastEvent.Type.PARTICIPANT_JOINED -> {
                val isLocal = eventData["isLocal"]?.toString()?.toBooleanStrictOrNull() == true
                val pid = eventData["participantId"]?.toString()?.takeIf { it.isNotBlank() }
                val name = eventData["name"]?.toString()?.trim().orEmpty()
                if (isLocal) {
                    if (pid != null) {
                        localJitsiParticipantId = pid
                    }
                } else {
                    if (pid != null) {
                        remoteParticipantIds.add(pid)
                        if (name.isNotBlank()) {
                            participantIdToDisplayName[pid] = name
                        }
                        announceIdentityTo(pid)
                        applyParticipantVolumes()
                        _state.value = _state.value.copy(
                            participantCount = 1 + remoteParticipantIds.size
                        )
                    } else {
                        _state.value = _state.value.copy(
                            participantCount = (_state.value.participantCount + 1).coerceAtLeast(1)
                        )
                    }
                    if (_state.value.phase == JitsiSessionPhase.CONNECTED && !desiredAudioMuted && _state.value.sdkAudioMuted) {
                        dispatchSetAudioMutedBroadcast(false)
                    }
                    if (_state.value.phase == JitsiSessionPhase.CONNECTED &&
                        pendingCallAcceptedSessionId.isNotBlank() &&
                        pendingCallAcceptedUserId.isNotBlank()
                    ) {
                        sendCallAcceptedEndpointPayload(pendingCallAcceptedSessionId, pendingCallAcceptedUserId)
                    }
                    if (_state.value.isLocalScreenSharing && _state.value.screenShareAllowed) {
                        broadcastScreenShareState(sharing = true)
                    }
                }
                listeners.toList().forEach { it.onParticipantJoined(eventData) }
                val participantsPayload = HashMap(eventData).apply {
                    put("participantCount", _state.value.participantCount)
                    put("source", "PARTICIPANT_JOINED")
                }
                listeners.toList().forEach { it.onParticipantsInfoChanged(participantsPayload) }
                requestParticipantsInfo()
            }
            BroadcastEvent.Type.PARTICIPANT_LEFT -> {
                val isLocal = eventData["isLocal"]?.toString()?.toBooleanStrictOrNull() == true
                val pid = eventData["participantId"]?.toString()?.takeIf { it.isNotBlank() }
                if (!isLocal) {
                    if (pid != null) {
                        remoteParticipantIds.remove(pid)
                        participantIdToDisplayName.remove(pid)
                        participantIdToUserId.remove(pid)
                        val clearRemoteShare = remoteParticipantIds.isEmpty() ||
                            _state.value.remoteScreenSharingUserId == pid
                        _state.value = _state.value.copy(
                            participantCount = 1 + remoteParticipantIds.size,
                            remoteScreenSharingActive = if (clearRemoteShare) false else _state.value.remoteScreenSharingActive,
                            remoteScreenSharingUserId = if (clearRemoteShare) null else _state.value.remoteScreenSharingUserId,
                            remoteScreenSharingName = if (clearRemoteShare) null else _state.value.remoteScreenSharingName
                        )
                    } else {
                        val nextCount = (_state.value.participantCount - 1).coerceAtLeast(1)
                        val clearRemoteShare = nextCount <= 1
                        _state.value = _state.value.copy(
                            participantCount = nextCount,
                            remoteScreenSharingActive = if (clearRemoteShare) false else _state.value.remoteScreenSharingActive,
                            remoteScreenSharingUserId = if (clearRemoteShare) null else _state.value.remoteScreenSharingUserId,
                            remoteScreenSharingName = if (clearRemoteShare) null else _state.value.remoteScreenSharingName
                        )
                    }
                }
                listeners.toList().forEach { it.onParticipantLeft(eventData) }
                val participantsPayload = HashMap(eventData).apply {
                    put("participantCount", _state.value.participantCount)
                    put("source", "PARTICIPANT_LEFT")
                }
                listeners.toList().forEach { it.onParticipantsInfoChanged(participantsPayload) }
                requestParticipantsInfo()
            }
            BroadcastEvent.Type.SCREEN_SHARE_TOGGLED -> {
                val sharing = parseBooleanFlag(eventData["sharing"], defaultValue = false)
                val pid = eventData["participantId"]?.toString()?.trim().orEmpty()
                val isRemoteParticipant = pid.isNotBlank() && (
                    pid in remoteParticipantIds ||
                        (localJitsiParticipantId != null && pid != localJitsiParticipantId)
                    )
                if (isRemoteParticipant) {
                    if (_state.value.screenShareAllowed || !sharing) {
                        val resolvedName = participantIdToDisplayName[pid]
                            ?: _state.value.remoteScreenSharingName
                            ?: "Friend"
                        _state.value = _state.value.copy(
                            remoteScreenSharingActive = sharing,
                            remoteScreenSharingUserId = if (sharing) pid else null,
                            remoteScreenSharingName = if (sharing) resolvedName else null
                        )
                        if (sharing) {
                            ensureVideoReceptionEnabled()
                        }
                    }
                } else {
                    awaitingLocalScreenShareToggle = false
                    if (sharing && !_state.value.screenShareAllowed) {
                        // Safety guard: immediately stop if screen sharing is not allowed in this session
                        try {
                            broadcastManager.sendBroadcast(BroadcastIntentHelper.buildToggleScreenShareIntent(false))
                        } catch (_: Exception) {
                        }
                        _state.value = _state.value.copy(isLocalScreenSharing = false)
                    } else {
                        _state.value = _state.value.copy(isLocalScreenSharing = sharing)
                        broadcastScreenShareState(sharing = sharing)
                        if (sharing) {
                            scheduleScreenShareReinforcement()
                        } else {
                            cancelScreenShareReinforcement()
                        }
                    }
                }
            }
            BroadcastEvent.Type.PARTICIPANTS_INFO_RETRIEVED -> {
                val parsedCount = parseParticipantCount(eventData) ?: _state.value.participantCount
                val normalizedCount = parsedCount.coerceAtLeast(1)
                _state.value = _state.value.copy(participantCount = normalizedCount)
                val normalizedPayload = HashMap(eventData).apply {
                    put("participantCount", normalizedCount)
                    put("source", "PARTICIPANTS_INFO_RETRIEVED")
                }
                listeners.toList().forEach { it.onParticipantsInfoChanged(normalizedPayload) }
            }
            BroadcastEvent.Type.CONFERENCE_FOCUSED -> {
                listeners.toList().forEach {
                    it.onConnectionQualityChanged(
                        mapOf("quality" to _state.value.connectionQuality, "source" to "CONFERENCE_FOCUSED")
                    )
                }
            }
            BroadcastEvent.Type.CONFERENCE_BLURRED -> {
                listeners.toList().forEach {
                    it.onConnectionQualityChanged(
                        mapOf("quality" to _state.value.connectionQuality, "source" to "CONFERENCE_BLURRED")
                    )
                }
            }
            BroadcastEvent.Type.ENDPOINT_TEXT_MESSAGE_RECEIVED -> {
                val rawText = eventData["message"]?.toString() ?: eventData["text"]?.toString()
                learnParticipantIdentity(eventData["senderId"]?.toString(), rawText)
                handleSpeakingEndpointPayload(rawText)
                handleScreenShareEndpointPayload(rawText)
                handleCallMediaAudioEndpointPayload(rawText)
                handleCallAcceptedEndpointPayload(rawText)
                val quality = extractQualityFromEndpointPayload(rawText) ?: eventData["connectionQuality"]?.toString()
                if (!quality.isNullOrBlank()) {
                    _state.value = _state.value.copy(connectionQuality = quality)
                    listeners.toList().forEach {
                        it.onConnectionQualityChanged(
                            HashMap(eventData).apply {
                                put("quality", quality)
                                put("source", "ENDPOINT_MESSAGE")
                            }
                        )
                    }
                }
            }
            BroadcastEvent.Type.READY_TO_CLOSE -> {
                if (shouldIgnoreStaleTermination(eventData)) {
                    return
                }
                cancelConnectionWatchdog()
                cancelPendingJoinDispatch()
                cancelPendingMuteVerifications()
                desiredAudioMuted = true
                hasReceivedAudioMutedEvent = false
                joinedWithScreenShareAllowed = false
                silentPreconnectActive = false
                silentPreconnectClaimed = false
                awaitingNewSessionAfterAbort = false
                currentConferenceWillJoinSeen = false
                intentionalLeaveInProgress = false
                muteCorrectionAttempts = 0
                currentJoinedRoom = null
                currentJoinedServer = null
                currentJwtToken = null
                currentIceServers = emptyList()
                activeJoinOptions = null
                remoteParticipantIds.clear()
                clearRemoteSpeakingState()
                clearScreenShareTracking()
                clearCallAcceptedTracking()
                _state.value = _state.value.copy(
                    phase = JitsiSessionPhase.IDLE,
                    participantCount = 1,
                    connectionQuality = "Standby",
                    statusDetail = "Disconnected",
                    isSilentPreconnect = false,
                    screenShareAllowed = false,
                    isLocalScreenSharing = false,
                    remoteScreenSharingActive = false,
                    remoteScreenSharingUserId = null,
                    remoteScreenSharingName = null
                )
                listeners.toList().forEach { it.onReadyToClose() }
            }
            else -> Unit
        }
    }

    fun requestParticipantsInfo() {
        try {
            broadcastManager.sendBroadcast(
                BroadcastIntentHelper.buildRetrieveParticipantsInfo("vdaa_${System.currentTimeMillis()}")
            )
        } catch (_: Exception) {
        }
    }

    fun reportConnectionQuality(quality: String, details: Map<String, Any?> = emptyMap()) {
        val cleanQuality = quality.trim().ifBlank { "Good" }
        _state.value = _state.value.copy(connectionQuality = cleanQuality)
        val payload = HashMap(details).apply {
            put("quality", cleanQuality)
        }
        listeners.toList().forEach { it.onConnectionQualityChanged(payload) }
    }

    private fun parseParticipantCount(eventData: Map<String, Any?>): Int? {
        val explicitCount = (eventData["participantCount"] as? Number)?.toInt()
            ?: (eventData["count"] as? Number)?.toInt()
            ?: eventData["participantCount"]?.toString()?.toIntOrNull()
        if (explicitCount != null) return explicitCount

        val raw = eventData["participantsInfo"] ?: eventData["participants"]
        return when (raw) {
            is Collection<*> -> raw.size
            is Array<*> -> raw.size
            is String -> {
                val trimmed = raw.trim()
                if (trimmed.startsWith("[")) {
                    try {
                        JSONArray(trimmed).length()
                    } catch (_: Exception) {
                        null
                    }
                } else {
                    null
                }
            }
            else -> null
        }
    }

    private fun handleSpeakingEndpointPayload(rawText: String?) {
        if (rawText.isNullOrBlank()) return
        val trimmed = rawText.trim()
        if (!trimmed.startsWith("{")) return
        try {
            val json = JSONObject(trimmed)
            if (json.optString("type") == "vdaa_speaking") {
                val uid = json.optString("uid").trim()
                if (uid.isNotBlank()) {
                    val speaking = json.optBoolean("speaking", false)
                    if (speaking) {
                        remoteSpeakingLastSeenMs[uid] = System.currentTimeMillis()
                        mainHandler.removeCallbacks(remoteSpeakingExpiryRunnable)
                        mainHandler.postDelayed(remoteSpeakingExpiryRunnable, 600L)
                    } else {
                        remoteSpeakingLastSeenMs.remove(uid)
                        if (remoteSpeakingLastSeenMs.isEmpty()) {
                            mainHandler.removeCallbacks(remoteSpeakingExpiryRunnable)
                        }
                    }
                    _remoteSpeakingUids.value = remoteSpeakingLastSeenMs.keys.toSet()
                }
            }
        } catch (_: Exception) {
        }
    }

    private fun parseBooleanFlag(raw: Any?, defaultValue: Boolean): Boolean = when (raw) {
        is Boolean -> raw
        else -> when (raw?.toString()?.trim()?.lowercase()) {
            "true", "1", "yes" -> true
            "false", "0", "no" -> false
            else -> defaultValue
        }
    }

    internal fun handleScreenShareEndpointPayload(rawText: String?) {
        if (rawText.isNullOrBlank()) return
        val trimmed = rawText.trim()
        if (!trimmed.startsWith("{")) return
        try {
            val json = JSONObject(trimmed)
            if (json.optString("type") == "vdaa_screen_share") {
                val uid = json.optString("uid").trim()
                val name = json.optString("name").trim().ifBlank { "Friend" }
                val sharing = json.optBoolean("sharing", false)
                // Ignore echoed messages from our own UID
                if (uid.isNotBlank() && uid == localShareUserId) return
                // Only reveal remote screen sharing when this conference permits screen sharing
                if (sharing && !_state.value.screenShareAllowed) return
                _state.value = _state.value.copy(
                    remoteScreenSharingActive = sharing,
                    remoteScreenSharingUserId = if (sharing) uid.ifBlank { "remote" } else null,
                    remoteScreenSharingName = if (sharing) name else null
                )
                if (sharing) {
                    ensureVideoReceptionEnabled()
                } else {
                    _remoteCallMediaAudio.value = null
                }
            }
        } catch (_: Exception) {
        }
    }

    internal fun handleCallMediaAudioEndpointPayload(rawText: String?) {
        if (rawText.isNullOrBlank()) return
        val trimmed = rawText.trim()
        if (!trimmed.startsWith("{")) return
        try {
            val json = JSONObject(trimmed)
            if (json.optString("type") == "vdaa_call_media_sync") {
                val uid = json.optString("uid").trim()
                if (uid.isNotBlank() && localShareUserId.isNotBlank() && uid == localShareUserId) {
                    return
                }
                if (!_state.value.screenShareAllowed) return
                val active = json.optBoolean("active", false)
                val videoId = json.optString("videoId").trim()
                if (!active || !YouTubeRoomService.isValidVideoId(videoId)) {
                    _remoteCallMediaAudio.value = null
                    return
                }
                val playing = json.optBoolean("playing", false)
                val pos = json.optLong("pos", 0L).coerceIn(0L, 86_400L)
                val title = json.optString("title").trim().take(120)
                _remoteCallMediaAudio.value = CallMediaAudioSync(
                    senderUid = uid.ifBlank { "remote" },
                    videoId = videoId,
                    playing = playing,
                    positionSeconds = pos,
                    title = title,
                    updatedAtEpochMs = System.currentTimeMillis()
                )
            }
        } catch (_: Exception) {
        }
    }

    fun broadcastCallMediaAudioSync(
        userId: String,
        videoId: String?,
        playing: Boolean,
        positionSeconds: Long,
        title: String = ""
    ) {
        if (_state.value.phase != JitsiSessionPhase.CONNECTED || !_state.value.screenShareAllowed) return
        val cleanId = videoId?.trim().orEmpty()
        val isActive = cleanId.isNotBlank() && YouTubeRoomService.isValidVideoId(cleanId)
        val dispatch = Runnable {
            try {
                val payload = JSONObject().apply {
                    put("type", "vdaa_call_media_sync")
                    put("uid", userId.ifBlank { localShareUserId })
                    put("active", isActive)
                    if (isActive) {
                        put("videoId", cleanId)
                        put("playing", playing)
                        put("pos", positionSeconds.coerceIn(0L, 86_400L))
                        put("title", title.trim().take(120))
                    }
                }.toString()
                broadcastManager.sendBroadcast(
                    BroadcastIntentHelper.buildSendEndpointTextMessageIntent("", payload)
                )
            } catch (_: Exception) {
            }
        }
        if (Looper.myLooper() == Looper.getMainLooper()) {
            dispatch.run()
        } else {
            mainHandler.post(dispatch)
        }
    }

    internal fun handleCallAcceptedEndpointPayload(rawText: String?) {
        if (rawText.isNullOrBlank()) return
        val trimmed = rawText.trim()
        if (!trimmed.startsWith("{")) return
        try {
            val json = JSONObject(trimmed)
            if (json.optString("type") == "vdaa_call_accepted") {
                val sessionId = json.optString("sessionId").trim()
                val senderUid = json.optString("uid").trim()
                if (sessionId.isBlank() || senderUid.isBlank()) return
                // Ignore echoed signals from our own UID
                if (senderUid == pendingCallAcceptedUserId || (localShareUserId.isNotBlank() && senderUid == localShareUserId)) {
                    return
                }
                _peerCallAccepted.value = PeerCallAcceptedSignal(
                    sessionId = sessionId,
                    senderUid = senderUid,
                    roomName = currentJoinedRoom.orEmpty(),
                    receivedAtMs = System.currentTimeMillis()
                )
            }
        } catch (_: Exception) {
        }
    }

    private fun sendCallAcceptedEndpointPayload(sessionId: String, userId: String) {
        if (_state.value.phase != JitsiSessionPhase.CONNECTED) return
        val dispatch = Runnable {
            try {
                val payload = JSONObject().apply {
                    put("type", "vdaa_call_accepted")
                    put("sessionId", sessionId)
                    put("uid", userId)
                }.toString()
                broadcastManager.sendBroadcast(
                    BroadcastIntentHelper.buildSendEndpointTextMessageIntent("", payload)
                )
            } catch (_: Exception) {
            }
        }
        if (Looper.myLooper() == Looper.getMainLooper()) {
            dispatch.run()
        } else {
            mainHandler.post(dispatch)
        }
    }

    /**
     * Broadcasts an ultra-low-latency (~30ms) call-accepted signal over Jitsi's already-open
     * WebRTC data channel so the waiting caller immediately stops ringback and unmutes without
     * waiting 800-1500ms for Firestore transaction + snapshot round-trip.
     */
    fun broadcastCallAcceptedSignal(sessionId: String, userId: String) {
        val cleanSession = sessionId.trim()
        val cleanUid = userId.trim()
        if (cleanSession.isBlank() || cleanUid.isBlank()) return
        pendingCallAcceptReinforceRunnables.forEach { mainHandler.removeCallbacks(it) }
        pendingCallAcceptReinforceRunnables.clear()
        pendingCallAcceptedSessionId = cleanSession
        pendingCallAcceptedUserId = cleanUid
        if (_state.value.phase == JitsiSessionPhase.CONNECTED) {
            sendCallAcceptedEndpointPayload(cleanSession, cleanUid)
        }
        listOf(120L, 350L, 800L).forEach { delayMs ->
            val r = Runnable {
                if (pendingCallAcceptedSessionId == cleanSession && _state.value.phase == JitsiSessionPhase.CONNECTED) {
                    sendCallAcceptedEndpointPayload(cleanSession, cleanUid)
                }
            }
            pendingCallAcceptReinforceRunnables.add(r)
            mainHandler.postDelayed(r, delayMs)
        }
    }

    private fun scheduleScreenShareReinforcement() {
        cancelScreenShareReinforcement()
        val runnable = Runnable {
            if (_state.value.isLocalScreenSharing && _state.value.phase == JitsiSessionPhase.CONNECTED) {
                broadcastScreenShareState(sharing = true)
            }
        }
        screenShareReinforceRunnable = runnable
        mainHandler.postDelayed(runnable, 900L)
    }

    private fun broadcastScreenShareState(sharing: Boolean) {
        if (_state.value.phase != JitsiSessionPhase.CONNECTED) return
        try {
            val payload = JSONObject().apply {
                put("type", "vdaa_screen_share")
                put("uid", localShareUserId)
                put("name", localShareDisplayName.ifBlank { currentJoinedDisplayName })
                put("sharing", sharing)
            }.toString()
            broadcastManager.sendBroadcast(
                BroadcastIntentHelper.buildSendEndpointTextMessageIntent("", payload)
            )
        } catch (_: Exception) {
        }
    }

    /**
     * Starts or stops native Android MediaProjection WebRTC screen sharing via Jitsi SDK.
     * Strictly gated to active conferences joined with [allowScreenShare] = true (2-friend calls only).
     */
    fun toggleScreenShare(
        enabled: Boolean,
        userId: String = "",
        displayName: String = ""
    ): Boolean {
        if (enabled && (!_state.value.screenShareAllowed || _state.value.phase != JitsiSessionPhase.CONNECTED)) {
            Log.w(TAG, "Screen share blocked: allowed=${_state.value.screenShareAllowed} phase=${_state.value.phase}")
            return false
        }
        if (userId.isNotBlank()) {
            localShareUserId = userId.trim()
        }
        if (displayName.isNotBlank()) {
            localShareDisplayName = displayName.trim()
        }
        return try {
            if (enabled) {
                pendingStartScreenShareOnConnect = false
                awaitingLocalScreenShareToggle = true
                val dispatchToggle = Runnable {
                    try {
                        broadcastManager.sendBroadcast(BroadcastIntentHelper.buildToggleScreenShareIntent(true))
                    } catch (e: Exception) {
                        awaitingLocalScreenShareToggle = false
                        Log.e(TAG, "Failed to dispatch screen share broadcast: ${e.message}", e)
                    }
                }
                if (Looper.myLooper() == Looper.getMainLooper()) {
                    dispatchToggle.run()
                } else {
                    mainHandler.post(dispatchToggle)
                }
            } else {
                pendingStartScreenShareOnConnect = false
                awaitingLocalScreenShareToggle = false
                cancelScreenShareReinforcement()
                broadcastManager.sendBroadcast(BroadcastIntentHelper.buildToggleScreenShareIntent(false))
                _state.value = _state.value.copy(isLocalScreenSharing = false)
                broadcastScreenShareState(sharing = false)
            }
            true
        } catch (e: Exception) {
            awaitingLocalScreenShareToggle = false
            Log.e(TAG, "Failed to toggle screen share: ${e.message}", e)
            false
        }
    }

    /**
     * Ensures screen sharing is enabled on the current active conference and triggers screen share
     * immediately (if already connected with screen share enabled) or automatically on CONFERENCE_JOINED
     * (if upgrading from audio-only or still finishing initial connection).
     */
    fun upgradeAndStartScreenShare(
        userId: String = "",
        displayName: String = ""
    ): Boolean {
        if (userId.isNotBlank()) {
            localShareUserId = userId.trim()
        }
        if (displayName.isNotBlank()) {
            localShareDisplayName = displayName.trim()
        }
        val snapshot = _state.value
        if (snapshot.phase == JitsiSessionPhase.CONNECTED && snapshot.screenShareAllowed) {
            return toggleScreenShare(enabled = true, userId = localShareUserId, displayName = localShareDisplayName)
        }
        if (snapshot.phase == JitsiSessionPhase.CONNECTING && snapshot.screenShareAllowed) {
            pendingStartScreenShareOnConnect = true
            return true
        }
        val activeRoom = currentJoinedRoom?.takeIf { it.isNotBlank() } ?: return false
        val activeServer = currentJoinedServer?.takeIf { it.isNotBlank() } ?: snapshot.serverUrl
        val targetDisplay = currentJoinedDisplayName.ifBlank { localShareDisplayName.ifBlank { "Friend" } }
        joinAudioConferenceInternal(
            serverUrl = activeServer,
            roomName = activeRoom,
            displayName = targetDisplay,
            jwtToken = currentJwtToken.orEmpty(),
            iceServers = currentIceServers,
            startMuted = desiredAudioMuted,
            isAutomaticRetry = false,
            silentPreconnect = false,
            hasAudioPermission = joinedWithAudioPermission,
            allowScreenShare = true
        )
        // Re-arm after joinAudioConferenceInternal clears stale tracking
        pendingStartScreenShareOnConnect = true
        return true
    }

    /**
     * Explicitly forces Jitsi out of audio-only and tile-view modes so the remote friend's
     * shared desktop/screen video track is immediately subscribed and rendered full-screen.
     */
    private fun ensureVideoReceptionEnabled() {
        val dispatch = Runnable {
            try {
                broadcastManager.sendBroadcast(
                    Intent(ACTION_SET_AUDIO_ONLY).putExtra("enabled", false)
                )
                broadcastManager.sendBroadcast(
                    Intent(ACTION_SET_TILE_VIEW).putExtra("enabled", false)
                )
            } catch (_: Exception) {
            }
        }
        if (Looper.myLooper() == Looper.getMainLooper()) {
            dispatch.run()
        } else {
            mainHandler.post(dispatch)
        }
    }

    /**
     * Nudges Jitsi conference state when a viewer requests a video stream refresh during screen share.
     */
    fun refreshRemoteVideoFocus() {
        if (_state.value.phase != JitsiSessionPhase.CONNECTED) return
        ensureVideoReceptionEnabled()
        requestParticipantsInfo()
        if (_state.value.isLocalScreenSharing && _state.value.screenShareAllowed) {
            broadcastScreenShareState(sharing = true)
        }
    }

    /**
     * Broadcasts real-time voice-activity status over Jitsi's WebRTC data channel so remote
     * participants see the green speaking border and mic vibration ONLY when this user is speaking.
     */
    fun broadcastSpeakingState(userId: String, speaking: Boolean) {
        val cleanUid = userId.trim()
        if (cleanUid.isBlank()) return
        if (_state.value.phase != JitsiSessionPhase.CONNECTED) return
        try {
            val payload = JSONObject().apply {
                put("type", "vdaa_speaking")
                put("uid", cleanUid)
                put("speaking", speaking)
            }.toString()
            broadcastManager.sendBroadcast(
                BroadcastIntentHelper.buildSendEndpointTextMessageIntent("", payload)
            )
        } catch (_: Exception) {
        }
    }

    private fun extractQualityFromEndpointPayload(rawText: String?): String? {
        if (rawText.isNullOrBlank()) return null
        val trimmed = rawText.trim()
        if (!trimmed.startsWith("{")) return null
        return try {
            val json = JSONObject(trimmed)
            json.optString("connectionQuality").takeIf { it.isNotBlank() }
                ?: json.optString("quality").takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }
    }

    fun attachView(view: JitsiMeetView, ownedByActivity: Boolean = false) {
        val previous = meetView
        if (previous === view) {
            meetViewOwnedByActivity = ownedByActivity
            registerReceiverIfNeeded()
            return
        }
        if (previous != null && !meetViewOwnedByActivity) {
            try {
                previous.abort()
                previous.dispose()
            } catch (_: Exception) {
            }
        }
        meetView = view
        meetViewOwnedByActivity = ownedByActivity
        registerReceiverIfNeeded()
        val optionsToJoin = pendingJoinOptions ?: activeJoinOptions?.takeIf {
            _state.value.phase == JitsiSessionPhase.CONNECTING || _state.value.phase == JitsiSessionPhase.CONNECTED
        }
        pendingJoinOptions = null
        optionsToJoin?.let { opts ->
            try {
                view.join(opts)
            } catch (e: Exception) {
                val msg = e.localizedMessage ?: "Audio connection failed"
                Log.e(TAG, "Failed deferred Jitsi join: ${e.message}", e)
                _state.value = _state.value.copy(
                    phase = JitsiSessionPhase.ERROR,
                    lastError = msg,
                    statusDetail = msg
                )
                val errPayload = mapOf("error" to msg, "source" to "DEFERRED_JOIN_EXCEPTION")
                listeners.toList().forEach { it.onConferenceError(errPayload) }
            }
        }
    }

    fun detachView(view: JitsiMeetView, disposeView: Boolean = false) {
        if (meetView === view) {
            meetView = null
            meetViewOwnedByActivity = false
            engineWarmedUp = false
        }
        try {
            view.abort()
            if (disposeView) {
                view.dispose()
            }
        } catch (_: Exception) {
        }
    }

    /**
     * Pre-boots JitsiMeetView's ReactRootView, Hermes JS runtime, index.android.bundle, and
     * WebRTC native modules while idle on Home/Rooms — without joining any conference or taking
     * Android audio focus. Eliminates the 2.5–4.5s cold-start lag on first room entry.
     */
    fun warmUpEngine(): Boolean {
        val view = meetView ?: return false
        if (engineWarmedUp) return false
        if (currentJoinedRoom != null || pendingJoinOptions != null || activeJoinOptions != null) return false
        if (_state.value.phase != JitsiSessionPhase.IDLE) return false
        engineWarmedUp = true
        val warmupAction = Runnable {
            if (meetView !== view ||
                currentJoinedRoom != null ||
                pendingJoinOptions != null ||
                activeJoinOptions != null ||
                _state.value.phase != JitsiSessionPhase.IDLE
            ) {
                return@Runnable
            }
            try {
                lastWarmupAbortAtMs = System.currentTimeMillis()
                view.abort()
                Log.i(TAG, "Pre-booted Jitsi React Native + WebRTC engine in idle standby")
            } catch (t: Throwable) {
                engineWarmedUp = false
                Log.d(TAG, "Jitsi engine pre-boot skipped: ${t.message}")
            }
        }
        if (Looper.myLooper() == Looper.getMainLooper()) {
            warmupAction.run()
        } else {
            mainHandler.post(warmupAction)
        }
        return true
    }

    internal fun isEngineWarmedUp(): Boolean = engineWarmedUp

    fun joinAudioConference(
        serverUrl: String,
        roomName: String,
        displayName: String,
        jwtToken: String = "",
        startMuted: Boolean = true,
        iceServers: List<JitsiIceServer> = emptyList(),
        silentPreconnect: Boolean = false,
        hasAudioPermission: Boolean = true,
        allowScreenShare: Boolean = false
    ) {
        joinAudioConferenceInternal(
            serverUrl = serverUrl,
            roomName = roomName,
            displayName = displayName,
            jwtToken = jwtToken,
            iceServers = iceServers,
            startMuted = startMuted,
            isAutomaticRetry = false,
            silentPreconnect = silentPreconnect,
            hasAudioPermission = hasAudioPermission,
            allowScreenShare = allowScreenShare
        )
    }

    private fun joinAudioConferenceInternal(
        serverUrl: String,
        roomName: String,
        displayName: String,
        jwtToken: String = "",
        iceServers: List<JitsiIceServer> = emptyList(),
        startMuted: Boolean = true,
        isAutomaticRetry: Boolean = false,
        silentPreconnect: Boolean = false,
        hasAudioPermission: Boolean = true,
        allowScreenShare: Boolean = false
    ) {
        val cleanRoom = roomName.trim()
        if (cleanRoom.isBlank()) return
        val cleanJwt = jwtToken.trim()
        val cleanServer = com.example.data.config.RemoteConfigManager.resolveSafeJitsiServerUrl(
            rawUrl = serverUrl,
            hasAuthCredentials = cleanJwt.isNotBlank()
        )
        Log.i(TAG, "joinAudioConference: server=$cleanServer room=$cleanRoom startMuted=$startMuted silent=$silentPreconnect hasPerm=$hasAudioPermission screenShare=$allowScreenShare retry=$isAutomaticRetry")

        // On the preview screen a newly granted mic reconnects right away, so the user never has to
        // sit through a reconnect later inside the room.
        val permissionUpgraded = (!startMuted || silentPreconnect) && hasAudioPermission && !joinedWithAudioPermission
        val screenShareUpgraded = allowScreenShare && !joinedWithScreenShareAllowed
        if (!isAutomaticRetry &&
            !permissionUpgraded &&
            !screenShareUpgraded &&
            currentJoinedRoom == cleanRoom &&
            currentJoinedServer == cleanServer &&
            (_state.value.phase == JitsiSessionPhase.CONNECTING || _state.value.phase == JitsiSessionPhase.CONNECTED)
        ) {
            if (!silentPreconnect && silentPreconnectActive) {
                silentPreconnectActive = false
                silentPreconnectClaimed = true
                _state.value = _state.value.copy(isSilentPreconnect = false)
            }
            syncAudioMuted(startMuted)
            return
        }

        // If switching server, room, JWT, or upgrading permissions mid-session, cleanly abort prior conference first
        val hadPriorRoom = currentJoinedRoom != null
        if (hadPriorRoom) {
            try {
                if (_state.value.isLocalScreenSharing) {
                    broadcastManager.sendBroadcast(BroadcastIntentHelper.buildToggleScreenShareIntent(false))
                }
                broadcastManager.sendBroadcast(BroadcastIntentHelper.buildHangUpIntent())
                meetView?.abort()
            } catch (_: Exception) {
            }
        }

        registerReceiverIfNeeded()
        cancelPendingJoinDispatch()
        cancelConnectionWatchdog()
        cancelPendingMuteVerifications()
        clearScreenShareTracking()
        clearCallAcceptedTracking()
        if (!isAutomaticRetry) {
            connectRetryCount = 0
        }
        val nowMs = System.currentTimeMillis()
        val hadRecentWarmup = engineWarmedUp && (nowMs - lastWarmupAbortAtMs) in 0L..6_000L
        val hadRecentLeave = (nowMs - lastLeaveAtMs) in 0L..STALE_TERMINATION_GUARD_MS
        connectTiming.markJoinSent(cleanRoom, SystemClock.elapsedRealtime())
        intentionalLeaveInProgress = false
        lastJoinRequestedAtMs = nowMs
        awaitingNewSessionAfterAbort = hadPriorRoom || isAutomaticRetry || hadRecentWarmup || hadRecentLeave
        currentConferenceWillJoinSeen = false
        desiredAudioMuted = startMuted
        hasReceivedAudioMutedEvent = false
        joinedWithAudioPermission = hasAudioPermission
        joinedWithScreenShareAllowed = allowScreenShare
        silentPreconnectActive = silentPreconnect
        silentPreconnectClaimed = !silentPreconnect
        muteCorrectionAttempts = 0
        currentJoinedRoom = cleanRoom
        currentJoinedServer = cleanServer
        currentJwtToken = cleanJwt
        currentIceServers = iceServers.filter { it.hasValidUrls }
        currentJoinedDisplayName = displayName.ifBlank { "Vdaa_Speaker" }
        remoteParticipantIds.clear()
        participantIdToDisplayName.clear()
        participantIdToUserId.clear()

        _state.value = JitsiBridgeState(
            phase = JitsiSessionPhase.CONNECTING,
            serverUrl = cleanServer,
            roomName = cleanRoom,
            participantCount = 1,
            sdkAudioMuted = startMuted,
            connectionQuality = "Connecting",
            statusDetail = when {
                isAutomaticRetry -> "Reconnecting audio..."
                else -> "Connecting audio..."
            },
            isSilentPreconnect = silentPreconnect,
            screenShareAllowed = allowScreenShare,
            isLocalScreenSharing = false,
            remoteScreenSharingActive = false,
            remoteScreenSharingUserId = null,
            remoteScreenSharingName = null
        )

        try {
            val serverUrlObj = URL(cleanServer)
            val userInfo = JitsiMeetUserInfo().apply {
                this.displayName = currentJoinedDisplayName
            }
            // Keep camera 100% muted (no CAMERA permission in manifest) while setting audioOnly=false
            // so jitsi-meet-sdk 11.x AudioModeModule routes natively to Loudspeaker/Headset instead of
            // locking into quiet earpiece/proximity-sensor AUDIO_CALL mode.
            // Preserve the Jitsi server's own low-latency STUN/TURN configuration by default; only pass
            // custom stunServers / iceServers when explicitly returned by a self-hosted token service.
            val prejoinDisabledConfig = Bundle().apply {
                putBoolean("enabled", false)
            }
            val analyticsDisabledConfig = Bundle().apply {
                putBoolean("disabled", true)
            }
            val audioQualityConfig = Bundle().apply {
                putBoolean("stereo", false)
                putInt("opusMaxAverageBitrate", if (farFieldVoiceBoostEnabled) 48000 else 36000)
            }
            val constraintsConfig = buildAudioConstraintsBundle(
                noiseCancellationEnabled = noiseCancellationEnabled,
                farFieldVoiceBoostEnabled = farFieldVoiceBoostEnabled
            )
            joinedNoiseCancellation = noiseCancellationEnabled
            joinedFarFieldVoiceBoost = farFieldVoiceBoostEnabled
            val p2pDisabledConfig = Bundle().apply {
                // CRITICAL: Always route 1-to-1 calls and 2-person rooms directly through the JVB SFU.
                // Enabling P2P under mobile CGNAT/symmetric NAT stalls ICE in 'checking' for 2-3 minutes
                // before falling back to JVB, causing complete voice blackout until timeout.
                putBoolean("enabled", P2P_ENABLED)
                putBoolean("useStunTurn", true)
            }

            val giphyDisabledConfig = Bundle().apply {
                putBoolean("enabled", false)
            }

            val perPersonAudioFlags = Bundle().apply {
                // With SSRC rewriting the server reuses a few shared audio tracks for whoever is
                // talking, so one person could not be muted on this phone. Keep one track per person.
                putBoolean("ssrcRewritingEnabled", false)
            }

            val builder = JitsiMeetConferenceOptions.Builder()
                .setServerURL(serverUrlObj)
                .setRoom(cleanRoom)
                .setSubject(cleanRoom)
                .setUserInfo(userInfo)
                .setAudioOnly(false)
                .setVideoMuted(true)
                .setAudioMuted(startMuted)
                .setFeatureFlag("call-integration.enabled", false)
                .setFeatureFlag("android.audio-focus.disabled", false)
                .setFeatureFlag("welcomepage.enabled", false)
                .setFeatureFlag("prejoinpage.enabled", false)
                .setFeatureFlag("lobby-mode.enabled", false)
                .setFeatureFlag("unsafeRoomWarning.enabled", false)
                .setFeatureFlag("tile-view.enabled", false)
                .setFeatureFlag("add-people.enabled", false)
                .setFeatureFlag("invite.enabled", false)
                .setFeatureFlag("chat.enabled", false)
                .setFeatureFlag("toolbox.enabled", false)
                .setFeatureFlag("filmstrip.enabled", false)
                .setFeatureFlag("fullscreen.enabled", true)
                .setFeatureFlag("recording.enabled", false)
                .setFeatureFlag("live-streaming.enabled", false)
                .setFeatureFlag("pip.enabled", false)
                .setFeatureFlag("notifications.enabled", false)
                .setFeatureFlag("car-mode.enabled", false)
                .setFeatureFlag("speakerstats.enabled", false)
                .setFeatureFlag("close-captions.enabled", false)
                .setFeatureFlag("breakout-rooms.enabled", false)
                .setFeatureFlag("raise-hand.enabled", false)
                .setFeatureFlag("android.screensharing.enabled", allowScreenShare)
                .setConfigOverride("startAudioOnly", false)
                .setConfigOverride("startWithVideoMuted", true)
                .setConfigOverride("startWithAudioMuted", startMuted)
                .setConfigOverride("startAudioMuted", 100)
                .setConfigOverride("startSilent", false)
                .setConfigOverride("disableInitialGUM", false)
                .setConfigOverride("channelLastN", if (allowScreenShare) -1 else 0)
                .setConfigOverride("audioQuality", audioQualityConfig)
                .setConfigOverride("constraints", constraintsConfig)
                .setConfigOverride("enableOpusDtx", false)
                .setConfigOverride("enableOpusRed", true)
                .setConfigOverride("disableSimulcast", true)
                .setConfigOverride("enableSaveLogs", false)
                .setConfigOverride("disableThirdPartyRequests", true)
                .setConfigOverride("dynamicBrandingUrl", "")
                .setConfigOverride("brandingDataUrl", "")
                .setConfigOverride("giphy", giphyDisabledConfig)
                .setConfigOverride("enableClosePage", false)
                .setConfigOverride("disablePolls", true)
                .setConfigOverride("disableReactions", true)
                .setConfigOverride("disableSelfView", true)
                .setConfigOverride("useTurnUdp", true)
                .setConfigOverride("prejoinPageEnabled", false)
                .setConfigOverride("prejoinConfig", prejoinDisabledConfig)
                .setConfigOverride("analytics", analyticsDisabledConfig)
                .setConfigOverride("disableDeepLinking", true)
                .setConfigOverride("enableWelcomePage", false)
                .setConfigOverride("enableLobbyChat", false)
                .setConfigOverride("hideLobbyButton", true)
                .setConfigOverride("enableNoAudioDetection", false)
                .setConfigOverride("enableNoisyMicDetection", false)
                .setConfigOverride("disableNS", !noiseCancellationEnabled)
                .setConfigOverride("disableAEC", false)
                .setConfigOverride("disableAGC", !farFieldVoiceBoostEnabled)
                .setConfigOverride("disableHPF", !noiseCancellationEnabled)
                .setConfigOverride("disableAP", false)
                .setConfigOverride("disableSounds", true)
                .setConfigOverride("disableJoinLeaveSounds", true)
                .setConfigOverride("requireDisplayName", false)
                .setConfigOverride("disableAudioLevels", false)
                .setConfigOverride("enableIceRestart", true)
                .setConfigOverride("p2p", p2pDisabledConfig)
                .setConfigOverride("flags", perPersonAudioFlags)

            // Do NOT pass ArrayList<Bundle> to setConfigOverride("iceServers", ...):
            // jitsi-meet-sdk 11.6.3 stores it via Bundle.putParcelableArrayList, which crashes
            // React Native 0.77.2 Arguments.fromBundle() with "Unsupported type: ArrayList".
            // Self-hosted Jitsi/Prosody natively delivers TURN/STUN credentials over XMPP (XEP-0215).
            if (currentIceServers.isNotEmpty()) {
                Log.i(
                    TAG,
                    "Skipping RN iceServers override (${currentIceServers.size} entries); using server XEP-0215 TURN/STUN"
                )
            }

            if (cleanJwt.isNotBlank()) {
                builder.setToken(cleanJwt)
            }

            val options = builder.build()
            activeJoinOptions = options
            armConnectionWatchdog(cleanRoom)
            val view = meetView
            if (view != null) {
                if (hadPriorRoom || isAutomaticRetry) {
                    val dispatch = Runnable {
                        if (currentJoinedRoom == cleanRoom && activeJoinOptions === options) {
                            try {
                                meetView?.join(options)
                            } catch (e: Exception) {
                                handleJoinException(e)
                            }
                        }
                    }
                    pendingJoinDispatchRunnable = dispatch
                    mainHandler.postDelayed(dispatch, 120L)
                } else {
                    view.join(options)
                }
            } else {
                pendingJoinOptions = options
            }
        } catch (e: Exception) {
            handleJoinException(e)
        }
    }

    private fun handleJoinException(e: Exception) {
        val msg = e.localizedMessage ?: "Could not connect room audio"
        Log.e(TAG, "Could not start Jitsi conference: ${e.message}", e)
        cancelConnectionWatchdog()
        currentJoinedRoom = null
        currentJoinedServer = null
        activeJoinOptions = null
        _state.value = _state.value.copy(
            phase = JitsiSessionPhase.ERROR,
            lastError = msg,
            statusDetail = msg
        )
        val errPayload = mapOf("error" to msg, "source" to "JOIN_EXCEPTION")
        listeners.toList().forEach { it.onConferenceError(errPayload) }
    }

    fun isRoomJoinedOrConnecting(roomName: String): Boolean {
        val clean = roomName.trim()
        if (clean.isBlank()) return false
        return currentJoinedRoom == clean &&
            (_state.value.phase == JitsiSessionPhase.CONNECTING || _state.value.phase == JitsiSessionPhase.CONNECTED)
    }

    fun hasAudioPermissionAtJoin(): Boolean = joinedWithAudioPermission

    /**
     * Marks an active silent pre-connection as owned by a mounted VoiceRoomViewModel so
     * orphan pre-connect timeouts will not tear it down.
     */
    fun claimSilentPreconnect(roomName: String) {
        val clean = roomName.trim()
        if (clean.isBlank()) return
        if (currentJoinedRoom == clean) {
            silentPreconnectClaimed = true
        }
    }

    /**
     * Instantly promotes an already-connecting or connected silent pre-connect into an active
     * live room session without disconnecting or re-negotiating ICE.
     * Returns false if RECORD_AUDIO permission was newly granted after the preconnect started
     * so the caller can cleanly rejoin with live microphone capture enabled.
     */
    fun promoteSilentPreconnect(
        roomName: String,
        muted: Boolean,
        hasAudioPermission: Boolean = true,
        requireScreenShare: Boolean = false
    ): Boolean {
        if (!isRoomJoinedOrConnecting(roomName)) return false
        if (!muted && hasAudioPermission && !joinedWithAudioPermission) return false
        if (requireScreenShare && !joinedWithScreenShareAllowed) return false
        silentPreconnectActive = false
        silentPreconnectClaimed = true
        if (_state.value.isSilentPreconnect) {
            _state.value = _state.value.copy(
                isSilentPreconnect = false,
                connectionQuality = if (_state.value.phase == JitsiSessionPhase.CONNECTED) _state.value.connectionQuality else "Connecting",
                statusDetail = if (_state.value.phase == JitsiSessionPhase.CONNECTED) "Voice audio live" else "Connecting audio..."
            )
        }
        syncAudioMuted(muted)
        return true
    }

    /**
     * Aborts a speculative silent pre-connection ONLY if it has not yet been claimed by a
     * mounted VoiceRoomViewModel (never disrupts an active live room or 1-to-1 call).
     */
    fun abortSilentPreconnectIfUnclaimed(roomName: String? = null) {
        if (!silentPreconnectActive || silentPreconnectClaimed) return
        val expected = roomName?.trim()
        if (!expected.isNullOrBlank() && currentJoinedRoom != expected) return
        leaveConference()
    }

    fun syncAudioMuted(muted: Boolean) {
        desiredAudioMuted = muted
        muteCorrectionAttempts = 0
        if (_state.value.phase == JitsiSessionPhase.CONNECTED) {
            dispatchSetAudioMutedBroadcast(muted)
            if (!muted) {
                scheduleMuteReinforcement(FAST_UNMUTE_VERIFY_DELAYS_MS)
            } else {
                cancelPendingMuteVerifications()
            }
        }
        // NOTE: Never overwrite _state.value.sdkAudioMuted before the SDK confirms via
        // AUDIO_MUTED_CHANGED; otherwise mute reinforcement thinks the SDK is already unmuted.
    }

    /**
     * Sets how loud [userId] is on this phone only (0f..1f). Works for people who join later too,
     * because the volume is applied again when their audio arrives.
     */
    fun setParticipantVolume(userId: String, displayName: String, volume: Float) {
        if (userId.isBlank()) return
        val name = displayName.trim()
        if (name.isNotBlank() && name != userId) volumeDisplayNames[userId] = name
        _participantVolumes.value = _participantVolumes.value + (userId to volume.coerceIn(0f, 1f))
        applyParticipantVolumes()
    }

    /**
     * Tells the others in [roomName] which app user this phone belongs to, so that "Mute & block for
     * me" reaches the right voice even when two people use the same name.
     */
    fun setLocalIdentity(userId: String, roomName: String) {
        if (localIdentityUserId == userId.trim() && localIdentityRoom == roomName.trim()) return
        localIdentityUserId = userId.trim()
        localIdentityRoom = roomName.trim()
        remoteParticipantIds.toList().forEach(::announceIdentityTo)
    }

    private fun announceIdentityTo(participantId: String) {
        if (localIdentityUserId.isBlank() || currentJoinedRoom != localIdentityRoom) return
        // The data channel can open a little after the join, so the message is sent twice.
        IDENTITY_ANNOUNCE_DELAYS_MS.forEach { delayMs ->
            mainHandler.postDelayed({
                val userId = localIdentityUserId
                val stillThere = participantId in remoteParticipantIds && currentJoinedRoom == localIdentityRoom
                if (userId.isBlank() || !stillThere) return@postDelayed
                val payload = JSONObject().put("type", "vdaa_identity").put("uid", userId).toString()
                runCatching {
                    broadcastManager.sendBroadcast(
                        BroadcastIntentHelper.buildSendEndpointTextMessageIntent(participantId, payload)
                    )
                }
            }, delayMs)
        }
    }

    private fun learnParticipantIdentity(senderId: String?, rawText: String?) {
        val participantId = senderId?.trim().orEmpty()
        if (participantId.isBlank() || rawText.isNullOrBlank()) return
        val json = runCatching { JSONObject(rawText.trim()) }.getOrNull() ?: return
        if (json.optString("type") !in IDENTITY_MESSAGE_TYPES) return
        val userId = json.optString("uid").trim()
        if (userId.isBlank() || participantIdToUserId.put(participantId, userId) == userId) return
        applyParticipantVolumes()
    }

    /** The chosen volume for each Jitsi participant this phone can recognise. */
    internal fun resolveParticipantVolumes(): Map<String, Float> {
        val volumes = _participantVolumes.value
        val resolved = mutableMapOf<String, Float>()
        participantIdToUserId.forEach { (participantId, userId) ->
            volumes[userId]?.let { resolved[participantId] = it }
        }
        // Older app versions do not announce themselves. Fall back to the name, but only when exactly
        // one unknown person has it, so nobody else is muted by mistake.
        val unknownByName = participantIdToDisplayName
            .filterKeys { it !in participantIdToUserId }
            .entries.groupBy({ it.value.trim().lowercase() }, { it.key })
        val recognisedUserIds = participantIdToUserId.values.toSet()
        volumes.filterKeys { it !in recognisedUserIds }.forEach { (userId, volume) ->
            val name = volumeDisplayNames[userId]?.lowercase() ?: return@forEach
            unknownByName[name]?.singleOrNull()?.let { resolved[it] = volume }
        }
        return resolved
    }

    private fun applyParticipantVolumes() {
        mainHandler.removeCallbacks(volumeReapplyRunnable)
        if (_participantVolumes.value.isEmpty() || _state.value.phase != JitsiSessionPhase.CONNECTED) return
        RemoteVoiceMixer.apply(resolveParticipantVolumes())
        // A new audio track (rejoin, reconnect, first unmute) starts at full volume.
        if (_participantVolumes.value.values.any { it < 1f }) {
            mainHandler.postDelayed(volumeReapplyRunnable, VOLUME_REAPPLY_INTERVAL_MS)
        }
    }

    fun clearParticipantVolumes() {
        mainHandler.removeCallbacks(volumeReapplyRunnable)
        _participantVolumes.value = emptyMap()
        volumeDisplayNames.clear()
        participantIdToUserId.clear()
        localIdentityUserId = ""
        localIdentityRoom = ""
    }

    fun leaveConference() {
        intentionalLeaveInProgress = true
        val wasLocalScreenSharing = _state.value.isLocalScreenSharing
        cancelConnectionWatchdog()
        cancelPendingJoinDispatch()
        cancelPendingMuteVerifications()
        connectRetryCount = 0
        desiredAudioMuted = true
        hasReceivedAudioMutedEvent = false
        joinedWithAudioPermission = true
        joinedWithScreenShareAllowed = false
        silentPreconnectActive = false
        silentPreconnectClaimed = false
        awaitingNewSessionAfterAbort = false
        currentConferenceWillJoinSeen = false
        muteCorrectionAttempts = 0
        clearParticipantVolumes()
        val hadActiveOrPendingSession = currentJoinedRoom != null ||
            pendingJoinOptions != null ||
            activeJoinOptions != null ||
            _state.value.phase != JitsiSessionPhase.IDLE
        if (wasLocalScreenSharing) {
            try {
                broadcastScreenShareState(sharing = false)
                broadcastManager.sendBroadcast(BroadcastIntentHelper.buildToggleScreenShareIntent(false))
            } catch (_: Exception) {
            }
        }
        pendingJoinOptions = null
        activeJoinOptions = null
        currentJoinedRoom = null
        currentJoinedServer = null
        currentJwtToken = null
        currentIceServers = emptyList()
        remoteParticipantIds.clear()
        clearRemoteSpeakingState()
        clearScreenShareTracking()
        clearCallAcceptedTracking()
        connectTiming.cancel()
        if (hadActiveOrPendingSession) {
            lastLeaveAtMs = System.currentTimeMillis()
            try {
                broadcastManager.sendBroadcast(BroadcastIntentHelper.buildSetAudioMutedIntent(true))
            } catch (_: Exception) {
            }
            try {
                broadcastManager.sendBroadcast(BroadcastIntentHelper.buildHangUpIntent())
            } catch (_: Exception) {
            }
            try {
                meetView?.abort()
            } catch (_: Exception) {
            }
            try {
                JitsiMeetOngoingConferenceService.abort(appContext)
            } catch (_: Throwable) {
            }
        }
        _state.value = JitsiBridgeState(
            phase = JitsiSessionPhase.IDLE,
            serverUrl = _state.value.serverUrl,
            sdkAudioMuted = true,
            statusDetail = "Standby",
            isSilentPreconnect = false,
            screenShareAllowed = false,
            isLocalScreenSharing = false,
            remoteScreenSharingActive = false,
            remoteScreenSharingUserId = null,
            remoteScreenSharingName = null
        )
    }

    fun dispose() {
        leaveConference()
        unregisterReceiver()
        listeners.clear()
        if (!meetViewOwnedByActivity) {
            try {
                meetView?.dispose()
            } catch (_: Exception) {
            }
        }
        meetView = null
        meetViewOwnedByActivity = false
    }

    private fun registerReceiverIfNeeded() {
        if (receiverRegistered) return
        val filter = IntentFilter().apply {
            for (type in BroadcastEvent.Type.entries) {
                addAction(type.action)
            }
        }
        broadcastManager.registerReceiver(eventReceiver, filter)
        receiverRegistered = true
    }

    private fun unregisterReceiver() {
        if (!receiverRegistered) return
        try {
            broadcastManager.unregisterReceiver(eventReceiver)
        } catch (_: Exception) {
        }
        receiverRegistered = false
    }

    companion object {
        private const val TAG = "JitsiBridge"
        private const val ACTION_SET_AUDIO_ONLY = "org.jitsi.meet.sdk.SET_AUDIO_ONLY"
        private const val ACTION_SET_TILE_VIEW = "org.jitsi.meet.sdk.SET_TILE_VIEW"
        private const val REMOTE_SPEAKING_TTL_MS = 2600L
        const val P2P_ENABLED = false
        const val CONNECT_WATCHDOG_TIMEOUT_MS = 10_000L
        const val CONNECT_WILL_JOIN_GRACE_MS = 12_000L
        private const val STALE_TERMINATION_GUARD_MS = 3_500L
        const val MAX_AUTO_RETRIES = 2
        private const val VOLUME_REAPPLY_INTERVAL_MS = 1_500L
        private val IDENTITY_ANNOUNCE_DELAYS_MS = listOf(500L, 4_000L)
        private val IDENTITY_MESSAGE_TYPES = setOf("vdaa_identity", "vdaa_speaking")
        val FAST_UNMUTE_VERIFY_DELAYS_MS = listOf(30L, 100L, 250L, 600L, 1200L)
    }
}
