package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.audio.CallAudioPreferences
import com.example.data.audio.CallPreferencesStore
import com.example.data.audio.CallToneMode
import com.example.data.audio.VoiceAudioEngine
import com.example.data.jitsi.JitsiBridgeState
import com.example.data.jitsi.JitsiConferenceBridge
import com.example.data.jitsi.JitsiConfigStore
import com.example.data.jitsi.JitsiConnectionWarmer
import com.example.data.jitsi.JitsiIceServer
import com.example.data.jitsi.JitsiMediaCredentials
import com.example.data.jitsi.JitsiServerConfig
import com.example.data.jitsi.JitsiSessionPhase
import com.example.data.jitsi.JitsiTokenFetcher
import com.example.data.model.CallGiftEvent
import com.example.data.model.CallReconnectRequest
import com.example.data.model.CallSession
import com.example.data.model.GiftItem
import com.example.data.model.MatchQueueEntry
import com.example.data.model.UserBlock
import com.example.data.model.UserProfile
import com.example.data.model.VdaaCatalog
import com.example.data.model.WalletAccount
import com.example.data.repository.ProfileWalletRepository
import com.example.data.repository.SocialMatchRepository
import kotlinx.coroutines.flow.map
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.UUID

class RandomCallViewModel(
    private val currentUserId: String,
    private val profileRepo: ProfileWalletRepository,
    private val socialRepo: SocialMatchRepository,
    private val audioEngine: VoiceAudioEngine,
    private val jitsiConfigStore: JitsiConfigStore,
    val jitsiBridge: JitsiConferenceBridge,
    private val callPrefsStore: CallPreferencesStore? = null
) : ViewModel() {

    private val _selectedLanguage = MutableStateFlow("any")
    val selectedLanguage: StateFlow<String> = _selectedLanguage.asStateFlow()

    private val _selectedInterests = MutableStateFlow(setOf("Music", "Tech"))
    val selectedInterests: StateFlow<Set<String>> = _selectedInterests.asStateFlow()

    private val _callTimerSeconds = MutableStateFlow(0L)
    val callTimerSeconds: StateFlow<Long> = _callTimerSeconds.asStateFlow()

    private val _isMicMuted = MutableStateFlow(false)
    val isMicMuted: StateFlow<Boolean> = _isMicMuted.asStateFlow()

    private val _feedback = MutableStateFlow<String?>(null)
    val feedback: StateFlow<String?> = _feedback.asStateFlow()

    val isSafetyAdmin: Boolean = profileRepo.isCurrentUserSafetyAdmin()

    val micLevel: StateFlow<Float> = audioEngine.micLevel
    val speakerphoneOn: StateFlow<Boolean> = audioEngine.speakerphoneOn
    val audioOutputLabel: StateFlow<String> = audioEngine.audioOutputLabel
    val hasExternalHeadsetConnected: StateFlow<Boolean> = audioEngine.hasExternalHeadsetConnected
    val masterVolume: StateFlow<Float> = audioEngine.masterVolume
    val hardwareVolumeHudTick: StateFlow<Long> = audioEngine.hardwareVolumeHudTick
    val activeCallToneMode: StateFlow<CallToneMode> = audioEngine.activeCallToneMode
    val callAudioPrefs: StateFlow<CallAudioPreferences> = (
        callPrefsStore?.preferencesFlow ?: kotlinx.coroutines.flow.flowOf(CallAudioPreferences())
        )
        .stateIn(viewModelScope, SharingStarted.Eagerly, CallAudioPreferences())
    val jitsiState: StateFlow<JitsiBridgeState> = jitsiBridge.state
    val jitsiConfig: StateFlow<JitsiServerConfig> = jitsiConfigStore.configFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, JitsiConfigStore.latestResolvedConfig)

    val walletState: StateFlow<WalletAccount> = profileRepo.observeWallet(currentUserId)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(WalletAccount(userId = currentUserId))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), WalletAccount(userId = currentUserId))

    private val _activeGiftEffect = MutableStateFlow<GiftEffectEvent?>(null)
    val activeGiftEffect: StateFlow<GiftEffectEvent?> = _activeGiftEffect.asStateFlow()

    private val _pendingSecondsLeft = MutableStateFlow(30)
    val pendingSecondsLeft: StateFlow<Int> = _pendingSecondsLeft.asStateFlow()

    private val _outgoingDirectCallTarget = MutableStateFlow<OutgoingDirectCallTarget?>(null)
    val outgoingDirectCallTarget: StateFlow<OutgoingDirectCallTarget?> = _outgoingDirectCallTarget.asStateFlow()

    private val _isInActiveRoom = MutableStateFlow(false)
    val isInActiveRoom: StateFlow<Boolean> = _isInActiveRoom.asStateFlow()

    private val _activeRoomTitle = MutableStateFlow<String?>(null)
    val activeRoomTitle: StateFlow<String?> = _activeRoomTitle.asStateFlow()

    private val giftEffectQueue = ArrayDeque<GiftEffectEvent>()
    private val seenCallGiftIds = mutableSetOf<String>()
    private var initialCallGiftsSeen = false
    private var callGiftsJob: Job? = null
    private var timerJob: Job? = null
    private var speakerRouteLockJob: Job? = null
    private var activeSessionId: String? = null
    @Volatile
    private var acceptingSessionId: String? = null
    private val _acceptingSessionId = MutableStateFlow<String?>(null)
    val acceptingSessionIdFlow: StateFlow<String?> = _acceptingSessionId.asStateFlow()
    @Volatile
    private var lastKnownCallAudioPermission: Boolean = true
    private var trackedPendingId: String? = null
    private var trackedPendingStartMs: Long = 0L
    private var startMatchingJob: Job? = null
    private var cancelMatchingJob: Job? = null
    private val _isRandomSearchActive = MutableStateFlow(false)
    val isRandomSearchActive: StateFlow<Boolean> = _isRandomSearchActive.asStateFlow()
    @Volatile
    private var userInitiatedRandomSearchThisSession: Boolean = false
    private var cleanedStaleColdLaunchQueue: Boolean = false

    private fun pendingTimeoutSecondsFor(session: CallSession): Int =
        if (session.callType == "group") DIRECT_CALL_RING_SECONDS else MATCH_ACCEPT_SECONDS

    private fun isPendingCallExpired(session: CallSession, nowMs: Long = System.currentTimeMillis()): Boolean {
        val serverMs = session.createdAt?.toDate()?.time ?: return false
        val timeoutMs = pendingTimeoutSecondsFor(session) * 1000L
        return serverMs <= nowMs && (nowMs - serverMs) >= timeoutMs
    }

    val myProfile: StateFlow<UserProfile?> = profileRepo.observeMyProfile(currentUserId)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(null)
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val queueEntry: StateFlow<MatchQueueEntry?> = socialRepo.observeMyQueueEntry(currentUserId)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(null)
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val callSessions: StateFlow<List<CallSession>> = socialRepo.observeMyCallSessions(currentUserId)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val blocks: StateFlow<List<UserBlock>> = socialRepo.observeBlocks(currentUserId)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val friendIds: StateFlow<Set<String>> = socialRepo.observeFriendships(currentUserId)
        .map { list ->
            list.filter { it.isMutualFollow() }.mapNotNull { f ->
                if (f.user1Id == currentUserId) f.user2Id else f.user1Id
            }.filter { it.isNotBlank() }.toSet()
        }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(emptySet())
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    val reconnectRequests: StateFlow<List<CallReconnectRequest>> = socialRepo.observeReconnectRequests(currentUserId)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val lastRandomCaller: StateFlow<LastRandomCaller?> = callSessions
        .map { sessions ->
            val latestRandom = sessions
                .filter { it.callType == "random" && (it.status == "ended" || it.status == "rejected") }
                .maxByOrNull { it.updatedAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L }
                ?: return@map null
            val partnerId = latestRandom.partnerIdFor(currentUserId)
            val partnerName = latestRandom.partnerNameFor(currentUserId).ifBlank { "Last Caller" }
            if (partnerId.isBlank()) null else LastRandomCaller(partnerId = partnerId, partnerName = partnerName)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val isWaitingToReconnectLastCaller: StateFlow<Boolean> = combine(lastRandomCaller, reconnectRequests) { last, reqs ->
        if (last == null) return@combine false
        val nowMs = System.currentTimeMillis()
        reqs.any { req ->
            last.partnerId in req.participantIds &&
                currentUserId in req.requesterUids &&
                req.callSessionId.isBlank() &&
                req.isActiveWindow(nowMs)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), false)

    val isLastCallerTryingToReconnect: StateFlow<Boolean> = combine(lastRandomCaller, reconnectRequests) { last, reqs ->
        if (last == null) return@combine false
        val nowMs = System.currentTimeMillis()
        reqs.any { req ->
            last.partnerId in req.participantIds &&
                last.partnerId in req.requesterUids &&
                req.callSessionId.isBlank() &&
                req.isActiveWindow(nowMs)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), false)

    init {
        // Proactively pre-warm Jitsi & token service DNS/TLS sockets whenever server config loads
        viewModelScope.launch {
            jitsiConfig.collectLatest { cfg ->
                JitsiConnectionWarmer.warmEndpoints(
                    scope = viewModelScope,
                    serverUrl = cfg.serverUrl,
                    tokenEndpointUrl = cfg.tokenEndpointUrl
                )
            }
        }
        viewModelScope.launch {
            callAudioPrefs
                .map { it.noiseCancellationEnabled to it.farFieldVoiceBoostEnabled }
                .distinctUntilChanged()
                .collect { (ncEnabled, boostEnabled) ->
                    audioEngine.setNoiseCancellationEnabled(ncEnabled)
                    audioEngine.setFarFieldVoiceBoostEnabled(boostEnabled)
                    jitsiBridge.setAudioProcessingPreferences(
                        noiseCancellationEnabled = ncEnabled,
                        farFieldVoiceBoostEnabled = boostEnabled,
                        reapplyIfLive = false
                    )
                }
        }
        // Silently clear any stale matchmaking queue entry left over from a prior killed session
        // so cold-launching the app never starts the repeating RANDOM_SEARCHING sonar beep.
        viewModelScope.launch {
            queueEntry.collectLatest { entry ->
                if (!cleanedStaleColdLaunchQueue && entry != null) {
                    cleanedStaleColdLaunchQueue = true
                    if (entry.status == "waiting" && !userInitiatedRandomSearchThisSession) {
                        socialRepo.cancelRandomQueue()
                    }
                }
            }
        }
        viewModelScope.launch {
            callSessions.collectLatest { sessions ->
                val pending = sessions
                    .filter { it.status == "pending" }
                    .maxByOrNull { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
                if (pending == null) {
                    trackedPendingId = null
                    _pendingSecondsLeft.value = MATCH_ACCEPT_SECONDS
                    return@collectLatest
                }
                val timeoutSeconds = pendingTimeoutSecondsFor(pending)
                val now = System.currentTimeMillis()
                // If this pending call is already older than its ring timeout (e.g. left over
                // from a previous app session), expire it immediately without playing any beep/ring!
                if (isPendingCallExpired(pending, now)) {
                    trackedPendingId = pending.id
                    _pendingSecondsLeft.value = 0
                    socialRepo.rejectCallSession(pending.id)
                    return@collectLatest
                }
                if (trackedPendingId != pending.id) {
                    trackedPendingId = pending.id
                    val serverMs = pending.createdAt?.toDate()?.time
                    trackedPendingStartMs = if (serverMs != null && serverMs <= now) {
                        serverMs
                    } else {
                        now
                    }
                }
                while (isActive) {
                    val elapsed = ((System.currentTimeMillis() - trackedPendingStartMs) / 1000L).toInt()
                    val remaining = (timeoutSeconds - elapsed).coerceAtLeast(0)
                    _pendingSecondsLeft.value = remaining
                    if (remaining <= 0) {
                        socialRepo.rejectCallSession(pending.id)
                        _feedback.value = if (pending.callType == "group") {
                            "No answer after ${timeoutSeconds}s"
                        } else {
                            "Match expired after ${timeoutSeconds}s"
                        }
                        break
                    }
                    delay(1000L)
                }
            }
        }
        viewModelScope.launch {
            data class CallToneInputs(
                val queue: MatchQueueEntry?,
                val sessions: List<CallSession>,
                val prefs: CallAudioPreferences,
                val dialingTarget: OutgoingDirectCallTarget?,
                val acceptingId: String?,
                val searchActive: Boolean
            )
            val sessionInputs = combine(
                queueEntry,
                callSessions,
                callAudioPrefs,
                outgoingDirectCallTarget,
                _acceptingSessionId
            ) { queue, sessions, prefs, dialingTarget, acceptingId ->
                CallToneInputs(queue, sessions, prefs, dialingTarget, acceptingId, _isRandomSearchActive.value)
            }
            val sessionInputsWithSearch = combine(sessionInputs, _isRandomSearchActive) { base, searchActive ->
                base.copy(searchActive = searchActive)
            }
            combine(
                sessionInputsWithSearch,
                jitsiState.map { it.phase }.distinctUntilChanged()
            ) { inputs, _ ->
                val rawActive = inputs.sessions.firstOrNull { it.status == "active" }
                // Only consider an active call owned by this session
                val ownedActive = rawActive?.takeIf {
                    activeSessionId == it.id || acceptingSessionId == it.id || inputs.acceptingId == it.id
                }
                val rawPending = inputs.sessions
                    .filter { it.status == "pending" }
                    .maxByOrNull { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
                val freshPending = rawPending?.takeUnless { isPendingCallExpired(it) }
                if (inputs.dialingTarget != null && (rawActive != null || freshPending != null)) {
                    _outgoingDirectCallTarget.value = null
                }
                if (rawActive != null || freshPending != null) {
                    userInitiatedRandomSearchThisSession = false
                    _isRandomSearchActive.value = false
                }
                val isSearching = inputs.searchActive && inputs.queue?.status == "waiting"
                val callingEnabled = inputs.prefs.soundsEnabled && inputs.prefs.callingSoundEnabled
                val receivingEnabled = inputs.prefs.soundsEnabled && inputs.prefs.receivingToneEnabled
                // Connecting / searching use a smooth visual loader instead of looping beep tones.
                if (ownedActive == null && inputs.acceptingId != null) {
                    CallToneMode.NONE
                } else {
                    VoiceAudioEngine.resolveCallToneMode(
                        isSearchingRandom = isSearching,
                        pendingCall = freshPending,
                        activeCall = ownedActive,
                        currentUserId = currentUserId,
                        callingSoundEnabled = callingEnabled,
                        receivingToneEnabled = receivingEnabled,
                        isDialingDirectCall = inputs.dialingTarget != null,
                        isAudioConnecting = false
                    )
                }
            }
                .distinctUntilChanged()
                .collectLatest { toneMode ->
                    // Never interfere with VoiceRoomViewModel's audio when RandomCallViewModel owns no call/queue
                    val hasPendingOrDialing = _outgoingDirectCallTarget.value != null ||
                        callSessions.value.any { it.status == "pending" && !isPendingCallExpired(it) }
                    val ownsAnyCallFlow = activeSessionId != null ||
                        acceptingSessionId != null ||
                        hasPendingOrDialing ||
                        _isRandomSearchActive.value
                    // Mark silent pre-connect active BEFORE starting ringtone/ringback so VoiceAudioEngine
                    // never switches AudioManager.mode to MODE_NORMAL / STREAM_RING and stalls WebRTC HAL.
                    if (hasPendingOrDialing && activeSessionId == null && acceptingSessionId == null) {
                        audioEngine.setSilentPreconnectActive(true)
                    }
                    if (toneMode != CallToneMode.NONE || ownsAnyCallFlow || audioEngine.activeCallToneMode.value != CallToneMode.NONE) {
                        audioEngine.updateCallTone(viewModelScope, toneMode)
                    }
                }
        }
        // INSTANT CALLER CUT-THROUGH (~30ms):
        // The moment the callee taps Accept and sends vdaa_call_accepted over Jitsi's already-open
        // WebRTC data channel, immediately stop caller ringback, promote pre-connect, and unmute
        // WITHOUT waiting 800-1500ms for Firestore transaction + snapshot round-trip.
        viewModelScope.launch {
            jitsiBridge.peerCallAccepted.collectLatest { signal ->
                if (signal == null) return@collectLatest
                val pending = callSessions.value.firstOrNull {
                    it.id == signal.sessionId && it.status == "pending"
                } ?: return@collectLatest
                val expectedPartner = pending.partnerIdFor(currentUserId)
                if (expectedPartner.isBlank() || signal.senderUid != expectedPartner) return@collectLatest
                if (activeSessionId == pending.id || acceptingSessionId == pending.id) return@collectLatest
                val confName = pending.conferenceName.trim()
                if (confName.isBlank()) return@collectLatest
                prewarmedRoomName = null
                acceptingSessionId = pending.id
                _acceptingSessionId.value = pending.id
                audioEngine.setSilentPreconnectActive(false)
                audioEngine.prepareVoiceAudioRouting()
                val hasPerm = lastKnownCallAudioPermission
                _isMicMuted.value = false
                jitsiBridge.claimSilentPreconnect(confName)
                val promoted = jitsiBridge.promoteSilentPreconnect(
                    roomName = confName,
                    muted = !hasPerm,
                    hasAudioPermission = hasPerm,
                    requireScreenShare = false
                )
                if (promoted && jitsiBridge.state.value.phase == JitsiSessionPhase.CONNECTED) {
                    audioEngine.setVoiceConferenceActive(true)
                    audioEngine.stopCallTone()
                    audioEngine.ensureCallStreamAudible()
                    scheduleFastSpeakerRoutingLocks()
                } else {
                    audioEngine.setVoiceConferenceActive(false)
                    audioEngine.ensureCallStreamAudible()
                }
                syncCallMicMonitor()
            }
        }
        viewModelScope.launch {
            jitsiState.map { it.phase to it.sdkAudioMuted }.distinctUntilChanged().collectLatest { (phase, _) ->
                // Only manage audio monitor when a 1-to-1 call is actually owned by RandomCallViewModel;
                // never interfere with VoiceRoomViewModel sharing the same JitsiConferenceBridge & VoiceAudioEngine.
                if (activeSessionId == null && acceptingSessionId == null) return@collectLatest
                if (phase == JitsiSessionPhase.CONNECTED) {
                    audioEngine.setVoiceConferenceActive(true)
                    audioEngine.stopCallTone()
                    audioEngine.ensureCallStreamAudible()
                    scheduleFastSpeakerRoutingLocks()
                    syncCallMicMonitor()
                } else if (activeSessionId != null || acceptingSessionId != null) {
                    audioEngine.setVoiceConferenceActive(false)
                    audioEngine.stopMicMonitor()
                }
            }
        }
        // Live reactive matchmaking while waiting in the random queue:
        // Solves simultaneous-tap races (both users entering queue at the exact same moment)
        // and gracefully widens language matching after 3.5s so two waiting users always connect.
        viewModelScope.launch {
            combine(queueEntry, callSessions, _isRandomSearchActive) { queue, sessions, searchActive ->
                val hasActiveOrPending = sessions.any { it.status == "active" || it.status == "pending" }
                if (searchActive && queue?.status == "waiting" && !hasActiveOrPending) queue else null
            }
                .distinctUntilChanged { old, new -> old?.userId == new?.userId && old?.language == new?.language }
                .collectLatest { activeQueue ->
                    if (activeQueue == null) return@collectLatest
                    val enteredAtMs = System.currentTimeMillis()
                    val queueLang = activeQueue.language.ifBlank { _selectedLanguage.value }
                    val queueInterests = activeQueue.interests.ifEmpty { _selectedInterests.value.toList() }

                    // 1. Live snapshot listener on match_queue for instant <300ms matching when another user arrives
                    val snapshotJob = launch {
                        socialRepo.observeWaitingQueue().collectLatest { waitingUsers ->
                            if (!userInitiatedRandomSearchThisSession || !_isRandomSearchActive.value) return@collectLatest
                            val others = waitingUsers.filter { it.userId.isNotBlank() && it.userId != currentUserId }
                            if (others.isEmpty()) return@collectLatest
                            val waitedMs = System.currentTimeMillis() - enteredAtMs
                            val allowAnyLang = waitedMs >= 1_500L
                            // Deterministic tie-breaker: higher UID claims immediately, lower UID backs off 100ms
                            val iAmInitiator = others.any { currentUserId > it.userId }
                            if (!iAmInitiator) {
                                delay(100L)
                            }
                            if (!userInitiatedRandomSearchThisSession || !_isRandomSearchActive.value) return@collectLatest
                            val profile = profileRepo.resolveOrFallbackProfile(myProfile.value) ?: return@collectLatest
                            val blockedSet = blocks.value.map { it.blockedUserId }.toSet()
                            socialRepo.tryMatchWaitingCandidate(
                                profile = profile,
                                language = queueLang,
                                interests = queueInterests,
                                allowAnyLanguageFallback = allowAnyLang,
                                cachedBlockedIds = blockedSet
                            )
                        }
                    }

                    // 2. Lightweight periodic fallback loop (widens language filter after 1.5s if still waiting)
                    try {
                        while (isActive && userInitiatedRandomSearchThisSession && _isRandomSearchActive.value) {
                            delay(700L)
                            val hasCallNow = callSessions.value.any { it.status == "active" || it.status == "pending" }
                            if (hasCallNow || !userInitiatedRandomSearchThisSession || queueEntry.value?.status != "waiting") break
                            val profile = profileRepo.resolveOrFallbackProfile(myProfile.value) ?: continue
                            val allowAnyLang = (System.currentTimeMillis() - enteredAtMs) >= 1_500L
                            val blockedSet = blocks.value.map { it.blockedUserId }.toSet()
                            val matchResult = socialRepo.tryMatchWaitingCandidate(
                                profile = profile,
                                language = queueLang,
                                interests = queueInterests,
                                allowAnyLanguageFallback = allowAnyLang,
                                cachedBlockedIds = blockedSet
                            )
                            if (!matchResult.getOrNull().isNullOrBlank()) {
                                break
                            }
                        }
                    } finally {
                        snapshotJob.cancel()
                    }
                }
        }
    }

    private var voiceCommandPipeActive: Boolean = false

    fun setVoiceCommandPcmConsumer(consumer: ((ShortArray, Int) -> Unit)?) {
        audioEngine.setPcmFrameConsumer(consumer)
    }

    fun setVoiceCommandPipeActive(active: Boolean) {
        if (voiceCommandPipeActive == active) return
        voiceCommandPipeActive = active
        syncCallMicMonitor()
    }

    private fun scheduleFastSpeakerRoutingLocks() {
        speakerRouteLockJob?.cancel()
        audioEngine.applyConferenceSpeakerRouting()
        speakerRouteLockJob = viewModelScope.launch {
            for (delayMs in listOf(150L, 450L, 1100L)) {
                delay(delayMs)
                if ((activeSessionId != null || acceptingSessionId != null) &&
                    jitsiState.value.phase == JitsiSessionPhase.CONNECTED
                ) {
                    audioEngine.applyConferenceSpeakerRouting()
                } else {
                    break
                }
            }
        }
    }

    private fun syncCallMicMonitor() {
        val ownsCall = activeSessionId != null || acceptingSessionId != null
        if (!ownsCall) return
        val muted = !lastKnownCallAudioPermission || _isMicMuted.value
        val bridgeState = jitsiState.value
        val connected = bridgeState.phase == JitsiSessionPhase.CONNECTED
        val shouldCapture = connected && lastKnownCallAudioPermission && !muted
        val shouldListenForSelfUnmute = connected && lastKnownCallAudioPermission && muted && voiceCommandPipeActive
        val canStartPassiveNow = when {
            !connected -> false
            shouldCapture -> !bridgeState.sdkAudioMuted
            shouldListenForSelfUnmute -> true
            else -> false
        }
        if (canStartPassiveNow) {
            audioEngine.startMicMonitor(
                scope = viewModelScope,
                hasPermission = true,
                useHardwareCapture = true,
                passiveCoexistMode = true,
                // Wait 1.8s after WebRTC unmutes so the secondary visual mic-level AudioRecord never
                // disturbs WebRTC's initial VOICE_COMMUNICATION capture handshake on strict OEM HALs.
                initialDelayMs = if (shouldCapture) 1800L else 500L,
                emitSpeakingLevel = shouldCapture
            )
        } else {
            audioEngine.stopMicMonitor()
        }
    }

    fun setCallingSoundEnabled(enabled: Boolean) {
        viewModelScope.launch {
            callPrefsStore?.setCallingSoundEnabled(enabled)
            _feedback.value = if (enabled) {
                "Calling & ringback sound enabled"
            } else {
                "Calling & ringback sound muted"
            }
        }
    }

    fun setReceivingToneEnabled(enabled: Boolean) {
        viewModelScope.launch {
            callPrefsStore?.setReceivingToneEnabled(enabled)
            _feedback.value = if (enabled) {
                "Incoming call ringtone enabled"
            } else {
                "Incoming call ringtone muted"
            }
        }
    }

    fun setLanguage(lang: String) {
        _selectedLanguage.value = lang
    }

    fun toggleInterest(interest: String) {
        val current = _selectedInterests.value.toMutableSet()
        if (interest in current) {
            if (current.size > 1) current.remove(interest)
        } else if (current.size < 5) {
            current.add(interest)
        }
        _selectedInterests.value = current
    }

    fun clearFeedback() {
        _feedback.value = null
    }

    fun saveJitsiConfig(serverUrl: String, jwtToken: String, tokenEndpointUrl: String = "") {
        viewModelScope.launch {
            jitsiConfigStore.saveConfig(serverUrl, jwtToken, tokenEndpointUrl)
            _feedback.value = "Voice audio settings updated"
        }
    }

    fun prewarmForCall() {
        val cfg = jitsiConfig.value
        JitsiConnectionWarmer.warmEndpoints(
            scope = viewModelScope,
            serverUrl = cfg.serverUrl,
            tokenEndpointUrl = cfg.tokenEndpointUrl
        )
        audioEngine.refreshConnectedAudioDevice()
    }

    fun setActiveRoomGuard(inRoom: Boolean, roomTitle: String? = null) {
        _isInActiveRoom.value = inRoom
        _activeRoomTitle.value = if (inRoom) roomTitle?.takeIf { it.isNotBlank() } else null
        if (inRoom && (userInitiatedRandomSearchThisSession || queueEntry.value?.status == "waiting")) {
            userInitiatedRandomSearchThisSession = false
            viewModelScope.launch {
                socialRepo.cancelRandomQueue()
            }
        }
    }

    fun startMatching() {
        if (isRandomCallBlockedByRoom(_isInActiveRoom.value)) {
            userInitiatedRandomSearchThisSession = false
            _isRandomSearchActive.value = false
            _feedback.value = "Exit your current voice room first before starting a random call."
            return
        }
        // Cancel any previous in-flight start/cancel race cleanly before starting a fresh search
        cancelMatchingJob?.cancel()
        cancelMatchingJob = null
        startMatchingJob?.cancel()
        userInitiatedRandomSearchThisSession = true
        _isRandomSearchActive.value = true
        // Immediately warm Jitsi DNS/TLS + lock connected earphone/audio route on tap (no beep!)
        audioEngine.stopCallTone()
        prewarmForCall()
        audioEngine.prepareVoiceAudioRouting()
        startMatchingJob = viewModelScope.launch {
            val profile = profileRepo.resolveOrFallbackProfile(myProfile.value)
            if (!isActive || !userInitiatedRandomSearchThisSession) return@launch
            if (profile == null) {
                userInitiatedRandomSearchThisSession = false
                _isRandomSearchActive.value = false
                _feedback.value = "Please sign in to start calling."
                return@launch
            }
            if (profile.accountStatus == "suspended" || profile.accountStatus == "restricted") {
                userInitiatedRandomSearchThisSession = false
                _isRandomSearchActive.value = false
                _feedback.value = "Account ${profile.accountStatus}: random 1-to-1 calling is disabled."
                return@launch
            }
            val blockedSet = blocks.value.map { it.blockedUserId }.toSet()
            socialRepo.enterRandomQueue(
                profile = profile,
                language = _selectedLanguage.value,
                interests = _selectedInterests.value.toList(),
                cachedBlockedIds = blockedSet
            )
                .onSuccess { callId ->
                    if (!userInitiatedRandomSearchThisSession || !_isRandomSearchActive.value) {
                        // User cancelled right as queue write finished — remove entry immediately!
                        socialRepo.cancelRandomQueue()
                        return@onSuccess
                    }
                    if (callId != null) {
                        userInitiatedRandomSearchThisSession = false
                        _isRandomSearchActive.value = false
                        _feedback.value = "Match found! Confirm to connect."
                    } else {
                        _feedback.value = "Searching for a match..."
                    }
                }
                .onFailure { err ->
                    if (err is CancellationException) return@onFailure
                    userInitiatedRandomSearchThisSession = false
                    _isRandomSearchActive.value = false
                    _feedback.value = err.message ?: "Could not enter queue"
                }
        }
    }

    fun cancelMatching() {
        userInitiatedRandomSearchThisSession = false
        _isRandomSearchActive.value = false
        startMatchingJob?.cancel()
        startMatchingJob = null
        audioEngine.stopCallTone()
        cancelMatchingJob?.cancel()
        cancelMatchingJob = viewModelScope.launch {
            socialRepo.cancelRandomQueue()
                .onSuccess { _feedback.value = "Search cancelled." }
                .onFailure { _feedback.value = it.message }
        }
    }

    fun requestReconnectLastCaller() {
        if (isRandomCallBlockedByRoom(_isInActiveRoom.value)) {
            _feedback.value = "Exit your current voice room first before reconnecting a random call."
            return
        }
        val target = lastRandomCaller.value
        if (target == null) {
            _feedback.value = "No previous random caller to reconnect with yet."
            return
        }
        viewModelScope.launch {
            val profile = profileRepo.resolveOrFallbackProfile(myProfile.value)
            if (profile == null) {
                _feedback.value = "Please sign in with Google to reconnect."
                return@launch
            }
            if (profile.accountStatus == "suspended" || profile.accountStatus == "restricted") {
                _feedback.value = "Account ${profile.accountStatus}: calling is disabled."
                return@launch
            }
            if (blocks.value.any { it.blockedUserId == target.partnerId }) {
                _feedback.value = "Unblock ${target.partnerName} first to reconnect."
                return@launch
            }
            socialRepo.requestReconnectLastCaller(profile, target.partnerId, target.partnerName)
                .onSuccess { matchedCallId ->
                    _feedback.value = if (!matchedCallId.isNullOrBlank()) {
                        "Both tapped Reconnect! Connecting with ${target.partnerName}..."
                    } else {
                        "Waiting for ${target.partnerName} to also tap Reconnect Last Caller (2 min window)..."
                    }
                }
                .onFailure { _feedback.value = it.message ?: "Could not request reconnect" }
        }
    }

    fun cancelReconnectLastCaller() {
        val target = lastRandomCaller.value ?: return
        viewModelScope.launch {
            socialRepo.cancelReconnectLastCaller(target.partnerId)
                .onSuccess { _feedback.value = "Reconnect request cancelled." }
                .onFailure { _feedback.value = it.message }
        }
    }

    private var callJoinJob: Job? = null
    private var prewarmJob: Job? = null
    @Volatile
    private var prewarmedRoomName: String? = null
    @Volatile
    private var prewarmedTokenRoom: String? = null
    @Volatile
    private var prewarmedJwtToken: String = ""
    @Volatile
    private var prewarmedServerUrl: String = ""
    @Volatile
    private var prewarmedIceServers: List<JitsiIceServer> = emptyList()

    /**
     * Pre-fetches dynamic JWT + TURN/STUN credentials AND silently pre-connects Jitsi (muted)
     * while the call is ringing so tapping Answer / becoming active opens live 2-way audio in 0ms.
     */
    fun syncPendingCall(
        pendingCall: CallSession?,
        hasAudioPermission: Boolean,
        config: JitsiServerConfig,
        hasActiveCall: Boolean = false,
        hasActiveRoom: Boolean = false
    ) {
        if (pendingCall == null || pendingCall.status != "pending" || isPendingCallExpired(pendingCall)) {
            // CRITICAL: While Caller A is dialing out (_outgoingDirectCallTarget != null),
            // Firestore has not emitted the new pending doc yet — NEVER abort Caller A's pre-connect!
            if (_outgoingDirectCallTarget.value != null) {
                return
            }
            prewarmJob?.cancel()
            prewarmJob = null
            val staleRoom = prewarmedRoomName
            prewarmedRoomName = null
            audioEngine.setSilentPreconnectActive(false)
            if (!hasActiveCall && !hasActiveRoom && acceptingSessionId == null && !staleRoom.isNullOrBlank()) {
                jitsiBridge.abortSilentPreconnectIfUnclaimed(staleRoom)
            }
            return
        }
        val confName = pendingCall.conferenceName.trim()
        if (confName.isBlank()) return
        val canPreconnectBridgeNow = !hasActiveCall && !hasActiveRoom
        prewarmedRoomName = confName
        val persona = myProfile.value?.publicPersonaName ?: "Vdaa_Caller"
        val allowScreenShare = isFriendCallEligibleForScreenShare(pendingCall)

        if (!config.hasDynamicTokenService) {
            prewarmedTokenRoom = confName
            prewarmedJwtToken = config.jwtToken
            prewarmedServerUrl = config.serverUrl
            prewarmedIceServers = emptyList()
            if (canPreconnectBridgeNow && !jitsiBridge.isRoomJoinedOrConnecting(confName)) {
                audioEngine.setSilentPreconnectActive(true)
                jitsiBridge.joinAudioConference(
                    serverUrl = config.serverUrl,
                    roomName = confName,
                    displayName = persona,
                    jwtToken = config.jwtToken,
                    startMuted = true,
                    iceServers = emptyList(),
                    silentPreconnect = true,
                    hasAudioPermission = hasAudioPermission,
                    allowScreenShare = allowScreenShare
                )
            }
            return
        }

        if (prewarmedTokenRoom == confName && prewarmedJwtToken.isNotBlank()) {
            if (canPreconnectBridgeNow && !jitsiBridge.isRoomJoinedOrConnecting(confName)) {
                audioEngine.setSilentPreconnectActive(true)
                jitsiBridge.joinAudioConference(
                    serverUrl = prewarmedServerUrl.ifBlank { config.serverUrl },
                    roomName = confName,
                    displayName = persona,
                    jwtToken = prewarmedJwtToken,
                    startMuted = true,
                    iceServers = prewarmedIceServers,
                    silentPreconnect = true,
                    hasAudioPermission = hasAudioPermission,
                    allowScreenShare = allowScreenShare
                )
            }
            return
        }

        prewarmJob?.cancel()
        prewarmJob = viewModelScope.launch {
            val role = if (pendingCall.callerId == currentUserId) "owner" else "speaker"
            val credResult = JitsiTokenFetcher.resolveMediaCredentials(
                config = config,
                roomName = confName,
                displayName = persona,
                role = role
            )
            val resolved = credResult.getOrNull() ?: return@launch
            if (credResult.isSuccess || resolved.jwtToken.isNotEmpty()) {
                val targetServer = resolved.serverUrlOverride.ifBlank { config.serverUrl }
                prewarmedTokenRoom = confName
                prewarmedJwtToken = resolved.jwtToken
                prewarmedServerUrl = targetServer
                prewarmedIceServers = resolved.iceServers
                if (canPreconnectBridgeNow && prewarmedRoomName == confName && !jitsiBridge.isRoomJoinedOrConnecting(confName)) {
                    audioEngine.setSilentPreconnectActive(true)
                    jitsiBridge.joinAudioConference(
                        serverUrl = targetServer,
                        roomName = confName,
                        displayName = persona,
                        jwtToken = resolved.jwtToken,
                        startMuted = true,
                        iceServers = resolved.iceServers,
                        silentPreconnect = true,
                        hasAudioPermission = hasAudioPermission,
                        allowScreenShare = allowScreenShare
                    )
                }
            }
        }
    }

    fun acceptMatch(
        session: CallSession,
        hasAudioPermission: Boolean = true,
        config: JitsiServerConfig = jitsiConfig.value
    ) {
        if (isRandomCallBlockedByRoom(_isInActiveRoom.value, session.callType)) {
            _feedback.value = "Exit your current voice room first before joining a random call."
            return
        }
        // Immediately stop ringtone, lock earphone/audio route, and promote the already-warmed silent Jitsi connection in 0ms
        prewarmedRoomName = null
        acceptingSessionId = session.id
        _acceptingSessionId.value = session.id
        lastKnownCallAudioPermission = hasAudioPermission
        audioEngine.setSilentPreconnectActive(false)
        audioEngine.prepareVoiceAudioRouting()
        val alreadyConnected = jitsiBridge.state.value.phase == JitsiSessionPhase.CONNECTED &&
            jitsiBridge.isRoomJoinedOrConnecting(session.conferenceName.trim())
        if (alreadyConnected) {
            audioEngine.setVoiceConferenceActive(true)
            audioEngine.stopCallTone()
            audioEngine.ensureCallStreamAudible()
        } else {
            // Keep voiceConferenceActive=false until CONFERENCE_JOINED so CallToneMode.CONNECTING plays audibly
            audioEngine.setVoiceConferenceActive(false)
            audioEngine.ensureCallStreamAudible()
        }
        _isMicMuted.value = false
        val confName = session.conferenceName.trim()
        val startMuted = !hasAudioPermission
        val allowScreenShare = isFriendCallEligibleForScreenShare(session)
        val isCaller = session.callerId == currentUserId
        val completesMutualAccept = (isCaller && session.calleeAccepted) || (!isCaller && session.callerAccepted)
        if (confName.isNotBlank()) {
            jitsiBridge.claimSilentPreconnect(confName)
            // Always preserve an already-warmed hot WebRTC audio session on Accept (never tear down
            // for screen-share flag mismatch — upgradeAndStartScreenShare handles that on demand).
            if (jitsiBridge.promoteSilentPreconnect(
                    roomName = confName,
                    muted = startMuted,
                    hasAudioPermission = hasAudioPermission,
                    requireScreenShare = false
                )
            ) {
                if (jitsiBridge.state.value.phase == JitsiSessionPhase.CONNECTED) {
                    audioEngine.setVoiceConferenceActive(true)
                    audioEngine.stopCallTone()
                    scheduleFastSpeakerRoutingLocks()
                }
                if (completesMutualAccept) {
                    jitsiBridge.broadcastCallAcceptedSignal(session.id, currentUserId)
                }
                syncCallMicMonitor()
            } else {
                val persona = myProfile.value?.publicPersonaName ?: "Vdaa_Caller"
                val cachedJwt = if (prewarmedTokenRoom == confName) prewarmedJwtToken else config.jwtToken
                val cachedServer = if (prewarmedTokenRoom == confName && prewarmedServerUrl.isNotBlank()) prewarmedServerUrl else config.serverUrl
                val cachedIce = if (prewarmedTokenRoom == confName) prewarmedIceServers else emptyList()
                if (!config.hasDynamicTokenService || cachedJwt.isNotBlank()) {
                    jitsiBridge.joinAudioConference(
                        serverUrl = cachedServer,
                        roomName = confName,
                        displayName = persona,
                        jwtToken = cachedJwt,
                        startMuted = startMuted,
                        iceServers = cachedIce,
                        silentPreconnect = false,
                        hasAudioPermission = hasAudioPermission,
                        allowScreenShare = allowScreenShare
                    )
                    if (completesMutualAccept) {
                        jitsiBridge.broadcastCallAcceptedSignal(session.id, currentUserId)
                    }
                } else {
                    // Fetch dynamic token immediately on Accept click instead of waiting for Firestore round-trip
                    callJoinJob?.cancel()
                    callJoinJob = viewModelScope.launch {
                        val role = if (session.callerId == currentUserId) "owner" else "speaker"
                        val credResult = JitsiTokenFetcher.resolveMediaCredentials(
                            config = config,
                            roomName = confName,
                            displayName = persona,
                            role = role
                        )
                        val resolved = credResult.getOrNull() ?: return@launch
                        if (acceptingSessionId != session.id && activeSessionId != session.id) return@launch
                        if (credResult.isSuccess || resolved.jwtToken.isNotEmpty()) {
                            val targetServer = resolved.serverUrlOverride.ifBlank { config.serverUrl }
                            prewarmedTokenRoom = confName
                            prewarmedJwtToken = resolved.jwtToken
                            prewarmedServerUrl = targetServer
                            prewarmedIceServers = resolved.iceServers
                            jitsiBridge.joinAudioConference(
                                serverUrl = targetServer,
                                roomName = confName,
                                displayName = persona,
                                jwtToken = resolved.jwtToken,
                                startMuted = startMuted,
                                iceServers = resolved.iceServers,
                                silentPreconnect = false,
                                hasAudioPermission = hasAudioPermission,
                                allowScreenShare = allowScreenShare
                            )
                            if (completesMutualAccept) {
                                jitsiBridge.broadcastCallAcceptedSignal(session.id, currentUserId)
                            }
                        }
                    }
                }
            }
        }
        viewModelScope.launch {
            socialRepo.acceptCallSession(session)
                .onFailure {
                    acceptingSessionId = null
                    _acceptingSessionId.value = null
                    audioEngine.setVoiceConferenceActive(false)
                    audioEngine.stopCallTone()
                    _feedback.value = it.message
                }
        }
    }

    fun rejectMatch(sessionId: String) {
        acceptingSessionId = null
        _acceptingSessionId.value = null
        audioEngine.setSilentPreconnectActive(false)
        audioEngine.stopCallTone()
        val staleRoom = prewarmedRoomName
        prewarmedRoomName = null
        if (!staleRoom.isNullOrBlank()) {
            jitsiBridge.abortSilentPreconnectIfUnclaimed(staleRoom)
        }
        viewModelScope.launch {
            socialRepo.rejectCallSession(sessionId)
                .onSuccess { _feedback.value = "Match declined." }
                .onFailure { _feedback.value = it.message }
        }
    }

    fun syncActiveCall(
        activeCall: CallSession?,
        hasAudioPermission: Boolean,
        config: JitsiServerConfig
    ) {
        if (activeCall != null) {
            audioEngine.setSilentPreconnectActive(false)
            val alreadyConnected = jitsiBridge.state.value.phase == JitsiSessionPhase.CONNECTED &&
                jitsiBridge.isRoomJoinedOrConnecting(activeCall.conferenceName.trim())
            if (alreadyConnected) {
                audioEngine.setVoiceConferenceActive(true)
                audioEngine.stopCallTone()
            } else {
                // Allow CallToneMode.CONNECTING to play until CONFERENCE_JOINED fires
                audioEngine.setVoiceConferenceActive(false)
            }
            audioEngine.ensureCallStreamAudible()
            prewarmedRoomName = null
            if (activeCall.status == "active") {
                acceptingSessionId = null
                _acceptingSessionId.value = null
            }
            if (activeSessionId != activeCall.id) {
                activeSessionId = activeCall.id
                timerJob?.cancel()
                timerJob = null
                _callTimerSeconds.value = 0L
                _isMicMuted.value = false
                startObservingCallGifts(activeCall.id)
            }
            if (timerJob == null || timerJob?.isActive != true) {
                val trackedCallId = activeCall.id
                val isRandomCall = activeCall.callType == "random"
                timerJob = viewModelScope.launch {
                    while (isActive) {
                        delay(1000L)
                        val nextSec = _callTimerSeconds.value + 1L
                        _callTimerSeconds.value = nextSec
                        if (isRandomCall && nextSec >= CallSession.MAX_RANDOM_CALL_SECONDS) {
                            _feedback.value = "Random call ended — 60-minute limit reached."
                            endCall(trackedCallId)
                            break
                        }
                    }
                }
            }
            lastKnownCallAudioPermission = hasAudioPermission
            val muted = !hasAudioPermission || _isMicMuted.value
            val allowScreenShare = isFriendCallEligibleForScreenShare(activeCall)
            jitsiBridge.claimSilentPreconnect(activeCall.conferenceName)
            if (jitsiBridge.promoteSilentPreconnect(
                    roomName = activeCall.conferenceName,
                    muted = muted,
                    hasAudioPermission = hasAudioPermission,
                    requireScreenShare = false
                )
            ) {
                if (jitsiBridge.state.value.phase == JitsiSessionPhase.CONNECTED) {
                    audioEngine.setVoiceConferenceActive(true)
                    audioEngine.stopCallTone()
                    scheduleFastSpeakerRoutingLocks()
                }
                syncCallMicMonitor()
                return
            }
            syncCallMicMonitor()
            val persona = myProfile.value?.publicPersonaName ?: "Vdaa_Caller"
            val cachedJwt = if (prewarmedTokenRoom == activeCall.conferenceName && prewarmedJwtToken.isNotBlank()) {
                prewarmedJwtToken
            } else {
                ""
            }
            val cachedServer = if (prewarmedTokenRoom == activeCall.conferenceName && prewarmedServerUrl.isNotBlank()) {
                prewarmedServerUrl
            } else {
                config.serverUrl
            }
            val cachedIce = if (prewarmedTokenRoom == activeCall.conferenceName) prewarmedIceServers else emptyList()
            if (!config.hasDynamicTokenService || cachedJwt.isNotBlank()) {
                jitsiBridge.joinAudioConference(
                    serverUrl = cachedServer,
                    roomName = activeCall.conferenceName,
                    displayName = persona,
                    jwtToken = if (!config.hasDynamicTokenService) config.jwtToken else cachedJwt,
                    startMuted = muted,
                    iceServers = cachedIce,
                    silentPreconnect = false,
                    hasAudioPermission = hasAudioPermission,
                    allowScreenShare = allowScreenShare
                )
                return
            }

            callJoinJob?.cancel()
            callJoinJob = viewModelScope.launch {
                val role = if (activeCall.callerId == currentUserId) "owner" else "speaker"
                val credResult = JitsiTokenFetcher.resolveMediaCredentials(
                    config = config,
                    roomName = activeCall.conferenceName,
                    displayName = persona,
                    role = role
                )
                val resolved = credResult.getOrElse { err ->
                    android.util.Log.e("RandomCallVM", "Call token fetch error: ${err.message}", err)
                    _feedback.value = "Could not connect voice call"
                    JitsiMediaCredentials()
                }
                if (credResult.isSuccess || resolved.jwtToken.isNotEmpty()) {
                    val targetServer = resolved.serverUrlOverride.ifBlank { config.serverUrl }
                    prewarmedTokenRoom = activeCall.conferenceName
                    prewarmedJwtToken = resolved.jwtToken
                    prewarmedServerUrl = targetServer
                    prewarmedIceServers = resolved.iceServers
                    jitsiBridge.joinAudioConference(
                        serverUrl = targetServer,
                        roomName = activeCall.conferenceName,
                        displayName = persona,
                        jwtToken = resolved.jwtToken,
                        startMuted = muted,
                        iceServers = resolved.iceServers,
                        hasAudioPermission = hasAudioPermission,
                        allowScreenShare = allowScreenShare
                    )
                }
            }
        } else {
            callJoinJob?.cancel()
            callJoinJob = null
            stopObservingCallGifts()
            val hadActiveCall = activeSessionId != null
            activeSessionId = null
            acceptingSessionId = null
            _acceptingSessionId.value = null
            timerJob?.cancel()
            timerJob = null
            speakerRouteLockJob?.cancel()
            speakerRouteLockJob = null
            if (hadActiveCall) {
                audioEngine.setVoiceConferenceActive(false)
                audioEngine.stopMicMonitor()
                jitsiBridge.leaveConference()
                audioEngine.resetAudioRouting()
            }
        }
    }

    private fun startObservingCallGifts(callId: String) {
        callGiftsJob?.cancel()
        seenCallGiftIds.clear()
        initialCallGiftsSeen = false
        callGiftsJob = viewModelScope.launch {
            socialRepo.observeCallGifts(callId, currentUserId)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                }
                .collect { gifts ->
                    if (!initialCallGiftsSeen) {
                        initialCallGiftsSeen = true
                        gifts.forEach { seenCallGiftIds.add(it.id) }
                        return@collect
                    }
                    gifts.forEach { giftEvent ->
                        if (giftEvent.id.isNotBlank() && seenCallGiftIds.add(giftEvent.id)) {
                            enqueueCallGiftEffect(giftEvent)
                        }
                    }
                }
        }
    }

    private fun stopObservingCallGifts() {
        callGiftsJob?.cancel()
        callGiftsJob = null
        seenCallGiftIds.clear()
        initialCallGiftsSeen = false
    }

    private fun enqueueCallGiftEffect(event: CallGiftEvent) {
        val resolvedGift = VdaaCatalog.resolveGift(event.giftName, event.giftCoins)
        val uiEvent = GiftEffectEvent(
            id = event.id.ifBlank { "${System.currentTimeMillis()}_${resolvedGift.id}" },
            gift = resolvedGift,
            senderName = event.senderName.ifBlank { "Partner" },
            recipientName = event.receiverName.ifBlank { "You" }
        )
        if (_activeGiftEffect.value == null) {
            _activeGiftEffect.value = uiEvent
        } else {
            giftEffectQueue.addLast(uiEvent)
        }
    }

    fun dismissCurrentGiftEffect(effectId: String) {
        if (_activeGiftEffect.value?.id != effectId) return
        _activeGiftEffect.value = if (giftEffectQueue.isNotEmpty()) giftEffectQueue.removeFirst() else null
    }

    fun sendGiftToCallPartner(session: CallSession, gift: GiftItem) {
        val isCaller = session.callerId == currentUserId
        val partnerId = if (isCaller) session.calleeId else session.callerId
        val partnerName = if (isCaller) session.calleeName else session.callerName
        viewModelScope.launch {
            val profile = profileRepo.resolveOrFallbackProfile(myProfile.value)
            if (profile == null) {
                _feedback.value = "Please sign in with Google to send gifts."
                return@launch
            }
            socialRepo.sendGiftInCall(
                session = session,
                sender = profile,
                receiverId = partnerId,
                receiverName = partnerName,
                gift = gift,
                isSafetyAdminBypass = isSafetyAdmin
            )
                .onSuccess { createdGift ->
                    if (createdGift.id.isNotBlank()) {
                        seenCallGiftIds.add(createdGift.id)
                    }
                    enqueueCallGiftEffect(createdGift)
                    launch { profileRepo.recordDailyMissionAction("giftsSent") }
                    val tierNote = when {
                        isSafetyAdmin -> "BIG BOSS Free"
                        gift.isFree -> "Free Gift"
                        else -> "${gift.coins} coins"
                    }
                    _feedback.value = "Sent ${gift.emoji} ${gift.name} to $partnerName ($tierNote · +${gift.xpBonus} XP)"
                }
                .onFailure { err ->
                    _feedback.value = err.message ?: "Could not send gift"
                }
        }
    }

    fun reconnectJitsi(
        activeCall: CallSession?,
        hasAudioPermission: Boolean,
        config: JitsiServerConfig
    ) {
        jitsiBridge.leaveConference()
        if (activeCall != null) {
            syncActiveCall(activeCall, hasAudioPermission, config)
            _feedback.value = "Reconnecting voice audio..."
        }
    }

    fun toggleMic(hasPermission: Boolean) {
        lastKnownCallAudioPermission = hasPermission
        val nextMuted = !_isMicMuted.value
        _isMicMuted.value = nextMuted
        if (!nextMuted && hasPermission) {
            audioEngine.stopMicMonitor()
        }
        jitsiBridge.syncAudioMuted(nextMuted || !hasPermission)
        syncCallMicMonitor()
    }

    fun setMicMuted(muted: Boolean, hasPermission: Boolean, fromVoiceCommand: Boolean = false) {
        lastKnownCallAudioPermission = hasPermission
        if (_isMicMuted.value == muted) {
            if (fromVoiceCommand) {
                _feedback.value = if (muted) "Mic is already muted" else "Mic is already unmuted"
            }
            return
        }
        _isMicMuted.value = muted
        if (!muted && hasPermission) {
            audioEngine.stopMicMonitor()
        }
        jitsiBridge.syncAudioMuted(muted || !hasPermission)
        syncCallMicMonitor()
        if (fromVoiceCommand) {
            _feedback.value = if (muted) "Mic muted" else "Mic unmuted"
        }
    }

    fun showVoiceCommandFeedback(message: String) {
        _feedback.value = message
    }

    fun toggleSpeaker() {
        audioEngine.toggleSpeakerphone()
    }

    fun setSpeakerphone(enabled: Boolean) {
        audioEngine.setSpeakerphone(enabled, userInitiated = true)
    }

    fun setMasterVolume(level: Float) {
        audioEngine.setMasterVolume(level)
    }

    fun setNoiseCancellationEnabled(enabled: Boolean) {
        val boostEnabled = audioEngine.farFieldVoiceBoostEnabled.value
        audioEngine.setNoiseCancellationEnabled(enabled)
        jitsiBridge.setAudioProcessingPreferences(
            noiseCancellationEnabled = enabled,
            farFieldVoiceBoostEnabled = boostEnabled,
            reapplyIfLive = activeSessionId != null || acceptingSessionId != null
        )
        viewModelScope.launch {
            callPrefsStore?.setNoiseCancellationEnabled(enabled)
        }
        _feedback.value = if (enabled) {
            "Noise cancellation ON — background noise suppressed"
        } else {
            "Noise cancellation OFF"
        }
    }

    fun setFarFieldVoiceBoostEnabled(enabled: Boolean) {
        val ncEnabled = audioEngine.antiFanClarityEnabled.value
        audioEngine.setFarFieldVoiceBoostEnabled(enabled)
        jitsiBridge.setAudioProcessingPreferences(
            noiseCancellationEnabled = ncEnabled,
            farFieldVoiceBoostEnabled = enabled,
            reapplyIfLive = activeSessionId != null || acceptingSessionId != null
        )
        viewModelScope.launch {
            callPrefsStore?.setFarFieldVoiceBoostEnabled(enabled)
        }
        _feedback.value = if (enabled) {
            "Far-field voice boost ON — distant & quiet voices amplified"
        } else {
            "Far-field voice boost OFF"
        }
    }

    private fun isFriendCallEligibleForScreenShare(session: CallSession?): Boolean {
        if (session == null) return false
        val distinctParticipants = session.participantIds.filter { it.isNotBlank() }.distinct()
        if (distinctParticipants.size != 2 || currentUserId !in distinctParticipants) return false
        val partnerId = session.partnerIdFor(currentUserId)
        if (partnerId.isBlank() || partnerId == currentUserId) return false
        return session.callType == "group" || partnerId in friendIds.value
    }

    /**
     * Toggles native screen sharing strictly between 2 friends on an active 1-to-1 call.
     */
    fun toggleScreenShare(
        activeCall: CallSession?,
        additionalFriendIds: Set<String> = emptySet()
    ) {
        val currentlySharing = jitsiState.value.isLocalScreenSharing
        if (currentlySharing) {
            jitsiBridge.toggleScreenShare(
                enabled = false,
                userId = currentUserId,
                displayName = myProfile.value?.publicPersonaName ?: "Friend"
            )
            _feedback.value = "Screen sharing stopped"
            return
        }
        val effectiveFriends = if (additionalFriendIds.isEmpty()) {
            friendIds.value
        } else {
            friendIds.value + additionalFriendIds
        }
        if (!canShareScreenInCall(activeCall, currentUserId, effectiveFriends)) {
            _feedback.value = "Screen sharing is only available during calls between friends."
            return
        }
        val persona = myProfile.value?.publicPersonaName?.ifBlank { "Friend" } ?: "Friend"
        val partnerName = activeCall?.partnerNameFor(currentUserId)?.ifBlank { "your friend" } ?: "your friend"
        val bridgeState = jitsiState.value
        val dispatched = when {
            bridgeState.phase == JitsiSessionPhase.CONNECTED && bridgeState.screenShareAllowed -> {
                jitsiBridge.toggleScreenShare(
                    enabled = true,
                    userId = currentUserId,
                    displayName = persona
                )
            }
            bridgeState.phase == JitsiSessionPhase.CONNECTED || bridgeState.phase == JitsiSessionPhase.CONNECTING -> {
                jitsiBridge.upgradeAndStartScreenShare(
                    userId = currentUserId,
                    displayName = persona
                )
            }
            else -> {
                _feedback.value = "Wait for call audio to connect before sharing your screen."
                return
            }
        }
        if (dispatched) {
            _feedback.value = if (bridgeState.phase == JitsiSessionPhase.CONNECTED && bridgeState.screenShareAllowed) {
                "Confirm system prompt to share your screen with $partnerName"
            } else {
                "Preparing screen share — confirm prompt when it appears"
            }
        } else {
            _feedback.value = "Screen sharing is not available for this call."
        }
    }

    fun startDirectFriendCall(
        friendId: String,
        friendName: String,
        hasAudioPermission: Boolean = true
    ) {
        if (friendId.isBlank() || friendId == currentUserId) return
        val cleanName = friendName.ifBlank { "Friend" }
        if (blocks.value.any { it.blockedUserId == friendId }) {
            _feedback.value = "Unblock $cleanName before calling."
            return
        }
        val confName = "vdaa-call-${UUID.randomUUID().toString().take(8)}"
        // Lock silentPreconnectActive and earphone/audio routing IMMEDIATELY before any tone or network call
        // so ringback never steals AudioFocus or resets AudioManager.mode to MODE_NORMAL.
        audioEngine.setSilentPreconnectActive(true)
        audioEngine.prepareVoiceAudioRouting()
        _outgoingDirectCallTarget.value = OutgoingDirectCallTarget(friendId = friendId, friendName = cleanName)
        _isMicMuted.value = false
        lastKnownCallAudioPermission = hasAudioPermission

        // Start Jitsi WebRTC silent pre-connect IMMEDIATELY on Call button tap BEFORE Firestore writes,
        // so by the moment the friend taps Accept, the caller's audio is already connected in 0ms.
        val config = jitsiConfig.value
        val persona = myProfile.value?.publicPersonaName ?: "Vdaa_Caller"
        prewarmedRoomName = confName
        if (!config.hasDynamicTokenService) {
            prewarmedTokenRoom = confName
            prewarmedJwtToken = config.jwtToken
            prewarmedServerUrl = config.serverUrl
            prewarmedIceServers = emptyList()
            jitsiBridge.joinAudioConference(
                serverUrl = config.serverUrl,
                roomName = confName,
                displayName = persona,
                jwtToken = config.jwtToken,
                startMuted = true,
                iceServers = emptyList(),
                silentPreconnect = true,
                hasAudioPermission = hasAudioPermission,
                allowScreenShare = true
            )
        } else {
            prewarmJob?.cancel()
            prewarmJob = viewModelScope.launch {
                val credResult = JitsiTokenFetcher.resolveMediaCredentials(
                    config = config,
                    roomName = confName,
                    displayName = persona,
                    role = "owner"
                )
                val resolved = credResult.getOrNull() ?: return@launch
                if (prewarmedRoomName != confName) return@launch
                if (credResult.isSuccess || resolved.jwtToken.isNotEmpty()) {
                    val targetServer = resolved.serverUrlOverride.ifBlank { config.serverUrl }
                    prewarmedTokenRoom = confName
                    prewarmedJwtToken = resolved.jwtToken
                    prewarmedServerUrl = targetServer
                    prewarmedIceServers = resolved.iceServers
                    if (!jitsiBridge.isRoomJoinedOrConnecting(confName)) {
                        audioEngine.setSilentPreconnectActive(true)
                        jitsiBridge.joinAudioConference(
                            serverUrl = targetServer,
                            roomName = confName,
                            displayName = persona,
                            jwtToken = resolved.jwtToken,
                            startMuted = true,
                            iceServers = resolved.iceServers,
                            silentPreconnect = true,
                            hasAudioPermission = hasAudioPermission,
                            allowScreenShare = true
                        )
                    }
                }
            }
        }

        viewModelScope.launch {
            val profile = profileRepo.resolveOrFallbackProfile(myProfile.value)
            if (profile == null) {
                _outgoingDirectCallTarget.value = null
                prewarmedRoomName = null
                audioEngine.setSilentPreconnectActive(false)
                jitsiBridge.abortSilentPreconnectIfUnclaimed(confName)
                _feedback.value = "Please sign in to call."
                return@launch
            }
            if (profile.accountStatus == "suspended" || profile.accountStatus == "restricted") {
                _outgoingDirectCallTarget.value = null
                prewarmedRoomName = null
                audioEngine.setSilentPreconnectActive(false)
                jitsiBridge.abortSilentPreconnectIfUnclaimed(confName)
                _feedback.value = "Account ${profile.accountStatus}: calling is disabled."
                return@launch
            }
            socialRepo.startDirectFriendCall(
                caller = profile,
                friendId = friendId,
                friendName = cleanName,
                conferenceName = confName,
                skipBlockCheck = true
            )
                .onFailure { err ->
                    _outgoingDirectCallTarget.value = null
                    prewarmedRoomName = null
                    audioEngine.setSilentPreconnectActive(false)
                    jitsiBridge.abortSilentPreconnectIfUnclaimed(confName)
                    _feedback.value = err.message ?: "Could not start private call"
                }
        }
    }

    fun cancelPendingDirectCall(sessionId: String?) {
        _outgoingDirectCallTarget.value = null
        acceptingSessionId = null
        _acceptingSessionId.value = null
        audioEngine.setSilentPreconnectActive(false)
        audioEngine.stopCallTone()
        val staleRoom = prewarmedRoomName
        prewarmedRoomName = null
        if (!staleRoom.isNullOrBlank()) {
            jitsiBridge.abortSilentPreconnectIfUnclaimed(staleRoom)
        }
        if (!sessionId.isNullOrBlank()) {
            viewModelScope.launch {
                socialRepo.rejectCallSession(sessionId)
            }
        }
    }

    fun endCall(sessionId: String) {
        val duration = _callTimerSeconds.value
        val endedSession = callSessions.value.firstOrNull { it.id == sessionId }
        val partnerId = endedSession?.let {
            if (it.callerId == currentUserId) it.calleeId else it.callerId
        } ?: ""
        activeSessionId = null
        acceptingSessionId = null
        _acceptingSessionId.value = null
        timerJob?.cancel()
        timerJob = null
        speakerRouteLockJob?.cancel()
        speakerRouteLockJob = null
        audioEngine.setVoiceConferenceActive(false)
        audioEngine.stopCallTone()
        audioEngine.stopMicMonitor()
        jitsiBridge.leaveConference()
        audioEngine.resetAudioRouting()
        viewModelScope.launch {
            socialRepo.endCallSession(sessionId, duration)
                .onSuccess {
                    val reason = evaluateCallXpIneligibility(
                        sessionId = sessionId,
                        partnerId = partnerId,
                        durationSeconds = duration
                    )
                    if (reason != null) {
                        _feedback.value = "Call ended (${duration}s) · $reason"
                    } else {
                        val xpGain = if (duration >= 300L) 150L else 40L
                        profileRepo.awardXp(xpGain)
                        _feedback.value = "Call ended (${duration}s) · +$xpGain XP earned!"
                    }
                }
                .onFailure { _feedback.value = it.message }
        }
    }

    private fun evaluateCallXpIneligibility(
        sessionId: String,
        partnerId: String,
        durationSeconds: Long
    ): String? {
        if (durationSeconds < MIN_XP_CALL_SECONDS) {
            return "Complete ${MIN_XP_CALL_SECONDS}s+ calls to earn XP"
        }
        if (partnerId.isNotBlank() && blocks.value.any { it.blockedUserId == partnerId }) {
            return "No XP awarded for blocked partners"
        }
        val nowMs = System.currentTimeMillis()
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMs
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val startOfDayMs = cal.timeInMillis
        val cooldownCutoffMs = nowMs - 24L * 3600L * 1000L
        val priorQualified = callSessions.value.filter {
            it.id != sessionId && it.status == "ended" && it.durationSeconds >= MIN_XP_CALL_SECONDS
        }
        val todayCount = priorQualified.count {
            (it.createdAt?.toDate()?.time ?: 0L) >= startOfDayMs
        }
        if (todayCount >= MAX_XP_CALLS_PER_DAY) {
            return "Daily $MAX_XP_CALLS_PER_DAY/$MAX_XP_CALLS_PER_DAY Call XP limit reached"
        }
        val recentSamePartner = partnerId.isNotBlank() && priorQualified.any {
            partnerId in it.participantIds && (it.createdAt?.toDate()?.time ?: 0L) >= cooldownCutoffMs
        }
        if (recentSamePartner) {
            return "24h same-partner XP cooldown active"
        }
        return null
    }

    fun callPartnerAgain(partnerId: String, partnerName: String) {
        startDirectFriendCall(partnerId, partnerName)
    }

    fun sendFriendRequest(partnerId: String, partnerName: String) {
        viewModelScope.launch {
            val profile = profileRepo.resolveOrFallbackProfile(myProfile.value)
            if (profile == null) {
                _feedback.value = "Please sign in with Google to add friends."
                return@launch
            }
            socialRepo.sendFriendRequest(profile, partnerId, partnerName, "random_call")
                .onSuccess { _feedback.value = "Friend request sent to $partnerName" }
                .onFailure { _feedback.value = it.message }
        }
    }

    fun reportUser(partnerId: String, reason: String) {
        viewModelScope.launch {
            socialRepo.submitReport(partnerId, "", reason)
                .onSuccess { _feedback.value = "Report sent. Our safety team will look at it." }
                .onFailure { _feedback.value = it.message ?: "Could not send the report" }
        }
    }

    fun blockUser(partnerId: String, partnerName: String) {
        viewModelScope.launch {
            val myName = myProfile.value?.publicPersonaName ?: ""
            socialRepo.blockUser(partnerId, partnerName, myName)
                .onSuccess { _feedback.value = "Blocked $partnerName" }
                .onFailure { _feedback.value = it.message }
        }
    }

    override fun onCleared() {
        super.onCleared()
        startMatchingJob?.cancel()
        cancelMatchingJob?.cancel()
        callJoinJob?.cancel()
        callGiftsJob?.cancel()
        timerJob?.cancel()
        speakerRouteLockJob?.cancel()
        audioEngine.setVoiceConferenceActive(false)
        audioEngine.stopCallTone()
        audioEngine.stopMicMonitor()
        jitsiBridge.leaveConference()
        audioEngine.resetAudioRouting()
        if (queueEntry.value?.status == "waiting" || _isRandomSearchActive.value) {
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                socialRepo.cancelRandomQueue()
            }
        }
    }

    companion object {
        const val MATCH_ACCEPT_SECONDS = 30
        const val DIRECT_CALL_RING_SECONDS = 45
        const val MIN_XP_CALL_SECONDS = 15L
        const val MAX_XP_CALLS_PER_DAY = 5

        /**
         * Random calling (matchmaking, reconnecting last caller, or accepting a random match)
         * is blocked while the user is staying in a voice room; direct friend calls ("group")
         * remain allowed because they handle room exit separately.
         */
        fun isRandomCallBlockedByRoom(
            isInActiveRoom: Boolean,
            callType: String = "random"
        ): Boolean = isInActiveRoom && callType != "group"

        /**
         * Returns true ONLY for an active 1-to-1 call between exactly 2 participants who are friends.
         * Voice rooms, pending/ended calls, and random calls with non-friends always return false.
         */
        fun canShareScreenInCall(
            session: CallSession?,
            currentUserId: String,
            friendIds: Set<String>
        ): Boolean {
            if (session == null || session.status != "active") return false
            if (currentUserId.isBlank()) return false
            val distinctParticipants = session.participantIds.filter { it.isNotBlank() }.distinct()
            if (distinctParticipants.size != 2 || currentUserId !in distinctParticipants) return false
            val partnerId = session.partnerIdFor(currentUserId)
            if (partnerId.isBlank() || partnerId == currentUserId) return false
            return partnerId in friendIds
        }
    }
}

data class OutgoingDirectCallTarget(
    val friendId: String,
    val friendName: String
)

data class LastRandomCaller(
    val partnerId: String,
    val partnerName: String
)
