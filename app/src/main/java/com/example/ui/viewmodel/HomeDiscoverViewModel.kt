package com.example.ui.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.audio.VoiceAudioEngine
import com.example.data.auth.AuthManager
import com.example.data.firebase.UiState
import com.example.data.firebase.unwrapFirestoreMessage
import com.example.data.games.MidnightMysteryStatus
import com.example.data.games.VelvetLoungeEngine
import com.example.data.model.DailyCheckInOutcome
import com.example.data.model.DailyMissionCatalog
import com.example.data.model.DailyMissionProgress
import com.example.data.model.DevicePolicyResult
import com.example.data.model.PlatformAd
import com.example.data.model.PlatformSettings
import com.example.data.model.UserProfile
import com.example.data.model.VdaaNotification
import com.example.data.model.VoiceRoom
import com.example.data.repository.ProfileWalletRepository
import com.example.data.repository.RoomAccountBannedException
import com.example.data.repository.RoomRepository
import com.example.data.security.DeviceIntegrityGuard
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class HomeDiscoverViewModel(
    private val profileRepo: ProfileWalletRepository,
    private val roomRepo: RoomRepository,
    private val currentUserId: String,
    private val audioEngine: VoiceAudioEngine? = null,
    private val deviceIdHash: String = "",
    private val appContext: Context? = null
) : ViewModel() {

    private val _selectedCategory = MutableStateFlow("All")
    val selectedCategory: StateFlow<String> = _selectedCategory.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _isClaimingDailyExp = MutableStateFlow(false)
    val isClaimingDailyExp: StateFlow<Boolean> = _isClaimingDailyExp.asStateFlow()

    private val _dailyCelebrationOutcome = MutableStateFlow<DailyCheckInOutcome?>(null)
    val dailyCelebrationOutcome: StateFlow<DailyCheckInOutcome?> = _dailyCelebrationOutcome.asStateFlow()

    private val _isSavingOnboarding = MutableStateFlow(false)
    val isSavingOnboarding: StateFlow<Boolean> = _isSavingOnboarding.asStateFlow()

    private val _onboardingError = MutableStateFlow<String?>(null)
    val onboardingError: StateFlow<String?> = _onboardingError.asStateFlow()

    private val _claimingMissionId = MutableStateFlow<String?>(null)
    val claimingMissionId: StateFlow<String?> = _claimingMissionId.asStateFlow()

    private val _missionClaimFeedback = MutableStateFlow<Pair<String, Boolean>?>(null)
    val missionClaimFeedback: StateFlow<Pair<String, Boolean>?> = _missionClaimFeedback.asStateFlow()

    private val _dailyMissionsRetryTrigger = MutableStateFlow(0)
    private val _roomsRetryTrigger = MutableStateFlow(0)
    private val _devicePolicyResult = MutableStateFlow<DevicePolicyResult?>(null)
    val devicePolicyResult: StateFlow<DevicePolicyResult?> = _devicePolicyResult.asStateFlow()

    private val _midnightMysteryStatus = MutableStateFlow(VelvetLoungeEngine.getMidnightMysteryStatus())
    val midnightMysteryStatus: StateFlow<MidnightMysteryStatus> = _midnightMysteryStatus.asStateFlow()

    val isSafetyAdmin: Boolean = profileRepo.isCurrentUserSafetyAdmin()
    val hasAllNormalUserFeatures: Boolean = profileRepo.isCurrentUserNormalFeatureTester()

    val dailyMissionsState: StateFlow<UiState<DailyMissionProgress>> = _dailyMissionsRetryTrigger
        .flatMapLatest {
            profileRepo.observeTodayDailyMissions(currentUserId)
                .map<DailyMissionProgress, UiState<DailyMissionProgress>> { UiState.Success(it) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    Log.w(TAG, "Daily missions error", firestoreError ?: error)
                    emit(UiState.Error(error.unwrapFirestoreMessage("Failed to load daily missions")))
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val myProfile: StateFlow<UiState<UserProfile?>> = profileRepo.observeMyProfile(currentUserId)
        .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            Log.w(TAG, "Profile error", firestoreError ?: error)
            emit(UiState.Error(error.unwrapFirestoreMessage("Failed to load profile")))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val platformSettings: StateFlow<PlatformSettings> = profileRepo.observePlatformSettings()
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(PlatformSettings())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), PlatformSettings())

    val activeAds: StateFlow<List<PlatformAd>> = profileRepo.observeActivePlatformAds()
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val notifications: StateFlow<List<VdaaNotification>> = profileRepo.observeNotifications(currentUserId)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val unreadNotificationCount: StateFlow<Int> = notifications
        .map { list -> list.count { !it.read } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), 0)

    private val rawPublicRooms: StateFlow<UiState<List<VoiceRoom>>> = _roomsRetryTrigger
        .flatMapLatest {
            (
                if (isSafetyAdmin) {
                    roomRepo.observeAllLiveRoomsForAdmin()
                } else {
                    combine(
                        roomRepo.observePublicRooms(),
                        roomRepo.observeMyRooms(currentUserId).catch { emit(emptyList()) }
                    ) { publicRooms, myRooms ->
                        (myRooms + publicRooms)
                            .distinctBy { it.id }
                            .filter { (it.status == "active" || it.status == "locked") && !it.isLoungeOrSanctuary }
                            .sortedWith(compareByDescending<VoiceRoom> { it.isGlobalRoom }.thenByDescending { it.memberCount })
                    }
                }
                )
                .map<List<VoiceRoom>, UiState<List<VoiceRoom>>> { UiState.Success(it) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    Log.w(TAG, "Public rooms error", firestoreError ?: error)
                    emit(UiState.Error(error.unwrapFirestoreMessage("Failed to load rooms")))
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private val blockedUserIds: StateFlow<Set<String>> = profileRepo.observeBlockedUserIds(currentUserId)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(emptySet())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptySet())

    val filteredRooms: StateFlow<UiState<List<VoiceRoom>>> = combine(
        rawPublicRooms,
        _selectedCategory,
        _searchQuery,
        blockedUserIds
    ) { state, category, query, blockedIds ->
        when (state) {
            is UiState.Loading -> UiState.Loading
            is UiState.Error -> state
            is UiState.Success -> {
                val q = query.trim().lowercase()
                val filtered = state.data.filter { room ->
                    val notBlocked = isSafetyAdmin || room.ownerId !in blockedIds
                    val catOk = category == "All" || room.category.equals(category, ignoreCase = true)
                    val queryOk = q.isEmpty() ||
                        room.title.lowercase().contains(q) ||
                        room.roomCode.lowercase().contains(q) ||
                        room.ownerUsername.lowercase().contains(q)
                    notBlocked && catOk && queryOk && !room.isLoungeOrSanctuary
                }.sortedWith(compareByDescending<VoiceRoom> { it.isGlobalRoom }.thenByDescending { it.memberCount })
                UiState.Success(filtered)
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private val isEmulatorEnvironment: Boolean = DeviceIntegrityGuard.isEmulator()
    private var emulatorGuestRotated = false

    val isRoomBanned: StateFlow<Boolean> = combine(myProfile, _devicePolicyResult) { profileState, policy ->
        if (isSafetyAdmin || isEmulatorEnvironment) return@combine false
        val profileBanned = (profileState as? UiState.Success)?.data?.roomBanned == true
        profileBanned || (policy?.roomBanned == true)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val myActiveOwnedRoom: StateFlow<VoiceRoom?> = rawPublicRooms
        .map { state ->
            (state as? UiState.Success)?.data?.firstOrNull {
                it.ownerId == currentUserId && (it.status == "active" || it.status == "locked")
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    init {
        viewModelScope.launch {
            profileRepo.ensureUserBootstrapped(expectedUid = currentUserId)
                .onSuccess { profile ->
                    val isGuestOnEmulator = isEmulatorEnvironment &&
                        !isSafetyAdmin &&
                        !emulatorGuestRotated &&
                        appContext != null &&
                        AuthManager.isGuestUser(Firebase.auth.currentUser)
                    val isServerBanned = profile.roomBanned ||
                        (isGuestOnEmulator && profileRepo.isCurrentUserServerRoomBanned(deviceIdHash))
                    if (isGuestOnEmulator && isServerBanned) {
                        emulatorGuestRotated = true
                        AuthManager.rotateBannedEmulatorGuest(appContext)
                        return@launch
                    }
                }
                .onFailure { err ->
                    val currentUid = runCatching { Firebase.auth.currentUser?.uid }.getOrNull()
                    if (currentUid == currentUserId) {
                        _actionMessage.value = err.message ?: "Could not initialize profile"
                    }
                }
            profileRepo.updateActivityPresence(UserProfile.PRESENCE_ONLINE)
            if (!isEmulatorEnvironment && deviceIdHash.isNotBlank()) {
                profileRepo.registerDeviceAndEnforceMultiAccountPolicy(deviceIdHash)
                    .onSuccess { policy ->
                        _devicePolicyResult.value = policy
                        if (policy.roomBanned && !isSafetyAdmin) {
                            _actionMessage.value = policy.banReason.ifBlank {
                                "This account is restricted from creating or joining rooms because more than 3 accounts were used on this device."
                            }
                        }
                    }
            }
        }
        viewModelScope.launch {
            while (true) {
                delay(15_000L)
                _midnightMysteryStatus.value = VelvetLoungeEngine.getMidnightMysteryStatus()
            }
        }
    }

    fun findLoadedRoom(roomId: String): VoiceRoom? {
        val cleanId = roomId.trim()
        if (cleanId.isEmpty()) return null
        return (rawPublicRooms.value as? UiState.Success)?.data?.firstOrNull { it.id == cleanId }
            ?: myActiveOwnedRoom.value?.takeIf { it.id == cleanId }
    }

    fun findLoadedRoomByCode(code: String): VoiceRoom? {
        val cleanCode = code.trim()
        if (cleanCode.isEmpty()) return null
        return (rawPublicRooms.value as? UiState.Success)?.data
            ?.firstOrNull { it.roomCode.equals(cleanCode, ignoreCase = true) }
            ?: myActiveOwnedRoom.value?.takeIf { it.roomCode.equals(cleanCode, ignoreCase = true) }
    }

    fun selectCategory(category: String) {
        _selectedCategory.value = category
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun clearMessage() {
        _actionMessage.value = null
    }

    fun markNotificationRead(notifId: String) {
        viewModelScope.launch {
            profileRepo.markNotificationRead(currentUserId, notifId)
        }
    }

    fun markAllNotificationsRead() {
        viewModelScope.launch {
            profileRepo.markAllNotificationsRead(currentUserId)
                .onSuccess { _actionMessage.value = "All notifications marked read" }
                .onFailure { _actionMessage.value = it.message ?: "Could not mark notifications" }
        }
    }

    fun completeNameOnboarding(
        displayName: String,
        username: String,
        anonymousMode: Boolean,
        avatarColorIndex: Long
    ) {
        viewModelScope.launch {
            _isSavingOnboarding.value = true
            _onboardingError.value = null
            profileRepo.completeNameOnboarding(displayName, username, anonymousMode, avatarColorIndex)
                .onSuccess {
                    _actionMessage.value = "Welcome to Voktalk, $displayName! Claim your Day 1 Login EXP below."
                }
                .onFailure { err ->
                    _onboardingError.value = err.message ?: "Could not save your name. Please try again."
                }
            _isSavingOnboarding.value = false
        }
    }

    fun dismissDailyCelebration() {
        _dailyCelebrationOutcome.value = null
    }

    fun claimDailyLoginReward() {
        if (isSafetyAdmin) return
        viewModelScope.launch {
            _isClaimingDailyExp.value = true
            profileRepo.claimDailyLoginReward()
                .onSuccess { outcome ->
                    _dailyCelebrationOutcome.value = outcome
                    val coinPart = if (outcome.reward.totalCoins > 0L) " + ${outcome.reward.totalCoins} Coins" else ""
                    val lvlPart = if (outcome.leveledUp) " • Level Up -> Lv.${outcome.newLevel}!" else " • Lv.${outcome.newLevel}"
                    _actionMessage.value = "Day ${outcome.reward.dayNumber} Claimed! +${outcome.reward.totalXp} XP$coinPart$lvlPart"
                }
                .onFailure { err ->
                    _actionMessage.value = err.message ?: "Could not claim Daily Login EXP"
                }
            _isClaimingDailyExp.value = false
        }
    }

    fun retryDailyMissions() {
        _dailyMissionsRetryTrigger.value += 1
    }

    fun retryRooms() {
        _roomsRetryTrigger.value += 1
    }

    fun clearMissionClaimFeedback() {
        _missionClaimFeedback.value = null
    }

    fun claimDailyMission(missionId: String, dateKey: String? = null) {
        viewModelScope.launch {
            _claimingMissionId.value = missionId
            _missionClaimFeedback.value = null
            profileRepo.claimDailyMissionReward(missionId, dateKeyOverride = dateKey)
                .onSuccess { outcome ->
                    val lvlPart = if (outcome.leveledUp) " · Level Up -> Lv.${outcome.newLevel}!" else " · Lv.${outcome.newLevel}"
                    val msg = "Mission Claimed! +${outcome.xpAwarded} XP$lvlPart"
                    _missionClaimFeedback.value = msg to false
                    _actionMessage.value = msg
                }
                .onFailure { err ->
                    val msg = err.message ?: "Could not claim mission reward"
                    _missionClaimFeedback.value = msg to true
                    _actionMessage.value = msg
                }
            _claimingMissionId.value = null
        }
    }

    fun claimAllClearBonus(dateKey: String? = null) {
        viewModelScope.launch {
            _claimingMissionId.value = DailyMissionCatalog.ALL_CLEAR_BONUS_ID
            _missionClaimFeedback.value = null
            profileRepo.claimDailyMissionsAllClearBonus(dateKeyOverride = dateKey)
                .onSuccess { outcome ->
                    val lvlPart = if (outcome.leveledUp) " · Level Up -> Lv.${outcome.newLevel}!" else " · Lv.${outcome.newLevel}"
                    val msg = "All-Clear Mastery! +${outcome.xpAwarded} XP & +${outcome.coinsAwarded} Coins$lvlPart"
                    _missionClaimFeedback.value = msg to false
                    _actionMessage.value = msg
                }
                .onFailure { err ->
                    val msg = err.message ?: "Could not claim All-Clear Bonus"
                    _missionClaimFeedback.value = msg to true
                    _actionMessage.value = msg
                }
            _claimingMissionId.value = null
        }
    }

    fun joinRoom(
        roomId: String,
        isStealthMode: Boolean = false,
        playArrivalSound: Boolean = false,
        onEntered: (roomId: String, stealth: Boolean) -> Unit
    ) {
        val profile = (myProfile.value as? UiState.Success)?.data
        if (!isSafetyAdmin && isRoomBanned.value) {
            _actionMessage.value = profile?.roomBanReason?.ifBlank { null }
                ?: "Account restricted from entering rooms: only the 3 oldest accounts on this device are allowed."
            return
        }
        val status = profile?.accountStatus
        if (status == "suspended" && !isSafetyAdmin) {
            _actionMessage.value = "Account suspended by Safety Admin. Check your Profile for details."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val effectiveStealth = isSafetyAdmin && isStealthMode
            if (isSafetyAdmin && playArrivalSound && !effectiveStealth) {
                val cfg = platformSettings.value
                val phrase = cfg.bigBossEntryPhrase.ifBlank { "Attention everyone! Big Boss is coming!" }
                launch { roomRepo.triggerBigBossArrival(roomId, phrase, cfg.bigBossEntryAudioUrl) }
                audioEngine?.playBigBossEntrySound(
                    scope = viewModelScope,
                    customAudioUrl = cfg.bigBossEntryAudioUrl,
                    phrase = phrase,
                    preferLocalUpload = true
                )
            }
            // Open real-time Room Preview Lobby directly without adding the viewer to memberUids
            // until they tap "Join Voice Call" (so empty rooms accurately show 0 Live online).
            onEntered(roomId, effectiveStealth)
            _isBusy.value = false
        }
    }

    fun joinByCode(
        code: String,
        isStealthMode: Boolean = false,
        onFailure: (() -> Unit)? = null,
        onEntered: (roomId: String, stealth: Boolean) -> Unit
    ) {
        val profile = (myProfile.value as? UiState.Success)?.data
        if (!isSafetyAdmin && isRoomBanned.value) {
            onFailure?.invoke()
            _actionMessage.value = profile?.roomBanReason?.ifBlank { null }
                ?: "Account restricted from entering rooms: only the 3 oldest accounts on this device are allowed."
            return
        }
        val status = profile?.accountStatus
        if (status == "suspended" && !isSafetyAdmin) {
            onFailure?.invoke()
            _actionMessage.value = "Account suspended by Safety Admin. Check your Profile for details."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val effectiveStealth = isSafetyAdmin && isStealthMode
            roomRepo.joinRoomByCode(
                code = code,
                isAdminBypass = isSafetyAdmin,
                isStealthMode = effectiveStealth
            )
                .onSuccess { roomId ->
                    if (!effectiveStealth) {
                        launch { profileRepo.recordDailyMissionAction("roomsJoined") }
                    }
                    onEntered(roomId, effectiveStealth)
                }
                .onFailure {
                    onFailure?.invoke()
                    handleRoomBanOrError(it, "Room code not found")
                }
            _isBusy.value = false
        }
    }

    fun createRoom(
        title: String,
        description: String,
        category: String,
        visibility: String,
        backgroundThemeId: String = "midnight_obsidian",
        onCreated: (String) -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val cached = (myProfile.value as? UiState.Success)?.data
            val profile = profileRepo.resolveOrFallbackProfile(cached)
            if (profile == null) {
                _actionMessage.value = "Please sign in with Google to create a room."
                _isBusy.value = false
                return@launch
            }
            if (!isSafetyAdmin && !isEmulatorEnvironment && (profile.roomBanned || isRoomBanned.value)) {
                _actionMessage.value = profile.roomBanReason.ifBlank {
                    "Account restricted from creating rooms: only the 3 oldest accounts on this device are allowed."
                }
                _isBusy.value = false
                return@launch
            }
            if (!isSafetyAdmin && (profile.accountStatus == "suspended" || profile.accountStatus == "restricted")) {
                _actionMessage.value = "Account ${profile.accountStatus}: creating rooms is currently disabled."
                _isBusy.value = false
                return@launch
            }
            roomRepo.createRoom(
                owner = profile,
                title = title,
                description = description,
                category = category,
                visibility = visibility,
                backgroundThemeId = backgroundThemeId,
                minLevelRequired = platformSettings.value.roomCreationMinLevel,
                isSafetyAdminBypass = isSafetyAdmin,
                bypassMinLevelCheck = hasAllNormalUserFeatures,
                deviceIdHash = deviceIdHash
            )
                .onSuccess { roomId ->
                    profileRepo.awardXp(80L)
                    onCreated(roomId)
                }
                .onFailure { handleRoomBanOrError(it, "Could not create room") }
            _isBusy.value = false
        }
    }

    fun openVelvetSofaLounge(
        bypassCommittedWarning: Boolean = false,
        onCommittedWarning: () -> Unit = {},
        onEntered: (roomId: String, stealth: Boolean) -> Unit
    ) {
        val profile = (myProfile.value as? UiState.Success)?.data
        if (!isSafetyAdmin && isRoomBanned.value) {
            _actionMessage.value = profile?.roomBanReason?.ifBlank { null }
                ?: "Account restricted from entering rooms: only the 3 oldest accounts on this device are allowed."
            return
        }
        if (profile != null && profile.isCommitted() && !bypassCommittedWarning && !isSafetyAdmin) {
            onCommittedWarning()
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val resolvedProfile = profileRepo.resolveOrFallbackProfile(profile)
            if (resolvedProfile == null) {
                _actionMessage.value = "Please sign in with Google first."
                _isBusy.value = false
                return@launch
            }
            roomRepo.createOrOpenVelvetLoungeRoom(
                owner = resolvedProfile,
                isSafetyAdminBypass = isSafetyAdmin,
                deviceIdHash = deviceIdHash
            ).onSuccess { roomId ->
                if (resolvedProfile.isCommitted() && resolvedProfile.bondedPartnerId.isNotBlank()) {
                    launch {
                        profileRepo.sendPartnerNotification(
                            targetUid = resolvedProfile.bondedPartnerId,
                            type = "lounge_entry_alert",
                            title = "⚠️ Velvet Lounge Entry Alert",
                            body = "${resolvedProfile.publicPersonaName} entered ValTalk — Velvet Sofa Lounge.",
                            roomId = roomId
                        )
                    }
                }
                launch { profileRepo.recordFlirtOrLoungeActivity(incrementLounge = true) }
                onEntered(roomId, false)
            }.onFailure { err ->
                handleRoomBanOrError(err, "Could not open Velvet Sofa Lounge")
            }
            _isBusy.value = false
        }
    }

    fun openCoupleSanctuary(onEntered: (roomId: String, stealth: Boolean) -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            val profile = profileRepo.resolveOrFallbackProfile((myProfile.value as? UiState.Success)?.data)
            if (profile == null) {
                _actionMessage.value = "Please sign in with Google first."
                _isBusy.value = false
                return@launch
            }
            val partnerId = profile.bondedPartnerId
            val partnerName = profile.bondedPartnerName.ifBlank { "Partner" }
            if (partnerId.isBlank()) {
                _actionMessage.value = "Link with a Loyal Bond partner in your Profile first to unlock Couple Sanctuary."
                _isBusy.value = false
                return@launch
            }
            roomRepo.createOrOpenCoupleSanctuaryRoom(
                owner = profile,
                partnerId = partnerId,
                partnerName = partnerName,
                existingSanctuaryRoomId = profile.sanctuaryRoomId,
                isSafetyAdminBypass = isSafetyAdmin
            ).onSuccess { roomId ->
                onEntered(roomId, false)
            }.onFailure { err ->
                handleRoomBanOrError(err, "Could not open Couple Sanctuary")
            }
            _isBusy.value = false
        }
    }

    private suspend fun handleRoomBanOrError(err: Throwable, fallbackMessage: String) {
        if (err is RoomAccountBannedException &&
            isEmulatorEnvironment &&
            !isSafetyAdmin &&
            !emulatorGuestRotated &&
            appContext != null &&
            AuthManager.isGuestUser(Firebase.auth.currentUser)
        ) {
            emulatorGuestRotated = true
            val rotated = AuthManager.rotateBannedEmulatorGuest(appContext)
            _actionMessage.value = if (rotated.isSuccess) {
                "Refreshed clean emulator guest session — please tap again."
            } else {
                err.message ?: fallbackMessage
            }
        } else {
            _actionMessage.value = err.message ?: fallbackMessage
        }
    }

    fun updateMyPresence(presence: String) {
        viewModelScope.launch {
            profileRepo.updateActivityPresence(presence)
        }
    }

    private companion object {
        const val TAG = "HomeDiscoverVM"
    }
}
