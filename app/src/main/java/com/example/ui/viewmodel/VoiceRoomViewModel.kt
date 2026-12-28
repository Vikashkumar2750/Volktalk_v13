package com.example.ui.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.audio.CallPreferencesStore
import com.example.data.audio.CallToneMode
import com.example.data.audio.VdaaVoiceCallService
import com.example.data.audio.VoiceAudioEngine
import com.example.data.firebase.UiState
import com.example.data.firebase.unwrapFirestoreMessage
import com.example.data.jitsi.JitsiBridgeState
import com.example.data.jitsi.JitsiConferenceBridge
import com.example.data.jitsi.JitsiConfigStore
import com.example.data.jitsi.JitsiDebugLogEntry
import com.example.data.jitsi.JitsiIceServer
import com.example.data.jitsi.JitsiLogLevel
import com.example.data.jitsi.JitsiMediaCredentials
import com.example.data.jitsi.JitsiRoomPreconnector
import com.example.data.jitsi.JitsiServerConfig
import com.example.data.jitsi.JitsiSessionPhase
import com.example.data.jitsi.JitsiTokenFetcher
import com.example.data.games.MidnightMysteryStatus
import com.example.data.games.RoomGameType
import com.example.data.games.RoomGamesEngine
import com.example.data.games.VelvetLoungeEngine
import com.example.data.model.FriendRequest
import com.example.data.model.GiftItem
import com.example.data.model.MicPrecedence
import com.example.data.model.PartnerBond
import com.example.data.model.PlatformAd
import com.example.data.model.PlatformSettings
import com.example.data.model.PremiumProtectedException
import com.example.data.model.RoomActiveGame
import com.example.data.model.RoomHandRaise
import com.example.data.model.RoomMentions
import com.example.data.model.RoomMessage
import com.example.data.model.RoomPresence
import com.example.data.model.RoomSeat
import com.example.data.model.RoomSeatOffer
import com.example.data.model.RoomYouTubeQueueItem
import com.example.data.model.TypingStatus
import com.example.data.model.UserProfile
import com.example.data.model.VdaaCatalog
import com.example.data.model.VoiceRoom
import com.example.data.model.WalletAccount
import com.example.data.moderation.HindiProfanityFilter
import com.example.data.notifications.RoomReminderScheduler
import com.example.data.repository.ProfileWalletRepository
import com.example.data.repository.RoomRepository
import com.example.data.repository.SocialMatchRepository
import com.example.data.config.RemoteConfigManager
import com.example.data.voice.CascadingVoiceFailoverController
import com.example.data.voice.VoiceMediaCredentials
import com.example.data.voice.VoiceProviderType
import com.example.data.voice.VoiceSessionPhase
import com.example.data.voice.VoiceTokenFetchResult
import com.example.data.voice.VoiceTokenFetcher
import com.example.data.voice.WebRtcBridgeVoiceAdapter
import com.example.data.youtube.YouTubeRoomService
import com.example.data.youtube.YouTubeSearchResult
import com.google.firebase.firestore.FirebaseFirestoreException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class VoiceRoomViewModel(
    private val roomId: String,
    private val currentUserId: String,
    private val profileRepo: ProfileWalletRepository,
    private val roomRepo: RoomRepository,
    private val socialRepo: SocialMatchRepository,
    private val audioEngine: VoiceAudioEngine,
    private val jitsiConfigStore: JitsiConfigStore,
    val jitsiBridge: JitsiConferenceBridge,
    initialStealthMode: Boolean = false,
    private val preconnector: JitsiRoomPreconnector? = null,
    private val appContext: Context? = null,
    private val initialRoom: VoiceRoom? = null
) : ViewModel() {

    val isSafetyAdmin: Boolean = profileRepo.isCurrentUserSafetyAdmin()
    val hasAllNormalUserFeatures: Boolean = profileRepo.isCurrentUserNormalFeatureTester()
    val micLevel: StateFlow<Float> = audioEngine.micLevel
    val speakerphoneOn: StateFlow<Boolean> = audioEngine.speakerphoneOn
    val audioOutputLabel: StateFlow<String> = audioEngine.audioOutputLabel
    val masterVolume: StateFlow<Float> = audioEngine.masterVolume
    val participantVolumes: StateFlow<Map<String, Float>> = jitsiBridge.participantVolumes
    val remoteSpeakingUids: StateFlow<Set<String>> = jitsiBridge.remoteSpeakingUids
    val deafened: StateFlow<Boolean> = audioEngine.deafened
    val antiFanClarityEnabled: StateFlow<Boolean> = audioEngine.antiFanClarityEnabled
    val farFieldVoiceBoostEnabled: StateFlow<Boolean> = audioEngine.farFieldVoiceBoostEnabled
    val jitsiState: StateFlow<JitsiBridgeState> = jitsiBridge.state
    val jitsiConfig: StateFlow<JitsiServerConfig> = jitsiConfigStore.configFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, JitsiConfigStore.latestResolvedConfig)

    private val localRoomPrefs by lazy {
        appContext?.getSharedPreferences(ROOM_LOCAL_PREFS_NAME, Context.MODE_PRIVATE)
    }
    private val clearChatPrefKey: String
        get() = "clear_chat_${currentUserId}_$roomId"
    private val localMutedUidsPrefKey: String
        get() = "room_blocked_uids_$currentUserId"

    private val _pushToTalkEnabled = MutableStateFlow(false)
    val pushToTalkEnabled: StateFlow<Boolean> = _pushToTalkEnabled.asStateFlow()

    private val _locallyClearedMessageIds = MutableStateFlow<Set<String>>(emptySet())
    private val _localClearEpochMs = MutableStateFlow(loadLocalClearFloorMs())

    private val _localRoomMutedUids = MutableStateFlow<Set<String>>(loadLocalMutedUids())
    private val accountBlockedUserIds: StateFlow<Set<String>> = profileRepo.observeBlockedUserIds(currentUserId)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(emptySet())
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    private val roomFriendRequestsState: StateFlow<List<FriendRequest>> = socialRepo.observeFriendRequests(currentUserId)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _optimisticSentRequestUids = MutableStateFlow<Set<String>>(emptySet())
    val sentFriendRequestUids: StateFlow<Set<String>> = combine(
        _optimisticSentRequestUids,
        roomFriendRequestsState
    ) { optimistic, requests ->
        val pendingOutgoing = requests
            .filter { it.senderId == currentUserId && it.status == "pending" }
            .map { it.receiverId }
            .toSet()
        (optimistic + pendingOutgoing).filter { it.isNotBlank() && it != currentUserId }.toSet()
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    val incomingFollowBackRequestUids: StateFlow<Set<String>> = roomFriendRequestsState
        .map { requests ->
            requests
                .filter { it.receiverId == currentUserId && it.status == "pending" }
                .map { it.senderId }
                .filter { it.isNotBlank() && it != currentUserId }
                .toSet()
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    private val _ghostMutedUids = MutableStateFlow<Set<String>>(emptySet())
    val ghostMutedUids: StateFlow<Set<String>> = combine(
        _ghostMutedUids,
        _localRoomMutedUids,
        accountBlockedUserIds
    ) { transientGhost, localMuted, accountBlocked ->
        (transientGhost + localMuted + accountBlocked)
            .filter { it.isNotBlank() && it != currentUserId }
            .toSet()
    }.stateIn(viewModelScope, SharingStarted.Eagerly, loadLocalMutedUids())

    private val localClearFilterState: StateFlow<Pair<Long, Set<String>>> = combine(
        _localClearEpochMs,
        _locallyClearedMessageIds
    ) { epochMs, clearedIds ->
        epochMs to clearedIds
    }.stateIn(viewModelScope, SharingStarted.Eagerly, _localClearEpochMs.value to emptySet())

    private val preGhostVolumes = mutableMapOf<String, Float>()
    private var silencedUids: Set<String> = emptySet()

    private fun loadLocalClearFloorMs(): Long = try {
        localRoomPrefs?.getLong(clearChatPrefKey, 0L) ?: 0L
    } catch (_: Throwable) {
        0L
    }

    private fun loadLocalMutedUids(): Set<String> = try {
        localRoomPrefs?.getStringSet(localMutedUidsPrefKey, emptySet())?.toSet() ?: emptySet()
    } catch (_: Throwable) {
        emptySet()
    }

    private fun persistLocalMutedUids(uids: Set<String>) {
        try {
            localRoomPrefs?.edit()?.putStringSet(localMutedUidsPrefKey, HashSet(uids))?.apply()
        } catch (_: Throwable) {
        }
    }

    private val _isGameCardMinimized = MutableStateFlow(false)
    val isGameCardMinimized: StateFlow<Boolean> = _isGameCardMinimized.asStateFlow()

    private val _showChemistryFireworks = MutableStateFlow(false)
    val showChemistryFireworks: StateFlow<Boolean> = _showChemistryFireworks.asStateFlow()

    private val _pendingShieldOverrideAction = MutableStateFlow<String?>(null)
    val pendingShieldOverrideAction: StateFlow<String?> = _pendingShieldOverrideAction.asStateFlow()

    private val _midnightMysteryStatus = MutableStateFlow(VelvetLoungeEngine.getMidnightMysteryStatus())
    val midnightMysteryStatus: StateFlow<MidnightMysteryStatus> = _midnightMysteryStatus.asStateFlow()

    private val vipTimerTickMs = MutableStateFlow(System.currentTimeMillis())
    private val vipAutoMutedUids = mutableSetOf<String>()
    @Volatile
    private var loungeEntryAlertSentForSession: Boolean = false
    private var lastWhisperAlertTargetUid: String = ""

    private val gamesEngine: RoomGamesEngine? = appContext?.let { RoomGamesEngine(it) }
    private val callPrefsStore: CallPreferencesStore? = appContext?.let { CallPreferencesStore(it) }
    private val _incognitoListenerRevealed = MutableStateFlow(false)
    val incognitoListenerActive: StateFlow<Boolean> = combine(
        callPrefsStore?.preferencesFlow?.map { it.incognitoListenerEnabled } ?: MutableStateFlow(false),
        _incognitoListenerRevealed
    ) { prefEnabled, revealed ->
        prefEnabled && !revealed && !isSafetyAdmin
    }.stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val activeRoomReminderEpochMs: StateFlow<Long?> = (
        appContext?.let { ctx ->
            RoomReminderScheduler.observeReminders(ctx).map { list ->
                list.firstOrNull { it.roomId == roomId }?.triggerAtEpochMs
            }
        } ?: MutableStateFlow<Long?>(null)
    ).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val youtubeQueueState: StateFlow<List<RoomYouTubeQueueItem>> = roomRepo.observeYouTubeQueue(roomId)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val handRaisesState: StateFlow<List<RoomHandRaise>> = roomRepo.observeHandRaises(roomId)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    // --- PHASE 4: CASCADING MULTI-PROVIDER VOICE ENGINE (LIVEKIT -> AGORA -> JITSI) ---
    val failoverController = CascadingVoiceFailoverController()
    val activeVoiceProvider: StateFlow<VoiceProviderType> = failoverController.activeProvider
    private val liveKitAdapter = WebRtcBridgeVoiceAdapter(VoiceProviderType.LIVEKIT)
    private val agoraAdapter = WebRtcBridgeVoiceAdapter(VoiceProviderType.AGORA)
    private val _activeWebRtcCredentials = MutableStateFlow<VoiceMediaCredentials?>(null)
    val activeWebRtcCredentials: StateFlow<VoiceMediaCredentials?> = _activeWebRtcCredentials.asStateFlow()

    fun adapterForProvider(provider: VoiceProviderType): WebRtcBridgeVoiceAdapter? = when (provider) {
        VoiceProviderType.LIVEKIT -> liveKitAdapter
        VoiceProviderType.AGORA -> agoraAdapter
        VoiceProviderType.JITSI -> null
    }

    @Volatile
    private var playedConnectChimeForJoin: Boolean = false

    private val _isStealthMode = MutableStateFlow(isSafetyAdmin && initialStealthMode)
    val isStealthMode: StateFlow<Boolean> = _isStealthMode.asStateFlow()

    private val _bigBossArrivalBanner = MutableStateFlow<String?>(null)
    val bigBossArrivalBanner: StateFlow<String?> = _bigBossArrivalBanner.asStateFlow()

    private val _feedbackBanner = MutableStateFlow<String?>(null)
    val feedbackBanner: StateFlow<String?> = _feedbackBanner.asStateFlow()

    private val _isErrorBanner = MutableStateFlow(false)
    val isErrorBanner: StateFlow<Boolean> = _isErrorBanner.asStateFlow()

    private val _jitsiDebugLogs = MutableStateFlow<List<JitsiDebugLogEntry>>(emptyList())
    val jitsiDebugLogs: StateFlow<List<JitsiDebugLogEntry>> = _jitsiDebugLogs.asStateFlow()

    private val _activeGiftEffect = MutableStateFlow<GiftEffectEvent?>(null)
    val activeGiftEffect: StateFlow<GiftEffectEvent?> = _activeGiftEffect.asStateFlow()

    val hardwareVolumeHudTick: StateFlow<Long> = audioEngine.hardwareVolumeHudTick

    // Show Room Preview lobby first; joining live audio connects silently without a "Connecting..." banner
    private val _hasJoinedLiveCall = MutableStateFlow(false)
    val hasJoinedLiveCall: StateFlow<Boolean> = _hasJoinedLiveCall.asStateFlow()

    private val _isJoiningCall = MutableStateFlow(false)
    val isJoiningCall: StateFlow<Boolean> = _isJoiningCall.asStateFlow()


    // Set when the user taps Enter before audio is live; they go in as soon as it connects
    private val _enterWhenReady = MutableStateFlow(false)
    val enterWhenReady: StateFlow<Boolean> = _enterWhenReady.asStateFlow()

    // Default ON ("Mic Ready on Entry") in the Room Preview Lobby
    private val _joinMuted = MutableStateFlow(false)
    val joinMuted: StateFlow<Boolean> = _joinMuted.asStateFlow()

    // YouTube Watch-Together (Owner-only playback controls, local mute per listener)
    private val _youtubeSearchQuery = MutableStateFlow("")
    val youtubeSearchQuery: StateFlow<String> = _youtubeSearchQuery.asStateFlow()

    private val _youtubeSearchResults = MutableStateFlow<List<YouTubeSearchResult>>(emptyList())
    val youtubeSearchResults: StateFlow<List<YouTubeSearchResult>> = _youtubeSearchResults.asStateFlow()

    private val _isSearchingYouTube = MutableStateFlow(false)
    val isSearchingYouTube: StateFlow<Boolean> = _isSearchingYouTube.asStateFlow()

    private val _isResolvingYouTubeLink = MutableStateFlow(false)
    val isResolvingYouTubeLink: StateFlow<Boolean> = _isResolvingYouTubeLink.asStateFlow()

    private val _youtubeSearchError = MutableStateFlow<String?>(null)
    val youtubeSearchError: StateFlow<String?> = _youtubeSearchError.asStateFlow()

    private val _localYouTubeMuted = MutableStateFlow(false)
    val localYouTubeMuted: StateFlow<Boolean> = _localYouTubeMuted.asStateFlow()

    val localYouTubeVolume: StateFlow<Float> = audioEngine.youtubeVolume
    val youtubeBoostEnabled: StateFlow<Boolean> = audioEngine.youtubeBoostEnabled

    private var youtubeSearchJob: Job? = null
    private var youtubeAutoSwitchJob: Job? = null
    private var youtubeAutoAdvanceWatchdogJob: Job? = null
    private var lastAutoAdvanceKey: String = ""
    private var lastKnownYouTubeVideoId: String = ""
    private var lastKnownYouTubeDurationSec: Long = 0L
    private var queueAutoPlayStoppedManually: Boolean = false
    private val failedYouTubeVideoIds = mutableSetOf<String>()
    private var lastAutoSwitchTitleKey: String = ""
    private var autoSwitchAttemptsForTitle: Int = 0

    private val giftEffectQueue = ArrayDeque<GiftEffectEvent>()
    private val seenGiftMessageIds = mutableSetOf<String>()
    private val preExistingMessageIds = mutableSetOf<String>()
    private var latestRawMessages: List<RoomMessage> = emptyList()
    private var initialMessagesSnapshotSeen = false
    @Volatile
    private var sessionEntryEpochMs: Long = System.currentTimeMillis()
    @Volatile
    private var lastKnownHasAudioPermission: Boolean = false
    private var lastKnownMySeat: RoomSeat? = null
    private var autoMembershipEnsured: Boolean = false

    private var initialRoomSnapshotSeen = false
    private var lastAnnouncementActive = false
    private var lastArrivalNonce = -1L
    private var arrivalBannerJob: Job? = null
    private var presenceHeartbeatJob: Job? = null
    private var roomTypingClearJob: Job? = null
    private var lastTypingWriteMs: Long = 0L
    private var audioRouteActive = false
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
    @Volatile
    private var prewarmDeafened: Boolean = false
    @Volatile
    private var isExitingRoom = false
    @Volatile
    private var leaveRoomCompleted = false

    private val presenceClockTick = MutableStateFlow(System.currentTimeMillis())
    private val _presenceSnapshotReceived = MutableStateFlow(false)
    private val recentGhostReapAttemptMs = mutableMapOf<String, Long>()

    val roomTypingUsers: StateFlow<List<TypingStatus>> = combine(
        roomRepo.observeRoomTyping(roomId),
        presenceClockTick
    ) { list, nowMs ->
        list.filter { it.isActivelyTyping(nowMs) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val incomingSeatOffer: StateFlow<RoomSeatOffer?> = roomRepo.observeMySeatOffer(roomId, currentUserId)
        .catch { emit(null) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    private val roomPresences: StateFlow<List<RoomPresence>> = roomRepo.observeRoomPresence(roomId)
        .map { list ->
            _presenceSnapshotReceived.value = true
            list
        }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val onlineMemberUids: StateFlow<Set<String>> = combine(
        roomPresences,
        _hasJoinedLiveCall,
        _isStealthMode,
        presenceClockTick
    ) { presences, joinedLive, stealth, nowMs ->
        RoomPresence.computeActiveOnlineUids(
            presences = presences,
            currentUserId = currentUserId,
            includeSelf = joinedLive && !stealth && !isExitingRoom,
            nowMs = nowMs
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptySet())

    val platformSettings: StateFlow<PlatformSettings> = profileRepo.observePlatformSettings()
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(PlatformSettings())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), PlatformSettings())

    val activeRoomAds: StateFlow<List<PlatformAd>> = profileRepo.observeActivePlatformAds()
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val roomState: StateFlow<UiState<VoiceRoom?>> = roomRepo.observeRoom(roomId)
        .map<VoiceRoom?, UiState<VoiceRoom?>> { room ->
            if (!isExitingRoom && room != null) {
                if (!initialRoomSnapshotSeen) {
                    initialRoomSnapshotSeen = true
                    lastAnnouncementActive = room.announcementLocked
                    lastArrivalNonce = room.bigBossArrivalNonce
                } else {
                    if (room.announcementLocked && !lastAnnouncementActive) {
                        audioEngine.speakAnnouncement(
                            scope = viewModelScope,
                            text = room.announcementText,
                            audioUrl = room.bigBossBroadcastAudioUrl
                        )
                    }
                    lastAnnouncementActive = room.announcementLocked

                    if (room.bigBossArrivalNonce > lastArrivalNonce) {
                        lastArrivalNonce = room.bigBossArrivalNonce
                        val phrase = room.bigBossArrivalPhrase.ifBlank { "Attention everyone! Big Boss is coming!" }
                        audioEngine.playBigBossEntrySound(
                            scope = viewModelScope,
                            customAudioUrl = room.bigBossArrivalAudioUrl,
                            phrase = phrase,
                            preferLocalUpload = isSafetyAdmin
                        )
                        showBigBossArrivalBanner(phrase)
                    }
                }
                val isTempBannedNow = !isSafetyAdmin &&
                    room.ownerId != currentUserId &&
                    room.isTempBanned(currentUserId)
                if (isTempBannedNow && _hasJoinedLiveCall.value) {
                    _hasJoinedLiveCall.value = false
                    audioEngine.setVoiceConferenceActive(false)
                    audioEngine.stopMicMonitor()
                    jitsiBridge.syncAudioMuted(true)
                    jitsiBridge.leaveConference()
                    showError("You were removed from this room for 10 minutes by room vote (5/5).")
                }
                if (_hasJoinedLiveCall.value &&
                    !autoMembershipEnsured &&
                    !isTempBannedNow &&
                    room.status != "closed" &&
                    room.status != "suspended" &&
                    (isSafetyAdmin || currentUserId !in room.bannedUids)
                ) {
                    autoMembershipEnsured = true
                    val effectiveStealth = isSafetyAdmin && _isStealthMode.value
                    if (!effectiveStealth && currentUserId !in room.memberUids) {
                        viewModelScope.launch {
                            roomRepo.joinRoomById(
                                roomId = roomId,
                                isAdminBypass = isSafetyAdmin,
                                isStealthMode = false
                            ).onSuccess {
                                launch { profileRepo.recordDailyMissionAction("roomsJoined") }
                            }
                        }
                    }
                }
            }
            UiState.Success(room)
        }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            Log.w(TAG, "Room stream error", firestoreError ?: error)
            emit(UiState.Error(error.unwrapFirestoreMessage("Failed to load room")))
        }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000L),
            if (initialRoom != null) UiState.Success(initialRoom) else UiState.Loading
        )

    val seatsState: StateFlow<UiState<List<RoomSeat>>> = roomRepo.observeRoomSeats(roomId)
        .map<List<RoomSeat>, UiState<List<RoomSeat>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(UiState.Error(error.unwrapFirestoreMessage("Failed to load speaker seats")))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    /**
     * Presence-filtered speaker seats for UI rendering so users whose app was force-killed by an
     * Android OEM disappear cleanly from the stage once their room presence expires.
     */
    val displaySeatsState: StateFlow<UiState<List<RoomSeat>>> = combine(
        seatsState,
        onlineMemberUids,
        _presenceSnapshotReceived,
        presenceClockTick
    ) { rawSeatsState, onlineUids, presenceLoaded, nowMs ->
        when (rawSeatsState) {
            is UiState.Success -> UiState.Success(
                RoomPresence.filterLiveSeats(
                    seats = rawSeatsState.data,
                    onlineUids = onlineUids,
                    currentUserId = currentUserId,
                    presenceLoaded = presenceLoaded,
                    nowMs = nowMs
                )
            )
            else -> rawSeatsState
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val messagesState: StateFlow<UiState<List<RoomMessage>>> = combine(
        roomRepo.observeRoomMessages(roomId),
        _hasJoinedLiveCall,
        ghostMutedUids,
        roomState.map { (it as? UiState.Success)?.data?.autoWipeChatMinutes ?: 0L }.distinctUntilChanged(),
        combine(presenceClockTick, localClearFilterState) { nowMs, clearState -> nowMs to clearState }
    ) { messages, joinedLive, blockedOrMuted, autoWipeMins, clockAndClear ->
        val (nowMs, clearState) = clockAndClear
        val (localClearEpochMs, locallyClearedIds) = clearState
        latestRawMessages = messages
        if (!initialMessagesSnapshotSeen) {
            initialMessagesSnapshotSeen = true
            messages.forEach { msg ->
                if (msg.id.isNotBlank()) {
                    preExistingMessageIds.add(msg.id)
                    if (msg.messageType == "gift") {
                        seenGiftMessageIds.add(msg.id)
                    }
                }
            }
        }
        val state: UiState<List<RoomMessage>> = if (isExitingRoom || !joinedLive) {
            messages.forEach { msg ->
                if (msg.id.isNotBlank()) {
                    preExistingMessageIds.add(msg.id)
                    if (msg.messageType == "gift") {
                        seenGiftMessageIds.add(msg.id)
                    }
                }
            }
            UiState.Success(emptyList())
        } else {
            val sessionMessages = filterSessionMessages(
                allMessages = messages,
                preExistingMessageIds = preExistingMessageIds,
                sessionActive = true,
                sessionEntryEpochMs = sessionEntryEpochMs,
                autoWipeChatMinutes = autoWipeMins,
                nowMs = nowMs,
                localClearEpochMs = localClearEpochMs,
                locallyClearedIds = locallyClearedIds
            ).filterNot { msg ->
                msg.messageType != "system" &&
                    msg.senderId.isNotBlank() &&
                    msg.senderId != currentUserId &&
                    msg.senderId in blockedOrMuted
            }
            processIncomingGiftMessages(sessionMessages)
            UiState.Success(sessionMessages)
        }
        state
    }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(UiState.Error(error.unwrapFirestoreMessage("Failed to load room chat")))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val myProfile: StateFlow<UserProfile?> = profileRepo.observeMyProfile(currentUserId)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(null)
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val walletState: StateFlow<WalletAccount> = profileRepo.observeWallet(currentUserId)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(WalletAccount(userId = currentUserId))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), WalletAccount(userId = currentUserId))

    val activeProfiles: StateFlow<List<UserProfile>> = profileRepo.observeActiveProfiles()
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val partnerBonds: StateFlow<List<PartnerBond>> = socialRepo.observeMyPartnerBonds(currentUserId)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val activeBond: StateFlow<PartnerBond?> = partnerBonds
        .map { list ->
            list.firstOrNull {
                it.status == PartnerBond.STATUS_ACTIVE || it.status == PartnerBond.STATUS_COOLING_OFF
            }
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val vipSofaSecondsRemaining: StateFlow<Long> = combine(roomState, vipTimerTickMs) { roomUi, nowMs ->
        val room = (roomUi as? UiState.Success)?.data ?: return@combine 0L
        room.vipSofaRemainingSeconds(nowMs)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), 0L)

    init {
        // Immediately claim any tap-time silent pre-connection (or start one at 0ms) using
        // the already-loaded room snapshot without waiting for Compose LaunchedEffect or Firestore.
        if (initialRoom != null && !_hasJoinedLiveCall.value) {
            prewarmRoomAudio(initialRoom, myProfile.value, jitsiConfig.value)
        }
        viewModelScope.launch {
            combine(
                micLevel.map { VoiceAudioEngine.isVoiceActive(it) }.distinctUntilChanged(),
                _hasJoinedLiveCall,
                jitsiState.map { it.phase == JitsiSessionPhase.CONNECTED }.distinctUntilChanged()
            ) { speaking, joined, connected ->
                !isExitingRoom && joined && connected && speaking
            }
                .distinctUntilChanged()
                .collectLatest { activelySpeaking ->
                    if (activelySpeaking) {
                        while (!isExitingRoom && _hasJoinedLiveCall.value && jitsiState.value.phase == JitsiSessionPhase.CONNECTED) {
                            jitsiBridge.broadcastSpeakingState(currentUserId, true)
                            delay(550L)
                        }
                    } else {
                        jitsiBridge.broadcastSpeakingState(currentUserId, false)
                    }
                }
        }
        // Take a waiting user into the room the moment preview audio is live
        viewModelScope.launch {
            combine(
                _enterWhenReady,
                jitsiState.map { it.phase == JitsiSessionPhase.CONNECTED }.distinctUntilChanged()
            ) { waiting, connected -> waiting && connected }
                .distinctUntilChanged()
                .collect { shouldEnter -> if (shouldEnter) enterLiveAudioCall() }
        }
        viewModelScope.launch {
            jitsiBridge.lastConnectTiming.drop(1).filterNotNull().collect { report ->
                logJitsiEvent(JitsiLogLevel.INFO, "CONNECT_TIMING", report.summary())
            }
        }
        // Re-sync passive MIC monitor whenever Jitsi phase or confirmed SDK mute state transitions
        viewModelScope.launch {
            jitsiState
                .map { it.phase to it.sdkAudioMuted }
                .distinctUntilChanged()
                .collect {
                    if (!isExitingRoom && _hasJoinedLiveCall.value) {
                        syncMicMonitor(lastKnownHasAudioPermission, lastKnownMySeat)
                    }
                }
        }
        // Manage YouTube media stream loudness & boost independently from voice-call ducking
        viewModelScope.launch {
            combine(
                roomState.map { (it as? UiState.Success)?.data?.hasActiveYouTubeVideo == true }.distinctUntilChanged(),
                _hasJoinedLiveCall,
                _localYouTubeMuted
            ) { hasVideo, joinedLive, muted ->
                Triple(hasVideo && joinedLive && !isExitingRoom, muted, Unit)
            }
                .distinctUntilChanged()
                .collectLatest { (stageActive, muted, _) ->
                    audioEngine.setYouTubeStageActive(active = stageActive, muted = muted)
                }
        }
        // Sync persisted Noise Cancellation & Far-Field Voice Boost preferences into AudioEngine,
        // Jitsi WebRTC bridge, and LiveKit/Agora web adapters.
        viewModelScope.launch {
            var initialPrefsSynced = false
            callPrefsStore?.preferencesFlow
                ?.map { it.noiseCancellationEnabled to it.farFieldVoiceBoostEnabled }
                ?.distinctUntilChanged()
                ?.collect { (ncEnabled, boostEnabled) ->
                    val shouldReapplyLive = initialPrefsSynced && _hasJoinedLiveCall.value
                    initialPrefsSynced = true
                    audioEngine.setNoiseCancellationEnabled(ncEnabled)
                    audioEngine.setFarFieldVoiceBoostEnabled(boostEnabled)
                    jitsiBridge.setAudioProcessingPreferences(
                        noiseCancellationEnabled = ncEnabled,
                        farFieldVoiceBoostEnabled = boostEnabled,
                        reapplyIfLive = shouldReapplyLive
                    )
                    liveKitAdapter.setAudioProcessing(ncEnabled, boostEnabled)
                    agoraAdapter.setAudioProcessing(ncEnabled, boostEnabled)
                }
        }
        viewModelScope.launch {
            combine(
                audioEngine.antiFanClarityEnabled,
                audioEngine.farFieldVoiceBoostEnabled
            ) { ncEnabled, boostEnabled -> ncEnabled to boostEnabled }
                .distinctUntilChanged()
                .collect { (ncEnabled, boostEnabled) ->
                    jitsiBridge.setAudioProcessingPreferences(
                        noiseCancellationEnabled = ncEnabled,
                        farFieldVoiceBoostEnabled = boostEnabled,
                        reapplyIfLive = false
                    )
                    liveKitAdapter.setAudioProcessing(ncEnabled, boostEnabled)
                    agoraAdapter.setAudioProcessing(ncEnabled, boostEnabled)
                }
        }
        // Manage speaker/headset routing and subtle connected chime whenever live voice room audio
        // transitions between CONNECTING and CONNECTED (zero annoying connecting beep).
        viewModelScope.launch {
            combine(
                _hasJoinedLiveCall,
                jitsiState.map { it.phase }.distinctUntilChanged()
            ) { joinedLive, phase -> joinedLive to phase }
                .distinctUntilChanged()
                .collectLatest { (joinedLive, phase) ->
                    if (isExitingRoom || !joinedLive) {
                        if (audioEngine.activeCallToneMode.value == CallToneMode.CONNECTING) {
                            audioEngine.stopCallTone()
                        }
                        return@collectLatest
                    }
                    when (phase) {
                        JitsiSessionPhase.CONNECTED -> {
                            audioEngine.setVoiceConferenceActive(true)
                            audioEngine.stopCallTone()
                            if (prewarmDeafened) {
                                prewarmDeafened = false
                                audioEngine.setDeafened(false)
                            }
                            audioEngine.ensureCallStreamAudible()
                            audioEngine.applyConferenceSpeakerRouting()
                            if (!playedConnectChimeForJoin) {
                                playedConnectChimeForJoin = true
                                audioEngine.playRoomConnectedChime(viewModelScope)
                            }
                            delay(350L)
                            if (!isExitingRoom && _hasJoinedLiveCall.value && jitsiState.value.phase == JitsiSessionPhase.CONNECTED) {
                                audioEngine.applyConferenceSpeakerRouting()
                            }
                            delay(1050L)
                            if (!isExitingRoom && _hasJoinedLiveCall.value && jitsiState.value.phase == JitsiSessionPhase.CONNECTED) {
                                audioEngine.applyConferenceSpeakerRouting()
                            }
                        }
                        JitsiSessionPhase.CONNECTING -> {
                            audioEngine.setVoiceConferenceActive(false)
                            val toneMode = VoiceAudioEngine.resolveRoomConnectingToneMode(
                                hasJoinedLiveCall = true,
                                isAudioConnecting = true,
                                soundsEnabled = true
                            )
                            audioEngine.updateCallTone(viewModelScope, toneMode)
                        }
                        else -> {
                            if (audioEngine.activeCallToneMode.value == CallToneMode.CONNECTING) {
                                audioEngine.stopCallTone()
                            }
                        }
                    }
                }
        }
        // Periodic presence freshness tick so disconnected/offline users drop off automatically
        viewModelScope.launch {
            while (true) {
                delay(5_000L)
                presenceClockTick.value = System.currentTimeMillis()
            }
        }
        // Maintain live Firestore presence heartbeat strictly while active in room (non-stealth & non-incognito)
        viewModelScope.launch {
            combine(_hasJoinedLiveCall, _isStealthMode, incognitoListenerActive) { joined, stealth, incognito ->
                joined && !stealth && !incognito && !isExitingRoom
            }
                .distinctUntilChanged()
                .collect { shouldHeartbeat ->
                    presenceHeartbeatJob?.cancel()
                    presenceHeartbeatJob = null
                    if (shouldHeartbeat) {
                        presenceHeartbeatJob = viewModelScope.launch {
                            while (!isExitingRoom && _hasJoinedLiveCall.value && !_isStealthMode.value && !incognitoListenerActive.value) {
                                val name = myProfile.value?.publicPersonaName ?: "Voktalk User"
                                try {
                                    roomRepo.pingRoomPresence(roomId, name)
                                } catch (ce: CancellationException) {
                                    throw ce
                                } catch (e: Exception) {
                                    Log.w(TAG, "Presence heartbeat failed", e)
                                }
                                presenceClockTick.value = System.currentTimeMillis()
                                delay(RoomPresence.HEARTBEAT_INTERVAL_MS)
                            }
                        }
                    } else {
                        try {
                            roomRepo.clearRoomPresence(roomId)
                        } catch (_: Exception) {
                        }
                    }
                }
        }
        // Automatic ghost-seat reaper for Room Owner / Room Admin / Safety Admin:
        // if a seated user was SIGKILLed by an OEM before exit cleanup finished, vacate their
        // stale Firestore seat once their presence has expired past ONLINE_TTL_MS.
        viewModelScope.launch {
            combine(
                roomState,
                seatsState,
                onlineMemberUids,
                _presenceSnapshotReceived,
                presenceClockTick
            ) { roomUi, seatsUi, onlineUids, presenceLoaded, nowMs ->
                GhostSeatReapInputs(roomUi, seatsUi, onlineUids, presenceLoaded, nowMs)
            }.collect { (roomUi, seatsUi, onlineUids, presenceLoaded, nowMs) ->
                if (isExitingRoom || !_hasJoinedLiveCall.value || !presenceLoaded) return@collect
                val room = (roomUi as? UiState.Success)?.data ?: return@collect
                if (room.status == "closed" || room.status == "suspended") return@collect
                val seats = (seatsUi as? UiState.Success)?.data ?: return@collect
                val isOwner = room.ownerId == currentUserId
                val isRoomAdmin = room.isEffectiveRoomAdmin(currentUserId, nowMs)
                if (!isSafetyAdmin && !isOwner && !isRoomAdmin) return@collect

                seats.forEach { seat ->
                    if (!seat.occupied) return@forEach
                    val occId = seat.occupantId
                    if (occId == currentUserId || occId in onlineUids) return@forEach
                    if (!isSafetyAdmin && !isOwner && occId == room.ownerId) return@forEach
                    val seatedAgeMs = if (seat.seatedAtEpochMs > 0L) nowMs - seat.seatedAtEpochMs else Long.MAX_VALUE
                    if (seatedAgeMs <= RoomPresence.ONLINE_TTL_MS) return@forEach

                    val attemptKey = "${seat.seatNumber}|$occId"
                    val lastAttempt = recentGhostReapAttemptMs[attemptKey] ?: 0L
                    if (nowMs - lastAttempt < 30_000L) return@forEach
                    recentGhostReapAttemptMs[attemptKey] = nowMs

                    viewModelScope.launch {
                        roomRepo.vacateGhostSeat(
                            roomId = roomId,
                            seatNumber = seat.seatNumber.toInt(),
                            expectedOccupantId = occId,
                            actorIsSafetyAdmin = isSafetyAdmin
                        )
                    }
                }
            }
        }
        // Midnight Mystery Window & VIP Sofa 1-second timer tick
        viewModelScope.launch {
            var tickCount = 0
            while (true) {
                delay(1_000L)
                val now = System.currentTimeMillis()
                vipTimerTickMs.value = now
                tickCount += 1
                if (tickCount % 15 == 0) {
                    _midnightMysteryStatus.value = VelvetLoungeEngine.getMidnightMysteryStatus(now)
                }
            }
        }
        // Keep myProfile bond cache synchronized while in room
        viewModelScope.launch {
            combine(partnerBonds, myProfile) { bonds, prof -> bonds to prof }
                .collect { (bonds, prof) ->
                    if (prof == null) return@collect
                    val activeOrCooling = bonds.firstOrNull {
                        it.status == PartnerBond.STATUS_ACTIVE || it.status == PartnerBond.STATUS_COOLING_OFF
                    }
                    val latestEnded = bonds.firstOrNull { it.status == PartnerBond.STATUS_ENDED }
                    socialRepo.syncMyProfileWithBond(activeOrCooling, latestEnded, prof)
                }
        }
        // 5-Minute Private VIP Sofa Audio Isolation: mute non-VIP-pair participants during VIP window
        viewModelScope.launch {
            combine(roomState, seatsState, _hasJoinedLiveCall, vipTimerTickMs) { roomUi, seatsUi, joined, now ->
                val room = (roomUi as? UiState.Success)?.data
                val seats = (seatsUi as? UiState.Success)?.data.orEmpty()
                Triple(room, seats, joined to now)
            }.collect { (room, seats, joinedAndNow) ->
                val (joined, now) = joinedAndNow
                if (!joined || isExitingRoom || room == null) {
                    if (vipAutoMutedUids.isNotEmpty()) {
                        vipAutoMutedUids.toList().forEach { uid ->
                            if (uid !in _ghostMutedUids.value) {
                                jitsiBridge.setParticipantVolume(uid, uid, 1f)
                            }
                        }
                        vipAutoMutedUids.clear()
                    }
                    return@collect
                }
                val targets = VelvetLoungeEngine.computeVipIsolatedMuteTargets(
                    room = room,
                    seats = seats,
                    currentUserId = currentUserId,
                    nowEpochMs = now
                )
                val toUnmute = vipAutoMutedUids - targets
                toUnmute.forEach { uid ->
                    vipAutoMutedUids.remove(uid)
                    if (uid !in ghostMutedUids.value) {
                        val name = seats.firstOrNull { it.occupantId == uid }?.occupantName ?: uid
                        jitsiBridge.setParticipantVolume(uid, name, 1f)
                        liveKitAdapter.setParticipantVolume(uid, 1f)
                        agoraAdapter.setParticipantVolume(uid, 1f)
                    }
                }
                val toMute = targets - vipAutoMutedUids
                toMute.forEach { uid ->
                    vipAutoMutedUids.add(uid)
                    val name = seats.firstOrNull { it.occupantId == uid }?.occupantName ?: uid
                    jitsiBridge.setParticipantVolume(uid, name, 0f)
                    liveKitAdapter.setParticipantVolume(uid, 0f)
                    agoraAdapter.setParticipantVolume(uid, 0f)
                }
            }
        }
        // Keep blocked & muted users strictly at 0% volume on this device across seat changes and WebRTC joins
        viewModelScope.launch {
            combine(
                ghostMutedUids,
                seatsState,
                _hasJoinedLiveCall,
                _activeWebRtcCredentials
            ) { mutedUids, seatsUi, joined, _ ->
                Triple(mutedUids, (seatsUi as? UiState.Success)?.data.orEmpty(), joined)
            }.collect { (mutedUids, seats, joined) ->
                if (!joined || isExitingRoom) return@collect
                // Unblocked somewhere else, such as Settings: bring the voice back.
                (silencedUids - mutedUids).forEach { uid ->
                    if (uid !in vipAutoMutedUids && (participantVolumes.value[uid] ?: 1f) <= 0.01f) {
                        setParticipantVolume(uid, uid, preGhostVolumes.remove(uid) ?: 1f)
                    }
                }
                silencedUids = mutedUids
                val seatNameByUid = seats.filter { it.occupied }.associate { it.occupantId to it.occupantName }
                mutedUids.forEach { uid ->
                    if (uid != currentUserId) {
                        val displayName = seatNameByUid[uid]
                            ?: activeProfiles.value.firstOrNull { it.userId == uid || it.id == uid }?.publicPersonaName
                            ?: uid
                        jitsiBridge.setParticipantVolume(uid, displayName, 0f)
                        liveKitAdapter.setParticipantVolume(uid, 0f)
                        agoraAdapter.setParticipantVolume(uid, 0f)
                    }
                }
            }
        }
    }

    private fun showBigBossArrivalBanner(phrase: String) {
        arrivalBannerJob?.cancel()
        _bigBossArrivalBanner.value = phrase
        arrivalBannerJob = viewModelScope.launch {
            delay(5000L)
            _bigBossArrivalBanner.value = null
        }
    }

    fun dismissBigBossArrivalBanner() {
        arrivalBannerJob?.cancel()
        _bigBossArrivalBanner.value = null
    }

    fun clearBanner() {
        _feedbackBanner.value = null
        _isErrorBanner.value = false
    }

    private fun showInfo(msg: String) {
        _isErrorBanner.value = false
        _feedbackBanner.value = msg
    }

    private fun showError(msg: String) {
        _isErrorBanner.value = true
        _feedbackBanner.value = msg
    }

    fun logJitsiEvent(level: JitsiLogLevel, eventName: String, message: String) {
        val now = System.currentTimeMillis()
        val timeLabel = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(now))
        val entry = JitsiDebugLogEntry(
            id = "${now}_${_jitsiDebugLogs.value.size}",
            timestampMs = now,
            timestampLabel = timeLabel,
            level = level,
            eventName = eventName,
            message = message
        )
        _jitsiDebugLogs.value = (listOf(entry) + _jitsiDebugLogs.value).take(80)
        try {
            when (level) {
                JitsiLogLevel.ERROR -> Log.e(JITSI_LOG_TAG, "[$eventName] $message")
                JitsiLogLevel.QUALITY -> Log.w(JITSI_LOG_TAG, "[$eventName] $message")
                JitsiLogLevel.INFO -> Log.i(JITSI_LOG_TAG, "[$eventName] $message")
            }
        } catch (_: Throwable) {
        }
    }

    fun clearJitsiDebugLogs() {
        _jitsiDebugLogs.value = emptyList()
    }

    fun onJitsiConferenceWillJoin() {
        logJitsiEvent(JitsiLogLevel.INFO, "CONFERENCE_WILL_JOIN", "Signaling room audio conference")
        // Silent instant connection — no "Connecting to room audio..." notification banner
    }

    fun onJitsiConferenceJoined() {
        logJitsiEvent(JitsiLogLevel.QUALITY, "CONFERENCE_JOINED", "Voice audio stream live (Quality: Good)")
        if (_hasJoinedLiveCall.value && !isExitingRoom) {
            audioEngine.setVoiceConferenceActive(true)
            audioEngine.stopCallTone()
            if (prewarmDeafened) {
                prewarmDeafened = false
                audioEngine.setDeafened(false)
            }
            audioEngine.ensureCallStreamAudible()
            audioEngine.applyConferenceSpeakerRouting()
            // Reinforce Loudspeaker (or connected headset) routing after Jitsi's AudioModeModule settles
            viewModelScope.launch {
                delay(400L)
                if (_hasJoinedLiveCall.value && !isExitingRoom && jitsiState.value.phase == JitsiSessionPhase.CONNECTED) {
                    audioEngine.applyConferenceSpeakerRouting()
                }
                delay(1000L)
                if (_hasJoinedLiveCall.value && !isExitingRoom && jitsiState.value.phase == JitsiSessionPhase.CONNECTED) {
                    audioEngine.applyConferenceSpeakerRouting()
                }
            }
        }
        // Immediately re-apply authoritative mic mute/unmute state once WebRTC conference is live
        syncMicMonitor(lastKnownHasAudioPermission, lastKnownMySeat)
    }

    fun onJitsiConferenceTerminated(errorMessage: String?) {
        if (!errorMessage.isNullOrBlank()) {
            logJitsiEvent(JitsiLogLevel.ERROR, "CONFERENCE_TERMINATED_ERROR", errorMessage)
            // The preview screen has its own failed state with a retry
            if (_hasJoinedLiveCall.value) showError("Audio disconnected: ${errorMessage.take(90)}")
        } else {
            logJitsiEvent(JitsiLogLevel.INFO, "CONFERENCE_TERMINATED", "Audio session ended cleanly")
        }
    }

    fun onJitsiConferenceError(data: Map<String, Any?>) {
        val errorMsg = data["error"]?.toString()?.takeIf { it.isNotBlank() }
            ?: data["message"]?.toString()?.takeIf { it.isNotBlank() }
            ?: "Unknown conference error"
        val source = data["source"]?.toString()?.takeIf { it.isNotBlank() } ?: "SDK"
        val details = if (data.isNotEmpty()) {
            data.entries.joinToString(", ") { "${it.key}=${it.value}" }
        } else {
            errorMsg
        }
        logJitsiEvent(JitsiLogLevel.ERROR, "ON_CONFERENCE_ERROR", "source=$source | $details")
        if (_hasJoinedLiveCall.value) showError("Audio connection error: ${errorMsg.take(90)}")
    }

    fun onJitsiConnectionQualityChanged(data: Map<String, Any?>) {
        val quality = data["quality"]?.toString()?.takeIf { it.isNotBlank() } ?: "Unknown"
        val source = data["source"]?.toString()?.takeIf { it.isNotBlank() } ?: "SDK"
        val err = data["error"]?.toString()?.takeIf { it.isNotBlank() }
        val extras = data.filterKeys { it !in setOf("quality", "source", "error") }
            .entries
            .takeIf { it.isNotEmpty() }
            ?.joinToString(", ") { "${it.key}=${it.value}" }
        if (err != null) {
            val detailMsg = buildString {
                append("$source: $quality ($err)")
                if (extras != null) append(" [$extras]")
            }
            logJitsiEvent(JitsiLogLevel.ERROR, "QUALITY_ERROR", detailMsg)
        } else {
            val detailMsg = buildString {
                append("Quality=$quality via $source")
                if (extras != null) append(" [$extras]")
            }
            logJitsiEvent(JitsiLogLevel.QUALITY, "CONNECTION_QUALITY", detailMsg)
        }
    }

    fun onJitsiParticipantsInfoChanged(participantCount: Int, source: String) {
        logJitsiEvent(
            JitsiLogLevel.INFO,
            "PARTICIPANTS_INFO_CHANGED",
            "Active participants: $participantCount ($source)"
        )
    }

    private fun processIncomingGiftMessages(sessionMessages: List<RoomMessage>) {
        if (isExitingRoom || !_hasJoinedLiveCall.value) return
        sessionMessages
            .filter { it.messageType == "gift" }
            .forEach { msg ->
                if (msg.id !in seenGiftMessageIds) {
                    enqueueGiftEffectFromMessage(msg)
                }
            }
    }

    fun enqueueGiftEffectFromMessage(msg: RoomMessage, explicitRecipient: String? = null) {
        if (msg.id.isNotBlank() && !seenGiftMessageIds.add(msg.id)) return
        val gift = VdaaCatalog.resolveGift(msg.giftName, msg.giftCoins)
        val recipient = explicitRecipient?.takeIf { it.isNotBlank() }
            ?: extractRecipientFromGiftContent(msg.content)
            ?: "Room Stage"
        val event = GiftEffectEvent(
            id = msg.id.ifBlank { "${System.currentTimeMillis()}_${gift.id}" },
            gift = gift,
            senderName = msg.senderName.ifBlank { "Someone" },
            recipientName = recipient
        )
        enqueueGiftEffect(event)
    }

    fun triggerGiftEffectPreview(gift: GiftItem, senderName: String, recipientName: String) {
        enqueueGiftEffect(
            GiftEffectEvent(
                id = "preview_${System.currentTimeMillis()}_${gift.id}",
                gift = gift,
                senderName = senderName.ifBlank { "You" },
                recipientName = recipientName.ifBlank { "Room Stage" }
            )
        )
    }

    private fun enqueueGiftEffect(event: GiftEffectEvent) {
        if (_activeGiftEffect.value == null) {
            _activeGiftEffect.value = event
        } else {
            giftEffectQueue.addLast(event)
        }
    }

    fun dismissCurrentGiftEffect(effectId: String) {
        if (_activeGiftEffect.value?.id != effectId) return
        _activeGiftEffect.value = if (giftEffectQueue.isNotEmpty()) giftEffectQueue.removeFirst() else null
    }

    private fun extractRecipientFromGiftContent(content: String): String? {
        val regex = Regex("""Sent .+ to (.+?)(?: \(\+\d+ XP\))?$""")
        return regex.find(content)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotBlank() }
    }

    fun toggleJoinMuted() {
        setJoinMuted(!_joinMuted.value)
    }

    fun setJoinMuted(muted: Boolean) {
        _joinMuted.value = muted
        if (!_hasJoinedLiveCall.value) syncMicMonitor(lastKnownHasAudioPermission, lastKnownMySeat)
    }

    private fun markSessionEnteredCleanly() {
        sessionEntryEpochMs = System.currentTimeMillis()
        latestRawMessages.forEach { msg ->
            if (msg.id.isNotBlank()) {
                preExistingMessageIds.add(msg.id)
                if (msg.messageType == "gift") {
                    seenGiftMessageIds.add(msg.id)
                }
            }
        }
        giftEffectQueue.clear()
        _activeGiftEffect.value = null
    }

    private fun clearSessionActivityState() {
        latestRawMessages.forEach { msg ->
            if (msg.id.isNotBlank()) {
                preExistingMessageIds.add(msg.id)
                if (msg.messageType == "gift") {
                    seenGiftMessageIds.add(msg.id)
                }
            }
        }
        giftEffectQueue.clear()
        _activeGiftEffect.value = null
    }

    /**
     * Pre-warms the Jitsi WebRTC connection silently (muted) while the user views the Room Preview Lobby
     * without muting STREAM_VOICE_CALL, so tapping "Join Voice Call" enters live audio in a fraction of a second.
     */
    fun prewarmRoomAudio(
        room: VoiceRoom?,
        profile: UserProfile?,
        config: JitsiServerConfig
    ) {
        if (isExitingRoom || _hasJoinedLiveCall.value || room == null) return
        val jitsiRoomName = "vdaa-room-${room.roomCode.lowercase()}"
        if (!room.canUserConnectAudio(currentUserId, isSafetyAdmin = isSafetyAdmin)) {
            // The room was locked, closed or filled while the preview was open: drop its audio
            _enterWhenReady.value = false
            prewarmJob?.cancel()
            prewarmJob = null
            if (jitsiBridge.isRoomJoinedOrConnecting(jitsiRoomName)) jitsiBridge.leaveConference()
            return
        }
        com.example.data.jitsi.JitsiConnectionWarmer.warmEndpoints(
            scope = viewModelScope,
            serverUrl = config.serverUrl,
            tokenEndpointUrl = config.tokenEndpointUrl
        )
        // Claim any tap-time silent pre-connection immediately so orphan timeouts never cancel it
        preconnector?.markRoomClaimed(jitsiRoomName)
        jitsiBridge.claimSilentPreconnect(jitsiRoomName)

        val hasMicPermNow = appContext?.let { ctx ->
            androidx.core.content.ContextCompat.checkSelfPermission(
                ctx,
                android.Manifest.permission.RECORD_AUDIO
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        } ?: lastKnownHasAudioPermission
        lastKnownHasAudioPermission = hasMicPermNow

        val persona = if (_isStealthMode.value && isSafetyAdmin) {
            "Vdaa_AudioMonitor"
        } else {
            profile?.publicPersonaName ?: "Vdaa_Listener"
        }
        val needsMicReconnect = hasMicPermNow && !jitsiBridge.hasAudioPermissionAtJoin()
        if (jitsiBridge.isRoomJoinedOrConnecting(jitsiRoomName) && !needsMicReconnect) {
            prewarmedRoomName = jitsiRoomName
            return
        }
        jitsiBridge.markConnectRequested(jitsiRoomName)
        prewarmedRoomName = jitsiRoomName

        if (!config.hasDynamicTokenService) {
            prewarmedTokenRoom = jitsiRoomName
            prewarmedJwtToken = config.jwtToken
            prewarmedServerUrl = config.serverUrl
            prewarmedIceServers = emptyList()
            jitsiBridge.joinAudioConference(
                serverUrl = config.serverUrl,
                roomName = jitsiRoomName,
                displayName = persona,
                jwtToken = config.jwtToken,
                startMuted = true,
                silentPreconnect = true,
                hasAudioPermission = hasMicPermNow
            )
            return
        }

        val role = when {
            isSafetyAdmin -> "safety_admin"
            room.ownerId == currentUserId -> "owner"
            room.isEffectiveRoomAdmin(currentUserId) -> "room_admin"
            else -> "listener"
        }

        val sharedCached = JitsiTokenFetcher.getCachedMediaCredentials(
            config = config,
            roomName = jitsiRoomName,
            role = role,
            userIdOverride = currentUserId
        )
        if (sharedCached != null) {
            val targetServer = sharedCached.serverUrlOverride.ifBlank { config.serverUrl }
            prewarmedTokenRoom = jitsiRoomName
            prewarmedJwtToken = sharedCached.jwtToken
            prewarmedServerUrl = targetServer
            prewarmedIceServers = sharedCached.iceServers
            jitsiBridge.joinAudioConference(
                serverUrl = targetServer,
                roomName = jitsiRoomName,
                displayName = persona,
                jwtToken = sharedCached.jwtToken,
                startMuted = true,
                iceServers = sharedCached.iceServers,
                silentPreconnect = true,
                hasAudioPermission = hasMicPermNow
            )
            return
        }

        if (prewarmedTokenRoom == jitsiRoomName && prewarmedJwtToken.isNotBlank()) {
            jitsiBridge.joinAudioConference(
                serverUrl = prewarmedServerUrl.ifBlank { config.serverUrl },
                roomName = jitsiRoomName,
                displayName = persona,
                jwtToken = prewarmedJwtToken,
                startMuted = true,
                iceServers = prewarmedIceServers,
                silentPreconnect = true,
                hasAudioPermission = hasMicPermNow
            )
            return
        }

        prewarmJob?.cancel()
        prewarmJob = viewModelScope.launch {
            val credResult = JitsiTokenFetcher.resolveMediaCredentials(config, jitsiRoomName, persona, role)
            val resolved = credResult.getOrNull() ?: return@launch
            if (isExitingRoom || _hasJoinedLiveCall.value) return@launch
            if (credResult.isSuccess || resolved.jwtToken.isNotEmpty()) {
                val targetServer = resolved.serverUrlOverride.ifBlank { config.serverUrl }
                prewarmedTokenRoom = jitsiRoomName
                prewarmedJwtToken = resolved.jwtToken
                prewarmedServerUrl = targetServer
                prewarmedIceServers = resolved.iceServers
                if (!jitsiBridge.isRoomJoinedOrConnecting(jitsiRoomName)) {
                    jitsiBridge.joinAudioConference(
                        serverUrl = targetServer,
                        roomName = jitsiRoomName,
                        displayName = persona,
                        jwtToken = resolved.jwtToken,
                        startMuted = true,
                        iceServers = resolved.iceServers,
                        silentPreconnect = true,
                        hasAudioPermission = hasMicPermNow
                    )
                }
            }
        }
    }

    /** Preview button: go in if audio is live, otherwise wait for it (tap again to stop waiting). */
    fun onPreviewEnterTapped() {
        if (jitsiState.value.phase == JitsiSessionPhase.CONNECTED) {
            enterLiveAudioCall()
        } else {
            _enterWhenReady.value = !_enterWhenReady.value
        }
    }

    /** Drops a stuck preview connection and starts again with a fresh token. */
    fun retryPreviewAudio() {
        if (isExitingRoom || _hasJoinedLiveCall.value) return
        val room = (roomState.value as? UiState.Success)?.data ?: return
        prewarmJob?.cancel()
        prewarmJob = null
        prewarmedTokenRoom = null
        prewarmedJwtToken = ""
        JitsiTokenFetcher.clearCache()
        jitsiBridge.leaveConference()
        prewarmRoomAudio(room, myProfile.value, jitsiConfig.value)
    }

    fun enterLiveAudioCall() {
        _enterWhenReady.value = false
        if (isExitingRoom || _isJoiningCall.value) return
        val effectiveStealth = isSafetyAdmin && _isStealthMode.value
        val currentRoom = (roomState.value as? UiState.Success)?.data
        if (currentRoom != null) {
            val isBanned = !isSafetyAdmin &&
                (currentUserId in currentRoom.bannedUids || (currentRoom.ownerId != currentUserId && currentRoom.isTempBanned(currentUserId)))
            if (isBanned || currentRoom.status == "closed" || currentRoom.status == "suspended") {
                showError("Unable to join this voice room right now.")
                return
            }
        }

        if (prewarmDeafened) {
            prewarmDeafened = false
            audioEngine.setDeafened(false)
        }
        val alreadyConnected = jitsiBridge.state.value.phase == JitsiSessionPhase.CONNECTED
        audioEngine.setVoiceConferenceActive(alreadyConnected)
        audioEngine.prepareVoiceAudioRouting()
        audioEngine.ensureCallStreamAudible()
        audioRouteActive = true
        markSessionEnteredCleanly()
        playedConnectChimeForJoin = false
        leaveRoomCompleted = false
        prewarmJob?.cancel()
        prewarmJob = null
        val cfgNow = jitsiConfig.value
        com.example.data.jitsi.JitsiConnectionWarmer.warmEndpoints(
            scope = viewModelScope,
            serverUrl = cfgNow.serverUrl,
            tokenEndpointUrl = cfgNow.tokenEndpointUrl
        )
        appContext?.let { VdaaVoiceCallService.persistActiveRoom(it, roomId, currentUserId) }
        _hasJoinedLiveCall.value = true

        // Update live Activity Presence & send Lounge Entry notification if committed
        val enteredProfile = myProfile.value
        val presenceValue = when {
            currentRoom?.isCoupleSanctuary == true -> UserProfile.PRESENCE_COUPLE_ROOM
            else -> UserProfile.PRESENCE_SOCIAL_LOUNGE
        }
        viewModelScope.launch {
            profileRepo.updateActivityPresence(presenceValue)
            if (currentRoom?.isVelvetLounge == true) {
                profileRepo.recordFlirtOrLoungeActivity(incrementLounge = true)
                if (enteredProfile != null &&
                    enteredProfile.isCommitted() &&
                    enteredProfile.bondedPartnerId.isNotBlank() &&
                    !loungeEntryAlertSentForSession
                ) {
                    loungeEntryAlertSentForSession = true
                    profileRepo.sendPartnerNotification(
                        targetUid = enteredProfile.bondedPartnerId,
                        type = "lounge_entry_alert",
                        title = "⚠️ Velvet Lounge Entry Alert",
                        body = "${enteredProfile.publicPersonaName} entered ${currentRoom.title.ifBlank { "ValTalk — Velvet Sofa Lounge" }}.",
                        roomId = currentRoom.id
                    )
                }
            }
        }

        // Immediately connect or promote pre-warmed Jitsi bridge in a fraction of a second
        if (currentRoom != null) {
            val mySeat = (seatsState.value as? UiState.Success)?.data?.firstOrNull { it.occupantId == currentUserId }
            syncJitsiRoomConnection(
                room = currentRoom,
                profile = myProfile.value,
                mySeat = mySeat,
                hasAudioPermission = lastKnownHasAudioPermission,
                config = jitsiConfig.value
            )
            if (jitsiBridge.state.value.phase == JitsiSessionPhase.CONNECTED) {
                audioEngine.setVoiceConferenceActive(true)
                audioEngine.stopCallTone()
                audioEngine.applyConferenceSpeakerRouting()
            }
        }

        if (effectiveStealth || (currentRoom != null && currentUserId in currentRoom.memberUids)) {
            return
        }

        // Sync Firestore membership concurrently without blocking instant room entry
        viewModelScope.launch {
            _isJoiningCall.value = true
            roomRepo.joinRoomById(
                roomId = roomId,
                isAdminBypass = isSafetyAdmin,
                isStealthMode = effectiveStealth
            )
                .onSuccess {
                    if (!effectiveStealth) {
                        launch { profileRepo.recordDailyMissionAction("roomsJoined") }
                    }
                }
                .onFailure { err ->
                    // Revert optimistic live entry if Firestore rejected (e.g., room locked or full)
                    _hasJoinedLiveCall.value = false
                    audioEngine.setVoiceConferenceActive(false)
                    audioEngine.stopMicMonitor()
                    jitsiBridge.syncAudioMuted(true)
                    jitsiBridge.leaveConference()
                    showError(err.message ?: "Unable to join voice room")
                }
            _isJoiningCall.value = false
        }
    }

    fun onScreenEntered() {
        isExitingRoom = false
        leaveRoomCompleted = false
    }

    fun onScreenDisposed() {
        isExitingRoom = true
        _hasJoinedLiveCall.value = false
        _enterWhenReady.value = false
        prewarmJob?.cancel()
        prewarmJob = null
        prewarmedRoomName = null
        if (prewarmDeafened) {
            prewarmDeafened = false
            audioEngine.setDeafened(false)
        }
        presenceHeartbeatJob?.cancel()
        presenceHeartbeatJob = null
        roomTypingClearJob?.cancel()
        roomTypingClearJob = null
        clearSessionActivityState()
        jitsiBridge.broadcastSpeakingState(currentUserId, false)
        roomJoinJob?.cancel()
        roomJoinJob = null
        arrivalBannerJob?.cancel()
        arrivalBannerJob = null
        audioEngine.setVoiceConferenceActive(false)
        if (audioEngine.activeCallToneMode.value == CallToneMode.CONNECTING) {
            audioEngine.stopCallTone()
        }
        audioEngine.stopMicMonitor()
        audioEngine.stopActiveMediaPlayer()
        jitsiBridge.leaveConference()
        if (audioRouteActive) {
            audioEngine.resetAudioRouting()
            audioRouteActive = false
        }
        if (!leaveRoomCompleted) {
            kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.IO).launch {
                try {
                    profileRepo.updateActivityPresence(UserProfile.PRESENCE_ONLINE)
                } catch (_: Exception) {
                }
                try {
                    roomRepo.setRoomTyping(roomId, "", false)
                } catch (_: Exception) {
                }
                try {
                    roomRepo.clearRoomPresence(roomId)
                } catch (_: Exception) {
                }
                try {
                    val res = roomRepo.leaveRoom(roomId, forceOverride = true)
                    if (res.isSuccess) {
                        leaveRoomCompleted = true
                        appContext?.let {
                            VdaaVoiceCallService.clearPersistedActiveRoom(it, expectedRoomId = roomId)
                        }
                    }
                } catch (_: Exception) {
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
        syncMicMonitor(lastKnownHasAudioPermission, lastKnownMySeat)
    }

    fun syncMicMonitor(hasAudioPermission: Boolean, mySeat: RoomSeat?) {
        lastKnownHasAudioPermission = hasAudioPermission
        lastKnownMySeat = mySeat
        if (isExitingRoom || !_hasJoinedLiveCall.value) {
            if (!isExitingRoom && hasAudioPermission && !_joinMuted.value) {
                // Preview mic check: read the level locally while the conference mic stays muted
                audioEngine.startMicMonitor(
                    scope = viewModelScope,
                    hasPermission = true,
                    useHardwareCapture = true,
                    passiveCoexistMode = true,
                    initialDelayMs = 300L,
                    emitSpeakingLevel = true
                )
            } else {
                audioEngine.stopMicMonitor()
            }
            jitsiBridge.broadcastSpeakingState(currentUserId, false)
            jitsiBridge.syncAudioMuted(true)
            return
        }
        val room = (roomState.value as? UiState.Success)?.data
        val isBanned = room != null && !isSafetyAdmin &&
            (currentUserId in room.bannedUids || (room.ownerId != currentUserId && room.isTempBanned(currentUserId)))
        val announcementLocked = room?.announcementLocked == true
        val isBigBossTakeoverLive = isSafetyAdmin && room?.bigBossTakeoverActive == true
        val shouldCapture = when {
            isBigBossTakeoverLive -> hasAudioPermission
            isSafetyAdmin && mySeat != null && mySeat.canSpeak -> hasAudioPermission
            else -> !isBanned && hasAudioPermission && mySeat != null && mySeat.canSpeak && !announcementLocked
        }
        // Only keep silent command-only capture running while self-muted if the silent on-device
        // voice-command pipe is actually active on this phone.
        val shouldListenForSelfUnmute = voiceCommandPipeActive &&
            !shouldCapture &&
            !isBanned &&
            !announcementLocked &&
            hasAudioPermission &&
            mySeat != null &&
            MicPrecedence.canUserSelfUnmute(mySeat.micPermission)

        val bridgeState = jitsiState.value
        val isConnected = bridgeState.phase == JitsiSessionPhase.CONNECTED

        // CRITICAL: If unmuting while WebRTC is still muted, release any local AudioRecord FIRST
        // so WebRTC acquires exclusive VOICE_COMMUNICATION capture cleanly with zero contention.
        if (shouldCapture && (!isConnected || bridgeState.sdkAudioMuted)) {
            audioEngine.stopMicMonitor()
        }

        // Always update WebRTC mute state first so outbound audio activates/mutes immediately
        jitsiBridge.syncAudioMuted(!shouldCapture)

        val canStartPassiveMonitorNow = when {
            !isConnected -> false
            shouldCapture -> !bridgeState.sdkAudioMuted
            shouldListenForSelfUnmute -> true
            else -> false
        }

        if (canStartPassiveMonitorNow) {
            audioEngine.startMicMonitor(
                scope = viewModelScope,
                hasPermission = true,
                useHardwareCapture = true,
                passiveCoexistMode = true,
                initialDelayMs = if (shouldCapture) 850L else 500L,
                emitSpeakingLevel = shouldCapture
            )
            if (!shouldCapture) {
                jitsiBridge.broadcastSpeakingState(currentUserId, false)
            }
        } else {
            audioEngine.stopMicMonitor()
            jitsiBridge.broadcastSpeakingState(currentUserId, false)
        }
    }

    fun saveJitsiConfig(serverUrl: String, jwtToken: String, tokenEndpointUrl: String = "") {
        viewModelScope.launch {
            jitsiConfigStore.saveConfig(serverUrl, jwtToken, tokenEndpointUrl)
            showInfo("Voice audio settings updated")
        }
    }

    private var roomJoinJob: Job? = null

    fun syncJitsiRoomConnection(
        room: VoiceRoom?,
        profile: UserProfile?,
        mySeat: RoomSeat?,
        hasAudioPermission: Boolean,
        config: JitsiServerConfig,
        forceTokenRefresh: Boolean = false
    ) {
        val isBanned = room != null && !isSafetyAdmin &&
            (currentUserId in room.bannedUids || (room.ownerId != currentUserId && room.isTempBanned(currentUserId)))
        if (isExitingRoom || !_hasJoinedLiveCall.value || room == null || room.status == "closed" || room.status == "suspended" || isBanned) {
            roomJoinJob?.cancel()
            roomJoinJob = null
            audioEngine.setVoiceConferenceActive(false)
            audioEngine.stopMicMonitor()
            if (isExitingRoom || room == null || room.status == "closed" || room.status == "suspended" || isBanned) {
                jitsiBridge.leaveConference()
            }
            if (audioRouteActive) {
                audioEngine.resetAudioRouting()
                audioRouteActive = false
            }
            return
        }
        if (prewarmDeafened) {
            prewarmDeafened = false
            audioEngine.setDeafened(false)
        }
        val jitsiRoomName = "vdaa-room-${room.roomCode.lowercase()}"
        val alreadyConnectedToThisRoom = jitsiBridge.state.value.phase == JitsiSessionPhase.CONNECTED &&
            jitsiBridge.isRoomJoinedOrConnecting(jitsiRoomName)
        audioEngine.setVoiceConferenceActive(alreadyConnectedToThisRoom)
        audioEngine.ensureCallStreamAudible()
        audioRouteActive = true
        preconnector?.markRoomClaimed(jitsiRoomName)
        jitsiBridge.claimSilentPreconnect(jitsiRoomName)
        if (!_isStealthMode.value) {
            jitsiBridge.setLocalIdentity(currentUserId, jitsiRoomName)
        }

        val persona = if (_isStealthMode.value && isSafetyAdmin) {
            "Vdaa_AudioMonitor"
        } else {
            profile?.publicPersonaName ?: "Vdaa_Listener"
        }
        val isBigBossTakeoverLive = isSafetyAdmin && room.bigBossTakeoverActive
        val canSpeakNow = isBigBossTakeoverLive || (hasAudioPermission && mySeat != null && mySeat.canSpeak && (!room.announcementLocked || isSafetyAdmin))
        val shouldStartMuted = if (isBigBossTakeoverLive) false else (!canSpeakNow || _isStealthMode.value)

        // Instant zero-delay promotion if tap-time silent preconnect or lobby pre-warm is already live/connecting
        if (!forceTokenRefresh && jitsiBridge.promoteSilentPreconnect(
                roomName = jitsiRoomName,
                muted = shouldStartMuted,
                hasAudioPermission = hasAudioPermission
            )
        ) {
            prewarmJob?.cancel()
            prewarmJob = null
            roomJoinJob?.cancel()
            roomJoinJob = null
            prewarmedRoomName = null
            return
        }

        val role = when {
            isSafetyAdmin -> "safety_admin"
            room.ownerId == currentUserId -> "owner"
            room.isEffectiveRoomAdmin(currentUserId) -> "room_admin"
            mySeat != null -> "speaker"
            else -> "listener"
        }

        val sharedCached = if (!forceTokenRefresh) {
            JitsiTokenFetcher.getCachedMediaCredentials(
                config = config,
                roomName = jitsiRoomName,
                role = role,
                userIdOverride = currentUserId
            ) ?: if (role == "speaker") {
                // Reuse the listener token prefetched on room tap if role upgraded after taking a seat
                JitsiTokenFetcher.getCachedMediaCredentials(
                    config = config,
                    roomName = jitsiRoomName,
                    role = "listener",
                    userIdOverride = currentUserId
                )
            } else null
        } else null

        val cachedJwt = when {
            forceTokenRefresh -> ""
            sharedCached != null -> sharedCached.jwtToken
            prewarmedTokenRoom == jitsiRoomName && prewarmedJwtToken.isNotBlank() -> prewarmedJwtToken
            else -> ""
        }
        val cachedIce = when {
            forceTokenRefresh -> emptyList()
            sharedCached != null -> sharedCached.iceServers
            prewarmedTokenRoom == jitsiRoomName -> prewarmedIceServers
            else -> emptyList()
        }
        val cachedServer = when {
            forceTokenRefresh -> config.serverUrl
            sharedCached != null && sharedCached.serverUrlOverride.isNotBlank() -> sharedCached.serverUrlOverride
            prewarmedTokenRoom == jitsiRoomName && prewarmedServerUrl.isNotBlank() -> prewarmedServerUrl
            else -> config.serverUrl
        }
        if (!config.hasDynamicTokenService || cachedJwt.isNotBlank()) {
            prewarmedRoomName = null
            jitsiBridge.joinAudioConference(
                serverUrl = cachedServer,
                roomName = jitsiRoomName,
                displayName = persona,
                jwtToken = if (!config.hasDynamicTokenService) config.jwtToken else cachedJwt,
                startMuted = shouldStartMuted,
                iceServers = cachedIce,
                silentPreconnect = false,
                hasAudioPermission = hasAudioPermission
            )
            return
        }

        roomJoinJob?.cancel()
        roomJoinJob = viewModelScope.launch {
            val credResult = JitsiTokenFetcher.resolveMediaCredentials(
                config = config,
                roomName = jitsiRoomName,
                displayName = persona,
                role = role,
                forceRefresh = forceTokenRefresh
            )
            val resolved = credResult.getOrElse { err ->
                Log.e(JITSI_LOG_TAG, "Token resolution failed: ${err.message}", err)
                showError("Could not connect room audio")
                JitsiMediaCredentials()
            }
            if (isExitingRoom) return@launch
            if (credResult.isSuccess || resolved.jwtToken.isNotEmpty()) {
                val targetServer = resolved.serverUrlOverride.ifBlank { config.serverUrl }
                prewarmedTokenRoom = jitsiRoomName
                prewarmedJwtToken = resolved.jwtToken
                prewarmedServerUrl = targetServer
                prewarmedIceServers = resolved.iceServers
                prewarmedRoomName = null
                jitsiBridge.joinAudioConference(
                    serverUrl = targetServer,
                    roomName = jitsiRoomName,
                    displayName = persona,
                    jwtToken = resolved.jwtToken,
                    startMuted = shouldStartMuted,
                    iceServers = resolved.iceServers,
                    silentPreconnect = false,
                    hasAudioPermission = hasAudioPermission
                )
            }
        }
    }

    fun reconnectJitsi(
        room: VoiceRoom?,
        profile: UserProfile?,
        mySeat: RoomSeat?,
        hasAudioPermission: Boolean,
        config: JitsiServerConfig
    ) {
        jitsiBridge.leaveConference()
        if (room != null) {
            syncJitsiRoomConnection(
                room = room,
                profile = profile,
                mySeat = mySeat,
                hasAudioPermission = hasAudioPermission,
                config = config,
                forceTokenRefresh = true
            )
            showInfo("Reconnecting room audio bridge...")
        }
    }

    fun toggleSpeakerphone() {
        audioEngine.toggleSpeakerphone()
    }

    fun setSpeakerphone(enabled: Boolean) {
        audioEngine.setSpeakerphone(enabled, userInitiated = true)
    }

    fun setMasterVolume(level: Float) {
        audioEngine.setMasterVolume(level)
    }

    fun setParticipantVolume(userId: String, displayName: String, volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        jitsiBridge.setParticipantVolume(userId, displayName, clamped)
        liveKitAdapter.setParticipantVolume(userId, clamped)
        agoraAdapter.setParticipantVolume(userId, clamped)
    }

    fun toggleDeafen(mySeat: RoomSeat?) {
        val nextDeafened = audioEngine.toggleDeafen()
        if (nextDeafened && mySeat != null && mySeat.micPermission == "allowed") {
            viewModelScope.launch {
                roomRepo.toggleOwnMic(roomId, mySeat)
            }
            audioEngine.stopMicMonitor()
            jitsiBridge.syncAudioMuted(true)
        }
    }

    fun setAntiFanClarityEnabled(enabled: Boolean) {
        setNoiseCancellationEnabled(enabled)
    }

    fun setNoiseCancellationEnabled(enabled: Boolean) {
        val boostEnabled = audioEngine.farFieldVoiceBoostEnabled.value
        audioEngine.setNoiseCancellationEnabled(enabled)
        jitsiBridge.setAudioProcessingPreferences(
            noiseCancellationEnabled = enabled,
            farFieldVoiceBoostEnabled = boostEnabled,
            reapplyIfLive = _hasJoinedLiveCall.value
        )
        liveKitAdapter.setAudioProcessing(enabled, boostEnabled)
        agoraAdapter.setAudioProcessing(enabled, boostEnabled)
        viewModelScope.launch {
            callPrefsStore?.setNoiseCancellationEnabled(enabled)
        }
        showInfo(
            if (enabled) "Noise cancellation ON — background noise suppressed"
            else "Noise cancellation OFF"
        )
    }

    fun setFarFieldVoiceBoostEnabled(enabled: Boolean) {
        val ncEnabled = audioEngine.antiFanClarityEnabled.value
        audioEngine.setFarFieldVoiceBoostEnabled(enabled)
        jitsiBridge.setAudioProcessingPreferences(
            noiseCancellationEnabled = ncEnabled,
            farFieldVoiceBoostEnabled = enabled,
            reapplyIfLive = _hasJoinedLiveCall.value
        )
        liveKitAdapter.setAudioProcessing(ncEnabled, enabled)
        agoraAdapter.setAudioProcessing(ncEnabled, enabled)
        viewModelScope.launch {
            callPrefsStore?.setFarFieldVoiceBoostEnabled(enabled)
        }
        showInfo(
            if (enabled) "Far-field voice boost ON — distant & quiet voices amplified"
            else "Far-field voice boost OFF"
        )
    }

    fun setPushToTalkEnabled(enabled: Boolean, mySeat: RoomSeat?) {
        _pushToTalkEnabled.value = enabled
        if (enabled && mySeat != null && mySeat.occupantId == currentUserId && mySeat.canSpeak) {
            // Immediately mute mic when switching to Hold-to-Speak so user only broadcasts while holding
            setMyMicMuted(mySeat, muted = true)
        }
    }

    fun setPushToTalkPressed(seat: RoomSeat, pressed: Boolean) {
        if (seat.occupantId != currentUserId) return
        setMyMicMuted(seat, muted = !pressed)
    }

    fun clearRoomChatLocally() {
        val nowMs = System.currentTimeMillis()
        val existingIds = latestRawMessages
            .mapNotNull { it.id.takeIf { id -> id.isNotBlank() } }
            .toSet()
        _locallyClearedMessageIds.value = _locallyClearedMessageIds.value + existingIds
        _localClearEpochMs.value = nowMs
        try {
            localRoomPrefs?.edit()?.putLong(clearChatPrefKey, nowMs)?.apply()
        } catch (_: Throwable) {
        }
        showInfo("Room chat cleared on your device only")
    }

    fun muteAndBlockUserInRoom(
        userId: String,
        displayName: String,
        persistAccountBlock: Boolean = true
    ) {
        if (userId.isBlank() || userId == currentUserId) return
        val prevVol = participantVolumes.value[userId] ?: 1f
        if (prevVol > 0.01f) {
            preGhostVolumes[userId] = prevVol.coerceAtLeast(0.25f)
        }
        _ghostMutedUids.value = _ghostMutedUids.value + userId
        val nextLocal = _localRoomMutedUids.value + userId
        _localRoomMutedUids.value = nextLocal
        persistLocalMutedUids(nextLocal)
        setParticipantVolume(userId, displayName, 0f)
        if (persistAccountBlock) {
            viewModelScope.launch {
                val myName = myProfile.value?.publicPersonaName ?: ""
                socialRepo.blockUser(userId, displayName, myName)
            }
        }
        showInfo("Muted & blocked $displayName for you only — others in the room still see & hear them")
    }

    fun unmuteAndUnblockUserInRoom(userId: String, displayName: String) {
        if (userId.isBlank() || userId == currentUserId) return
        _ghostMutedUids.value = _ghostMutedUids.value - userId
        val nextLocal = _localRoomMutedUids.value - userId
        _localRoomMutedUids.value = nextLocal
        persistLocalMutedUids(nextLocal)
        if (userId in accountBlockedUserIds.value) {
            viewModelScope.launch {
                socialRepo.unblockUser(userId)
            }
        }
        val restoreVol = preGhostVolumes.remove(userId) ?: 1f
        setParticipantVolume(userId, displayName, restoreVol)
        showInfo("Unmuted & unblocked $displayName")
    }

    fun toggleGhostMute(userId: String, displayName: String) {
        if (userId.isBlank() || userId == currentUserId) return
        if (userId in ghostMutedUids.value) {
            unmuteAndUnblockUserInRoom(userId, displayName)
        } else {
            muteAndBlockUserInRoom(userId, displayName, persistAccountBlock = true)
        }
    }

    fun createPrivateInvite(onCreated: (String) -> Unit) {
        val room = (roomState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            roomRepo.createRoomInvite(room)
                .onSuccess { code ->
                    showInfo("Private invite $code created (25 uses)")
                    onCreated(code)
                }
                .onFailure { showError(it.message ?: "Could not create invite") }
        }
    }

    fun takeSeat(seatNumber: Int, startMuted: Boolean = false) {
        viewModelScope.launch {
            val profile = profileRepo.resolveOrFallbackProfile(myProfile.value)
            if (profile == null) {
                showError("Please sign in with Google to take a seat.")
                return@launch
            }
            if (!isSafetyAdmin && (profile.accountStatus == "suspended" || profile.accountStatus == "restricted")) {
                showError("Account ${profile.accountStatus}: speaking on stage is disabled. Listening & profile editing remain available.")
                return@launch
            }
            if (_isStealthMode.value && isSafetyAdmin) {
                // Taking a stage seat reveals BIG BOSS in member list
                _isStealthMode.value = false
                roomRepo.joinRoomById(roomId, isAdminBypass = true, isStealthMode = false)
            }
            if (incognitoListenerActive.value) {
                _incognitoListenerRevealed.value = true
                roomRepo.joinRoomById(roomId, isAdminBypass = isSafetyAdmin, isStealthMode = false)
            }
            roomRepo.takeSeat(
                roomId = roomId,
                seatNumber = seatNumber,
                profile = profile,
                isSafetyAdminBypass = isSafetyAdmin,
                startMuted = startMuted
            )
                .onSuccess {
                    launch { roomRepo.lowerHand(roomId, currentUserId) }
                    if (!startMuted && lastKnownHasAudioPermission) {
                        audioEngine.stopMicMonitor()
                        jitsiBridge.syncAudioMuted(false)
                    }
                    launch { profileRepo.awardXp(3L) }
                    launch { profileRepo.recordDailyMissionAction("seatsTaken") }
                    if (startMuted) {
                        showInfo("You joined Seat #$seatNumber muted. Grant mic permission to speak.")
                    }
                }
                .onFailure { showError(it.message ?: "Could not take seat") }
        }
    }

    /**
     * Silently moves an already-seated user to another open empty seat with zero popups,
     * zero confirmations, and zero notification banners.
     */
    fun switchSeatSilently(fromSeat: RoomSeat, toSeatNumber: Int) {
        if (fromSeat.seatNumber.toInt() == toSeatNumber) return
        if (fromSeat.occupantLocked && !isSafetyAdmin) {
            notifyLockedOnSeatBlocked()
            return
        }
        viewModelScope.launch {
            val profile = profileRepo.resolveOrFallbackProfile(myProfile.value) ?: return@launch
            if (!isSafetyAdmin && (profile.accountStatus == "suspended" || profile.accountStatus == "restricted")) {
                showError("Account ${profile.accountStatus}: speaking on stage is disabled.")
                return@launch
            }
            roomRepo.switchSeatSilently(
                roomId = roomId,
                fromSeatNumber = fromSeat.seatNumber.toInt(),
                toSeatNumber = toSeatNumber,
                profile = profile,
                isSafetyAdminBypass = isSafetyAdmin
            ).onFailure { err ->
                showError(err.message ?: "Could not move to Seat #$toSeatNumber")
            }
        }
    }

    fun isCurrentUserLockedOnSeat(): Boolean {
        if (isSafetyAdmin) return false
        val seats = (seatsState.value as? UiState.Success)?.data.orEmpty()
        val mySeat = seats.firstOrNull { it.occupantId == currentUserId }
        return mySeat?.occupantLocked == true
    }

    fun notifyLockedOnSeatBlocked() {
        val seats = (seatsState.value as? UiState.Success)?.data.orEmpty()
        val mySeat = seats.firstOrNull { it.occupantId == currentUserId }
        val num = mySeat?.seatNumber ?: 1L
        showError("You are locked on Seat #$num by the room owner/admin and cannot leave the seat or room until unlocked.")
    }

    fun leaveSeat(seatNumber: Int) {
        if (isCurrentUserLockedOnSeat()) {
            notifyLockedOnSeatBlocked()
            return
        }
        viewModelScope.launch {
            audioEngine.stopMicMonitor()
            jitsiBridge.syncAudioMuted(true)
            roomRepo.leaveSeat(roomId, seatNumber)
                .onSuccess { showInfo("Stepped down to Listeners") }
                .onFailure { showError(it.message ?: "Could not leave seat") }
        }
    }

    fun toggleMyMic(seat: RoomSeat) {
        viewModelScope.launch {
            roomRepo.toggleOwnMic(roomId, seat)
                .onFailure { showError(it.message ?: "Cannot toggle mic") }
        }
    }

    fun setMyMicMuted(seat: RoomSeat, muted: Boolean, fromVoiceCommand: Boolean = false) {
        if (seat.occupantId != currentUserId) {
            showError("Sit on a speaker seat to control your microphone.")
            return
        }
        if (!muted && !MicPrecedence.canUserSelfUnmute(seat.micPermission)) {
            showError("Cannot unmute: ${MicPrecedence.labelForPermission(seat.micPermission)}")
            return
        }
        val alreadyMuted = seat.micPermission != "allowed"
        if (muted == alreadyMuted) {
            if (fromVoiceCommand) {
                showInfo(if (muted) "Mic is already muted" else "Mic is already unmuted")
            }
            return
        }
        // Apply immediate local mute/unmute so audio reacts in <50ms while Firestore persists;
        // release any local AudioRecord before unmuting so WebRTC opens mic capture cleanly first.
        if (!muted) {
            audioEngine.stopMicMonitor()
        }
        jitsiBridge.syncAudioMuted(muted)
        audioEngine.setEmitSpeakingLevel(!muted)
        if (muted) {
            jitsiBridge.broadcastSpeakingState(currentUserId, false)
        }
        viewModelScope.launch {
            roomRepo.setOwnMicMuted(roomId, seat, muted)
                .onSuccess { nextPermission ->
                    if (fromVoiceCommand) {
                        val isNowMuted = nextPermission != "allowed"
                        showInfo(if (isNowMuted) "Mic muted" else "Mic unmuted")
                    }
                }
                .onFailure {
                    // Revert optimistic local audio state if Firestore rejected the update
                    syncMicMonitor(lastKnownHasAudioPermission, lastKnownMySeat)
                    showError(it.message ?: "Cannot update microphone state")
                }
        }
    }

    fun notifyVoiceCommandStatus(message: String, isError: Boolean = false) {
        if (isError) showError(message) else showInfo(message)
    }

    fun moderateSeat(
        seat: RoomSeat,
        lockSeat: Boolean? = null,
        occupantLocked: Boolean? = null,
        micPermission: String? = null,
        kickFromSeat: Boolean = false
    ) {
        val currentRoom = (roomState.value as? UiState.Success)?.data
        viewModelScope.launch {
            roomRepo.moderateSeat(
                roomId = roomId,
                seat = seat,
                newLock = lockSeat,
                newOccupantLocked = occupantLocked,
                newMicPermission = micPermission,
                kickFromSeat = kickFromSeat,
                actorIsSafetyAdmin = isSafetyAdmin,
                roomOwnerId = currentRoom?.ownerId
            )
                .onFailure { showError(it.message ?: "Moderation failed") }
        }
    }

    fun toggleOccupantLock(seat: RoomSeat) {
        if (!seat.occupied) {
            showError("No user is sitting on Seat #${seat.seatNumber}.")
            return
        }
        moderateSeat(seat = seat, occupantLocked = !seat.occupantLocked)
    }

    fun voteForSeat(seat: RoomSeat) {
        if (!seat.occupied || seat.occupantId == currentUserId) return
        val room = (roomState.value as? UiState.Success)?.data
        if (room != null && seat.occupantId == room.ownerId) {
            showError("Room Owner cannot be removed by voting.")
            return
        }
        viewModelScope.launch {
            roomRepo.toggleVoteForSeat(roomId, seat.seatNumber.toInt())
                .onSuccess { outcome ->
                    if (outcome.removedFromSeat) {
                        showInfo("${outcome.targetName} received 5 votes and was removed for 10 minutes.")
                    }
                }
                .onFailure { err ->
                    showError(err.message ?: "Could not submit vote")
                }
        }
    }

    fun removeTempBan(targetUid: String, targetName: String) {
        val room = (roomState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            roomRepo.removeTempBan(room, targetUid, isSafetyAdmin = isSafetyAdmin)
                .onSuccess {
                    showInfo("Removed temporary ban for $targetName")
                }
                .onFailure { err ->
                    showError(err.message ?: "Could not remove temporary ban")
                }
        }
    }

    fun offerSeatToUser(targetUid: String, targetName: String) {
        val room = (roomState.value as? UiState.Success)?.data ?: return
        val seats = (seatsState.value as? UiState.Success)?.data.orEmpty()
        if (seats.any { it.occupantId == targetUid }) {
            showInfo("$targetName is already on a speaker seat.")
            return
        }
        val openSeat = seats.firstOrNull { !it.occupied && !it.seatLocked }
        if (openSeat == null) {
            showError("No open speaker seats available right now.")
            return
        }
        val myName = myProfile.value?.publicPersonaName ?: "Host"
        viewModelScope.launch {
            roomRepo.offerSeatToUser(
                room = room,
                targetUserId = targetUid,
                targetName = targetName,
                offeredByName = myName,
                seatNumber = openSeat.seatNumber.toInt(),
                isSafetyAdmin = isSafetyAdmin
            )
                .onSuccess {
                    showInfo("Offered Seat #${openSeat.seatNumber} to $targetName")
                }
                .onFailure { err ->
                    showError(err.message ?: "Could not offer seat")
                }
        }
    }

    fun acceptSeatOffer(offer: RoomSeatOffer, startMuted: Boolean = false) {
        val seats = (seatsState.value as? UiState.Success)?.data.orEmpty()
        val preferred = seats.firstOrNull { it.seatNumber == offer.seatNumber && !it.occupied && !it.seatLocked }
            ?: seats.firstOrNull { !it.occupied && !it.seatLocked }
        viewModelScope.launch {
            roomRepo.clearSeatOffer(roomId, currentUserId)
            if (preferred == null) {
                showError("All speaker seats are currently full.")
                return@launch
            }
            takeSeat(preferred.seatNumber.toInt(), startMuted = startMuted)
        }
    }

    fun declineSeatOffer() {
        viewModelScope.launch {
            roomRepo.clearSeatOffer(roomId, currentUserId)
        }
    }

    fun onRoomTypingChanged(draft: String) {
        if (!_hasJoinedLiveCall.value || isExitingRoom) return
        val trimmed = draft.trim()
        roomTypingClearJob?.cancel()
        if (trimmed.isEmpty()) {
            lastTypingWriteMs = 0L
            viewModelScope.launch {
                roomRepo.setRoomTyping(roomId, "", false)
            }
            return
        }
        val now = System.currentTimeMillis()
        if (now - lastTypingWriteMs >= 2200L) {
            lastTypingWriteMs = now
            val myName = myProfile.value?.publicPersonaName ?: "User"
            viewModelScope.launch {
                roomRepo.setRoomTyping(roomId, myName, true)
            }
        }
        roomTypingClearJob = viewModelScope.launch {
            delay(3500L)
            lastTypingWriteMs = 0L
            roomRepo.setRoomTyping(roomId, "", false)
        }
    }

    fun removeMemberFromRoom(targetUid: String, targetName: String, targetIsPremium: Boolean) {
        if (!isSafetyAdmin) {
            showError("Room Owners and Admins can mute or remove users from seats only, not from the room.")
            return
        }
        val room = (roomState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            roomRepo.removeMemberFromRoom(
                room = room,
                targetUserId = targetUid,
                targetIsPremium = targetIsPremium,
                actorIsSafetyAdmin = true,
                reason = "Safety Admin intervention"
            ).onFailure { err ->
                showError(err.message ?: "Could not remove member")
            }
        }
    }

    fun toggleRoomLock() {
        val room = (roomState.value as? UiState.Success)?.data ?: return
        val nextMode = if (room.effectiveLockMode == VoiceRoom.LOCK_MODE_OPEN) {
            VoiceRoom.LOCK_MODE_ADMINS_MEMBERS
        } else {
            VoiceRoom.LOCK_MODE_OPEN
        }
        setRoomLockMode(nextMode)
    }

    fun setRoomLockMode(lockMode: String) {
        val room = (roomState.value as? UiState.Success)?.data ?: return
        if (!isSafetyAdmin && lockMode != VoiceRoom.LOCK_MODE_OPEN && !platformSettings.value.roomLockEnabledForOwners) {
            showError("Room Lock is currently disabled by Platform Super Admin.")
            return
        }
        viewModelScope.launch {
            roomRepo.setRoomLockMode(room, lockMode, isSafetyAdmin = isSafetyAdmin)
                .onFailure { showError(it.message ?: "Failed to update room lock") }
        }
    }

    fun updateRoomSettings(
        title: String,
        description: String,
        visibility: String,
        backgroundThemeId: String? = null,
        youtubeEnabled: Boolean? = null,
        autoWipeChatMinutes: Long? = null
    ) {
        val room = (roomState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            roomRepo.updateRoomSettings(
                room = room,
                title = title,
                description = description,
                visibility = visibility,
                backgroundThemeId = backgroundThemeId,
                youtubeEnabled = youtubeEnabled,
                autoWipeChatMinutes = autoWipeChatMinutes,
                isSafetyAdmin = isSafetyAdmin
            )
                .onSuccess { showInfo("Room settings saved") }
                .onFailure { showError(it.message ?: "Failed to update room settings") }
        }
    }

    fun setRoomYouTubeEnabled(enabled: Boolean) {
        val room = (roomState.value as? UiState.Success)?.data ?: return
        if (room.ownerId != currentUserId && !isSafetyAdmin) {
            showError("Only the Room Owner can change YouTube settings.")
            return
        }
        viewModelScope.launch {
            roomRepo.setRoomYouTubeEnabled(room, enabled, isSafetyAdmin = isSafetyAdmin)
                .onSuccess {
                    if (!enabled) {
                        _youtubeSearchResults.value = emptyList()
                        _youtubeSearchError.value = null
                    }
                    showInfo(if (enabled) "YouTube stage enabled for room" else "YouTube stage disabled")
                }
                .onFailure { showError(it.message ?: "Failed to update YouTube setting") }
        }
    }

    fun updateYouTubeSearchQuery(query: String) {
        _youtubeSearchQuery.value = query.take(120)
        if (query.isBlank()) {
            _youtubeSearchError.value = null
        }
    }

    fun searchYouTubeVideos(query: String) {
        val room = (roomState.value as? UiState.Success)?.data
        if (room == null || !room.youtubeEnabled) {
            _youtubeSearchError.value = "YouTube stage is not enabled in this room yet."
            return
        }
        val clean = query.trim()
        _youtubeSearchQuery.value = clean
        if (clean.isBlank()) {
            _youtubeSearchResults.value = emptyList()
            _youtubeSearchError.value = null
            return
        }
        youtubeSearchJob?.cancel()
        youtubeSearchJob = viewModelScope.launch {
            _isSearchingYouTube.value = true
            _youtubeSearchError.value = null
            YouTubeRoomService.searchVideos(clean)
                .onSuccess { list ->
                    _youtubeSearchResults.value = list
                }
                .onFailure { err ->
                    _youtubeSearchError.value = err.message ?: "YouTube search failed."
                }
            _isSearchingYouTube.value = false
        }
    }

    private fun isCurrentUserOnSeatOne(): Boolean {
        val seats = (seatsState.value as? UiState.Success)?.data.orEmpty()
        val seatOne = seats.firstOrNull { it.seatNumber == 1L }
        return seatOne != null && seatOne.occupied && seatOne.occupantId == currentUserId
    }

    private fun canControlYouTubePlayback(room: VoiceRoom): Boolean {
        val hasAllowedRole = isSafetyAdmin ||
            room.ownerId == currentUserId ||
            room.isEffectiveRoomAdmin(currentUserId, System.currentTimeMillis())
        return hasAllowedRole && isCurrentUserOnSeatOne()
    }

    fun playYouTubeSearchResult(result: YouTubeSearchResult) {
        val room = (roomState.value as? UiState.Success)?.data ?: return
        val seatedOnOne = isCurrentUserOnSeatOne()
        if (!canControlYouTubePlayback(room)) {
            showError("Only the Room Owner or Admin seated on Seat #1 can play or change YouTube songs.")
            return
        }
        if (!room.youtubeEnabled) {
            showError("Enable YouTube in Room Settings first.")
            return
        }
        val starterName = myProfile.value?.publicPersonaName?.ifBlank { room.ownerUsername }
            ?: room.ownerUsername.ifBlank { "Seat #1 Host" }
        youtubeAutoSwitchJob?.cancel()
        youtubeAutoAdvanceWatchdogJob?.cancel()
        queueAutoPlayStoppedManually = false
        lastAutoAdvanceKey = ""
        failedYouTubeVideoIds.remove(result.videoId)
        lastAutoSwitchTitleKey = result.title.trim().lowercase()
        autoSwitchAttemptsForTitle = 0
        viewModelScope.launch {
            roomRepo.setRoomYouTubeVideo(
                room = room,
                videoId = result.videoId,
                title = result.title,
                channelTitle = result.channelTitle,
                thumbnailUrl = result.thumbnailUrl,
                startedBy = starterName,
                isSeatedOnSeatOne = seatedOnOne,
                isSafetyAdmin = isSafetyAdmin
            ).onFailure { err ->
                showError(err.message ?: "Could not start YouTube video")
            }
        }
    }

    fun playYouTubeByLink(rawInput: String, onDone: (Boolean) -> Unit = {}) {
        val room = (roomState.value as? UiState.Success)?.data
        if (room == null) {
            onDone(false)
            return
        }
        val seatedOnOne = isCurrentUserOnSeatOne()
        if (!canControlYouTubePlayback(room)) {
            showError("Only the Room Owner or Admin seated on Seat #1 can play or change YouTube songs.")
            onDone(false)
            return
        }
        if (!room.youtubeEnabled) {
            showError("Enable YouTube in Room Settings first.")
            onDone(false)
            return
        }
        val starterName = myProfile.value?.publicPersonaName?.ifBlank { room.ownerUsername }
            ?: room.ownerUsername.ifBlank { "Seat #1 Host" }
        viewModelScope.launch {
            _isResolvingYouTubeLink.value = true
            val resolved = YouTubeRoomService.resolveVideoByUrlOrId(rawInput)
            val result = resolved.getOrNull()
            if (result == null) {
                _isResolvingYouTubeLink.value = false
                showError(resolved.exceptionOrNull()?.message ?: "Invalid YouTube video link.")
                onDone(false)
                return@launch
            }
            youtubeAutoSwitchJob?.cancel()
            failedYouTubeVideoIds.remove(result.videoId)
            lastAutoSwitchTitleKey = result.title.trim().lowercase()
            autoSwitchAttemptsForTitle = 0
            val writeRes = roomRepo.setRoomYouTubeVideo(
                room = room,
                videoId = result.videoId,
                title = result.title,
                channelTitle = result.channelTitle,
                thumbnailUrl = result.thumbnailUrl,
                startedBy = starterName,
                isSeatedOnSeatOne = seatedOnOne,
                isSafetyAdmin = isSafetyAdmin
            )
            _isResolvingYouTubeLink.value = false
            writeRes
                .onSuccess { onDone(true) }
                .onFailure { err ->
                    showError(err.message ?: "Could not play YouTube video")
                    onDone(false)
                }
        }
    }

    fun toggleYouTubePlayPause(currentPositionSeconds: Long) {
        val room = (roomState.value as? UiState.Success)?.data ?: return
        val seatedOnOne = isCurrentUserOnSeatOne()
        if (!canControlYouTubePlayback(room)) {
            showError("Only the Room Owner or Admin seated on Seat #1 can pause or resume YouTube songs.")
            return
        }
        if (!room.hasActiveYouTubeVideo) return
        viewModelScope.launch {
            roomRepo.updateRoomYouTubePlayback(
                room = room,
                playing = !room.youtubePlaying,
                positionSeconds = currentPositionSeconds.coerceIn(0L, 86_400L),
                isSeatedOnSeatOne = seatedOnOne,
                isSafetyAdmin = isSafetyAdmin
            ).onFailure { err ->
                showError(err.message ?: "Failed to sync YouTube playback")
            }
        }
    }

    fun restartYouTubeVideo() {
        val room = (roomState.value as? UiState.Success)?.data ?: return
        val seatedOnOne = isCurrentUserOnSeatOne()
        if (!canControlYouTubePlayback(room)) {
            showError("Only the Room Owner or Admin seated on Seat #1 can restart YouTube songs.")
            return
        }
        if (!room.hasActiveYouTubeVideo) return
        viewModelScope.launch {
            roomRepo.updateRoomYouTubePlayback(
                room = room,
                playing = true,
                positionSeconds = 0L,
                isSeatedOnSeatOne = seatedOnOne,
                isSafetyAdmin = isSafetyAdmin
            ).onFailure { err ->
                showError(err.message ?: "Failed to restart YouTube video")
            }
        }
    }

    fun seekYouTubeTo(targetSeconds: Long) {
        val room = (roomState.value as? UiState.Success)?.data ?: return
        val seatedOnOne = isCurrentUserOnSeatOne()
        if (!canControlYouTubePlayback(room)) {
            showError("Only the Room Owner or Admin seated on Seat #1 can seek YouTube songs.")
            return
        }
        if (!room.hasActiveYouTubeVideo) return
        val clamped = targetSeconds.coerceIn(0L, 86_400L)
        viewModelScope.launch {
            roomRepo.updateRoomYouTubePlayback(
                room = room,
                playing = room.youtubePlaying,
                positionSeconds = clamped,
                isSeatedOnSeatOne = seatedOnOne,
                isSafetyAdmin = isSafetyAdmin
            ).onFailure { err ->
                showError(err.message ?: "Failed to seek YouTube video")
            }
        }
    }

    fun trySwitchToPlayableYouTubeAlternative(failedVideoId: String) {
        val room = (roomState.value as? UiState.Success)?.data ?: return
        if (failedVideoId.isBlank() || room.youtubeVideoId != failedVideoId) return
        if (!room.youtubeEnabled || !canControlYouTubePlayback(room)) return

        failedYouTubeVideoIds.add(failedVideoId)
        val rawTitle = room.youtubeVideoTitle.trim()
        val titleKey = rawTitle.lowercase().ifBlank { _youtubeSearchQuery.value.trim().lowercase() }
        if (titleKey != lastAutoSwitchTitleKey) {
            lastAutoSwitchTitleKey = titleKey
            autoSwitchAttemptsForTitle = 0
        }
        if (autoSwitchAttemptsForTitle >= 2) return
        autoSwitchAttemptsForTitle += 1

        val starterName = myProfile.value?.publicPersonaName?.ifBlank { room.ownerUsername }
            ?: room.ownerUsername.ifBlank { "Seat #1 Host" }

        youtubeAutoSwitchJob?.cancel()
        youtubeAutoSwitchJob = viewModelScope.launch {
            val cleanedSearchTerm = rawTitle
                .replace(Regex("""[\(\[\{].*?[\)\]\}]"""), " ")
                .substringBefore("|")
                .substringBefore("//")
                .replace(Regex("""\s+"""), " ")
                .trim()
                .ifBlank { _youtubeSearchQuery.value.trim() }

            val titleKeywords = cleanedSearchTerm
                .lowercase()
                .split(Regex("""\W+"""))
                .filter { it.length >= 3 }
                .toSet()

            // First try another already-verified embeddable candidate from current search results
            var replacement = _youtubeSearchResults.value.firstOrNull { candidate ->
                candidate.videoId !in failedYouTubeVideoIds &&
                    (titleKeywords.isEmpty() || titleKeywords.any { kw -> candidate.title.lowercase().contains(kw) })
            }

            // Otherwise run a fresh embeddable-only search for this song title
            if (replacement == null && cleanedSearchTerm.isNotBlank()) {
                val searchRes = YouTubeRoomService.searchVideos(cleanedSearchTerm).getOrNull().orEmpty()
                replacement = searchRes.firstOrNull { it.videoId !in failedYouTubeVideoIds }
            }

            val latestRoom = (roomState.value as? UiState.Success)?.data ?: return@launch
            val seatedOnOneNow = isCurrentUserOnSeatOne()
            if (latestRoom.youtubeVideoId != failedVideoId || !canControlYouTubePlayback(latestRoom)) {
                return@launch
            }
            if (replacement == null) {
                if (!queueAutoPlayStoppedManually && youtubeQueueState.value.isNotEmpty()) {
                    showInfo("Skipping restricted song — auto-playing next in queue")
                    playNextQueuedYouTubeSong(autoTriggered = true)
                }
                return@launch
            }

            roomRepo.setRoomYouTubeVideo(
                room = latestRoom,
                videoId = replacement.videoId,
                title = replacement.title,
                channelTitle = replacement.channelTitle,
                thumbnailUrl = replacement.thumbnailUrl,
                startedBy = starterName,
                isSeatedOnSeatOne = seatedOnOneNow,
                isSafetyAdmin = isSafetyAdmin
            ).onSuccess {
                showInfo("Switched to a playable version of this song")
            }
        }
    }

    fun onYouTubeVideoDurationKnown(videoId: String, durationSeconds: Long) {
        if (videoId.isBlank() || durationSeconds <= 5L) return
        lastKnownYouTubeVideoId = videoId
        lastKnownYouTubeDurationSec = durationSeconds
        scheduleQueueAutoAdvanceWatchdog()
    }

    fun refreshYouTubeQueueWatchdog() {
        scheduleQueueAutoAdvanceWatchdog()
    }

    private fun scheduleQueueAutoAdvanceWatchdog() {
        youtubeAutoAdvanceWatchdogJob?.cancel()
        val room = (roomState.value as? UiState.Success)?.data ?: return
        if (queueAutoPlayStoppedManually) return
        if (!room.youtubeEnabled || !room.hasActiveYouTubeVideo || !room.youtubePlaying) return
        if (!canControlYouTubePlayback(room)) return
        if (youtubeQueueState.value.isEmpty()) return
        if (lastKnownYouTubeVideoId != room.youtubeVideoId || lastKnownYouTubeDurationSec <= 5L) return

        val watchedVideoId = room.youtubeVideoId
        val watchedUpdatedAt = room.youtubeUpdatedAtEpochMs
        val elapsedSec = room.computeCurrentYouTubePositionSeconds().coerceAtLeast(0L)
        val remainingMs = ((lastKnownYouTubeDurationSec - elapsedSec).coerceAtLeast(0L) * 1000L) + 1800L
        youtubeAutoAdvanceWatchdogJob = viewModelScope.launch {
            delay(remainingMs)
            val latestRoom = (roomState.value as? UiState.Success)?.data ?: return@launch
            if (queueAutoPlayStoppedManually) return@launch
            if (!latestRoom.youtubeEnabled || !latestRoom.youtubePlaying) return@launch
            if (latestRoom.youtubeVideoId != watchedVideoId || latestRoom.youtubeUpdatedAtEpochMs != watchedUpdatedAt) return@launch
            if (!canControlYouTubePlayback(latestRoom)) return@launch
            if (youtubeQueueState.value.isEmpty()) return@launch
            playNextQueuedYouTubeSong(autoTriggered = true)
        }
    }

    fun stopYouTubeVideo() {
        val room = (roomState.value as? UiState.Success)?.data ?: return
        val seatedOnOne = isCurrentUserOnSeatOne()
        if (!canControlYouTubePlayback(room)) {
            showError("Only the Room Owner or Admin seated on Seat #1 can stop YouTube playback.")
            return
        }
        queueAutoPlayStoppedManually = true
        youtubeAutoSwitchJob?.cancel()
        youtubeAutoAdvanceWatchdogJob?.cancel()
        lastAutoAdvanceKey = ""
        autoSwitchAttemptsForTitle = 0
        viewModelScope.launch {
            roomRepo.clearRoomYouTubeVideo(
                room = room,
                isSeatedOnSeatOne = seatedOnOne,
                isSafetyAdmin = isSafetyAdmin
            ).onFailure { err ->
                showError(err.message ?: "Failed to clear YouTube video")
            }
        }
    }

    fun toggleLocalYouTubeMuted() {
        val nextMuted = !_localYouTubeMuted.value
        _localYouTubeMuted.value = nextMuted
        if (!nextMuted && audioEngine.youtubeVolume.value <= 0.02f) {
            audioEngine.setYouTubeVolume(0.85f, muted = false)
        } else {
            audioEngine.setYouTubeVolume(audioEngine.youtubeVolume.value, muted = nextMuted)
        }
    }

    fun setLocalYouTubeVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        val shouldMute = clamped <= 0.01f
        if (_localYouTubeMuted.value != shouldMute) {
            _localYouTubeMuted.value = shouldMute
        }
        audioEngine.setYouTubeVolume(clamped, muted = shouldMute)
    }

    fun toggleYouTubeBoost() {
        val next = !audioEngine.youtubeBoostEnabled.value
        audioEngine.setYouTubeBoostEnabled(next, muted = _localYouTubeMuted.value)
    }

    fun updateRoomBackgroundTheme(themeId: String, themeName: String) {
        val room = (roomState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            roomRepo.updateRoomBackgroundTheme(room, themeId, isSafetyAdmin)
                .onSuccess { showInfo("Room theme changed to $themeName") }
                .onFailure { showError(it.message ?: "Could not update room theme") }
        }
    }

    fun sendChat(
        content: String,
        messageType: String = "text",
        onAccepted: () -> Unit = {}
    ) {
        if (messageType != "emoji") {
            val check = HindiProfanityFilter.checkChatMessage(content)
            if (check.isBlocked) {
                showError(check.message)
                return
            }
        }
        onAccepted()
        roomTypingClearJob?.cancel()
        lastTypingWriteMs = 0L
        viewModelScope.launch {
            roomRepo.setRoomTyping(roomId, "", false)
            val profile = profileRepo.resolveOrFallbackProfile(myProfile.value)
            if (profile == null) {
                showError("Please sign in with Google to chat.")
                return@launch
            }
            if (!isSafetyAdmin && profile.accountStatus == "suspended") {
                showError("Account suspended by Safety Admin: room chat is disabled.")
                return@launch
            }
            val room = (roomState.value as? UiState.Success)?.data
            val roleLabel = when {
                isSafetyAdmin -> "safety_admin"
                room?.ownerId == currentUserId -> "owner"
                room?.isEffectiveRoomAdmin(currentUserId) == true -> "admin"
                currentUserId in (room?.approvedMemberUids ?: emptyList()) -> "member"
                else -> "listener"
            }
            roomRepo.sendRoomMessage(roomId, profile, roleLabel, messageType, content)
                .onSuccess {
                    if (messageType != "system") {
                        launch { profileRepo.recordDailyMissionAction("roomMessagesSent") }
                    }
                    if (messageType == "text" && content.contains('@') && room != null) {
                        val mentionedUids = resolveMentionedUserIds(content, room)
                        if (mentionedUids.isNotEmpty()) {
                            launch {
                                roomRepo.sendMentionNotifications(
                                    room = room,
                                    sender = profile,
                                    mentionedUserIds = mentionedUids,
                                    messageContent = content
                                )
                            }
                        }
                    }
                }
                .onFailure { showError(it.message ?: "Failed to send message") }
        }
    }

    private fun resolveMentionedUserIds(content: String, room: VoiceRoom): List<String> {
        val seats = (seatsState.value as? UiState.Success)?.data.orEmpty()
        val profileMap = activeProfiles.value.associateBy { it.userId.ifBlank { it.id } }
        val candidateIds = (room.memberUids + seats.filter { it.occupied }.map { it.occupantId } + room.ownerId)
            .filter { it.isNotBlank() && it != currentUserId }
            .distinct()
        val matched = mutableListOf<String>()
        for (uid in candidateIds) {
            val prof = profileMap[uid]
            val seat = seats.firstOrNull { it.occupantId == uid }
            val handles = listOfNotNull(
                prof?.publicPersonaName?.takeIf { it.isNotBlank() },
                prof?.username?.takeIf { it.isNotBlank() },
                prof?.displayName?.takeIf { it.isNotBlank() },
                seat?.occupantName?.takeIf { it.isNotBlank() }
            ).distinct()
            if (handles.any { handle -> RoomMentions.mentions(content, handle) }) {
                matched.add(uid)
            }
        }
        return matched
    }

    fun sendGift(receiverId: String, receiverName: String, gift: GiftItem) {
        viewModelScope.launch {
            val profile = profileRepo.resolveOrFallbackProfile(myProfile.value)
            if (profile == null) {
                showError("Please sign in with Google to send gifts.")
                return@launch
            }
            val room = (roomState.value as? UiState.Success)?.data
            val roleLabel = when {
                isSafetyAdmin -> "safety_admin"
                room?.ownerId == currentUserId -> "owner"
                room?.isEffectiveRoomAdmin(currentUserId) == true -> "admin"
                currentUserId in (room?.approvedMemberUids ?: emptyList()) -> "member"
                else -> "listener"
            }
            roomRepo.sendGiftInRoom(
                roomId = roomId,
                sender = profile,
                receiverId = receiverId,
                receiverName = receiverName,
                gift = gift,
                senderRole = roleLabel,
                isSafetyAdminBypass = isSafetyAdmin
            )
                .onSuccess { createdMsg ->
                    enqueueGiftEffectFromMessage(createdMsg, explicitRecipient = receiverName)
                    launch { profileRepo.recordDailyMissionAction("giftsSent") }
                    val tierNote = when {
                        isSafetyAdmin -> "BIG BOSS Free"
                        gift.isFree -> "Free Gift"
                        else -> "${gift.coins} coins"
                    }
                    showInfo("Sent ${gift.emoji} ${gift.name} ($tierNote · +${gift.xpBonus} XP)")
                }
                .onFailure { showError(it.message ?: "Gift failed") }
        }
    }

    fun sendFriendRequest(targetId: String, targetName: String) {
        if (targetId.isBlank() || targetId == currentUserId) return
        val incomingReq = roomFriendRequestsState.value.firstOrNull {
            it.senderId == targetId && it.receiverId == currentUserId && it.status == "pending"
        }
        if (incomingReq != null) {
            viewModelScope.launch {
                socialRepo.respondFriendRequest(incomingReq, accept = true)
                    .onSuccess { showInfo("You and $targetName are now Friends ✓") }
                    .onFailure { showError(it.message ?: "Could not follow back") }
            }
            return
        }
        if (targetId in sentFriendRequestUids.value) return
        _optimisticSentRequestUids.value = _optimisticSentRequestUids.value + targetId
        viewModelScope.launch {
            val profile = profileRepo.resolveOrFallbackProfile(myProfile.value)
            if (profile == null) {
                _optimisticSentRequestUids.value = _optimisticSentRequestUids.value - targetId
                showError("Please sign in with Google to follow users.")
                return@launch
            }
            socialRepo.sendFriendRequest(profile, targetId, targetName, "same_room")
                .onSuccess { showInfo("Following $targetName · Follow back request sent") }
                .onFailure {
                    _optimisticSentRequestUids.value = _optimisticSentRequestUids.value - targetId
                    showError(it.message ?: "Could not follow user")
                }
        }
    }

    fun voteForTempAdmin(targetUserId: String, targetName: String) {
        viewModelScope.launch {
            val voterLevel = myProfile.value?.level ?: 1L
            roomRepo.voteForTempRoomAdmin(
                roomId = roomId,
                targetUserId = targetUserId,
                targetName = targetName,
                voterLevel = voterLevel
            ).onSuccess { outcome ->
                if (outcome.blockedByCooldown) {
                    showError(outcome.message)
                } else {
                    showInfo(outcome.message)
                }
            }.onFailure { err ->
                showError(err.message ?: "Could not cast admin vote")
            }
        }
    }

    fun submitReport(targetId: String, reason: String) {
        viewModelScope.launch {
            socialRepo.submitReport(targetId, roomId, reason)
                .onSuccess { showInfo("Safety report submitted for Safety Admin review.") }
                .onFailure { showError(it.message ?: "Report failed") }
        }
    }

    fun toggleRoomAdmin(targetUid: String, targetName: String) {
        val room = (roomState.value as? UiState.Success)?.data ?: return
        val ownerLevel = myProfile.value?.level ?: 30L
        viewModelScope.launch {
            roomRepo.toggleRoomAdmin(
                room = room,
                ownerLevel = ownerLevel,
                targetUserId = targetUid,
                isSafetyAdmin = isSafetyAdmin,
                hasAllNormalUserFeatures = hasAllNormalUserFeatures
            )
                .onSuccess { appointed ->
                    showInfo(if (appointed) "$targetName appointed as Room Admin" else "Revoked Room Admin from $targetName")
                }
                .onFailure { showError(it.message ?: "Could not update Room Admin") }
        }
    }

    fun toggleApprovedRoomMember(targetUid: String, targetName: String) {
        val room = (roomState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            roomRepo.toggleApprovedRoomMember(room, targetUid, isSafetyAdmin = isSafetyAdmin)
                .onSuccess { added ->
                    showInfo(
                        if (added) "$targetName is now a Room Member (can enter even when room is locked)"
                        else "Removed $targetName from permanent Room Members"
                    )
                }
                .onFailure { showError(it.message ?: "Could not update Room Member status") }
        }
    }

    fun blockUser(targetUid: String, targetName: String) {
        muteAndBlockUserInRoom(targetUid, targetName, persistAccountBlock = true)
    }

    // --- BIG BOSS SUPER ADMIN CONTROLS ---
    fun toggleStealthMode() {
        if (!isSafetyAdmin) return
        val nextStealth = !_isStealthMode.value
        viewModelScope.launch {
            if (nextStealth) {
                // Hide from memberUids silently
                roomRepo.leaveRoom(roomId, forceOverride = true)
                _isStealthMode.value = true
                showInfo("Ghost Mode ON — invisible to room members")
            } else {
                // Reveal presence visibly
                roomRepo.joinRoomById(roomId, isAdminBypass = true, isStealthMode = false)
                _isStealthMode.value = false
                showInfo("Visible Mode ON — now visible in room")
            }
        }
    }

    fun bigBossTriggerArrivalInRoom() {
        if (!isSafetyAdmin) return
        viewModelScope.launch {
            val cfg = platformSettings.value
            val phrase = cfg.bigBossEntryPhrase.ifBlank { "Attention everyone! Big Boss is coming!" }
            roomRepo.triggerBigBossArrival(roomId, phrase, cfg.bigBossEntryAudioUrl)
                .onSuccess {
                    showInfo("Played 'Big Boss Coming' entrance for everyone!")
                }
                .onFailure { showError(it.message ?: "Could not play entrance sound") }
        }
    }

    fun bigBossOneTapTakeover(
        announcementText: String = "BIG BOSS has taken over the room. All mics muted.",
        audioUrl: String = ""
    ) {
        if (!isSafetyAdmin) return
        viewModelScope.launch {
            _hasJoinedLiveCall.value = true
            _joinMuted.value = false
            roomRepo.bigBossStartTakeover(roomId, announcementText, audioUrl)
                .onSuccess {
                    jitsiBridge.syncAudioMuted(false)
                    audioEngine.startMicMonitor(
                        scope = viewModelScope,
                        hasPermission = true,
                        useHardwareCapture = true,
                        passiveCoexistMode = true,
                        initialDelayMs = 750L
                    )
                    showInfo("TAKEOVER LIVE: All speakers muted & BIG BOSS mic is LIVE!")
                }
                .onFailure { showError(it.message ?: "Takeover failed") }
        }
    }

    fun bigBossReleaseTakeover() {
        if (!isSafetyAdmin) return
        viewModelScope.launch {
            roomRepo.bigBossEndTakeover(roomId)
                .onSuccess {
                    audioEngine.stopActiveMediaPlayer()
                    showInfo("Takeover released; eligible speaker mics restored.")
                }
                .onFailure { showError(it.message ?: "Could not release takeover") }
        }
    }

    fun safetyMuteAll() {
        viewModelScope.launch {
            roomRepo.safetyMuteAll(roomId, "BIG BOSS live moderation")
                .onSuccess { showInfo("BIG BOSS muted all active speakers.") }
                .onFailure { showError(it.message ?: "Mute all failed") }
        }
    }

    fun safetyBroadcastAnnouncement(text: String) {
        viewModelScope.launch {
            roomRepo.safetyStartAnnouncement(roomId, text)
                .onSuccess {
                    audioEngine.speakAnnouncement(viewModelScope, text)
                    showInfo("Big Boss announcement broadcast live!")
                }
                .onFailure { showError(it.message ?: "Announcement failed") }
        }
    }

    fun safetyEndAnnouncement() {
        viewModelScope.launch {
            roomRepo.safetyEndAnnouncement(roomId)
                .onSuccess { showInfo("Announcement ended; speaker mics restored.") }
                .onFailure { showError(it.message ?: "Could not end announcement") }
        }
    }

    fun toggleGameCardMinimized() {
        _isGameCardMinimized.value = !_isGameCardMinimized.value
    }

    private fun canManageRoomGamesNow(room: VoiceRoom): Boolean {
        val seats = (seatsState.value as? UiState.Success)?.data.orEmpty()
        val isSeatedOnSeatOne = seats.any {
            it.seatNumber == 1L && it.occupied && it.occupantId == currentUserId
        }
        return RoomRepository.canUserManageRoomGames(
            room = room,
            uid = currentUserId,
            isSeatedOnSeatOne = isSeatedOnSeatOne,
            isSafetyAdmin = isSafetyAdmin
        )
    }

    private fun pickOccupiedSeatForGame(preferred: RoomSeat? = null, excludeUserId: String? = null): RoomSeat? {
        val seats = (displaySeatsState.value as? UiState.Success)?.data.orEmpty()
            .filter { it.occupied && it.occupantId.isNotBlank() }
        if (preferred != null && seats.any { it.occupantId == preferred.occupantId }) {
            return preferred
        }
        val pool = if (!excludeUserId.isNullOrBlank()) {
            seats.filter { it.occupantId != excludeUserId }.ifEmpty { seats }
        } else {
            seats
        }
        return pool.randomOrNull()
    }

    fun startRapidFire(targetSeat: RoomSeat? = null, durationSec: Long = 30L) {
        val room = (roomState.value as? UiState.Success)?.data ?: return
        if (!canManageRoomGamesNow(room)) {
            showError("Only Room Host, Admin, or Seat #1 can start room games.")
            return
        }
        val engine = gamesEngine ?: run {
            showError("Games bank unavailable on this device.")
            return
        }
        val boundedDuration = if (durationSec >= 60L) 60L else 30L
        viewModelScope.launch {
            val chosenSeat = pickOccupiedSeatForGame(preferred = targetSeat)
            val prompt = engine.pickNextPrompt(RoomGameType.RAPID_FIRE) ?: run {
                showError("Could not load Rapid Fire prompts.")
                return@launch
            }
            val now = System.currentTimeMillis()
            val hostName = myProfile.value?.publicPersonaName?.ifBlank { "Host" } ?: "Host"
            val nextGame = RoomActiveGame(
                type = RoomGameType.RAPID_FIRE.wireValue,
                subMode = "",
                promptId = prompt.id,
                promptText = prompt.promptText,
                promptCategory = prompt.category,
                targetUserId = chosenSeat?.occupantId.orEmpty(),
                targetUserName = chosenSeat?.occupantName.orEmpty(),
                targetSeatNumber = chosenSeat?.seatNumber ?: 0L,
                score = 0L,
                roundNumber = 1L,
                timerDurationSec = boundedDuration,
                timerEndsAtEpochMs = now + boundedDuration * 1000L,
                startedByUid = currentUserId,
                startedByName = hostName,
                usedPromptIds = listOf(prompt.id)
            )
            _isGameCardMinimized.value = false
            roomRepo.updateRoomActiveGame(roomId, nextGame, clearDebateVotes = true)
                .onFailure { showError(it.message ?: "Could not start Rapid Fire") }
        }
    }

    fun rapidFireAdvance(answered: Boolean) {
        val room = (roomState.value as? UiState.Success)?.data ?: return
        val current = room.activeGame ?: return
        if (current.type != RoomGameType.RAPID_FIRE.wireValue) return
        if (!canManageRoomGamesNow(room)) return
        val engine = gamesEngine ?: return
        viewModelScope.launch {
            val prompt = engine.pickNextPrompt(
                type = RoomGameType.RAPID_FIRE,
                sessionUsedIds = current.usedPromptIds
            ) ?: return@launch
            val nextUsed = (current.usedPromptIds + prompt.id).takeLast(55)
            val nextGame = current.copy(
                promptId = prompt.id,
                promptText = prompt.promptText,
                promptCategory = prompt.category,
                score = if (answered) (current.score + 1L).coerceAtMost(999L) else current.score,
                roundNumber = (current.roundNumber + 1L).coerceAtMost(999L),
                usedPromptIds = nextUsed
            )
            roomRepo.updateRoomActiveGame(roomId, nextGame)
                .onFailure { showError(it.message ?: "Could not advance Rapid Fire") }
        }
    }

    fun rapidFireSpinNextSeat() {
        val room = (roomState.value as? UiState.Success)?.data ?: return
        val current = room.activeGame ?: return
        if (current.type != RoomGameType.RAPID_FIRE.wireValue) return
        if (!canManageRoomGamesNow(room)) return
        val engine = gamesEngine ?: return
        viewModelScope.launch {
            val nextSeat = pickOccupiedSeatForGame(excludeUserId = current.targetUserId)
            val prompt = engine.pickNextPrompt(
                type = RoomGameType.RAPID_FIRE,
                sessionUsedIds = current.usedPromptIds
            ) ?: return@launch
            val duration = if (current.timerDurationSec >= 60L) 60L else 30L
            val now = System.currentTimeMillis()
            val nextUsed = (current.usedPromptIds + prompt.id).takeLast(55)
            val nextGame = current.copy(
                promptId = prompt.id,
                promptText = prompt.promptText,
                promptCategory = prompt.category,
                targetUserId = nextSeat?.occupantId.orEmpty(),
                targetUserName = nextSeat?.occupantName.orEmpty(),
                targetSeatNumber = nextSeat?.seatNumber ?: 0L,
                score = 0L,
                roundNumber = 1L,
                timerDurationSec = duration,
                timerEndsAtEpochMs = now + duration * 1000L,
                usedPromptIds = nextUsed
            )
            roomRepo.updateRoomActiveGame(roomId, nextGame)
                .onFailure { showError(it.message ?: "Could not spin next speaker") }
        }
    }

    fun startTruthDare(targetSeat: RoomSeat? = null) {
        val room = (roomState.value as? UiState.Success)?.data ?: return
        if (!canManageRoomGamesNow(room)) {
            showError("Only Room Host, Admin, or Seat #1 can start room games.")
            return
        }
        val engine = gamesEngine ?: run {
            showError("Games bank unavailable on this device.")
            return
        }
        viewModelScope.launch {
            val chosenSeat = pickOccupiedSeatForGame(preferred = targetSeat)
            val prompt = engine.pickNextPrompt(RoomGameType.TRUTH_DARE) ?: run {
                showError("Could not load Truth & Dare prompts.")
                return@launch
            }
            val hostName = myProfile.value?.publicPersonaName?.ifBlank { "Host" } ?: "Host"
            val nextGame = RoomActiveGame(
                type = RoomGameType.TRUTH_DARE.wireValue,
                subMode = prompt.subMode.ifBlank { "truth" },
                promptId = prompt.id,
                promptText = prompt.promptText,
                promptCategory = prompt.category,
                targetUserId = chosenSeat?.occupantId.orEmpty(),
                targetUserName = chosenSeat?.occupantName.orEmpty(),
                targetSeatNumber = chosenSeat?.seatNumber ?: 0L,
                score = 0L,
                roundNumber = 1L,
                timerDurationSec = 0L,
                timerEndsAtEpochMs = 0L,
                startedByUid = currentUserId,
                startedByName = hostName,
                usedPromptIds = listOf(prompt.id)
            )
            _isGameCardMinimized.value = false
            roomRepo.updateRoomActiveGame(roomId, nextGame, clearDebateVotes = true)
                .onFailure { showError(it.message ?: "Could not start Truth & Dare") }
        }
    }

    fun truthDareChooseSubMode(subMode: String) {
        val room = (roomState.value as? UiState.Success)?.data ?: return
        val current = room.activeGame ?: return
        if (current.type != RoomGameType.TRUTH_DARE.wireValue) return
        val isTarget = current.targetUserId.isNotBlank() && current.targetUserId == currentUserId
        if (!canManageRoomGamesNow(room) && !isTarget) return
        val engine = gamesEngine ?: return
        val effectiveFilter = when (subMode.lowercase()) {
            "truth" -> "truth"
            "dare" -> "dare"
            else -> if (kotlin.random.Random.nextBoolean()) "truth" else "dare"
        }
        viewModelScope.launch {
            val prompt = engine.pickNextPrompt(
                type = RoomGameType.TRUTH_DARE,
                sessionUsedIds = current.usedPromptIds,
                subModeFilter = effectiveFilter
            ) ?: return@launch
            val nextUsed = (current.usedPromptIds + prompt.id).takeLast(55)
            val nextGame = current.copy(
                subMode = prompt.subMode.ifBlank { effectiveFilter },
                promptId = prompt.id,
                promptText = prompt.promptText,
                promptCategory = prompt.category,
                roundNumber = (current.roundNumber + 1L).coerceAtMost(999L),
                usedPromptIds = nextUsed
            )
            roomRepo.updateRoomActiveGame(roomId, nextGame)
                .onFailure { showError(it.message ?: "Could not pick next Truth/Dare") }
        }
    }

    fun truthDareSpinMic() {
        val room = (roomState.value as? UiState.Success)?.data ?: return
        val current = room.activeGame ?: return
        if (current.type != RoomGameType.TRUTH_DARE.wireValue) return
        if (!canManageRoomGamesNow(room)) return
        val engine = gamesEngine ?: return
        viewModelScope.launch {
            val nextSeat = pickOccupiedSeatForGame(excludeUserId = current.targetUserId)
            val prompt = engine.pickNextPrompt(
                type = RoomGameType.TRUTH_DARE,
                sessionUsedIds = current.usedPromptIds
            ) ?: return@launch
            val nextUsed = (current.usedPromptIds + prompt.id).takeLast(55)
            val nextGame = current.copy(
                subMode = prompt.subMode.ifBlank { "truth" },
                promptId = prompt.id,
                promptText = prompt.promptText,
                promptCategory = prompt.category,
                targetUserId = nextSeat?.occupantId.orEmpty(),
                targetUserName = nextSeat?.occupantName.orEmpty(),
                targetSeatNumber = nextSeat?.seatNumber ?: 0L,
                roundNumber = (current.roundNumber + 1L).coerceAtMost(999L),
                usedPromptIds = nextUsed
            )
            roomRepo.updateRoomActiveGame(roomId, nextGame)
                .onFailure { showError(it.message ?: "Could not spin mic") }
        }
    }

    fun startDebate() {
        val room = (roomState.value as? UiState.Success)?.data ?: return
        if (!canManageRoomGamesNow(room)) {
            showError("Only Room Host, Admin, or Seat #1 can start room games.")
            return
        }
        val engine = gamesEngine ?: run {
            showError("Games bank unavailable on this device.")
            return
        }
        viewModelScope.launch {
            val prompt = engine.pickNextPrompt(RoomGameType.DEBATE) ?: run {
                showError("Could not load Debate topics.")
                return@launch
            }
            val hostName = myProfile.value?.publicPersonaName?.ifBlank { "Host" } ?: "Host"
            val nextGame = RoomActiveGame(
                type = RoomGameType.DEBATE.wireValue,
                subMode = "",
                promptId = prompt.id,
                promptText = prompt.promptText,
                optionA = prompt.optionA.ifBlank { "Side A" },
                optionB = prompt.optionB.ifBlank { "Side B" },
                promptCategory = prompt.category,
                roundNumber = 1L,
                startedByUid = currentUserId,
                startedByName = hostName,
                usedPromptIds = listOf(prompt.id)
            )
            _isGameCardMinimized.value = false
            roomRepo.updateRoomActiveGame(roomId, nextGame, clearDebateVotes = true)
                .onFailure { showError(it.message ?: "Could not start Debate") }
        }
    }

    fun debateNextTopic() {
        val room = (roomState.value as? UiState.Success)?.data ?: return
        val current = room.activeGame ?: return
        if (current.type != RoomGameType.DEBATE.wireValue) return
        if (!canManageRoomGamesNow(room)) return
        val engine = gamesEngine ?: return
        viewModelScope.launch {
            val prompt = engine.pickNextPrompt(
                type = RoomGameType.DEBATE,
                sessionUsedIds = current.usedPromptIds
            ) ?: return@launch
            val nextUsed = (current.usedPromptIds + prompt.id).takeLast(55)
            val nextGame = current.copy(
                promptId = prompt.id,
                promptText = prompt.promptText,
                optionA = prompt.optionA.ifBlank { "Side A" },
                optionB = prompt.optionB.ifBlank { "Side B" },
                promptCategory = prompt.category,
                roundNumber = (current.roundNumber + 1L).coerceAtMost(999L),
                usedPromptIds = nextUsed
            )
            roomRepo.updateRoomActiveGame(roomId, nextGame, clearDebateVotes = true)
                .onFailure { showError(it.message ?: "Could not load next topic") }
        }
    }

    fun castDebateVote(side: String) {
        val room = (roomState.value as? UiState.Success)?.data ?: return
        if (room.activeGame?.type != RoomGameType.DEBATE.wireValue) return
        viewModelScope.launch {
            roomRepo.castDebateVote(roomId, side)
                .onFailure { showError(it.message ?: "Could not submit vote") }
        }
    }

    fun closeActiveGame() {
        val room = (roomState.value as? UiState.Success)?.data ?: return
        val current = room.activeGame ?: return
        if (!canManageRoomGamesNow(room)) {
            showError("Only Room Host, Admin, or Seat #1 can close the game.")
            return
        }
        val summary = when (RoomGameType.fromWire(current.type)) {
            RoomGameType.RAPID_FIRE -> {
                val target = current.targetUserName.ifBlank { "Player" }
                "⚡ Rapid Fire ended — $target scored ${current.score} pts!"
            }
            RoomGameType.TRUTH_DARE -> {
                "🎭 Truth & Dare wrapped up after ${current.roundNumber} round(s)!"
            }
            RoomGameType.DEBATE -> {
                val (votesA, votesB) = room.debateVoteCounts()
                val labelA = current.optionA.ifBlank { "Side A" }
                val labelB = current.optionB.ifBlank { "Side B" }
                "⚖️ Debate ended: $labelA ($votesA) vs $labelB ($votesB)"
            }
            null -> "🎲 Room game ended."
        }
        val profile = myProfile.value
        val role = when {
            isSafetyAdmin -> "safety_admin"
            room.ownerId == currentUserId -> "owner"
            room.isEffectiveRoomAdmin(currentUserId) -> "room_admin"
            else -> "speaker"
        }
        viewModelScope.launch {
            _isGameCardMinimized.value = false
            roomRepo.endRoomGame(
                roomId = roomId,
                summaryMessage = summary,
                senderName = profile?.publicPersonaName ?: "Host",
                senderLevel = profile?.level ?: 1L,
                senderRole = role
            ).onFailure { showError(it.message ?: "Could not close game") }
        }
    }

    fun closeRoom() {
        viewModelScope.launch {
            roomRepo.closeRoom(roomId, isSafetyAdmin, "Room closed by moderator")
                .onSuccess { showInfo("Room closed") }
                .onFailure { showError(it.message ?: "Could not close room") }
        }
    }

    fun leaveRoom(onLeft: () -> Unit) {
        if (isExitingRoom) return
        if (isCurrentUserLockedOnSeat()) {
            notifyLockedOnSeatBlocked()
            return
        }
        val wasJoinedLive = _hasJoinedLiveCall.value
        // Immediately mark exiting & stop heartbeats/mic before Firestore write so no late presence
        // ping can re-add this user while exiting the room.
        isExitingRoom = true
        playedConnectChimeForJoin = false
        _hasJoinedLiveCall.value = false
        _enterWhenReady.value = false
        prewarmJob?.cancel()
        prewarmJob = null
        prewarmedRoomName = null
        if (prewarmDeafened) {
            prewarmDeafened = false
            audioEngine.setDeafened(false)
        }
        presenceHeartbeatJob?.cancel()
        presenceHeartbeatJob = null
        roomTypingClearJob?.cancel()
        roomTypingClearJob = null
        roomJoinJob?.cancel()
        roomJoinJob = null
        jitsiBridge.broadcastSpeakingState(currentUserId, false)
        audioEngine.setVoiceConferenceActive(false)
        audioEngine.stopMicMonitor()
        audioEngine.stopActiveMediaPlayer()

        viewModelScope.launch {
            val res = withContext(NonCancellable) {
                try {
                    profileRepo.updateActivityPresence(UserProfile.PRESENCE_ONLINE)
                } catch (_: Exception) {
                }
                try {
                    roomRepo.setRoomTyping(roomId, "", false)
                } catch (_: Exception) {
                }
                try {
                    roomRepo.clearRoomPresence(roomId)
                } catch (_: Exception) {
                }
                roomRepo.leaveRoom(roomId, forceOverride = isSafetyAdmin)
            }
            val errMsg = res.exceptionOrNull()?.message.orEmpty()
            val blockedBySeatLock = res.isFailure && !isSafetyAdmin &&
                errMsg.contains("locked on Seat", ignoreCase = true)
            if (blockedBySeatLock) {
                isExitingRoom = false
                _hasJoinedLiveCall.value = wasJoinedLive
                showError(errMsg.ifBlank { "Cannot leave room while locked on seat." })
                return@launch
            }
            if (res.isSuccess) {
                leaveRoomCompleted = true
                appContext?.let {
                    VdaaVoiceCallService.clearPersistedActiveRoom(it, expectedRoomId = roomId)
                }
            }
            clearSessionActivityState()
            audioEngine.resetAudioRouting()
            audioRouteActive = false
            jitsiBridge.leaveConference()
            onLeft()
        }
    }

    // --- COLLABORATIVE YOUTUBE SONG QUEUE ACTIONS ---
    fun suggestYouTubeSong(result: YouTubeSearchResult) {
        val room = (roomState.value as? UiState.Success)?.data ?: return
        if (!room.youtubeEnabled) {
            showError("YouTube stage is disabled in this room.")
            return
        }
        val requesterName = myProfile.value?.publicPersonaName?.ifBlank { "Listener" } ?: "Listener"
        val autoApprove = canControlYouTubePlayback(room)
        viewModelScope.launch {
            roomRepo.requestYouTubeSong(
                roomId = room.id,
                videoId = result.videoId,
                title = result.title,
                channelTitle = result.channelTitle,
                thumbnailUrl = result.thumbnailUrl,
                requesterName = requesterName,
                autoApprove = autoApprove
            )
                .onSuccess { showInfo("Added \"${result.title.take(36)}\" to room song queue") }
                .onFailure { showError(it.message ?: "Could not add song to queue") }
        }
    }

    fun suggestYouTubeByLink(rawInput: String, onDone: (Boolean) -> Unit = {}) {
        val room = (roomState.value as? UiState.Success)?.data
        if (room == null || !room.youtubeEnabled) {
            onDone(false)
            return
        }
        val requesterName = myProfile.value?.publicPersonaName?.ifBlank { "Listener" } ?: "Listener"
        val autoApprove = canControlYouTubePlayback(room)
        viewModelScope.launch {
            _isResolvingYouTubeLink.value = true
            val resolved = YouTubeRoomService.resolveVideoByUrlOrId(rawInput)
            val result = resolved.getOrNull()
            if (result == null) {
                _isResolvingYouTubeLink.value = false
                showError(resolved.exceptionOrNull()?.message ?: "Invalid YouTube video link.")
                onDone(false)
                return@launch
            }
            val addRes = roomRepo.requestYouTubeSong(
                roomId = room.id,
                videoId = result.videoId,
                title = result.title,
                channelTitle = result.channelTitle,
                thumbnailUrl = result.thumbnailUrl,
                requesterName = requesterName,
                autoApprove = autoApprove
            )
            _isResolvingYouTubeLink.value = false
            addRes
                .onSuccess {
                    showInfo("Suggested \"${result.title.take(36)}\" to song queue")
                    onDone(true)
                }
                .onFailure {
                    showError(it.message ?: "Could not suggest song")
                    onDone(false)
                }
        }
    }

    fun toggleYouTubeQueueUpvote(itemId: String) {
        viewModelScope.launch {
            roomRepo.toggleYouTubeQueueUpvote(roomId, itemId)
                .onFailure { showError(it.message ?: "Could not update upvote") }
        }
    }

    fun approveYouTubeQueueItem(itemId: String) {
        val room = (roomState.value as? UiState.Success)?.data ?: return
        if (!canControlYouTubePlayback(room)) {
            showError("Seat #1 Host/Admin can approve queued songs.")
            return
        }
        viewModelScope.launch {
            roomRepo.updateYouTubeQueueStatus(roomId, itemId, RoomYouTubeQueueItem.STATUS_APPROVED)
                .onSuccess { showInfo("Song approved in queue") }
                .onFailure { showError(it.message ?: "Could not approve song") }
        }
    }

    fun playYouTubeQueueItem(item: RoomYouTubeQueueItem) {
        val room = (roomState.value as? UiState.Success)?.data ?: return
        if (!canControlYouTubePlayback(room)) {
            showError("Sit on Seat #1 (Host/Admin) to play queued songs.")
            return
        }
        playYouTubeSearchResult(
            YouTubeSearchResult(
                videoId = item.videoId,
                title = item.title,
                channelTitle = item.channelTitle,
                thumbnailUrl = item.thumbnailUrl,
                durationText = ""
            )
        )
        viewModelScope.launch {
            roomRepo.updateYouTubeQueueStatus(roomId, item.id, RoomYouTubeQueueItem.STATUS_PLAYED)
        }
    }

    fun playNextQueuedYouTubeSong(autoTriggered: Boolean = false) {
        val room = (roomState.value as? UiState.Success)?.data ?: return
        if (autoTriggered && queueAutoPlayStoppedManually) return
        if (!canControlYouTubePlayback(room)) {
            if (!autoTriggered) {
                showError("Sit on Seat #1 (Host/Admin) to skip to the next queued song.")
            }
            return
        }
        val playbackKey = "${room.youtubeVideoId}_${room.youtubeUpdatedAtEpochMs}"
        if (autoTriggered && playbackKey == lastAutoAdvanceKey) {
            return
        }
        val nextItem = selectNextYouTubeQueueItem(
            queue = youtubeQueueState.value,
            currentVideoId = room.youtubeVideoId
        )
        if (nextItem == null) {
            if (!autoTriggered) {
                showInfo("Song queue is empty — add songs in the Queue sheet.")
            }
            return
        }
        lastAutoAdvanceKey = playbackKey
        queueAutoPlayStoppedManually = false
        playYouTubeQueueItem(nextItem)
        val prefix = if (autoTriggered) "Auto-playing next" else "Playing next"
        showInfo("$prefix: ${nextItem.title.take(42)}")
    }

    fun removeYouTubeQueueItem(itemId: String) {
        viewModelScope.launch {
            roomRepo.removeYouTubeQueueItem(roomId, itemId)
                .onFailure { showError(it.message ?: "Could not remove queued song") }
        }
    }

    // --- RAISE-HAND SEAT WAITLIST ACTIONS ---
    fun toggleRaiseHand() {
        val alreadyRaised = handRaisesState.value.any { it.userId == currentUserId }
        viewModelScope.launch {
            if (alreadyRaised) {
                roomRepo.lowerHand(roomId, currentUserId)
                    .onSuccess { showInfo("Hand lowered") }
            } else {
                val prof = myProfile.value
                roomRepo.raiseHand(
                    roomId = roomId,
                    displayName = prof?.publicPersonaName?.ifBlank { "Listener" } ?: "Listener",
                    level = prof?.level ?: 1L
                )
                    .onSuccess { showInfo("✋ Hand raised — Host can invite you to a seat") }
                    .onFailure { showError(it.message ?: "Could not raise hand") }
            }
        }
    }

    fun dismissHandRaise(targetUid: String) {
        viewModelScope.launch {
            roomRepo.lowerHand(roomId, targetUid)
        }
    }

    // --- LOCAL SCHEDULED ROOM REMINDERS ---
    fun scheduleRoomReminder(delayMinutes: Long) {
        val ctx = appContext ?: return
        val room = (roomState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            RoomReminderScheduler.scheduleReminder(
                context = ctx,
                roomId = room.id,
                roomTitle = room.title,
                roomCode = room.roomCode,
                delayMinutes = delayMinutes
            )
            val label = if (delayMinutes >= 60L) "${delayMinutes / 60L}h" else "${delayMinutes}m"
            showInfo("⏰ Reminder set for ${room.title.take(28)} in $label")
        }
    }

    fun cancelRoomReminder() {
        val ctx = appContext ?: return
        viewModelScope.launch {
            RoomReminderScheduler.cancelReminder(ctx, roomId)
            showInfo("Room reminder cancelled")
        }
    }

    // --- PHASE 4: CASCADING VOICE ROUTING & EPOCH FAILOVER ---
    fun resolveAndConnectCascadingVoice(room: VoiceRoom, displayName: String, startMuted: Boolean) {
        val failoverCfg = RemoteConfigManager.config.value.toVoiceFailoverConfig()
        val roomProvider = VoiceProviderType.fromWire(room.voiceProvider)
        val target = failoverController.resolveTargetProvider(
            config = failoverCfg,
            roomLockedProvider = roomProvider,
            roomEpoch = room.voiceProviderEpoch
        )
        if (target == VoiceProviderType.JITSI || failoverCfg.voiceTokenEndpoint.isBlank()) {
            liveKitAdapter.disconnect()
            agoraAdapter.disconnect()
            _activeWebRtcCredentials.value = null
            failoverController.markConnected(VoiceProviderType.JITSI, room.voiceProviderEpoch)
            return
        }
        viewModelScope.launch {
            val channelId = room.voiceChannelId.ifBlank { "vdaa-room-${room.roomCode.lowercase()}" }
            val result = VoiceTokenFetcher.fetchVoiceCredentials(
                endpointUrl = failoverCfg.voiceTokenEndpoint,
                roomId = room.id,
                channelId = channelId,
                displayName = displayName,
                role = if (room.ownerId == currentUserId) "owner" else "speaker",
                preferredProvider = target,
                excludeProviders = failoverController.failedProvidersInSession.value
            )
            when (result) {
                is VoiceTokenFetchResult.Success -> {
                    val creds = result.credentials
                    if (creds.provider == VoiceProviderType.JITSI) {
                        liveKitAdapter.disconnect()
                        agoraAdapter.disconnect()
                        _activeWebRtcCredentials.value = null
                        failoverController.markConnected(VoiceProviderType.JITSI, room.voiceProviderEpoch)
                    } else {
                        val adapter = adapterForProvider(creds.provider)
                        if (adapter != null) {
                            _activeWebRtcCredentials.value = creds
                            adapter.connect(creds, displayName, startMuted)
                            failoverController.armConnectWatchdog(
                                scope = viewModelScope,
                                attemptingProvider = creds.provider,
                                config = failoverCfg,
                                isConnectedCheck = { adapter.state.value.phase == VoiceSessionPhase.CONNECTED },
                                onFailoverToNext = { nextProvider, reason ->
                                    handleCascadingFailover(room, nextProvider, reason, displayName, startMuted)
                                }
                            )
                        }
                    }
                }
                is VoiceTokenFetchResult.QuotaOrOutageFailure -> {
                    val next = result.suggestedFallback ?: failoverController.recordFailureAndAdvance(
                        failedProvider = target,
                        config = failoverCfg,
                        reason = result.message
                    )
                    handleCascadingFailover(room, next, result.message, displayName, startMuted)
                }
                is VoiceTokenFetchResult.AuthOrConfigFailure -> {
                    liveKitAdapter.disconnect()
                    agoraAdapter.disconnect()
                    _activeWebRtcCredentials.value = null
                    failoverController.markConnected(VoiceProviderType.JITSI, room.voiceProviderEpoch)
                }
            }
        }
    }

    private fun handleCascadingFailover(
        room: VoiceRoom,
        nextProvider: VoiceProviderType,
        reason: String,
        displayName: String,
        startMuted: Boolean
    ) {
        liveKitAdapter.disconnect()
        agoraAdapter.disconnect()
        _activeWebRtcCredentials.value = null
        val canLockRoom = isSafetyAdmin || room.ownerId == currentUserId || room.isEffectiveRoomAdmin(currentUserId)
        if (canLockRoom) {
            viewModelScope.launch {
                roomRepo.updateRoomVoiceProvider(
                    roomId = room.id,
                    nextProvider = nextProvider.wireValue,
                    expectedEpoch = room.voiceProviderEpoch,
                    channelId = room.voiceChannelId.ifBlank { "vdaa-room-${room.roomCode.lowercase()}" }
                )
            }
        }
        showInfo("Voice failover → ${nextProvider.displayLabel}")
        Log.w(TAG, "Cascading voice failover to ${nextProvider.wireValue}: $reason")
        if (nextProvider != VoiceProviderType.JITSI) {
            resolveAndConnectCascadingVoice(room.copy(voiceProvider = nextProvider.wireValue), displayName, startMuted)
        }
    }

    override fun onCleared() {
        super.onCleared()
        failoverController.disarmWatchdog()
        liveKitAdapter.disconnect()
        agoraAdapter.disconnect()
        onScreenDisposed()
    }

    // --- VELVET SOFA LOUNGE, COUPLE SANCTUARY & NO-DUAL-CHEMISTRY ACTIONS ---
    private fun resolveActiveLoungePairUids(room: VoiceRoom): List<String> {
        val seats = (displaySeatsState.value as? UiState.Success)?.data.orEmpty()
            .filter { it.occupied && it.occupantId.isNotBlank() }
        val seatedOthers = seats.map { it.occupantId }.filter { it != currentUserId }
        val otherFromMembers = room.memberUids.filter { it.isNotBlank() && it != currentUserId }
        val secondUid = seatedOthers.firstOrNull()
            ?: room.chemistryPartnerUids.firstOrNull { it != currentUserId }
            ?: otherFromMembers.firstOrNull()
        return listOfNotNull(currentUserId, secondUid).distinct().take(2)
    }

    fun setMoodLighting(lightingId: String, label: String) {
        viewModelScope.launch {
            roomRepo.updateVelvetLoungeAtmosphere(roomId, moodLightingId = lightingId)
                .onSuccess { showInfo("Mood lighting set to $label") }
                .onFailure { showError(it.message ?: "Could not update mood lighting") }
        }
    }

    fun setSofaColor(sofaColorId: String, label: String) {
        viewModelScope.launch {
            roomRepo.updateVelvetLoungeAtmosphere(roomId, sofaColorId = sofaColorId)
                .onSuccess { showInfo("Sofa style updated to $label") }
                .onFailure { showError(it.message ?: "Could not update sofa color") }
        }
    }

    fun dismissShieldOverrideDialog() {
        _pendingShieldOverrideAction.value = null
    }

    fun confirmShieldOffAndRun() {
        val action = _pendingShieldOverrideAction.value ?: return
        _pendingShieldOverrideAction.value = null
        val prof = myProfile.value
        val bond = activeBond.value
        viewModelScope.launch {
            if (prof != null) {
                val label = when (action) {
                    "whisper" -> "Whisper Mode"
                    "blindfold" -> "Blindfold Flirt"
                    "spicy_card" -> "Spicy Truth/Dare Card"
                    else -> "Flirty Lounge Mode"
                }
                socialRepo.recordBondShieldOff(bond, prof, roomId, label)
            }
            when (action) {
                "whisper" -> toggleWhisperMode(bypassBondShield = true)
                "blindfold" -> toggleBlindfoldFlirt(bypassBondShield = true)
                "spicy_card" -> triggerOrAgreeSpicyCard(bypassBondShield = true)
            }
        }
    }

    fun triggerOrAgreeSpicyCard(bypassBondShield: Boolean = false) {
        val room = (roomState.value as? UiState.Success)?.data ?: return
        val prof = myProfile.value
        val existingCard = room.spicyCardState
        val isJoiningExisting = existingCard != null && existingCard.active &&
            currentUserId !in existingCard.agreedUids && existingCard.agreedUids.size < 2

        val isBlockedByBond = VelvetLoungeEngine.isFlirtyGameBlockedByBond(
            profile = prof,
            room = room,
            shieldOverrideAccepted = bypassBondShield
        )
        if (!isJoiningExisting && isBlockedByBond) {
            _pendingShieldOverrideAction.value = "spicy_card"
            return
        }

        val isMidnight = VelvetLoungeEngine.getMidnightMysteryStatus().isLiveNow
        val cardPrompt = VelvetLoungeEngine.pickSpicyCard(
            preferMidnightExclusive = isMidnight,
            excludeIds = listOfNotNull(existingCard?.cardId)
        )
        viewModelScope.launch {
            roomRepo.triggerOrAgreeSpicyCard(
                roomId = roomId,
                promptText = cardPrompt.promptText,
                cardType = cardPrompt.type,
                isMidnightExclusive = cardPrompt.isMidnightExclusive
            ).onSuccess { resultCard ->
                profileRepo.recordFlirtOrLoungeActivity(incrementFlirt = !room.isCoupleSanctuary)
                if (resultCard.isRevealed) {
                    showInfo("🔥 Both agreed! Spicy Card revealed (+20% Chemistry)")
                    boostChemistry(delta = 20)
                } else {
                    showInfo("🃏 Spicy Card proposed — waiting for partner's 2/2 agreement")
                }
            }.onFailure { showError(it.message ?: "Could not draw Spicy Card") }
        }
    }

    fun dismissSpicyCard() {
        viewModelScope.launch {
            roomRepo.dismissSpicyCard(roomId)
                .onFailure { showError(it.message ?: "Could not close Spicy Card") }
        }
    }

    fun generateRoleplayPrompt() {
        val picked = VelvetLoungeEngine.pickRoleplayPrompt()
        val formatted = "${picked.duoTitle}: ${picked.scenario}"
        viewModelScope.launch {
            roomRepo.setRoleplayPrompt(roomId, formatted)
                .onSuccess { showInfo("🎭 New Roleplay prompt ready!") }
                .onFailure { showError(it.message ?: "Could not set Roleplay prompt") }
        }
    }

    fun boostChemistry(delta: Int = 20) {
        val room = (roomState.value as? UiState.Success)?.data ?: return
        val prevScore = room.chemistryScore.toInt()
        val nextScore = VelvetLoungeEngine.advanceChemistry(prevScore, delta)
        val pairUids = resolveActiveLoungePairUids(room)
        val unlockVip = nextScore >= 100 && !room.isVipSofaActive()
        viewModelScope.launch {
            roomRepo.updateChemistryMeter(
                roomId = roomId,
                nextScore = nextScore,
                pairUids = pairUids,
                unlockVipSofa = unlockVip
            ).onSuccess {
                if (nextScore >= 100) {
                    _showChemistryFireworks.value = true
                    showInfo("💥 100% Chemistry! 5-Minute Private VIP Sofa unlocked!")
                } else {
                    showInfo("💓 Chemistry +$delta% → $nextScore%")
                }
            }.onFailure { showError(it.message ?: "Could not update chemistry") }
        }
    }

    fun dismissChemistryFireworks() {
        _showChemistryFireworks.value = false
    }

    fun toggleWhisperMode(bypassBondShield: Boolean = false) {
        val room = (roomState.value as? UiState.Success)?.data ?: return
        val nextEnabled = !room.whisperModeEnabled
        val prof = myProfile.value
        if (nextEnabled && VelvetLoungeEngine.isFlirtyGameBlockedByBond(prof, room, bypassBondShield)) {
            _pendingShieldOverrideAction.value = "whisper"
            return
        }
        val pairUids = if (nextEnabled) resolveActiveLoungePairUids(room) else emptyList()
        val otherUid = pairUids.firstOrNull { it != currentUserId }.orEmpty()
        viewModelScope.launch {
            roomRepo.toggleLoungeFlirtyMode(
                roomId = roomId,
                whisperModeEnabled = nextEnabled,
                whisperPairUids = pairUids
            ).onSuccess {
                if (nextEnabled && prof != null) {
                    profileRepo.recordFlirtOrLoungeActivity(incrementFlirt = !room.isCoupleSanctuary)
                    // Rule 18: Single-Sofa Bond Lock alert if bonded user starts 1-on-1 whisper in Lounge with non-partner
                    if (room.isVelvetLounge &&
                        prof.isCommitted() &&
                        prof.bondedPartnerId.isNotBlank() &&
                        otherUid != prof.bondedPartnerId &&
                        otherUid != lastWhisperAlertTargetUid
                    ) {
                        lastWhisperAlertTargetUid = otherUid
                        profileRepo.sendPartnerNotification(
                            targetUid = prof.bondedPartnerId,
                            type = "lounge_whisper_alert",
                            title = "🔒 Single-Sofa Bond Lock Alert",
                            body = "Aapke partner ne lounge mein kisi aur ke saath private interaction shuru kiya hai.",
                            roomId = roomId
                        )
                    }
                    showInfo("🤫 Whisper Mode ON for sofa pair")
                } else {
                    lastWhisperAlertTargetUid = ""
                    showInfo("Whisper Mode OFF")
                }
            }.onFailure { showError(it.message ?: "Could not toggle Whisper Mode") }
        }
    }

    fun toggleBlindfoldFlirt(bypassBondShield: Boolean = false) {
        val room = (roomState.value as? UiState.Success)?.data ?: return
        val nextEnabled = !room.blindfoldFlirtEnabled
        val prof = myProfile.value
        if (nextEnabled && VelvetLoungeEngine.isFlirtyGameBlockedByBond(prof, room, bypassBondShield)) {
            _pendingShieldOverrideAction.value = "blindfold"
            return
        }
        viewModelScope.launch {
            roomRepo.toggleLoungeFlirtyMode(
                roomId = roomId,
                blindfoldFlirtEnabled = nextEnabled
            ).onSuccess {
                if (nextEnabled) {
                    profileRepo.recordFlirtOrLoungeActivity(incrementFlirt = !room.isCoupleSanctuary)
                }
                showInfo(if (nextEnabled) "🎭 Blindfold Flirt ON" else "Blindfold Flirt OFF")
            }.onFailure { showError(it.message ?: "Could not toggle Blindfold Flirt") }
        }
    }

    fun sendBondRequest(targetUid: String, targetName: String) {
        val prof = myProfile.value
        if (prof == null) {
            showError("Please wait for your profile to load before sending a bond request.")
            return
        }
        viewModelScope.launch {
            socialRepo.sendBondRequest(prof, targetUid, targetName)
                .onSuccess { showInfo("💞 Loyal Bond request sent to $targetName!") }
                .onFailure { showError(it.message ?: "Could not send Loyal Bond request") }
        }
    }

    private data class GhostSeatReapInputs(
        val roomUi: UiState<VoiceRoom?>,
        val seatsUi: UiState<List<RoomSeat>>,
        val onlineUids: Set<String>,
        val presenceLoaded: Boolean,
        val nowMs: Long
    )

    companion object {
        private const val TAG = "VoiceRoomVM"
        private const val JITSI_LOG_TAG = "VdaaJitsiDebug"
        private const val CLOCK_SKEW_GRACE_MS = 10_000L
        private const val ROOM_LOCAL_PREFS_NAME = "voktalk_room_local_prefs"

        /**
         * Filters room chat, system activity, and gift activity strictly to events that occurred
         * while this user is actively inside the room session. Any message that existed prior to
         * entry or when the user is outside/exited vanishes completely.
         * Also honors [autoWipeChatMinutes] when > 0 and local device Clear Chat ([localClearEpochMs] / [locallyClearedIds]).
         */
        fun filterSessionMessages(
            allMessages: List<RoomMessage>,
            preExistingMessageIds: Set<String>,
            sessionActive: Boolean,
            sessionEntryEpochMs: Long,
            autoWipeChatMinutes: Long = 0L,
            nowMs: Long = System.currentTimeMillis(),
            localClearEpochMs: Long = 0L,
            locallyClearedIds: Set<String> = emptySet()
        ): List<RoomMessage> {
            if (!sessionActive) return emptyList()
            val entryFloorMs = sessionEntryEpochMs - CLOCK_SKEW_GRACE_MS
            val autoWipeFloorMs = if (autoWipeChatMinutes > 0L) {
                nowMs - (autoWipeChatMinutes * 60_000L)
            } else {
                Long.MIN_VALUE
            }
            val minAllowedTimestampMs = maxOf(entryFloorMs, autoWipeFloorMs)
            return allMessages.filter { msg ->
                if (msg.id.isNotBlank() && (msg.id in preExistingMessageIds || msg.id in locallyClearedIds)) {
                    false
                } else {
                    val createdMs = msg.createdAt?.toDate()?.time
                    val passesSession = createdMs == null || createdMs >= minAllowedTimestampMs
                    val passesLocalClear = localClearEpochMs <= 0L || createdMs == null || createdMs > localClearEpochMs
                    passesSession && passesLocalClear
                }
            }
        }

        internal fun selectNextYouTubeQueueItem(
            queue: List<RoomYouTubeQueueItem>,
            currentVideoId: String
        ): RoomYouTubeQueueItem? {
            val sorted = RoomYouTubeQueueItem.sortQueue(queue)
            if (sorted.isEmpty()) return null
            val cleanCurrent = currentVideoId.trim()
            return sorted.firstOrNull { it.videoId.trim() != cleanCurrent } ?: sorted.first()
        }
    }
}

data class GiftEffectEvent(
    val id: String,
    val gift: GiftItem,
    val senderName: String,
    val recipientName: String
)
