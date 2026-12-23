package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.audio.CallAudioPreferences
import com.example.data.audio.CallPreferencesStore
import com.example.data.audio.VdaaWebRtcAudioManager
import com.example.data.audio.VoiceAudioEngine
import com.example.data.auth.AuthManager
import com.example.data.firebase.UiState
import com.example.data.firebase.unwrapFirestoreMessage
import com.example.data.jitsi.JitsiConfigStore
import com.example.data.jitsi.JitsiServerConfig
import com.example.data.model.AuditLog
import com.example.data.model.DailyCheckInOutcome
import com.example.data.model.DailyMissionCatalog
import com.example.data.model.DailyMissionProgress
import com.example.data.model.Friendship
import com.example.data.model.ModerationReport
import com.example.data.model.PartnerBond
import com.example.data.model.PlatformAd
import com.example.data.model.PlatformSettings
import com.example.data.model.RoomSeat
import com.example.data.model.UserProfile
import com.example.data.model.VoiceRoom
import com.example.data.model.WalletAccount
import com.example.data.model.WalletTransaction
import com.example.data.repository.ProfileWalletRepository
import com.example.data.repository.RoomRepository
import com.example.data.repository.SocialMatchRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalCoroutinesApi::class)
class ProfileAdminViewModel(
    val currentUserId: String,
    private val profileRepo: ProfileWalletRepository,
    private val roomRepo: RoomRepository,
    private val socialRepo: SocialMatchRepository,
    private val jitsiConfigStore: JitsiConfigStore,
    private val audioEngine: VoiceAudioEngine,
    appContext: Context,
    private val callPrefsStore: CallPreferencesStore = CallPreferencesStore(appContext)
) : ViewModel() {

    private val context = appContext.applicationContext
    val isSafetyAdmin: Boolean = profileRepo.isCurrentUserSafetyAdmin()
    val hasAllNormalUserFeatures: Boolean = profileRepo.isCurrentUserNormalFeatureTester()
    val jitsiConfig: StateFlow<JitsiServerConfig> = jitsiConfigStore.configFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), JitsiServerConfig())
    val callAudioPrefs: StateFlow<CallAudioPreferences> = callPrefsStore.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), CallAudioPreferences())

    private val _feedback = MutableStateFlow<String?>(null)
    val feedback: StateFlow<String?> = _feedback.asStateFlow()

    private val _isClaimingDailyExp = MutableStateFlow(false)
    val isClaimingDailyExp: StateFlow<Boolean> = _isClaimingDailyExp.asStateFlow()

    private val _dailyCelebrationOutcome = MutableStateFlow<DailyCheckInOutcome?>(null)
    val dailyCelebrationOutcome: StateFlow<DailyCheckInOutcome?> = _dailyCelebrationOutcome.asStateFlow()

    private val _localCustomAudioName = MutableStateFlow(VoiceAudioEngine.getLocalCustomEntryAudioName(context))
    val localCustomAudioName: StateFlow<String?> = _localCustomAudioName.asStateFlow()

    private val _claimingMissionId = MutableStateFlow<String?>(null)
    val claimingMissionId: StateFlow<String?> = _claimingMissionId.asStateFlow()

    private val _missionClaimFeedback = MutableStateFlow<Pair<String, Boolean>?>(null)
    val missionClaimFeedback: StateFlow<Pair<String, Boolean>?> = _missionClaimFeedback.asStateFlow()

    private val _isDeletingAccount = MutableStateFlow(false)
    val isDeletingAccount: StateFlow<Boolean> = _isDeletingAccount.asStateFlow()

    private val _deleteAccountError = MutableStateFlow<String?>(null)
    val deleteAccountError: StateFlow<String?> = _deleteAccountError.asStateFlow()

    private val _dailyMissionsRetryTrigger = MutableStateFlow(0)
    private val _ownedRoomsRetryTrigger = MutableStateFlow(0)

    val dailyMissionsState: StateFlow<UiState<DailyMissionProgress>> = _dailyMissionsRetryTrigger
        .flatMapLatest {
            profileRepo.observeTodayDailyMissions(currentUserId)
                .map<DailyMissionProgress, UiState<DailyMissionProgress>> { UiState.Success(it) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    emit(UiState.Error(error.unwrapFirestoreMessage("Failed to load daily missions")))
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val ownedRoomsState: StateFlow<UiState<List<VoiceRoom>>> = _ownedRoomsRetryTrigger
        .flatMapLatest {
            roomRepo.observeOwnedRooms(currentUserId)
                .map<List<VoiceRoom>, UiState<List<VoiceRoom>>> { UiState.Success(it) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    emit(UiState.Error(error.unwrapFirestoreMessage("Failed to load your rooms")))
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val profileState: StateFlow<UiState<UserProfile?>> = profileRepo.observeMyProfile(currentUserId)
        .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(UiState.Error(error.unwrapFirestoreMessage("Failed to load profile")))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val walletState: StateFlow<WalletAccount> = profileRepo.observeWallet(currentUserId)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(WalletAccount(userId = currentUserId))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), WalletAccount(userId = currentUserId))

    val transactionsState: StateFlow<List<WalletTransaction>> = profileRepo.observeWalletTransactions(currentUserId)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val leaderboardState: StateFlow<List<UserProfile>> = profileRepo.observeActiveProfiles()
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val platformSettings: StateFlow<PlatformSettings> = profileRepo.observePlatformSettings()
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(PlatformSettings())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), PlatformSettings())

    private val _optimisticUnfollowOverrides = MutableStateFlow<Map<String, Boolean>>(emptyMap())

    private val rawFriendships: Flow<List<Friendship>> = socialRepo.observeFriendships(currentUserId)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(emptyList())
        }

    val allFriendships: StateFlow<List<Friendship>> = combine(
        rawFriendships,
        _optimisticUnfollowOverrides
    ) { list, overrides ->
        if (overrides.isEmpty()) list
        else list.map { f ->
            val overrideUnfollowed = overrides[f.id] ?: return@map f
            val nextList = if (overrideUnfollowed) {
                (f.unfollowedByUids + currentUserId).distinct()
            } else {
                f.unfollowedByUids.filter { it != currentUserId }
            }
            f.copy(unfollowedByUids = nextList)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val friendshipsCount: StateFlow<Int> = allFriendships
        .map { list -> list.count { it.isFollowingFor(currentUserId) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), 0)

    val followersCount: StateFlow<Int> = allFriendships
        .map { list ->
            list.count { f ->
                val peerId = if (f.user1Id == currentUserId) f.user2Id else f.user1Id
                f.isFollowingFor(peerId)
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), 0)

    val followingCount: StateFlow<Int> = friendshipsCount

    fun unfollowFriend(friendshipId: String, friendName: String) {
        _optimisticUnfollowOverrides.value = _optimisticUnfollowOverrides.value + (friendshipId to true)
        viewModelScope.launch {
            socialRepo.removeFriend(friendshipId)
                .onSuccess {
                    _feedback.value = "Unfollowed $friendName. They remain in your Followers until they unfollow you (max 3 messages in chat)."
                }
                .onFailure {
                    _optimisticUnfollowOverrides.value = _optimisticUnfollowOverrides.value - friendshipId
                    _feedback.value = it.message ?: "Could not unfollow $friendName"
                }
        }
    }

    fun reFollowFriend(friendshipId: String, friendName: String) {
        _optimisticUnfollowOverrides.value = _optimisticUnfollowOverrides.value + (friendshipId to false)
        viewModelScope.launch {
            socialRepo.reFollowFriend(friendshipId)
                .onSuccess {
                    _feedback.value = "You are following $friendName again."
                }
                .onFailure {
                    _optimisticUnfollowOverrides.value = _optimisticUnfollowOverrides.value - friendshipId
                    _feedback.value = it.message ?: "Could not follow $friendName"
                }
        }
    }

    val completedCallsCount: StateFlow<Int> = socialRepo.observeMyCallSessions(currentUserId)
        .map { list -> list.count { it.status == "ended" } }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(0)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), 0)

    val managedUsersForAdmin: StateFlow<List<UserProfile>> = (
        if (isSafetyAdmin) profileRepo.observeAllProfilesForAdmin() else flowOf(emptyList())
        )
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val liveRoomsForAdmin: StateFlow<List<VoiceRoom>> = (
        if (isSafetyAdmin) roomRepo.observeAllLiveRoomsForAdmin() else flowOf(emptyList())
        )
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val allAdsForAdmin: StateFlow<List<PlatformAd>> = (
        if (isSafetyAdmin) profileRepo.observeAllPlatformAdsForAdmin() else flowOf(emptyList())
        )
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val auditLogs: StateFlow<List<AuditLog>> = (
        if (isSafetyAdmin) roomRepo.observeAuditLogs() else flowOf(emptyList())
        )
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val adminReports: StateFlow<List<ModerationReport>> = (
        if (isSafetyAdmin) socialRepo.observeReportsForAdmin() else flowOf(emptyList())
        )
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

    val incomingPendingBond: StateFlow<PartnerBond?> = partnerBonds
        .map { list ->
            list.firstOrNull { it.status == PartnerBond.STATUS_PENDING && it.partnerId == currentUserId }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val outgoingPendingBond: StateFlow<PartnerBond?> = partnerBonds
        .map { list ->
            list.firstOrNull { it.status == PartnerBond.STATUS_PENDING && it.requesterId == currentUserId }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    init {
        viewModelScope.launch {
            combine(partnerBonds, profileState) { bonds, profileUi ->
                bonds to (profileUi as? UiState.Success)?.data
            }.collect { (bonds, prof) ->
                if (prof == null) return@collect
                val activeOrCooling = bonds.firstOrNull {
                    it.status == PartnerBond.STATUS_ACTIVE || it.status == PartnerBond.STATUS_COOLING_OFF
                }
                val latestEnded = bonds.firstOrNull { it.status == PartnerBond.STATUS_ENDED }
                socialRepo.syncMyProfileWithBond(activeOrCooling, latestEnded, prof)
            }
        }
    }

    fun clearFeedback() {
        _feedback.value = null
    }

    fun retryBootstrapProfile() {
        viewModelScope.launch {
            profileRepo.ensureUserBootstrapped()
                .onSuccess { _feedback.value = "Profile ready!" }
                .onFailure { _feedback.value = it.message ?: "Could not initialize profile" }
        }
    }

    fun saveJitsiConfig(serverUrl: String, jwtToken: String, tokenEndpointUrl: String = "") {
        viewModelScope.launch {
            jitsiConfigStore.saveConfig(serverUrl, jwtToken, tokenEndpointUrl)
            _feedback.value = "Jitsi WebRTC server updated"
        }
    }

    fun updateProfile(
        username: String,
        displayName: String,
        bio: String,
        anonymousMode: Boolean,
        avatarColorIndex: Long
    ) {
        viewModelScope.launch {
            profileRepo.updateProfile(username, displayName, bio, anonymousMode, avatarColorIndex)
                .onSuccess { _feedback.value = "Identity updated!" }
                .onFailure { _feedback.value = it.message ?: "Update failed" }
        }
    }

    fun togglePremium(enabled: Boolean) {
        viewModelScope.launch {
            profileRepo.setPremiumMembership(enabled)
                .onSuccess {
                    _feedback.value = if (enabled) {
                        "Premium Protection active! Room owners cannot remove you."
                    } else {
                        "Premium Protection paused."
                    }
                }
                .onFailure { _feedback.value = it.message }
        }
    }

    fun toggleAllowFriendRequests(enabled: Boolean) {
        viewModelScope.launch {
            profileRepo.setAllowFriendRequests(enabled)
                .onSuccess {
                    _feedback.value = if (enabled) {
                        "Friend requests enabled — others can send you requests."
                    } else {
                        "Friend requests disabled — incoming requests are blocked."
                    }
                }
                .onFailure { _feedback.value = it.message ?: "Could not update privacy setting" }
        }
    }

    fun toggleDirectCallDnd(enabled: Boolean) {
        viewModelScope.launch {
            profileRepo.setDirectCallDnd(enabled)
                .onSuccess {
                    _feedback.value = if (enabled) {
                        "Direct Call Do Not Disturb ON — private call rings are paused."
                    } else {
                        "Direct Call Do Not Disturb OFF — friends can call you."
                    }
                }
                .onFailure { _feedback.value = it.message ?: "Could not update Do Not Disturb setting" }
        }
    }

    fun setIncognitoListenerEnabled(enabled: Boolean) {
        viewModelScope.launch {
            callPrefsStore.setIncognitoListenerEnabled(enabled)
            _feedback.value = if (enabled) {
                "Incognito Listener ON — enter rooms silently until you take a seat."
            } else {
                "Incognito Listener OFF — your presence shows normally in rooms."
            }
        }
    }

    fun setCallingSoundEnabled(enabled: Boolean) {
        viewModelScope.launch {
            callPrefsStore.setCallingSoundEnabled(enabled)
            _feedback.value = if (enabled) "Calling sound enabled" else "Calling sound disabled"
        }
    }

    fun setReceivingToneEnabled(enabled: Boolean) {
        viewModelScope.launch {
            callPrefsStore.setReceivingToneEnabled(enabled)
            _feedback.value = if (enabled) "Incoming call tone enabled" else "Incoming call tone disabled"
        }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            callPrefsStore.setNotificationsEnabled(enabled)
            _feedback.value = if (enabled) "Notifications turned ON" else "Notifications turned OFF"
        }
    }

    fun setSoundsEnabled(enabled: Boolean) {
        audioEngine.setAppSoundsEnabled(enabled)
        viewModelScope.launch {
            callPrefsStore.setSoundsEnabled(enabled)
            _feedback.value = if (enabled) "App sounds turned ON" else "App sounds turned OFF"
        }
    }

    fun setNoiseCancellationEnabled(enabled: Boolean) {
        val boostEnabled = callAudioPrefs.value.farFieldVoiceBoostEnabled
        audioEngine.setNoiseCancellationEnabled(enabled)
        VdaaWebRtcAudioManager.updateFieldTrials(
            noiseCancellationEnabled = enabled,
            farFieldVoiceBoostEnabled = boostEnabled
        )
        viewModelScope.launch {
            callPrefsStore.setNoiseCancellationEnabled(enabled)
            _feedback.value = if (enabled) {
                "Noise cancellation enabled for calls & rooms"
            } else {
                "Noise cancellation disabled"
            }
        }
    }

    fun setFarFieldVoiceBoostEnabled(enabled: Boolean) {
        val ncEnabled = callAudioPrefs.value.noiseCancellationEnabled
        audioEngine.setFarFieldVoiceBoostEnabled(enabled)
        VdaaWebRtcAudioManager.updateFieldTrials(
            noiseCancellationEnabled = ncEnabled,
            farFieldVoiceBoostEnabled = enabled
        )
        viewModelScope.launch {
            callPrefsStore.setFarFieldVoiceBoostEnabled(enabled)
            _feedback.value = if (enabled) {
                "Far-field voice boost enabled for calls & rooms"
            } else {
                "Far-field voice boost disabled"
            }
        }
    }

    fun topUpCoins(amount: Long, label: String) {
        viewModelScope.launch {
            profileRepo.topUpCoins(amount, label)
                .onSuccess { _feedback.value = "+$amount coins added to wallet" }
                .onFailure { _feedback.value = it.message }
        }
    }

    fun awardRewardedAdCoins(coins: Long) {
        viewModelScope.launch {
            profileRepo.topUpCoins(coins, "Rewarded Video Ad Bonus")
                .onSuccess { _feedback.value = "Thank you for watching! +$coins Bonus Coins added." }
                .onFailure { _feedback.value = it.message ?: "Could not credit rewarded ad coins" }
        }
    }

    fun clearDeleteAccountError() {
        _deleteAccountError.value = null
    }

    fun deleteAccountAndData(
        activityContext: Context,
        credentialManager: CredentialManager,
        onDeleted: () -> Unit
    ) {
        if (_isDeletingAccount.value) return
        viewModelScope.launch {
            _isDeletingAccount.value = true
            _deleteAccountError.value = null
            val user = Firebase.auth.currentUser
            if (user == null) {
                _isDeletingAccount.value = false
                _deleteAccountError.value = "You are not currently signed in."
                return@launch
            }

            // Re-authenticate Google accounts via Credential Manager, or Guest accounts via cached credentials
            val isGuest = AuthManager.isGuestUser(user)
            if (isGuest) {
                AuthManager.reauthenticateGuest(activityContext)
            } else {
                val reauthResult = AuthManager.reauthenticateWithGoogle(activityContext, credentialManager)
                val reauthFailure = reauthResult.exceptionOrNull()
                if (reauthFailure != null && reauthFailure.message?.contains("cancelled", ignoreCase = true) == true) {
                    _isDeletingAccount.value = false
                    _deleteAccountError.value = "Google verification cancelled. Please verify your Google account to delete."
                    return@launch
                }
            }

            val dataResult = profileRepo.deleteCurrentUserData()
            if (dataResult.isFailure) {
                _isDeletingAccount.value = false
                _deleteAccountError.value = dataResult.exceptionOrNull()?.message
                    ?: "Failed to remove account data. Please try again."
                return@launch
            }

            try {
                user.delete().await()
                if (isGuest) {
                    AuthManager.clearCachedGuestIdentity(activityContext)
                }
                AuthManager.clearCredentialsAndSignOut(credentialManager)
                _isDeletingAccount.value = false
                onDeleted()
            } catch (e: FirebaseAuthRecentLoginRequiredException) {
                _isDeletingAccount.value = false
                _deleteAccountError.value = "Please sign out, sign back in with Google, and retry deletion."
            } catch (e: Exception) {
                _isDeletingAccount.value = false
                _deleteAccountError.value = e.localizedMessage ?: "Failed to delete Firebase account."
            }
        }
    }

    fun claimXpMilestone(xpAmount: Long, reason: String) {
        viewModelScope.launch {
            profileRepo.awardXp(xpAmount)
                .onSuccess { newLevel ->
                    _feedback.value = "$reason (+$xpAmount XP) · Now Level $newLevel"
                }
                .onFailure { _feedback.value = it.message }
        }
    }

    fun dismissDailyCelebration() {
        _dailyCelebrationOutcome.value = null
    }

    fun claimDailyLoginReward() {
        viewModelScope.launch {
            _isClaimingDailyExp.value = true
            profileRepo.claimDailyLoginReward()
                .onSuccess { outcome ->
                    _dailyCelebrationOutcome.value = outcome
                    val coinPart = if (outcome.reward.totalCoins > 0L) " + ${outcome.reward.totalCoins} Coins" else ""
                    val lvlPart = if (outcome.leveledUp) " • Level Up -> Lv.${outcome.newLevel}!" else " • Lv.${outcome.newLevel}"
                    _feedback.value = "Day ${outcome.reward.dayNumber} Claimed! +${outcome.reward.totalXp} XP$coinPart$lvlPart"
                }
                .onFailure { err ->
                    _feedback.value = err.message ?: "Could not claim Daily Login EXP"
                }
            _isClaimingDailyExp.value = false
        }
    }

    fun retryDailyMissions() {
        _dailyMissionsRetryTrigger.value += 1
    }

    fun retryOwnedRooms() {
        _ownedRoomsRetryTrigger.value += 1
    }

    fun observeSeatsForRoom(roomId: String): Flow<List<RoomSeat>> =
        roomRepo.observeRoomSeats(roomId).catch { emit(emptyList()) }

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
                    _feedback.value = msg
                }
                .onFailure { err ->
                    val msg = err.message ?: "Could not claim mission reward"
                    _missionClaimFeedback.value = msg to true
                    _feedback.value = msg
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
                    _feedback.value = msg
                }
                .onFailure { err ->
                    val msg = err.message ?: "Could not claim All-Clear Bonus"
                    _missionClaimFeedback.value = msg to true
                    _feedback.value = msg
                }
            _claimingMissionId.value = null
        }
    }

    fun submitReport(targetId: String, reason: String) {
        viewModelScope.launch {
            socialRepo.submitReport(targetId, "", reason)
                .onSuccess {
                    _feedback.value = "Safety report sent to BIG BOSS Safety Admins."
                }
                .onFailure { err ->
                    _feedback.value = err.message ?: "Could not submit safety report"
                }
        }
    }

    // --- BIG BOSS ENTRY VOICE & AUDIO UPLOAD ---
    fun uploadLocalBigBossAudio(uri: Uri) {
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                VoiceAudioEngine.saveCustomEntryAudio(context, uri)
            }
            res.onSuccess { savedName ->
                _localCustomAudioName.value = savedName
                _feedback.value = "Uploaded custom entry audio: $savedName"
            }.onFailure { err ->
                _feedback.value = err.message ?: "Could not save audio clip"
            }
        }
    }

    fun clearLocalBigBossAudio() {
        VoiceAudioEngine.clearLocalCustomEntryAudio(context)
        _localCustomAudioName.value = null
        _feedback.value = "Reverted to built-in Big Boss voice"
    }

    fun testBigBossEntrySound(phrase: String, audioUrl: String) {
        audioEngine.playBigBossEntrySound(
            scope = viewModelScope,
            customAudioUrl = audioUrl,
            phrase = phrase.ifBlank { "Attention everyone! Big Boss is coming!" },
            preferLocalUpload = true
        )
        _feedback.value = "Playing Big Boss entry sound..."
    }

    fun saveBigBossVoiceSettings(
        entryVoiceEnabled: Boolean,
        entryPhrase: String,
        entryAudioUrl: String,
        entryAudioName: String,
        stealthDefault: Boolean
    ) {
        viewModelScope.launch {
            val current = platformSettings.value
            profileRepo.updatePlatformSettings(
                roomCreationMinLevel = current.roomCreationMinLevel,
                maxRoomMembers = current.maxRoomMembers,
                maxRoomSpeakers = current.maxRoomSpeakers,
                bigBossEntryVoiceEnabled = entryVoiceEnabled,
                bigBossEntryPhrase = entryPhrase,
                bigBossEntryAudioUrl = entryAudioUrl,
                bigBossEntryAudioName = entryAudioName,
                bigBossStealthDefault = stealthDefault
            )
                .onSuccess { _feedback.value = "Big Boss entry voice & stealth settings saved!" }
                .onFailure { _feedback.value = it.message ?: "Could not save voice settings" }
        }
    }

    // --- BIG BOSS PLATFORM ADS ---
    fun adminCreateAd(
        title: String,
        subtitle: String,
        adType: String,
        placement: String,
        mediaUrl: String,
        ctaLabel: String,
        ctaUrl: String,
        accentHex: String
    ) {
        viewModelScope.launch {
            profileRepo.createPlatformAd(
                title = title,
                subtitle = subtitle,
                adType = adType,
                placement = placement,
                mediaUrl = mediaUrl,
                ctaLabel = ctaLabel,
                ctaUrl = ctaUrl,
                accentHex = accentHex
            )
                .onSuccess { _feedback.value = "Published live ${adType.replace('_', '-')} ad!" }
                .onFailure { _feedback.value = it.message ?: "Could not publish ad" }
        }
    }

    fun adminToggleAdActive(adId: String, active: Boolean) {
        viewModelScope.launch {
            profileRepo.togglePlatformAdActive(adId, active)
                .onSuccess { _feedback.value = if (active) "Ad resumed live" else "Ad paused" }
                .onFailure { _feedback.value = it.message ?: "Could not toggle ad" }
        }
    }

    fun adminDeleteAd(adId: String) {
        viewModelScope.launch {
            profileRepo.deletePlatformAd(adId)
                .onSuccess { _feedback.value = "Ad deleted" }
                .onFailure { _feedback.value = it.message ?: "Could not delete ad" }
        }
    }

    fun adminTriggerRoomArrival(roomId: String, onEnterAfterSound: (() -> Unit)? = null) {
        viewModelScope.launch {
            val cfg = platformSettings.value
            val phrase = cfg.bigBossEntryPhrase.ifBlank { "Attention everyone! Big Boss is coming!" }
            roomRepo.triggerBigBossArrival(roomId, phrase, cfg.bigBossEntryAudioUrl)
                .onSuccess {
                    audioEngine.playBigBossEntrySound(
                        scope = viewModelScope,
                        customAudioUrl = cfg.bigBossEntryAudioUrl,
                        phrase = phrase,
                        preferLocalUpload = true
                    )
                    _feedback.value = "Broadcasted 'Big Boss Coming' sound to room!"
                    onEnterAfterSound?.invoke()
                }
                .onFailure { _feedback.value = it.message ?: "Could not play arrival sound" }
        }
    }

    fun adminMuteAll(roomId: String) {
        viewModelScope.launch {
            roomRepo.safetyMuteAll(roomId, "Big Boss Dashboard mute-all")
                .onSuccess { _feedback.value = "Muted all speakers in room" }
                .onFailure { _feedback.value = it.message }
        }
    }

    fun adminStartAnnouncement(roomId: String, text: String) {
        viewModelScope.launch {
            roomRepo.safetyStartAnnouncement(roomId, text)
                .onSuccess { _feedback.value = "Announcement broadcast live" }
                .onFailure { _feedback.value = it.message }
        }
    }

    fun adminEndAnnouncement(roomId: String) {
        viewModelScope.launch {
            roomRepo.safetyEndAnnouncement(roomId)
                .onSuccess { _feedback.value = "Announcement ended" }
                .onFailure { _feedback.value = it.message }
        }
    }

    fun adminCloseRoom(roomId: String) {
        viewModelScope.launch {
            roomRepo.closeRoom(roomId, true, "Closed from Big Boss Dashboard")
                .onSuccess { _feedback.value = "Room closed and audited" }
                .onFailure { _feedback.value = it.message }
        }
    }

    fun adminResolveReport(reportId: String) {
        viewModelScope.launch {
            socialRepo.resolveReport(reportId)
                .onSuccess { _feedback.value = "Report marked resolved" }
                .onFailure { _feedback.value = it.message }
        }
    }

    fun adminSetUserStatus(
        targetUserId: String,
        targetName: String,
        newStatus: String,
        reason: String = "Big Boss safety review"
    ) {
        viewModelScope.launch {
            profileRepo.updateAccountStatus(targetUserId, newStatus, reason)
                .onSuccess {
                    _feedback.value = "$targetName status updated to $newStatus (audited)"
                }
                .onFailure { _feedback.value = it.message ?: "Status update failed" }
        }
    }

    fun adminUpdateRoomMinLevel(minLevel: Long) {
        viewModelScope.launch {
            profileRepo.updatePlatformSettings(roomCreationMinLevel = minLevel)
                .onSuccess {
                    _feedback.value = "Room creation minimum level set to Level $minLevel"
                }
                .onFailure { _feedback.value = it.message ?: "Could not update settings" }
        }
    }

    fun adminSetRoomLockEnabledForOwners(enabled: Boolean) {
        viewModelScope.launch {
            profileRepo.updatePlatformSettings(
                roomCreationMinLevel = platformSettings.value.roomCreationMinLevel,
                roomLockEnabledForOwners = enabled
            )
                .onSuccess {
                    _feedback.value = if (enabled) {
                        "Room Lock feature enabled for all Room Owners"
                    } else {
                        "Room Lock feature disabled for all Room Owners"
                    }
                }
                .onFailure { _feedback.value = it.message ?: "Could not update Room Lock setting" }
        }
    }

    fun adminGlobalAnnouncement(text: String) {
        viewModelScope.launch {
            roomRepo.safetyGlobalAnnouncement(text)
                .onSuccess { count ->
                    _feedback.value = if (count > 0) {
                        "Big Boss announcement broadcast to $count live room(s)!"
                    } else {
                        "No active rooms currently live"
                    }
                }
                .onFailure { _feedback.value = it.message ?: "Global broadcast failed" }
        }
    }

    fun adminEndAllAnnouncements() {
        viewModelScope.launch {
            roomRepo.safetyEndAllAnnouncements()
                .onSuccess { count ->
                    _feedback.value = if (count > 0) {
                        "Ended announcements in $count room(s) and restored speaker mics"
                    } else {
                        "No active announcements running"
                    }
                }
                .onFailure { _feedback.value = it.message ?: "Could not end announcements" }
        }
    }

    // --- ONE-BOND PARTNER & COUPLE SANCTUARY ACTIONS ---
    fun sendBondRequest(targetUid: String, targetName: String) {
        viewModelScope.launch {
            val prof = (profileState.value as? UiState.Success)?.data
                ?: profileRepo.resolveOrFallbackProfile(null)
            if (prof == null) {
                _feedback.value = "Please sign in with Google first."
                return@launch
            }
            socialRepo.sendBondRequest(prof, targetUid, targetName)
                .onSuccess { _feedback.value = "Loyal Bond request sent to $targetName!" }
                .onFailure { _feedback.value = it.message ?: "Could not send bond request" }
        }
    }

    fun respondToBondRequest(bond: PartnerBond, accept: Boolean) {
        viewModelScope.launch {
            val prof = (profileState.value as? UiState.Success)?.data
                ?: profileRepo.resolveOrFallbackProfile(null)
            if (prof == null) {
                _feedback.value = "Please sign in with Google first."
                return@launch
            }
            socialRepo.respondToBondRequest(bond, prof, accept)
                .onSuccess {
                    _feedback.value = if (accept) {
                        "💞 Loyal Bond formed with ${bond.otherPartnerName(currentUserId)}!"
                    } else {
                        "Bond request declined."
                    }
                }
                .onFailure { _feedback.value = it.message ?: "Could not respond to bond request" }
        }
    }

    fun initiateBondUnlink(bond: PartnerBond) {
        viewModelScope.launch {
            val prof = (profileState.value as? UiState.Success)?.data
                ?: profileRepo.resolveOrFallbackProfile(null) ?: return@launch
            socialRepo.initiateBondUnlink(bond, prof)
                .onSuccess {
                    _feedback.value = "⏳ 24-hour unlink grace period started. Partner notified."
                }
                .onFailure { _feedback.value = it.message ?: "Could not start unlink" }
        }
    }

    fun cancelBondUnlink(bond: PartnerBond) {
        viewModelScope.launch {
            val prof = (profileState.value as? UiState.Success)?.data
                ?: profileRepo.resolveOrFallbackProfile(null) ?: return@launch
            socialRepo.cancelBondUnlink(bond, prof)
                .onSuccess { _feedback.value = "💞 Unlink cancelled — Loyal Bond remains active." }
                .onFailure { _feedback.value = it.message ?: "Could not cancel unlink" }
        }
    }

    fun finalizeBondUnlink(bond: PartnerBond) {
        viewModelScope.launch {
            val prof = (profileState.value as? UiState.Success)?.data
                ?: profileRepo.resolveOrFallbackProfile(null) ?: return@launch
            socialRepo.finalizeBondUnlink(bond, prof)
                .onSuccess { _feedback.value = "Loyal Bond ended." }
                .onFailure { _feedback.value = it.message ?: "Cannot finalize unlink yet" }
        }
    }

    fun openCoupleSanctuary(onEntered: (String) -> Unit) {
        viewModelScope.launch {
            val prof = (profileState.value as? UiState.Success)?.data
                ?: profileRepo.resolveOrFallbackProfile(null) ?: return@launch
            val bond = activeBond.value
            val partnerId = bond?.otherPartnerId(currentUserId) ?: prof.bondedPartnerId
            val partnerName = bond?.otherPartnerName(currentUserId)?.ifBlank { prof.bondedPartnerName }
                ?: prof.bondedPartnerName.ifBlank { "Partner" }
            val existingRoomId = bond?.sanctuaryRoomId?.ifBlank { prof.sanctuaryRoomId } ?: prof.sanctuaryRoomId
            if (partnerId.isBlank()) {
                _feedback.value = "Form a Loyal Bond first to open Couple Sanctuary."
                return@launch
            }
            roomRepo.createOrOpenCoupleSanctuaryRoom(
                owner = prof,
                partnerId = partnerId,
                partnerName = partnerName,
                existingSanctuaryRoomId = existingRoomId,
                isSafetyAdminBypass = isSafetyAdmin
            ).onSuccess { roomId ->
                if (bond != null && bond.sanctuaryRoomId != roomId) {
                    socialRepo.linkSanctuaryRoomToBond(bond, roomId, prof)
                }
                onEntered(roomId)
            }.onFailure { _feedback.value = it.message ?: "Could not open Couple Sanctuary" }
        }
    }
}
