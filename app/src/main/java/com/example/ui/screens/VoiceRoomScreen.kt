package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.EmojiEmotions
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Headset
import androidx.compose.material.icons.rounded.HeadsetOff
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.VolumeDown
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.audio.VoiceAudioEngine
import com.example.data.audio.VoiceCommandAction
import com.example.data.audio.VoiceCommandController
import com.example.data.firebase.UiState
import com.example.data.jitsi.JitsiBridgeState
import com.example.data.jitsi.JitsiLogLevel
import com.example.data.jitsi.JitsiMeetViewListener
import com.example.data.jitsi.JitsiSessionPhase
import com.example.data.model.Friendship
import com.example.data.model.MicPrecedence
import com.example.data.model.RoomMessage
import com.example.data.model.RoomRole
import com.example.data.model.RoomSeat
import com.example.data.model.VdaaCatalog
import com.example.data.model.VoiceRoom
import com.example.data.repository.RoomRepository
import com.example.ui.components.AvatarBubble
import com.example.ui.components.GiftOverlayComponent
import com.example.ui.components.JitsiAudioBridgeHost
import com.example.ui.components.PresentUsersDialog
import com.example.ui.components.RoomActiveGameStageCard
import com.example.ui.components.RoomAudioMixerDialog
import com.example.ui.components.RoomBackgroundCanvas
import com.example.ui.components.RoomEmojiPicker
import com.example.ui.components.RoomGamesPickerSheet
import com.example.ui.components.RoomLobbyComponent
import com.example.ui.components.RoomOwnerAnalyticsDialog
import com.example.ui.components.RoomThemeCatalog
import com.example.ui.components.RoomThemePickerDialog
import com.example.ui.components.RoomYouTubePickerDialog
import com.example.ui.components.RoomYouTubeStage
import com.example.ui.components.ShareRoomToFriendsDialog
import com.example.ui.components.TypingIndicatorBar
import com.example.ui.components.UserProfileReportDialog
import com.example.ui.components.VdaaLiveBadge
import com.example.ui.components.VdaaMotion
import com.example.ui.components.VdaaWindowLayout
import com.example.ui.components.classifyVdaaWindowLayout
import com.example.ui.theme.LocalVdaaDarkTheme
import com.example.ui.theme.VdaaAccent
import com.example.ui.theme.VdaaError
import com.example.ui.theme.VdaaErrorContainer
import com.example.ui.theme.VdaaGold
import com.example.ui.theme.VdaaGoldContainer
import com.example.ui.theme.VdaaGreen
import com.example.ui.theme.VdaaMidnight
import com.example.ui.theme.VdaaMidnightDeep
import com.example.ui.theme.VdaaOutline
import com.example.ui.theme.VdaaSurface
import com.example.ui.theme.VdaaSurfaceElevated
import com.example.ui.theme.VdaaTeal
import com.example.ui.theme.VdaaTealContainer
import com.example.ui.theme.VdaaTextMuted
import com.example.ui.theme.VdaaTextPrimary
import com.example.ui.theme.VdaaTextSecondary
import com.example.ui.viewmodel.VoiceRoomViewModel
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

@Composable
fun VoiceRoomScreen(
    viewModel: VoiceRoomViewModel,
    currentUserId: String,
    onExitRoom: () -> Unit,
    mountJitsiHost: Boolean = true,
    unreadInboxCount: Int = 0,
    friendships: List<Friendship> = emptyList(),
    onMinimizeRoom: (() -> Unit)? = null,
    onOpenInboxInRoom: (() -> Unit)? = null,
    onShareRoomToFriend: ((friendId: String, friendName: String, room: VoiceRoom, note: String, onDone: (Boolean) -> Unit) -> Unit)? = null,
    disposeAudioOnUnmount: Boolean = true,
    isSelfHosted: Boolean = false,
    adsEnabled: Boolean = true
) {
    val context = LocalContext.current
    val roomState by viewModel.roomState.collectAsStateWithLifecycle()
    val seatsState by viewModel.seatsState.collectAsStateWithLifecycle()
    val displaySeatsState by viewModel.displaySeatsState.collectAsStateWithLifecycle()
    val messagesState by viewModel.messagesState.collectAsStateWithLifecycle()
    val walletState by viewModel.walletState.collectAsStateWithLifecycle()
    val micLevel by viewModel.micLevel.collectAsStateWithLifecycle()
    val remoteSpeakingUids by viewModel.remoteSpeakingUids.collectAsStateWithLifecycle()
    val speakerphoneOn by viewModel.speakerphoneOn.collectAsStateWithLifecycle()
    val audioOutputLabel by viewModel.audioOutputLabel.collectAsStateWithLifecycle()
    val masterVolume by viewModel.masterVolume.collectAsStateWithLifecycle()
    val participantVolumes by viewModel.participantVolumes.collectAsStateWithLifecycle()
    val deafened by viewModel.deafened.collectAsStateWithLifecycle()
    val jitsiState by viewModel.jitsiState.collectAsStateWithLifecycle()
    val jitsiConfig by viewModel.jitsiConfig.collectAsStateWithLifecycle()
    val myProfile by viewModel.myProfile.collectAsStateWithLifecycle()
    val activeProfiles by viewModel.activeProfiles.collectAsStateWithLifecycle()
    val feedbackBanner by viewModel.feedbackBanner.collectAsStateWithLifecycle()
    val isErrorBanner by viewModel.isErrorBanner.collectAsStateWithLifecycle()
    val activeGiftEffect by viewModel.activeGiftEffect.collectAsStateWithLifecycle()
    val hasJoinedLiveCall by viewModel.hasJoinedLiveCall.collectAsStateWithLifecycle()
    val isJoiningCall by viewModel.isJoiningCall.collectAsStateWithLifecycle()
    val isWaitingToEnter by viewModel.enterWhenReady.collectAsStateWithLifecycle()
    val previewMicLevel = viewModel.micLevel.collectAsStateWithLifecycle()
    val joinMuted by viewModel.joinMuted.collectAsStateWithLifecycle()
    val isStealthMode by viewModel.isStealthMode.collectAsStateWithLifecycle()
    val bigBossArrivalBanner by viewModel.bigBossArrivalBanner.collectAsStateWithLifecycle()
    val hardwareVolumeHudTick by viewModel.hardwareVolumeHudTick.collectAsStateWithLifecycle()
    val onlineMemberUids by viewModel.onlineMemberUids.collectAsStateWithLifecycle()
    val platformSettings by viewModel.platformSettings.collectAsStateWithLifecycle()
    val roomTypingUsers by viewModel.roomTypingUsers.collectAsStateWithLifecycle()
    val incomingSeatOffer by viewModel.incomingSeatOffer.collectAsStateWithLifecycle()
    val youtubeSearchQuery by viewModel.youtubeSearchQuery.collectAsStateWithLifecycle()
    val youtubeSearchResults by viewModel.youtubeSearchResults.collectAsStateWithLifecycle()
    val isSearchingYouTube by viewModel.isSearchingYouTube.collectAsStateWithLifecycle()
    val isResolvingYouTubeLink by viewModel.isResolvingYouTubeLink.collectAsStateWithLifecycle()
    val youtubeSearchError by viewModel.youtubeSearchError.collectAsStateWithLifecycle()
    val localYouTubeMuted by viewModel.localYouTubeMuted.collectAsStateWithLifecycle()
    val localYouTubeVolume by viewModel.localYouTubeVolume.collectAsStateWithLifecycle()
    val youtubeBoostEnabled by viewModel.youtubeBoostEnabled.collectAsStateWithLifecycle()
    val antiFanClarityEnabled by viewModel.antiFanClarityEnabled.collectAsStateWithLifecycle()
    val farFieldVoiceBoostEnabled by viewModel.farFieldVoiceBoostEnabled.collectAsStateWithLifecycle()
    val pushToTalkEnabled by viewModel.pushToTalkEnabled.collectAsStateWithLifecycle()
    val ghostMutedUids by viewModel.ghostMutedUids.collectAsStateWithLifecycle()
    val sentFriendRequestUids by viewModel.sentFriendRequestUids.collectAsStateWithLifecycle()
    val isGameCardMinimized by viewModel.isGameCardMinimized.collectAsStateWithLifecycle()
    val youtubeQueue by viewModel.youtubeQueueState.collectAsStateWithLifecycle()
    val handRaises by viewModel.handRaisesState.collectAsStateWithLifecycle()
    val incognitoListenerActive by viewModel.incognitoListenerActive.collectAsStateWithLifecycle()
    val activeRoomReminderEpochMs by viewModel.activeRoomReminderEpochMs.collectAsStateWithLifecycle()
    val activeVoiceProvider by viewModel.activeVoiceProvider.collectAsStateWithLifecycle()
    val activeWebRtcCredentials by viewModel.activeWebRtcCredentials.collectAsStateWithLifecycle()

    var showVolumeHud by remember { mutableStateOf(false) }
    LaunchedEffect(hardwareVolumeHudTick) {
        if (hardwareVolumeHudTick > 0L) {
            showVolumeHud = true
            delay(2000L)
            showVolumeHud = false
        }
    }

    val incomingFollowBackRequestUids by viewModel.incomingFollowBackRequestUids.collectAsStateWithLifecycle()
    val friendIds = remember(friendships, currentUserId) {
        friendships.filter { it.isMutualFollow() }
            .map { if (it.user1Id == currentUserId) it.user2Id else it.user1Id }
            .toSet()
    }
    val followingIds = remember(friendships, sentFriendRequestUids, currentUserId) {
        val oneSidedFollowing = friendships
            .filter { !it.isMutualFollow() && it.isFollowingFor(currentUserId) }
            .map { if (it.user1Id == currentUserId) it.user2Id else it.user1Id }
            .toSet()
        (sentFriendRequestUids + oneSidedFollowing) - friendIds
    }
    val incomingFollowBackIds = remember(friendships, incomingFollowBackRequestUids, currentUserId) {
        val oneSidedFollowers = friendships
            .filter {
                val peerId = if (it.user1Id == currentUserId) it.user2Id else it.user1Id
                !it.isMutualFollow() && !it.isFollowingFor(currentUserId) && it.isFollowingFor(peerId)
            }
            .map { if (it.user1Id == currentUserId) it.user2Id else it.user1Id }
            .toSet()
        (incomingFollowBackRequestUids + oneSidedFollowers) - friendIds - followingIds
    }

    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var pendingActionAfterPermission by remember { mutableStateOf<(() -> Unit)?>(null) }
    var pendingSeatNumberIfDenied by remember { mutableStateOf<Int?>(null) }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasAudioPermission = granted
        if (granted) {
            pendingActionAfterPermission?.invoke()
        } else {
            pendingSeatNumberIfDenied?.let { seatNum ->
                viewModel.takeSeat(seatNum, startMuted = true)
            }
            if (!viewModel.hasJoinedLiveCall.value) {
                viewModel.setJoinMuted(true)
            }
        }
        pendingActionAfterPermission = null
        pendingSeatNumberIfDenied = null
    }

    var selectedSeat by remember { mutableStateOf<RoomSeat?>(null) }
    var showGiftSheet by remember { mutableStateOf(false) }
    var showInfoDialog by remember { mutableStateOf(false) }
    var showPresentUsersDialog by remember { mutableStateOf(false) }
    var showAudioMixerDialog by remember { mutableStateOf(false) }
    var showEmojiPicker by remember { mutableStateOf(false) }
    var showRoomSettingsDialog by remember { mutableStateOf(false) }
    var showAnnounceDialog by remember { mutableStateOf(false) }
    var showThemePickerDialog by remember { mutableStateOf(false) }
    var showShareRoomDialog by remember { mutableStateOf(false) }
    var showOwnerAnalyticsDialog by remember { mutableStateOf(false) }
    var showYouTubePickerDialog by remember { mutableStateOf(false) }
    var showGamesSheet by remember { mutableStateOf(false) }
    var isYouTubeMiniBar by remember { mutableStateOf(false) }
    var inspectedRoomUser by remember { mutableStateOf<InspectedRoomUser?>(null) }
    var tappedChatUser by remember { mutableStateOf<Pair<String, String>?>(null) }
    var showClearChatConfirmDialog by remember { mutableStateOf(false) }
    var chatDraft by remember { mutableStateOf("") }
    var jitsiListenerStatus by remember { mutableStateOf("") }
    var activeParticipantsCount by remember { mutableIntStateOf(jitsiState.participantCount.coerceAtLeast(1)) }

    val jitsiViewListener = remember(viewModel) {
        object : JitsiMeetViewListener {
            override fun onConferenceWillJoin(data: Map<String, Any?>) {
                android.util.Log.i("VdaaVoiceRoom", "onConferenceWillJoin: $data")
                viewModel.onJitsiConferenceWillJoin()
            }

            override fun onConferenceJoined(data: Map<String, Any?>) {
                jitsiListenerStatus = "Audio Live"
                android.util.Log.i("VdaaVoiceRoom", "onConferenceJoined: $data")
                viewModel.onJitsiConferenceJoined()
            }

            override fun onConferenceTerminated(data: Map<String, Any?>) {
                val error = data["error"]?.toString()
                jitsiListenerStatus = if (!error.isNullOrBlank()) {
                    "Disconnected"
                } else {
                    "Audio Ended"
                }
                activeParticipantsCount = 1
                if (!error.isNullOrBlank()) {
                    android.util.Log.e("VdaaVoiceRoom", "onConferenceTerminated error=$error data=$data")
                } else {
                    android.util.Log.i("VdaaVoiceRoom", "onConferenceTerminated cleanly: $data")
                }
                viewModel.onJitsiConferenceTerminated(error)
            }

            override fun onConferenceError(data: Map<String, Any?>) {
                jitsiListenerStatus = "Disconnected"
                val error = data["error"]?.toString() ?: "Unknown error"
                android.util.Log.e(
                    "VdaaVoiceRoom",
                    "onConferenceError: error=$error payload=${data.entries.joinToString { "${it.key}=${it.value}" }}"
                )
                viewModel.onJitsiConferenceError(data)
            }

            override fun onParticipantJoined(data: Map<String, Any?>) {
                jitsiListenerStatus = "Audio Live"
            }

            override fun onParticipantLeft(data: Map<String, Any?>) {
                // Keep live indicator while local conference remains joined
            }

            override fun onParticipantsInfoChanged(data: Map<String, Any?>) {
                val count = (data["participantCount"] as? Number)?.toInt()
                    ?: data["participantCount"]?.toString()?.toIntOrNull()
                    ?: viewModel.jitsiState.value.participantCount
                val normalized = count.coerceAtLeast(1)
                activeParticipantsCount = normalized
                val source = data["source"]?.toString() ?: "SDK"
                android.util.Log.d("VdaaVoiceRoom", "onParticipantsInfoChanged: count=$normalized source=$source")
                viewModel.onJitsiParticipantsInfoChanged(normalized, source)
            }

            override fun onConnectionQualityChanged(data: Map<String, Any?>) {
                val quality = data["quality"]?.toString() ?: "Unknown"
                val source = data["source"]?.toString() ?: "SDK"
                android.util.Log.d(
                    "VdaaVoiceRoom",
                    "onConnectionQualityChanged: quality=$quality source=$source payload=${data.entries.joinToString { "${it.key}=${it.value}" }}"
                )
                viewModel.onJitsiConnectionQualityChanged(data)
            }

            override fun onReadyToClose() {
                jitsiListenerStatus = "Standby"
                activeParticipantsCount = 1
                android.util.Log.i("VdaaVoiceRoom", "onReadyToClose: voice bridge returned to standby")
                viewModel.logJitsiEvent(JitsiLogLevel.INFO, "READY_TO_CLOSE", "Voice bridge returned to standby")
            }
        }
    }

    DisposableEffect(viewModel, viewModel.jitsiBridge, jitsiViewListener, disposeAudioOnUnmount) {
        viewModel.onScreenEntered()
        viewModel.jitsiBridge.addListener(jitsiViewListener)
        onDispose {
            viewModel.jitsiBridge.removeListener(jitsiViewListener)
            if (disposeAudioOnUnmount) {
                viewModel.onScreenDisposed()
            }
        }
    }

    DisposableEffect(context, viewModel.jitsiBridge) {
        val cm = context.getSystemService(android.content.Context.CONNECTIVITY_SERVICE)
            as? android.net.ConnectivityManager
        val callback = object : android.net.ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: android.net.Network) {
                viewModel.jitsiBridge.reportConnectionQuality(
                    quality = "Good",
                    details = mapOf("source" to "NetworkCallback", "event" to "AVAILABLE")
                )
            }

            override fun onLost(network: android.net.Network) {
                viewModel.jitsiBridge.reportConnectionQuality(
                    quality = "Lost",
                    details = mapOf("source" to "NetworkCallback", "error" to "Network connection lost")
                )
            }

            override fun onCapabilitiesChanged(
                network: android.net.Network,
                caps: android.net.NetworkCapabilities
            ) {
                val validated = caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                val unmetered = caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
                val quality = when {
                    !validated -> "Degraded"
                    unmetered -> "HD"
                    else -> "Good"
                }
                viewModel.jitsiBridge.reportConnectionQuality(
                    quality = quality,
                    details = mapOf("source" to "NetworkCapabilities", "unmetered" to unmetered)
                )
            }
        }
        try {
            cm?.registerDefaultNetworkCallback(callback)
        } catch (_: Throwable) {
        }
        onDispose {
            try {
                cm?.unregisterNetworkCallback(callback)
            } catch (_: Throwable) {
            }
        }
    }

    BackHandler {
        if (viewModel.isCurrentUserLockedOnSeat()) {
            viewModel.notifyLockedOnSeatBlocked()
        } else if (hasJoinedLiveCall && onMinimizeRoom != null) {
            onMinimizeRoom()
        } else {
            viewModel.leaveRoom(onExitRoom)
        }
    }

    val room = (roomState as? UiState.Success)?.data
    val seats = (seatsState as? UiState.Success)?.data ?: emptyList()
    val displaySeats = (displaySeatsState as? UiState.Success)?.data ?: seats
    val messages = (messagesState as? UiState.Success)?.data ?: emptyList()
    val mySeat = seats.firstOrNull { it.occupantId == currentUserId }
    val isLockedOnSeat = mySeat?.occupantLocked == true && !viewModel.isSafetyAdmin
    val isTempBannedFromRoom = room != null && room.isTempBanned(currentUserId) && !viewModel.isSafetyAdmin
    val isBannedFromRoom = room != null && (currentUserId in room.bannedUids || isTempBannedFromRoom) && !viewModel.isSafetyAdmin
    val presentUsersCount = remember(onlineMemberUids) {
        onlineMemberUids.size.coerceAtLeast(1)
    }
    var roomClockMs by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(room?.id, room?.tempAdmins) {
        roomClockMs = System.currentTimeMillis()
        while (room?.tempAdmins?.isNotEmpty() == true) {
            kotlinx.coroutines.delay(15_000L)
            roomClockMs = System.currentTimeMillis()
        }
    }
    val myRoomRole = remember(room?.ownerId, room?.adminUids, room?.tempAdmins, roomClockMs, currentUserId, viewModel.isSafetyAdmin) {
        when {
            viewModel.isSafetyAdmin -> RoomRole.SAFETY_ADMIN
            room?.ownerId == currentUserId -> RoomRole.OWNER
            room != null && room.isEffectiveRoomAdmin(currentUserId, roomClockMs) -> RoomRole.ROOM_ADMIN
            else -> RoomRole.MEMBER
        }
    }

    // Keep runtime RECORD_AUDIO permission state in sync if granted upfront by MainActivity
    LaunchedEffect(hasJoinedLiveCall, mySeat?.occupantId) {
        val grantedNow = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (grantedNow != hasAudioPermission) {
            hasAudioPermission = grantedNow
        }
    }

    val canEnterRoom = room?.canUserConnectAudio(
        currentUserId,
        isSafetyAdmin = viewModel.isSafetyAdmin,
        nowMs = roomClockMs
    ) == true

    // Ask for the mic while the preview is open, so granting it never interrupts live audio later
    var hasAskedForPreviewMic by rememberSaveable(room?.id) { mutableStateOf(false) }
    LaunchedEffect(canEnterRoom, hasJoinedLiveCall) {
        if (canEnterRoom && !hasJoinedLiveCall && !joinMuted && !hasAudioPermission && !hasAskedForPreviewMic) {
            hasAskedForPreviewMic = true
            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    // Connect room audio silently behind the preview, so entering the room is instant. Runs again
    // when access to the room changes or the mic is granted.
    LaunchedEffect(
        hasJoinedLiveCall,
        hasAudioPermission,
        canEnterRoom,
        room?.id,
        room?.status,
        isBannedFromRoom,
        myProfile?.publicPersonaName,
        jitsiConfig.serverUrl,
        jitsiConfig.jwtToken,
        jitsiConfig.tokenEndpointUrl
    ) {
        if (!hasJoinedLiveCall && room != null && !isBannedFromRoom) {
            viewModel.prewarmRoomAudio(room, myProfile, jitsiConfig)
        }
    }

    LaunchedEffect(
        hasJoinedLiveCall,
        hasAudioPermission,
        jitsiState.phase,
        jitsiState.sdkAudioMuted,
        mySeat?.occupantId,
        mySeat?.micPermission,
        room?.announcementLocked,
        room?.bigBossTakeoverActive,
        isStealthMode,
        isBannedFromRoom
    ) {
        viewModel.syncMicMonitor(hasAudioPermission, mySeat)
    }

    val latestMySeat by rememberUpdatedState(mySeat)
    val isSeatedInLiveRoom = hasJoinedLiveCall && hasAudioPermission && mySeat != null && !isBannedFromRoom
    DisposableEffect(isSeatedInLiveRoom, viewModel) {
        if (!isSeatedInLiveRoom) {
            viewModel.setVoiceCommandPcmConsumer(null)
            viewModel.setVoiceCommandPipeActive(false)
            onDispose { }
        } else {
            val controller = VoiceCommandController(
                context = context,
                onCommand = { action ->
                    val seat = latestMySeat ?: return@VoiceCommandController
                    viewModel.setMyMicMuted(
                        seat = seat,
                        muted = action == VoiceCommandAction.MUTE_SELF,
                        fromVoiceCommand = true
                    )
                },
                onPipeActiveChanged = viewModel::setVoiceCommandPipeActive
            )
            viewModel.setVoiceCommandPcmConsumer(controller::offerPcmFrame)
            controller.start()
            onDispose {
                viewModel.setVoiceCommandPcmConsumer(null)
                viewModel.setVoiceCommandPipeActive(false)
                controller.destroy()
            }
        }
    }

    LaunchedEffect(
        hasJoinedLiveCall,
        hasAudioPermission,
        room?.id,
        room?.status,
        room?.bigBossTakeoverActive,
        isStealthMode,
        isBannedFromRoom,
        myProfile?.publicPersonaName,
        jitsiConfig.serverUrl,
        jitsiConfig.jwtToken,
        jitsiConfig.tokenEndpointUrl
    ) {
        if (hasJoinedLiveCall && room != null) {
            viewModel.syncJitsiRoomConnection(room, myProfile, mySeat, hasAudioPermission, jitsiConfig)
        }
    }

    val isKeyboardOpen = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    val listState = rememberLazyListState()
    LaunchedEffect(messages.size, isKeyboardOpen) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
            if (isKeyboardOpen) {
                // Re-anchor to bottom after the 200ms mini-player / seat-strip collapse completes
                kotlinx.coroutines.delay(220L)
                if (messages.isNotEmpty()) {
                    listState.animateScrollToItem(messages.lastIndex)
                }
            }
        }
    }

    val isOwnerOrRoomAdmin = room != null && (room.ownerId == currentUserId || room.isEffectiveRoomAdmin(currentUserId, roomClockMs))
    val canCustomizeTheme = room != null && (room.ownerId == currentUserId || viewModel.isSafetyAdmin)
    val canViewOwnerAnalytics = room != null && (room.ownerId == currentUserId || viewModel.isSafetyAdmin)
    val activeTheme = RoomThemeCatalog.resolve(room?.backgroundThemeId)

    val isDarkTheme = LocalVdaaDarkTheme.current
    Box(modifier = Modifier.fillMaxSize()) {
        // Full-bleed aesthetic voice room background artwork saved in Firestore
        RoomBackgroundCanvas(
            themeId = room?.backgroundThemeId,
            modifier = Modifier.fillMaxSize()
        )
        if (!isDarkTheme) {
            // Soft alabaster daylight veil so Light Mode voice room surfaces & slate typography stay crisp
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(VdaaMidnight.copy(alpha = 0.86f))
            )
        }
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
        ) { innerPadding ->
        if (roomState is UiState.Loading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = VdaaAccent)
            }
            return@Scaffold
        }

        if (room == null || room.status == "closed" || room.status == "suspended" || isBannedFromRoom) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = VdaaSurface),
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier.testTag("room_unavailable_card")
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = when {
                                room == null -> "Room unavailable"
                                isBannedFromRoom -> "Removed from room"
                                else -> "Room ${room.status}"
                            },
                            style = MaterialTheme.typography.headlineMedium,
                            color = VdaaTextPrimary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = if (isTempBannedFromRoom && room != null) {
                                val expiresAt = room.activeTempBanExpiresAt(currentUserId) ?: 0L
                                val remSec = ((expiresAt - System.currentTimeMillis()).coerceAtLeast(0L) + 999L) / 1000L
                                val m = remSec / 60L
                                val s = remSec % 60L
                                "You were temporarily banned from this room for 10 min (${m}m ${s}s remaining)."
                            } else if (isBannedFromRoom) {
                                "You were removed from this room by moderation and cannot rejoin."
                            } else {
                                "This voice room session has ended."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = VdaaTextSecondary
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        TextButton(
                            onClick = { viewModel.leaveRoom(onExitRoom) },
                            modifier = Modifier.testTag("room_unavailable_back_btn")
                        ) {
                            Text("Back to Discover", color = VdaaAccent)
                        }
                    }
                }
            }
            return@Scaffold
        }

        if (!hasJoinedLiveCall) {
            if (mountJitsiHost) {
                JitsiAudioBridgeHost(bridge = viewModel.jitsiBridge)
            }
            // The preview draws its cover behind the status bar and applies its own insets
            Box(modifier = Modifier.fillMaxSize()) {
                RoomLobbyComponent(
                    room = room,
                    seats = displaySeats,
                    memberProfiles = activeProfiles,
                    currentUserId = currentUserId,
                    activeParticipantsCount = onlineMemberUids.size,
                    joinMuted = joinMuted,
                    onlineMemberUids = onlineMemberUids,
                    isJoining = isJoiningCall,
                    canEnter = canEnterRoom,
                    isWaitingToEnter = isWaitingToEnter,
                    errorMessage = if (isErrorBanner) feedbackBanner else null,
                    jitsiPhase = jitsiState.phase,
                    handshakeStarted = jitsiState.handshakeStarted,
                    micLevel = { previewMicLevel.value },
                    onToggleJoinMuted = {
                        if (joinMuted && !hasAudioPermission) {
                            pendingActionAfterPermission = { viewModel.setJoinMuted(false) }
                            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        } else {
                            viewModel.toggleJoinMuted()
                        }
                    },
                    onJoinCall = viewModel::onPreviewEnterTapped,
                    onRetryAudio = viewModel::retryPreviewAudio,
                    onEnterWithoutAudio = viewModel::enterLiveAudioCall,
                    onBack = { viewModel.leaveRoom(onExitRoom) }
                )
            }
            return@Scaffold
        }

        val haptics = LocalHapticFeedback.current
        var isStageCollapsed by rememberSaveable(room.id) { mutableStateOf(false) }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
        ) {
            // Native JitsiMeetView audio-only WebRTC bridge (hosted persistently by shell when mountJitsiHost = false)
            if (mountJitsiHost) {
                JitsiAudioBridgeHost(bridge = viewModel.jitsiBridge)
            }

            // 1. Room Header (stays completely steady when typing — no jumping/shifting)
            RoomHeaderBar(
                room = room,
                jitsiState = jitsiState,
                callStatusLabel = "",
                activeParticipantsCount = presentUsersCount,
                presentUsersCount = presentUsersCount,
                isOwnerOrAdmin = isOwnerOrRoomAdmin || viewModel.isSafetyAdmin,
                isLockedOnSeat = isLockedOnSeat,
                compactMode = room.youtubeEnabled && isKeyboardOpen,
                canCustomizeTheme = canCustomizeTheme,
                canViewOwnerAnalytics = canViewOwnerAnalytics,
                unreadInboxCount = unreadInboxCount,
                onMinimize = onMinimizeRoom,
                onOpenThemePicker = { showThemePickerDialog = true },
                onOpenOwnerAnalytics = { showOwnerAnalyticsDialog = true },
                onOpenShareRoom = { showShareRoomDialog = true },
                onOpenInbox = onOpenInboxInRoom,
                onShowPresentUsers = { showPresentUsersDialog = true },
                onToggleLock = viewModel::toggleRoomLock,
                onShowInfo = { showInfoDialog = true },
                onLeave = { viewModel.leaveRoom(onExitRoom) }
            )

            // Persistent Locked-on-Seat Guard Banner
            AnimatedVisibility(visible = isLockedOnSeat) {
                Surface(
                    color = VdaaGold.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, VdaaGold),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 4.dp)
                        .testTag("locked_on_seat_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = "Locked on seat",
                            tint = VdaaGold,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Locked on Seat #${mySeat?.seatNumber ?: 0} by Host/Admin — you cannot leave seat or exit room until unlocked.",
                            style = MaterialTheme.typography.labelMedium,
                            color = VdaaGold,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            // Show sleek connecting loader while room audio is establishing, or reconnect banner on error/drop
            val isAudioError = jitsiState.phase == JitsiSessionPhase.ERROR ||
                jitsiState.phase == JitsiSessionPhase.TERMINATED
            val isAudioConnecting = hasJoinedLiveCall && !isAudioError &&
                jitsiState.phase != JitsiSessionPhase.CONNECTED
            AnimatedVisibility(visible = isAudioConnecting) {
                Surface(
                    color = VdaaGold.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, VdaaGold.copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 4.dp)
                        .testTag("room_audio_connecting_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(
                            color = VdaaGold,
                            trackColor = VdaaGold.copy(alpha = 0.22f),
                            strokeWidth = 2.dp,
                            modifier = Modifier
                                .size(16.dp)
                                .testTag("room_audio_connecting_loader")
                        )
                        Text(
                            text = if (jitsiState.statusDetail.isNotBlank() && jitsiState.statusDetail != "Standby") {
                                jitsiState.statusDetail
                            } else {
                                "Connecting room audio..."
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = VdaaGold,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
            AnimatedVisibility(visible = isAudioError) {
                Surface(
                    color = VdaaErrorContainer,
                    border = BorderStroke(1.dp, VdaaError.copy(alpha = 0.6f)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 4.dp)
                        .testTag("room_audio_reconnect_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Room audio: ${jitsiState.statusDetail}",
                            style = MaterialTheme.typography.labelMedium,
                            color = VdaaError,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = { viewModel.reconnectJitsi(room, myProfile, mySeat, hasAudioPermission, jitsiConfig) },
                            modifier = Modifier.testTag("room_banner_reconnect_btn")
                        ) {
                            Text("Reconnect", color = VdaaTeal, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Show horizontal alert banner ONLY for real errors/blocks (never green info cards on speaker/mic/icon toggles)
            AnimatedVisibility(visible = feedbackBanner != null && isErrorBanner) {
                Surface(
                    color = VdaaErrorContainer,
                    border = BorderStroke(1.dp, VdaaError.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = feedbackBanner.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = VdaaError,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = viewModel::clearBanner, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Rounded.Close, contentDescription = "Dismiss", tint = VdaaTextSecondary)
                        }
                    }
                }
            }

            // Dramatic "BIG BOSS IS COMING" Entry Banner
            AnimatedVisibility(visible = bigBossArrivalBanner != null) {
                Surface(
                    color = VdaaGold.copy(alpha = 0.24f),
                    border = BorderStroke(1.5.dp, VdaaGold),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 4.dp)
                        .testTag("big_boss_arrival_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WorkspacePremium,
                            contentDescription = "Big Boss Arrival",
                            tint = VdaaGold,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "BIG BOSS ENTRANCE",
                                style = MaterialTheme.typography.labelSmall,
                                color = VdaaGold,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = bigBossArrivalBanner.orEmpty(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = VdaaTextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        IconButton(
                            onClick = viewModel::dismissBigBossArrivalBanner,
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Dismiss arrival", tint = VdaaGold)
                        }
                    }
                }
            }

            // BIG BOSS Ghost / Stealth Mode Indicator (visible ONLY to BIG BOSS)
            AnimatedVisibility(visible = viewModel.isSafetyAdmin && isStealthMode) {
                Surface(
                    color = VdaaAccent.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, VdaaAccent.copy(alpha = 0.7f)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 3.dp)
                        .testTag("big_boss_ghost_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(
                                imageVector = Icons.Rounded.VisibilityOff,
                                contentDescription = "Ghost mode active",
                                tint = VdaaAccent,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "GHOST MODE · Invisible in room roster",
                                style = MaterialTheme.typography.labelMedium,
                                color = VdaaTextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        TextButton(onClick = viewModel::toggleStealthMode) {
                            Text("Appear", color = VdaaTeal, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Big Boss Takeover / Announcement Banner
            AnimatedVisibility(visible = room.announcementLocked || room.bigBossTakeoverActive) {
                Surface(
                    color = VdaaGold.copy(alpha = 0.18f),
                    border = BorderStroke(1.dp, VdaaGold),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 4.dp)
                        .testTag("announcement_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (room.bigBossTakeoverActive) Icons.Rounded.Mic else Icons.Rounded.Campaign,
                            contentDescription = "Announcement",
                            tint = VdaaGold,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (room.bigBossTakeoverActive) {
                                    "BIG BOSS TAKEOVER LIVE · ALL MICS MUTED"
                                } else {
                                    "BIG BOSS ANNOUNCEMENT · ${room.announcementBy}"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = VdaaGold,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = room.announcementText.ifBlank {
                                    "BIG BOSS has taken over room audio."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = VdaaTextPrimary
                            )
                        }
                    }
                }
            }

            // Visible BIG BOSS Super Admin Command Bar (hidden while typing to keep all 10 seats visible)
            if (viewModel.isSafetyAdmin && !isKeyboardOpen) {
                SafetyAdminBar(
                    isStealthMode = isStealthMode,
                    takeoverActive = room.bigBossTakeoverActive,
                    announcementLocked = room.announcementLocked,
                    onToggleStealth = viewModel::toggleStealthMode,
                    onToggleTakeover = {
                        if (room.bigBossTakeoverActive) {
                            viewModel.bigBossReleaseTakeover()
                        } else if (hasAudioPermission) {
                            viewModel.bigBossOneTapTakeover()
                        } else {
                            pendingActionAfterPermission = { viewModel.bigBossOneTapTakeover() }
                            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    },
                    onPlayArrival = viewModel::bigBossTriggerArrivalInRoom,
                    onAnnounce = { showAnnounceDialog = true },
                    onEndAnnounce = viewModel::safetyEndAnnouncement,
                    onCloseRoom = viewModel::closeRoom
                )
            }

            val isSeatedOnSeatOne = mySeat?.seatNumber == 1L && mySeat.occupied && mySeat.occupantId == currentUserId
            val hasYouTubeControlRole = isOwnerOrRoomAdmin || viewModel.isSafetyAdmin
            val canControlYouTube = hasYouTubeControlRole && isSeatedOnSeatOne
            val canManageRoomGames = RoomRepository.canUserManageRoomGames(
                room = room,
                uid = currentUserId,
                isSeatedOnSeatOne = isSeatedOnSeatOne,
                isSafetyAdmin = viewModel.isSafetyAdmin
            )
            LaunchedEffect(room.youtubeEnabled) {
                if (!room.youtubeEnabled && showYouTubePickerDialog) {
                    showYouTubePickerDialog = false
                }
            }
            LaunchedEffect(room.hasActiveGame, room.hasActiveYouTubeVideo) {
                if (room.hasActiveGame && room.hasActiveYouTubeVideo) {
                    isYouTubeMiniBar = true
                }
            }
            LaunchedEffect(
                room.youtubeVideoId,
                room.youtubePlaying,
                room.youtubePositionSeconds,
                room.youtubeUpdatedAtEpochMs,
                youtubeQueue.size
            ) {
                viewModel.refreshYouTubeQueueWatchdog()
            }

            val stageSection: @Composable (Boolean) -> Unit = { isTwoPane ->
                if (room.youtubeEnabled) {
                    RoomYouTubeStage(
                        room = room,
                        canControlYouTube = canControlYouTube,
                        isOwnerOrRoomAdmin = hasYouTubeControlRole,
                        localMuted = localYouTubeMuted,
                        localVolume = localYouTubeVolume,
                        boostEnabled = youtubeBoostEnabled,
                        compactKeyboardMode = isKeyboardOpen && !isTwoPane,
                        collapsedToMiniBar = isYouTubeMiniBar,
                        accentColor = activeTheme.accentColor,
                        onToggleCollapsed = { isYouTubeMiniBar = !isYouTubeMiniBar },
                        onOpenPicker = { showYouTubePickerDialog = true },
                        onTogglePlayPause = { pos -> viewModel.toggleYouTubePlayPause(pos) },
                        onSeekTo = viewModel::seekYouTubeTo,
                        onRestartVideo = viewModel::restartYouTubeVideo,
                        onStopVideo = viewModel::stopYouTubeVideo,
                        onAutoSwitchWorkingVersion = viewModel::trySwitchToPlayableYouTubeAlternative,
                        queuedCount = youtubeQueue.size,
                        onPlayNextQueued = { viewModel.playNextQueuedYouTubeSong(autoTriggered = false) },
                        onVideoEnded = { viewModel.playNextQueuedYouTubeSong(autoTriggered = true) },
                        onVideoDurationKnown = viewModel::onYouTubeVideoDurationKnown,
                        onToggleLocalMute = viewModel::toggleLocalYouTubeMuted,
                        onVolumeChange = viewModel::setLocalYouTubeVolume,
                        onToggleBoost = viewModel::toggleYouTubeBoost
                    )
                }

                val isKeyboardCompactLayout = isKeyboardOpen && !isTwoPane
                TenSpeakerStage(
                    seats = displaySeats,
                    currentUserId = currentUserId,
                    myMicLevel = micLevel,
                    remoteSpeakingUids = remoteSpeakingUids,
                    compactMode = (room.youtubeEnabled && !isYouTubeMiniBar) || (room.hasActiveGame && !isGameCardMinimized),
                    keyboardCompactStrip = isKeyboardCompactLayout,
                    accentColor = activeTheme.accentColor,
                    isCollapsed = isStageCollapsed && !isKeyboardCompactLayout,
                    onToggleCollapsed = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        isStageCollapsed = !isStageCollapsed
                    },
                        onSeatClick = { seat ->
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            val canModerateRoom = isOwnerOrRoomAdmin || viewModel.isSafetyAdmin
                            if (!seat.occupied && canModerateRoom) {
                                selectedSeat = seat
                            } else if (!seat.occupied && !seat.seatLocked) {
                                if (mySeat != null && mySeat.seatNumber != seat.seatNumber) {
                                    if (!mySeat.occupantLocked) {
                                        viewModel.switchSeatSilently(mySeat, seat.seatNumber.toInt())
                                    } else {
                                        viewModel.notifyLockedOnSeatBlocked()
                                    }
                                } else if (mySeat == null) {
                                    val micGranted = hasAudioPermission ||
                                        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                                        PackageManager.PERMISSION_GRANTED
                                    if (micGranted) {
                                        hasAudioPermission = true
                                        viewModel.takeSeat(seat.seatNumber.toInt())
                                    } else {
                                        pendingActionAfterPermission = { viewModel.takeSeat(seat.seatNumber.toInt()) }
                                        pendingSeatNumberIfDenied = seat.seatNumber.toInt()
                                        audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                }
                            } else {
                                selectedSeat = seat
                            }
                        }
                    )

                val currentActiveGame = room.activeGame
                if (room.hasActiveGame && currentActiveGame != null && (isTwoPane || !isKeyboardOpen || isGameCardMinimized)) {
                    RoomActiveGameStageCard(
                        room = room,
                        activeGame = currentActiveGame,
                        currentUserId = currentUserId,
                        canManageGames = canManageRoomGames,
                        isMinimized = isGameCardMinimized,
                        accentColor = activeTheme.accentColor,
                        onToggleMinimized = viewModel::toggleGameCardMinimized,
                        onCloseGame = viewModel::closeActiveGame,
                        onRapidFireScoreNext = viewModel::rapidFireAdvance,
                        onRapidFireSpinNextSeat = viewModel::rapidFireSpinNextSeat,
                        onTruthDareChoose = viewModel::truthDareChooseSubMode,
                        onTruthDareSpinMic = viewModel::truthDareSpinMic,
                        onDebateVote = viewModel::castDebateVote,
                        onDebateNextTopic = viewModel::debateNextTopic
                    )
                }
            }

            val mentionQuery = remember(chatDraft) { extractActiveMentionQuery(chatDraft) }
            val mentionCandidates = remember(mentionQuery, room.memberUids, seats, activeProfiles, currentUserId) {
                if (mentionQuery == null) {
                    emptyList()
                } else {
                    val profileMap = activeProfiles.associateBy { it.userId.ifBlank { it.id } }
                    val seatMap = seats.filter { it.occupied }.associateBy { it.occupantId }
                    val liveUids = (room.memberUids + seatMap.keys)
                        .filter { it.isNotBlank() && it != currentUserId }
                        .distinct()
                    liveUids.mapNotNull { uid ->
                        val handle = profileMap[uid]?.publicPersonaName?.takeIf { it.isNotBlank() }
                            ?: seatMap[uid]?.occupantName?.takeIf { it.isNotBlank() }
                            ?: return@mapNotNull null
                        if (mentionQuery.isEmpty() || handle.contains(mentionQuery, ignoreCase = true)) {
                            uid to handle
                        } else {
                            null
                        }
                    }.take(6)
                }
            }
            val isMyMicActivelySpeaking = mySeat != null && mySeat.canSpeak && VoiceAudioEngine.isVoiceActive(micLevel)

            val chatAndDockPane: @Composable (Modifier) -> Unit = { paneModifier ->
                Column(modifier = paneModifier) {
                    when (val chatState = messagesState) {
                        is UiState.Error -> {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = chatState.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = VdaaError
                                )
                            }
                        }
                        else -> {
                            LazyColumn(
                                state = listState,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp),
                                contentPadding = PaddingValues(vertical = 4.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (messages.isEmpty()) {
                                    item {
                                        Surface(
                                            color = VdaaSurface.copy(alpha = 0.58f),
                                            shape = RoundedCornerShape(12.dp),
                                            border = BorderStroke(0.75.dp, VdaaOutline.copy(alpha = 0.35f)),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = "No messages yet. Say hi or tap an emoji below!",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = VdaaTextMuted,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                            )
                                        }
                                    }
                                } else {
                                    items(messages, key = { it.id }) { msg ->
                                        RoomChatBubble(
                                            message = msg,
                                            onSenderClick = if (
                                                msg.messageType != "system" &&
                                                msg.senderId.isNotBlank() &&
                                                msg.senderId != currentUserId
                                            ) {
                                                { tappedChatUser = msg.senderId to msg.senderName.ifBlank { "Member" } }
                                            } else {
                                                null
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = !isKeyboardOpen,
                        enter = fadeIn(animationSpec = tween(200)) + expandVertically(animationSpec = tween(200)),
                        exit = fadeOut(animationSpec = tween(200)) + shrinkVertically(animationSpec = tween(200))
                    ) {
                        RoomQuickActionStrip(
                            room = room,
                            mySeat = mySeat,
                            deafened = deafened,
                            speakerphoneOn = speakerphoneOn,
                            masterVolume = masterVolume,
                            antiFanClarityEnabled = antiFanClarityEnabled,
                            accentColor = activeTheme.accentColor,
                            youtubeQueueCount = youtubeQueue.size,
                            isMyHandRaised = handRaises.any { it.userId == currentUserId },
                            canModerateHandRaises = isOwnerOrRoomAdmin || viewModel.isSafetyAdmin,
                            handRaisesCount = handRaises.size,
                            unreadInboxCount = unreadInboxCount,
                            hasInboxHandler = onOpenInboxInRoom != null,
                            onOpenAudioMixer = { showAudioMixerDialog = true },
                            onToggleNoiseCancellation = { viewModel.setNoiseCancellationEnabled(!antiFanClarityEnabled) },
                            onOpenGames = { showGamesSheet = true },
                            onOpenYouTubeQueue = { showYouTubePickerDialog = true },
                            onToggleRaiseHand = viewModel::toggleRaiseHand,
                            onOpenWaitlist = { showPresentUsersDialog = true },
                            onOpenShare = { showShareRoomDialog = true },
                            onOpenInbox = { onOpenInboxInRoom?.invoke() },
                            onOpenClearChat = { showClearChatConfirmDialog = true },
                            onQuickEmoji = { emoji ->
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.sendChat(emoji, "emoji")
                            }
                        )
                    }

                    AnimatedVisibility(visible = mentionQuery != null && mentionCandidates.isNotEmpty()) {
                        RoomMentionSuggestionBar(
                            candidates = mentionCandidates,
                            onSelectHandle = { handle ->
                                chatDraft = insertMentionToken(chatDraft, handle)
                            }
                        )
                    }

                    AnimatedVisibility(visible = showEmojiPicker) {
                        RoomEmojiPicker(
                            onEmojiSelected = { emoji ->
                                if (chatDraft.length + emoji.length <= 300) {
                                    chatDraft += emoji
                                }
                            },
                            onQuickSendEmoji = { emoji ->
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.sendChat(emoji, "emoji")
                            },
                            onClose = { showEmojiPicker = false }
                        )
                    }

                    TypingIndicatorBar(
                        typingUsers = roomTypingUsers,
                        accentColor = activeTheme.accentColor
                    )

                    RoomControlDock(
                        mySeat = mySeat,
                        isMyMicSpeaking = isMyMicActivelySpeaking,
                        myMicLevel = micLevel,
                        speakerphoneOn = speakerphoneOn,
                        deafened = deafened,
                        pushToTalkEnabled = pushToTalkEnabled,
                        showEmojiPicker = showEmojiPicker,
                        chatDraft = chatDraft,
                        onChatDraftChange = {
                            chatDraft = it
                            viewModel.onRoomTypingChanged(it)
                        },
                        onSendChat = {
                            viewModel.sendChat(chatDraft) {
                                chatDraft = ""
                                viewModel.onRoomTypingChanged("")
                                showEmojiPicker = false
                            }
                        },
                        onToggleEmojiPicker = { showEmojiPicker = !showEmojiPicker },
                        onToggleMic = {
                            val seat = mySeat ?: return@RoomControlDock
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            if (!hasAudioPermission && seat.micPermission == "self_muted") {
                                pendingActionAfterPermission = { viewModel.toggleMyMic(seat) }
                                audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            } else {
                                viewModel.toggleMyMic(seat)
                            }
                        },
                        onPushToTalkPressChange = { pressed ->
                            val seat = mySeat ?: return@RoomControlDock
                            if (pressed && !hasAudioPermission) {
                                pendingActionAfterPermission = { viewModel.setPushToTalkPressed(seat, true) }
                                audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            } else {
                                viewModel.setPushToTalkPressed(seat, pressed)
                            }
                        },
                        onToggleSpeaker = viewModel::toggleSpeakerphone,
                        onToggleDeafen = { viewModel.toggleDeafen(mySeat) },
                        onOpenGifts = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            showGiftSheet = true
                        }
                    )
                }
            }

            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                val windowLayout = classifyVdaaWindowLayout(maxWidth)
                if (windowLayout == VdaaWindowLayout.EXPANDED) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        Column(
                            modifier = Modifier
                                .weight(0.55f)
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState())
                                .padding(bottom = 8.dp)
                        ) {
                            stageSection(true)
                        }
                        VerticalDivider(
                            thickness = 0.75.dp,
                            color = VdaaOutline.copy(alpha = 0.45f)
                        )
                        chatAndDockPane(
                            Modifier
                                .weight(0.45f)
                                .fillMaxHeight()
                        )
                    }
                } else {
                    Column(modifier = Modifier.fillMaxSize()) {
                        stageSection(false)
                        chatAndDockPane(
                            Modifier
                                .weight(1f)
                                .fillMaxWidth()
                        )
                    }
                }
            }
        }
    }

    selectedSeat?.let { seat ->
        SeatActionDialog(
            seat = seat,
            currentUserId = currentUserId,
            isRoomOwner = room?.ownerId == currentUserId,
            isOwnerOrRoomAdmin = isOwnerOrRoomAdmin,
            isTargetRoomAdmin = seat.occupantId in (room?.adminUids ?: emptyList()),
            isTargetTempAdmin = room?.isActiveTempAdmin(seat.occupantId, roomClockMs) == true,
            isTargetRoomOwner = seat.occupied && seat.occupantId == room?.ownerId,
            isTargetApprovedMember = seat.occupantId in (room?.approvedMemberUids ?: emptyList()),
            isAlreadyFriend = seat.occupantId in friendIds,
            isFriendRequestSent = seat.occupantId in sentFriendRequestUids,
            isSafetyAdmin = viewModel.isSafetyAdmin,
            hasMyVote = currentUserId in seat.voteUids,
            adminVoteCount = room?.adminVoteCountFor(seat.occupantId) ?: 0,
            hasMyAdminVote = room?.hasVotedForAdmin(seat.occupantId, currentUserId) == true,
            userVolume = participantVolumes[seat.occupantId] ?: 1f,
            isGhostMuted = seat.occupantId in ghostMutedUids,
            onSetUserVolume = { vol ->
                viewModel.setParticipantVolume(seat.occupantId, seat.occupantName, vol)
            },
            onToggleGhostMute = {
                viewModel.toggleGhostMute(seat.occupantId, seat.occupantName)
            },
            onToggleVote = {
                selectedSeat = null
                viewModel.voteForSeat(seat)
            },
            onVoteTempAdmin = {
                selectedSeat = null
                viewModel.voteForTempAdmin(seat.occupantId, seat.occupantName)
            },
            onToggleOccupantLock = {
                selectedSeat = null
                viewModel.toggleOccupantLock(seat)
            },
            onToggleApprovedMember = {
                selectedSeat = null
                viewModel.toggleApprovedRoomMember(seat.occupantId, seat.occupantName)
            },
            onDismiss = { selectedSeat = null },
            onTakeSeat = {
                selectedSeat = null
                if (mySeat != null && mySeat.seatNumber != seat.seatNumber) {
                    if (!mySeat.occupantLocked || viewModel.isSafetyAdmin) {
                        viewModel.switchSeatSilently(mySeat, seat.seatNumber.toInt())
                    } else {
                        viewModel.notifyLockedOnSeatBlocked()
                    }
                } else {
                    val micGranted = hasAudioPermission ||
                        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                        PackageManager.PERMISSION_GRANTED
                    if (micGranted) {
                        hasAudioPermission = true
                        viewModel.takeSeat(seat.seatNumber.toInt())
                    } else {
                        pendingActionAfterPermission = { viewModel.takeSeat(seat.seatNumber.toInt()) }
                        pendingSeatNumberIfDenied = seat.seatNumber.toInt()
                        audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                }
            },
            onLeaveSeat = {
                selectedSeat = null
                viewModel.leaveSeat(seat.seatNumber.toInt())
            },
            onToggleMyMic = {
                selectedSeat = null
                viewModel.toggleMyMic(seat)
            },
            onModerateSeat = { lock, micPerm, kick ->
                selectedSeat = null
                viewModel.moderateSeat(
                    seat = seat,
                    lockSeat = lock,
                    micPermission = micPerm,
                    kickFromSeat = kick
                )
            },
            onToggleRoomAdmin = {
                selectedSeat = null
                viewModel.toggleRoomAdmin(seat.occupantId, seat.occupantName)
            },
            onRemoveFromRoom = {
                selectedSeat = null
                viewModel.removeMemberFromRoom(seat.occupantId, seat.occupantName, seat.occupantPremium)
            },
            onAddFriend = {
                viewModel.sendFriendRequest(seat.occupantId, seat.occupantName)
            },
            onOpenGift = {
                selectedSeat = null
                showGiftSheet = true
            },
            onBlockUser = {
                selectedSeat = null
                viewModel.blockUser(seat.occupantId, seat.occupantName)
            },
            onReport = { reason ->
                selectedSeat = null
                viewModel.submitReport(seat.occupantId, reason)
            }
        )
    }

    if (showPresentUsersDialog && room != null) {
        val activeSpeakingUids = remember(micLevel, remoteSpeakingUids, mySeat?.canSpeak, currentUserId) {
            if (mySeat?.canSpeak == true && VoiceAudioEngine.isVoiceActive(micLevel)) {
                remoteSpeakingUids + currentUserId
            } else {
                remoteSpeakingUids
            }
        }
        PresentUsersDialog(
            room = room,
            seats = displaySeats,
            allProfiles = activeProfiles,
            myUserId = currentUserId,
            myRole = myRoomRole,
            friendIds = friendIds,
            speakingUids = activeSpeakingUids,
            onlineUserIds = onlineMemberUids,
            participantVolumes = participantVolumes,
            ghostMutedUids = ghostMutedUids,
            onSetUserVolume = viewModel::setParticipantVolume,
            onToggleGhostMute = viewModel::toggleGhostMute,
            onToggleOccupantLock = viewModel::toggleOccupantLock,
            onMuteOrUnmuteSeat = { seat ->
                val mutePerm = when {
                    viewModel.isSafetyAdmin -> "platform_muted"
                    room.ownerId == currentUserId -> "owner_muted"
                    else -> "admin_muted"
                }
                viewModel.moderateSeat(
                    seat = seat,
                    micPermission = if (seat.micPermission == "allowed") mutePerm else "allowed"
                )
            },
            onKickFromSeat = { seat ->
                viewModel.moderateSeat(seat = seat, kickFromSeat = true)
            },
            onRemoveFromRoom = { uid, isPremium ->
                val targetName = activeProfiles.firstOrNull { it.userId == uid || it.id == uid }?.publicPersonaName
                    ?: "Member"
                viewModel.removeMemberFromRoom(uid, targetName, isPremium)
            },
            onToggleApprovedMember = { uid, name ->
                viewModel.toggleApprovedRoomMember(uid, name)
            },
            onOfferSeat = { uid, name ->
                showPresentUsersDialog = false
                viewModel.offerSeatToUser(uid, name)
            },
            handRaises = handRaises,
            onDismissHandRaise = viewModel::dismissHandRaise,
            onSendFriendRequest = { uid, name ->
                viewModel.sendFriendRequest(uid, name)
            },
            onOpenUserProfile = { uid, name, roleSubtitle, openReport ->
                showPresentUsersDialog = false
                inspectedRoomUser = InspectedRoomUser(
                    uid = uid,
                    displayName = name,
                    roleSubtitle = roleSubtitle,
                    startWithReport = openReport
                )
            },
            onVoteTempAdmin = { uid, name ->
                viewModel.voteForTempAdmin(uid, name)
            },
            onDismiss = { showPresentUsersDialog = false }
        )
    }

    // Incoming Seat Offer from Room Owner / Admin
    incomingSeatOffer?.let { offer ->
        AlertDialog(
            onDismissRequest = { viewModel.declineSeatOffer() },
            containerColor = VdaaSurface,
            title = {
                Text(
                    text = "Speaker Seat Invitation",
                    color = VdaaTextPrimary,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "${offer.offeredByName} invited you to take Seat #${offer.seatNumber} on stage.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = VdaaTextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val micGranted = hasAudioPermission ||
                            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                            PackageManager.PERMISSION_GRANTED
                        if (micGranted) {
                            hasAudioPermission = true
                            viewModel.acceptSeatOffer(offer, startMuted = false)
                        } else {
                            pendingActionAfterPermission = { viewModel.acceptSeatOffer(offer, startMuted = false) }
                            pendingSeatNumberIfDenied = offer.seatNumber.toInt()
                            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = VdaaTeal, contentColor = VdaaMidnightDeep),
                    modifier = Modifier.testTag("accept_seat_offer_btn")
                ) {
                    Text("Accept Seat #${offer.seatNumber}", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { viewModel.declineSeatOffer() },
                    modifier = Modifier.testTag("decline_seat_offer_btn")
                ) {
                    Text("Decline", color = VdaaTextSecondary)
                }
            }
        )
    }

    if (showAudioMixerDialog) {
        RoomAudioMixerDialog(
            speakerphoneOn = speakerphoneOn,
            audioOutputLabel = audioOutputLabel,
            masterVolume = masterVolume,
            antiFanClarityEnabled = antiFanClarityEnabled,
            farFieldVoiceBoostEnabled = farFieldVoiceBoostEnabled,
            pushToTalkEnabled = pushToTalkEnabled,
            seats = seats,
            myUserId = currentUserId,
            participantVolumes = participantVolumes,
            ghostMutedUids = ghostMutedUids,
            onSelectSpeakerphone = viewModel::setSpeakerphone,
            onSetMasterVolume = viewModel::setMasterVolume,
            onToggleAntiFanClarity = viewModel::setNoiseCancellationEnabled,
            onToggleFarFieldVoiceBoost = viewModel::setFarFieldVoiceBoostEnabled,
            onTogglePushToTalk = { enabled -> viewModel.setPushToTalkEnabled(enabled, mySeat) },
            onSetUserVolume = viewModel::setParticipantVolume,
            onToggleGhostMute = viewModel::toggleGhostMute,
            onDismiss = { showAudioMixerDialog = false }
        )
    }

    if (showGiftSheet && room != null) {
        GiftStoreDialog(
            coinBalance = walletState.coinBalance,
            speakers = seats.filter { it.occupied },
            hostId = room.ownerId,
            hostName = room.ownerUsername,
            isSafetyAdmin = viewModel.isSafetyAdmin,
            onDismiss = { showGiftSheet = false },
            onSendGift = { targetId, targetName, gift ->
                showGiftSheet = false
                viewModel.sendGift(targetId, targetName, gift)
            }
        )
    }

    if (showInfoDialog && room != null) {
        RoomInfoDialog(
            room = room,
            jitsiState = jitsiState,
            seats = seats,
            memberProfiles = activeProfiles,
            currentUserId = currentUserId,
            isRoomOwner = room.ownerId == currentUserId,
            isOwnerOrRoomAdmin = isOwnerOrRoomAdmin,
            isSafetyAdmin = viewModel.isSafetyAdmin,
            roomLockFeatureEnabled = platformSettings.roomLockEnabledForOwners,
            friendIds = friendIds,
            followingIds = followingIds,
            incomingFollowBackIds = incomingFollowBackIds,
            onlineUserIds = onlineMemberUids,
            onOpenSettings = {
                showInfoDialog = false
                showRoomSettingsDialog = true
            },
            onSelectLockMode = { lockMode ->
                viewModel.setRoomLockMode(lockMode)
            },
            onOpenThemePicker = if (canCustomizeTheme) {
                {
                    showInfoDialog = false
                    showThemePickerDialog = true
                }
            } else {
                null
            },
            onOpenOwnerAnalytics = if (canViewOwnerAnalytics) {
                {
                    showInfoDialog = false
                    showOwnerAnalyticsDialog = true
                }
            } else {
                null
            },
            onCreateInvite = { onReady -> viewModel.createPrivateInvite(onReady) },
            onToggleRoomAdmin = { targetUid, targetName ->
                viewModel.toggleRoomAdmin(targetUid, targetName)
            },
            onToggleApprovedMember = { targetUid, targetName ->
                viewModel.toggleApprovedRoomMember(targetUid, targetName)
            },
            onRemoveTempBan = { targetUid, targetName ->
                viewModel.removeTempBan(targetUid, targetName)
            },
            onRemoveMember = { targetUid, targetName, targetIsPremium ->
                viewModel.removeMemberFromRoom(targetUid, targetName, targetIsPremium)
            },
            onAddFriend = { targetUid, targetName ->
                viewModel.sendFriendRequest(targetUid, targetName)
            },
            onBlockUser = { targetUid, targetName ->
                viewModel.blockUser(targetUid, targetName)
            },
            onReportUser = { targetUid, reason ->
                viewModel.submitReport(targetUid, reason)
            },
            onOpenUserProfile = { targetUid, targetName, roleSubtitle, startWithReport ->
                showInfoDialog = false
                inspectedRoomUser = InspectedRoomUser(
                    uid = targetUid,
                    displayName = targetName,
                    roleSubtitle = roleSubtitle,
                    startWithReport = startWithReport
                )
            },
            onReconnectJitsi = {
                showInfoDialog = false
                viewModel.reconnectJitsi(room, myProfile, mySeat, hasAudioPermission, jitsiConfig)
            },
            onToggleYouTubeEnabled = if (room.ownerId == currentUserId || viewModel.isSafetyAdmin) {
                { enabled -> viewModel.setRoomYouTubeEnabled(enabled) }
            } else {
                null
            },
            onOpenYouTubePicker = if (room.youtubeEnabled) {
                {
                    showInfoDialog = false
                    showYouTubePickerDialog = true
                }
            } else {
                null
            },
            activeReminderEpochMs = activeRoomReminderEpochMs,
            onScheduleRoomReminder = { mins -> viewModel.scheduleRoomReminder(mins) },
            onCancelRoomReminder = { viewModel.cancelRoomReminder() },
            onDismiss = { showInfoDialog = false }
        )
    }

    inspectedRoomUser?.let { target ->
        val matchedProfile = activeProfiles.firstOrNull { it.userId == target.uid || it.id == target.uid }
        val alreadyFriend = target.uid in friendIds
        UserProfileReportDialog(
            targetUserId = target.uid,
            displayName = target.displayName,
            profile = matchedProfile,
            roleSubtitle = target.roleSubtitle,
            isAlreadyFriend = alreadyFriend,
            startWithReportExpanded = target.startWithReport,
            onAddFriend = if (alreadyFriend) null else {
                {
                    inspectedRoomUser = null
                    viewModel.sendFriendRequest(target.uid, target.displayName)
                }
            },
            onBlockUser = {
                inspectedRoomUser = null
                viewModel.blockUser(target.uid, target.displayName)
            },
            onSubmitReport = { reason ->
                inspectedRoomUser = null
                viewModel.submitReport(target.uid, reason)
            },
            onDismiss = { inspectedRoomUser = null }
        )
    }

    val canControlYouTubeDialog = room != null &&
        (isOwnerOrRoomAdmin || viewModel.isSafetyAdmin) &&
        mySeat?.seatNumber == 1L &&
        mySeat.occupied &&
        mySeat.occupantId == currentUserId
    if (showYouTubePickerDialog && room != null && room.youtubeEnabled) {
        RoomYouTubePickerDialog(
            searchQuery = youtubeSearchQuery,
            searchResults = youtubeSearchResults,
            isSearching = isSearchingYouTube,
            isResolvingLink = isResolvingYouTubeLink,
            searchError = youtubeSearchError,
            currentVideoId = room.youtubeVideoId,
            canControlYouTube = canControlYouTubeDialog,
            currentUserId = currentUserId,
            queueItems = youtubeQueue,
            onSearchQueryChange = viewModel::updateYouTubeSearchQuery,
            onSubmitSearch = viewModel::searchYouTubeVideos,
            onPlaySearchResult = viewModel::playYouTubeSearchResult,
            onPlayByLink = viewModel::playYouTubeByLink,
            onSuggestSearchResult = viewModel::suggestYouTubeSong,
            onSuggestByLink = viewModel::suggestYouTubeByLink,
            onToggleQueueUpvote = viewModel::toggleYouTubeQueueUpvote,
            onApproveQueueItem = viewModel::approveYouTubeQueueItem,
            onPlayQueueItem = viewModel::playYouTubeQueueItem,
            onRemoveQueueItem = viewModel::removeYouTubeQueueItem,
            onDismiss = { showYouTubePickerDialog = false },
            adsEnabled = adsEnabled
        )
    }

    if (showRoomSettingsDialog && room != null) {
        RoomSettingsDialog(
            room = room,
            onDismiss = { showRoomSettingsDialog = false },
            onSaveFullWithPrivacy = { title, description, visibility, backgroundThemeId, youtubeEnabled, autoWipeMins ->
                showRoomSettingsDialog = false
                viewModel.updateRoomSettings(
                    title = title,
                    description = description,
                    visibility = visibility,
                    backgroundThemeId = backgroundThemeId,
                    youtubeEnabled = youtubeEnabled,
                    autoWipeChatMinutes = autoWipeMins
                )
            }
        )
    }

    if (showThemePickerDialog && room != null) {
        RoomThemePickerDialog(
            currentThemeId = room.backgroundThemeId,
            onSelectTheme = { chosen ->
                showThemePickerDialog = false
                viewModel.updateRoomBackgroundTheme(chosen.id, chosen.name)
            },
            onDismiss = { showThemePickerDialog = false }
        )
    }

    if (showShareRoomDialog && room != null) {
        ShareRoomToFriendsDialog(
            room = room,
            currentUserId = currentUserId,
            friendships = friendships,
            onShareToFriend = { friendId, friendName, note, onDone ->
                val handler = onShareRoomToFriend
                if (handler != null) {
                    handler(friendId, friendName, room, note, onDone)
                } else {
                    onDone(false)
                }
            },
            onOpenInboxWhileStaying = {
                showShareRoomDialog = false
                onOpenInboxInRoom?.invoke()
            },
            onDismiss = { showShareRoomDialog = false }
        )
    }

    if (showAnnounceDialog) {
        AnnouncementInputDialog(
            onDismiss = { showAnnounceDialog = false },
            onBroadcast = { text, audioUrl ->
                showAnnounceDialog = false
                if (hasAudioPermission) {
                    viewModel.bigBossOneTapTakeover(text, audioUrl)
                } else {
                    pendingActionAfterPermission = { viewModel.bigBossOneTapTakeover(text, audioUrl) }
                    audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }
            }
        )
    }

    if (showOwnerAnalyticsDialog && room != null) {
        RoomOwnerAnalyticsDialog(
            room = room,
            seats = seats,
            onDismiss = { showOwnerAnalyticsDialog = false }
        )
    }

    val activeAdapter = viewModel.adapterForProvider(activeVoiceProvider)
    if (activeAdapter != null && activeWebRtcCredentials != null && hasJoinedLiveCall) {
        com.example.data.voice.WebRtcProviderAudioHost(
            adapter = activeAdapter,
            credentials = activeWebRtcCredentials!!,
            startMuted = mySeat?.canSpeak != true,
            noiseCancellationEnabled = antiFanClarityEnabled,
            farFieldVoiceBoostEnabled = farFieldVoiceBoostEnabled
        )
    }

    if (showGamesSheet && room != null) {
        val isSeatedOnSeatOneForSheet = mySeat?.seatNumber == 1L && mySeat.occupied && mySeat.occupantId == currentUserId
        val canManageGamesForSheet = RoomRepository.canUserManageRoomGames(
            room = room,
            uid = currentUserId,
            isSeatedOnSeatOne = isSeatedOnSeatOneForSheet,
            isSafetyAdmin = viewModel.isSafetyAdmin
        )
        RoomGamesPickerSheet(
            occupiedSeats = displaySeats.filter { it.occupied },
            canManageGames = canManageGamesForSheet,
            hasActiveGame = room.hasActiveGame,
            onStartRapidFire = { seat, durationSec ->
                showGamesSheet = false
                viewModel.startRapidFire(seat, durationSec)
            },
            onStartTruthDare = { seat ->
                showGamesSheet = false
                viewModel.startTruthDare(seat)
            },
            onStartDebate = {
                showGamesSheet = false
                viewModel.startDebate()
            },
            onCloseActiveGame = {
                showGamesSheet = false
                viewModel.closeActiveGame()
            },
            onDismiss = { showGamesSheet = false }
        )
    }

        // Transient Hardware Volume HUD (shows exact % down to 2% when pressing mobile volume keys)
        AnimatedVisibility(
            visible = showVolumeHud && hasJoinedLiveCall,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 64.dp)
        ) {
            Surface(
                color = VdaaSurface.copy(alpha = 0.96f),
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, activeTheme.accentColor.copy(alpha = 0.75f)),
                modifier = Modifier.testTag("room_hardware_volume_hud")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = when {
                            masterVolume <= 0.005f -> Icons.Rounded.VolumeOff
                            masterVolume < 0.4f -> Icons.Rounded.VolumeDown
                            else -> Icons.Rounded.VolumeUp
                        },
                        contentDescription = "Room volume",
                        tint = activeTheme.accentColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Volume ${(masterVolume * 100).roundToInt()}%",
                        style = MaterialTheme.typography.labelLarge,
                        color = VdaaTextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Full-Screen Gift Effect Overlay (plays for every Free and Premium gift sent in room)
        GiftOverlayComponent(
            giftEvent = activeGiftEffect,
            onFinished = viewModel::dismissCurrentGiftEffect
        )

        if (showClearChatConfirmDialog) {
            AlertDialog(
                onDismissRequest = { showClearChatConfirmDialog = false },
                containerColor = VdaaSurface,
                title = {
                    Text(
                        text = "Clear Chat on Your Device?",
                        color = VdaaTextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                },
                text = {
                    Text(
                        text = "This clears room messages only on your device. Other members in the room still see the chat, and any new messages sent afterwards will appear here.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = VdaaTextSecondary
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            showClearChatConfirmDialog = false
                            viewModel.clearRoomChatLocally()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = VdaaAccent, contentColor = Color.White),
                        modifier = Modifier.testTag("confirm_room_clear_chat_btn")
                    ) {
                        Text("Clear for Me", fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = { showClearChatConfirmDialog = false },
                        modifier = Modifier.testTag("cancel_room_clear_chat_btn")
                    ) {
                        Text("Cancel", color = VdaaTextSecondary)
                    }
                },
                modifier = Modifier.testTag("confirm_room_clear_chat_dialog")
            )
        }

        tappedChatUser?.let { (targetUid, targetName) ->
            val isMutedOrBlocked = targetUid in ghostMutedUids
            val seatedIds = displaySeats.filter { it.occupied }.map { it.occupantId }.toSet()
            val canOfferSeat = (isOwnerOrRoomAdmin || viewModel.isSafetyAdmin) && targetUid !in seatedIds
            AlertDialog(
                onDismissRequest = { tappedChatUser = null },
                containerColor = VdaaSurface,
                title = {
                    Text(
                        text = targetName,
                        color = VdaaTextPrimary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = if (isMutedOrBlocked) {
                                "This member is muted and blocked on your device. Their voice audio and room messages are hidden only for you; other users still hear and see them."
                            } else {
                                "Mute & block hides this user's voice audio and room messages only on your device. Other members in the room can still hear and see them."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = VdaaTextSecondary
                        )
                        Button(
                            onClick = {
                                tappedChatUser = null
                                viewModel.toggleGhostMute(targetUid, targetName)
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isMutedOrBlocked) VdaaTeal else VdaaError,
                                contentColor = if (isMutedOrBlocked) VdaaMidnightDeep else Color.White
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("room_tap_mute_block_btn")
                        ) {
                            Icon(
                                imageVector = if (isMutedOrBlocked) Icons.Rounded.VolumeUp else Icons.Rounded.Block,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isMutedOrBlocked) "Unmute & Unblock (For Me)" else "Mute & Block (For Me)",
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (canOfferSeat) {
                            OutlinedButton(
                                onClick = {
                                    tappedChatUser = null
                                    viewModel.offerSeatToUser(targetUid, targetName)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("room_tap_offer_seat_btn")
                            ) {
                                Text("Offer Speaker Seat", color = VdaaTeal, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                tappedChatUser = null
                                inspectedRoomUser = InspectedRoomUser(
                                    uid = targetUid,
                                    displayName = targetName,
                                    roleSubtitle = if (targetUid in seatedIds) "Speaker" else "Listener",
                                    startWithReport = false
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("room_tap_profile_btn")
                        ) {
                            Text("View Profile / Report", color = VdaaTextPrimary, fontWeight = FontWeight.SemiBold)
                        }
                    }
                },
                confirmButton = {},
                dismissButton = {
                    TextButton(onClick = { tappedChatUser = null }) {
                        Text("Close", color = VdaaTextSecondary)
                    }
                },
                modifier = Modifier.testTag("room_tap_user_dialog")
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RoomHeaderBar(
    room: VoiceRoom,
    jitsiState: JitsiBridgeState,
    callStatusLabel: String,
    activeParticipantsCount: Int = jitsiState.participantCount.coerceAtLeast(1),
    presentUsersCount: Int = room.memberCount.toInt().coerceAtLeast(1),
    isOwnerOrAdmin: Boolean,
    isLockedOnSeat: Boolean = false,
    compactMode: Boolean = false,
    canCustomizeTheme: Boolean = false,
    canViewOwnerAnalytics: Boolean = false,
    unreadInboxCount: Int = 0,
    onMinimize: (() -> Unit)? = null,
    onOpenThemePicker: (() -> Unit)? = null,
    onOpenOwnerAnalytics: (() -> Unit)? = null,
    onOpenShareRoom: (() -> Unit)? = null,
    onOpenInbox: (() -> Unit)? = null,
    onShowPresentUsers: () -> Unit = {},
    onToggleLock: () -> Unit,
    onShowInfo: () -> Unit,
    onLeave: () -> Unit
) {
    val activeTheme = RoomThemeCatalog.resolve(room.backgroundThemeId)
    val isDark = LocalVdaaDarkTheme.current
    Surface(
        color = if (isDark) Color(0xFF333333).copy(alpha = 0.92f) else VdaaSurface.copy(alpha = 0.96f),
        border = BorderStroke(0.5.dp, if (isDark) VdaaOutline.copy(alpha = 0.38f) else VdaaOutline.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = if (compactMode) 3.dp else 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            if (onMinimize != null) {
                IconButton(
                    onClick = onMinimize,
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("minimize_room_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "Minimize room and keep listening",
                        tint = VdaaTextPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 4.dp),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Text(
                    text = room.title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontSize = if (compactMode) 14.sp else 15.sp,
                        lineHeight = 18.sp
                    ),
                    color = VdaaTextPrimary,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!compactMode) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Room ID = ${room.roomCode}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.5.sp,
                                lineHeight = 13.sp,
                                fontFeatureSettings = "tnum"
                            ),
                            color = VdaaTeal,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("room_header_room_id_badge")
                        )
                        if (room.effectiveLockMode != VoiceRoom.LOCK_MODE_OPEN) {
                            val lockBadgeLabel = when (room.effectiveLockMode) {
                                VoiceRoom.LOCK_MODE_FULL -> "LOCKED"
                                else -> "MEMBERS"
                            }
                            Surface(
                                color = VdaaGold.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(999.dp),
                                border = BorderStroke(0.75.dp, VdaaGold.copy(alpha = 0.45f))
                            ) {
                                Text(
                                    text = lockBadgeLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, lineHeight = 11.sp),
                                    color = VdaaGold,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }
                }
            }
            // Eye Button: View all users present in the room
            Surface(
                color = VdaaTeal.copy(alpha = 0.14f),
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(0.75.dp, VdaaTeal.copy(alpha = 0.38f)),
                modifier = Modifier
                    .height(32.dp)
                    .clickable(onClick = onShowPresentUsers)
                    .testTag("room_eye_users_btn")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Visibility,
                        contentDescription = "View all users present in room",
                        tint = VdaaTeal,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "$presentUsersCount",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, fontFeatureSettings = "tnum"),
                        color = VdaaTextPrimary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }
            if (!compactMode) {
                IconButton(
                    onClick = onShowInfo,
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("room_info_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "Room settings",
                        tint = VdaaTextSecondary,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
            IconButton(
                onClick = onLeave,
                modifier = Modifier
                    .size(40.dp)
                    .testTag("leave_room_button")
            ) {
                Icon(
                    imageVector = if (isLockedOnSeat) Icons.Rounded.Lock else Icons.AutoMirrored.Rounded.ExitToApp,
                    contentDescription = if (isLockedOnSeat) "Locked on seat cannot leave" else stringResource(id = R.string.cd_leave_room),
                    tint = if (isLockedOnSeat) VdaaGold else VdaaAccent,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SafetyAdminBar(
    isStealthMode: Boolean,
    takeoverActive: Boolean,
    announcementLocked: Boolean,
    onToggleStealth: () -> Unit,
    onToggleTakeover: () -> Unit,
    onPlayArrival: () -> Unit,
    onAnnounce: () -> Unit,
    onEndAnnounce: () -> Unit,
    onCloseRoom: () -> Unit
) {
    Surface(
        color = VdaaGold.copy(alpha = 0.11f),
        border = BorderStroke(0.75.dp, VdaaGold.copy(alpha = 0.48f)),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 2.dp)
            .testTag("big_boss_command_bar")
    ) {
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier.padding(end = 2.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = VdaaGold,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = if (takeoverActive) "LIVE" else if (isStealthMode) "GHOST" else "BOSS",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                        color = if (takeoverActive) VdaaError else VdaaGold,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
            item {
                Surface(
                    color = if (takeoverActive) VdaaError else VdaaGold,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .clickable(onClick = onToggleTakeover)
                        .testTag("admin_takeover_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = if (takeoverActive) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                            contentDescription = null,
                            tint = if (takeoverActive) Color.White else VdaaMidnightDeep,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = if (takeoverActive) "Release" else "Takeover",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                            color = if (takeoverActive) Color.White else VdaaMidnightDeep,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
            item {
                Surface(
                    color = if (isStealthMode) VdaaAccent.copy(alpha = 0.25f) else VdaaSurfaceElevated,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(0.75.dp, if (isStealthMode) VdaaAccent else VdaaOutline.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .clickable(onClick = onToggleStealth)
                        .testTag("admin_stealth_toggle_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = if (isStealthMode) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = null,
                            tint = if (isStealthMode) VdaaAccent else VdaaTeal,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = if (isStealthMode) "Ghost ON" else "Go Ghost",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                            color = if (isStealthMode) VdaaAccent else VdaaTextPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
            item {
                Surface(
                    color = VdaaSurfaceElevated,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(0.75.dp, VdaaGold.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .clickable(onClick = onPlayArrival)
                        .testTag("admin_arrival_sound_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = null,
                            tint = VdaaGold,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = "Boss SFX",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                            color = VdaaGold,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
            item {
                Surface(
                    color = VdaaSurfaceElevated,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(0.75.dp, VdaaTeal.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .clickable(onClick = if (announcementLocked && !takeoverActive) onEndAnnounce else onAnnounce)
                        .testTag("admin_announce_btn")
                ) {
                    Text(
                        text = if (announcementLocked && !takeoverActive) "End Cast" else "Voice Cast",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                        color = VdaaTeal,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
            item {
                Surface(
                    color = VdaaErrorContainer,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(0.75.dp, VdaaError.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .clickable(onClick = onCloseRoom)
                        .testTag("admin_close_room_btn")
                ) {
                    Text(
                        text = "Close Room",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                        color = VdaaError,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

internal fun orderSeatsActiveFirst(seats: List<RoomSeat>): List<RoomSeat> {
    val seatMap = seats.associateBy { it.seatNumber.toInt() }
    val allTen = (1..10).map { num ->
        seatMap[num] ?: RoomSeat(seatNumber = num.toLong())
    }
    return allTen.sortedWith(
        compareByDescending<RoomSeat> { it.occupied }.thenBy { it.seatNumber }
    )
}

@Composable
internal fun TenSpeakerStage(
    seats: List<RoomSeat>,
    currentUserId: String,
    myMicLevel: Float,
    onSeatClick: (RoomSeat) -> Unit,
    compactMode: Boolean = false,
    keyboardCompactStrip: Boolean = false,
    accentColor: Color = VdaaTeal,
    remoteSpeakingUids: Set<String> = emptySet(),
    isCollapsed: Boolean = false,
    onToggleCollapsed: (() -> Unit)? = null
) {
    val seatMap = seats.associateBy { it.seatNumber.toInt() }
    val allTen = (1..10).map { num ->
        seatMap[num] ?: RoomSeat(seatNumber = num.toLong())
    }
    val orderedActiveFirst = remember(seats) { orderSeatsActiveFirst(seats) }
    val occupiedSeats = allTen.filter { it.occupied }
    val speakingSeatsCount = occupiedSeats.count { seat ->
        val isMe = seat.occupantId == currentUserId
        seat.canSpeak && (if (isMe) VoiceAudioEngine.isVoiceActive(myMicLevel) else seat.occupantId in remoteSpeakingUids)
    }

    val isDark = LocalVdaaDarkTheme.current
    Card(
        shape = RoundedCornerShape(if (compactMode || isCollapsed) 14.dp else 18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isDark) VdaaMidnightDeep.copy(alpha = 0.58f) else VdaaSurface.copy(alpha = 0.96f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isDark) 0.dp else 2.dp),
        border = BorderStroke(0.75.dp, if (isDark) accentColor.copy(alpha = 0.28f) else VdaaOutline.copy(alpha = 0.65f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                horizontal = 10.dp,
                vertical = if (compactMode || isCollapsed || keyboardCompactStrip) 2.dp else 4.dp
            )
            .animateContentSize(animationSpec = tween(durationMillis = 200))
            .testTag("ten_speaker_stage")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            if (isDark) VdaaSurfaceElevated.copy(alpha = 0.38f) else VdaaSurface,
                            if (isDark) VdaaSurface.copy(alpha = 0.54f) else VdaaSurfaceElevated.copy(alpha = 0.45f)
                        )
                    )
                )
                .padding(
                    horizontal = if (compactMode || keyboardCompactStrip) 6.dp else 8.dp,
                    vertical = if (compactMode || isCollapsed || keyboardCompactStrip) 4.dp else 7.dp
                ),
            verticalArrangement = Arrangement.spacedBy(if (compactMode || keyboardCompactStrip) 2.dp else 5.dp)
        ) {
            if (onToggleCollapsed != null && !keyboardCompactStrip) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onToggleCollapsed)
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                        .testTag("room_stage_collapse_btn"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(if (speakingSeatsCount > 0) VdaaGreen else accentColor)
                        )
                        Text(
                            text = "STAGE · ${occupiedSeats.size}/10",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                letterSpacing = 0.6.sp,
                                fontFeatureSettings = "tnum"
                            ),
                            color = VdaaTextSecondary,
                            fontWeight = FontWeight.Bold
                        )
                        if (speakingSeatsCount > 0) {
                            Surface(
                                color = VdaaGreen.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(999.dp),
                                border = BorderStroke(0.75.dp, VdaaGreen.copy(alpha = 0.45f))
                            ) {
                                Text(
                                    text = "$speakingSeatsCount LIVE",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp, fontFeatureSettings = "tnum"),
                                    color = VdaaGreen,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = if (isCollapsed) "Expand" else "Collapse",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = accentColor,
                            fontWeight = FontWeight.SemiBold
                        )
                        Icon(
                            imageVector = if (isCollapsed) Icons.Rounded.KeyboardArrowDown else Icons.Rounded.KeyboardArrowUp,
                            contentDescription = if (isCollapsed) "Expand speaker stage" else "Collapse speaker stage",
                            tint = accentColor,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            if (keyboardCompactStrip) {
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(60.dp)
                        .testTag("room_keyboard_seat_strip"),
                    contentPadding = PaddingValues(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items(orderedActiveFirst, key = { it.seatNumber }) { seat ->
                        val isMe = seat.occupantId == currentUserId
                        val isActivelySpeaking = seat.occupied && seat.canSpeak && (
                            if (isMe) VoiceAudioEngine.isVoiceActive(myMicLevel)
                            else seat.occupantId in remoteSpeakingUids
                        )
                        val audioLvl = when {
                            !isActivelySpeaking -> 0f
                            isMe -> myMicLevel
                            else -> 0.55f
                        }
                        SpeakerSeatNode(
                            seat = seat,
                            isMe = isMe,
                            isActivelySpeaking = isActivelySpeaking,
                            audioLevel = audioLvl,
                            compactMode = true,
                            onClick = { onSeatClick(seat) },
                            modifier = Modifier.width(62.dp)
                        )
                    }
                }
            } else if (isCollapsed) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 34.dp)
                        .clickable { onToggleCollapsed?.invoke() }
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    if (occupiedSeats.isEmpty()) {
                        Text(
                            text = "Open stage · 10 seats available · Tap to expand",
                            style = MaterialTheme.typography.labelSmall,
                            color = VdaaTextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            occupiedSeats.take(6).forEach { seat ->
                                val isMe = seat.occupantId == currentUserId
                                val isSpeaking = seat.canSpeak && (if (isMe) VoiceAudioEngine.isVoiceActive(myMicLevel) else seat.occupantId in remoteSpeakingUids)
                                AvatarBubble(
                                    name = seat.occupantName,
                                    size = 26.dp,
                                    isSpeaking = isSpeaking,
                                    audioLevel = if (isSpeaking) 0.6f else 0f,
                                    isPremium = seat.occupantPremium,
                                    speakingColor = VdaaGreen
                                )
                            }
                            if (occupiedSeats.size > 6) {
                                Text(
                                    text = "+${occupiedSeats.size - 6}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = VdaaTextSecondary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Text(
                            text = "${occupiedSeats.size} on stage",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = VdaaTextSecondary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            } else {
                listOf(allTen.subList(0, 5), allTen.subList(5, 10)).forEach { rowSeats ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        rowSeats.forEach { seat ->
                            val isMe = seat.occupantId == currentUserId
                            val isActivelySpeaking = seat.occupied && seat.canSpeak && (
                                if (isMe) {
                                    VoiceAudioEngine.isVoiceActive(myMicLevel)
                                } else {
                                    seat.occupantId in remoteSpeakingUids
                                }
                            )
                            val audioLvl = when {
                                !isActivelySpeaking -> 0f
                                isMe -> myMicLevel
                                else -> 0.55f
                            }
                            SpeakerSeatNode(
                                seat = seat,
                                isMe = isMe,
                                isActivelySpeaking = isActivelySpeaking,
                                audioLevel = audioLvl,
                                compactMode = compactMode,
                                onClick = { onSeatClick(seat) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RoomQuickActionStrip(
    room: VoiceRoom,
    mySeat: RoomSeat?,
    deafened: Boolean,
    speakerphoneOn: Boolean,
    masterVolume: Float,
    antiFanClarityEnabled: Boolean = true,
    accentColor: Color,
    youtubeQueueCount: Int,
    isMyHandRaised: Boolean,
    canModerateHandRaises: Boolean,
    handRaisesCount: Int,
    unreadInboxCount: Int,
    hasInboxHandler: Boolean,
    onOpenAudioMixer: () -> Unit,
    onToggleNoiseCancellation: () -> Unit = {},
    onOpenGames: () -> Unit,
    onOpenYouTubeQueue: () -> Unit,
    onToggleRaiseHand: () -> Unit,
    onOpenWaitlist: () -> Unit,
    onOpenShare: () -> Unit,
    onOpenInbox: () -> Unit,
    onOpenClearChat: () -> Unit = {},
    onQuickEmoji: (String) -> Unit
) {
    val speakerIcon = when {
        deafened || masterVolume <= 0.005f -> Icons.Rounded.VolumeOff
        !speakerphoneOn -> Icons.Rounded.Hearing
        masterVolume < 0.45f -> Icons.Rounded.VolumeDown
        else -> Icons.Rounded.VolumeUp
    }
    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 3.dp),
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        item(key = "mixer") {
            Surface(
                onClick = onOpenAudioMixer,
                color = VdaaSurfaceElevated.copy(alpha = 0.9f),
                shape = CircleShape,
                border = BorderStroke(
                    1.dp,
                    if (deafened || masterVolume <= 0.005f) VdaaError.copy(alpha = 0.65f) else accentColor.copy(alpha = 0.55f)
                ),
                modifier = Modifier
                    .size(36.dp)
                    .testTag("room_audio_mixer_btn")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = speakerIcon,
                        contentDescription = "Audio mixer and volume ${(masterVolume * 100).roundToInt()}%",
                        tint = if (deafened || masterVolume <= 0.005f) VdaaError else accentColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
        item(key = "games") {
            Surface(
                onClick = onOpenGames,
                color = if (room.hasActiveGame) VdaaGold.copy(alpha = 0.22f) else VdaaSurfaceElevated.copy(alpha = 0.9f),
                shape = RoundedCornerShape(50),
                border = BorderStroke(
                    1.dp,
                    if (room.hasActiveGame) VdaaGold.copy(alpha = 0.78f) else VdaaTeal.copy(alpha = 0.5f)
                ),
                modifier = Modifier
                    .height(34.dp)
                    .testTag("room_games_pill_btn")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Casino,
                        contentDescription = "Open room social games",
                        tint = if (room.hasActiveGame) VdaaGold else VdaaTeal,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Games",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
                        color = if (room.hasActiveGame) VdaaGold else VdaaTextPrimary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
        if (room.youtubeEnabled) {
            item(key = "youtube_queue") {
                Surface(
                    onClick = onOpenYouTubeQueue,
                    color = if (youtubeQueueCount > 0) VdaaTeal.copy(alpha = 0.2f) else VdaaSurfaceElevated.copy(alpha = 0.9f),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, VdaaTeal.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .height(34.dp)
                        .testTag("room_youtube_queue_pill_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = if (youtubeQueueCount > 0) "🎵 $youtubeQueueCount" else "🎵 Queue",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp, fontFeatureSettings = "tnum"),
                            color = VdaaTeal,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
        if (mySeat == null) {
            item(key = "raise_hand") {
                Surface(
                    onClick = onToggleRaiseHand,
                    color = if (isMyHandRaised) VdaaGold.copy(alpha = 0.24f) else VdaaSurfaceElevated.copy(alpha = 0.9f),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(
                        1.dp,
                        if (isMyHandRaised) VdaaGold.copy(alpha = 0.85f) else VdaaOutline.copy(alpha = 0.5f)
                    ),
                    modifier = Modifier
                        .height(34.dp)
                        .testTag("room_raise_hand_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = if (isMyHandRaised) "✋ Raised" else "✋ Hand",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
                            color = if (isMyHandRaised) VdaaGold else VdaaTextPrimary,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        } else if (canModerateHandRaises && handRaisesCount > 0) {
            item(key = "waitlist") {
                Surface(
                    onClick = onOpenWaitlist,
                    color = VdaaGold.copy(alpha = 0.22f),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, VdaaGold.copy(alpha = 0.8f)),
                    modifier = Modifier
                        .height(34.dp)
                        .testTag("room_waitlist_badge_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "✋ $handRaisesCount",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp, fontFeatureSettings = "tnum"),
                            color = VdaaGold,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
        item(key = "share") {
            Surface(
                onClick = onOpenShare,
                color = VdaaAccent.copy(alpha = 0.16f),
                shape = CircleShape,
                border = BorderStroke(1.dp, VdaaAccent.copy(alpha = 0.5f)),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(34.dp)
                    .testTag("room_share_btn")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = "Share Room to Friends",
                        tint = VdaaAccent,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
        if (hasInboxHandler) {
            item(key = "inbox") {
                Surface(
                    onClick = onOpenInbox,
                    color = VdaaSurfaceElevated.copy(alpha = 0.9f),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(
                        1.dp,
                        if (unreadInboxCount > 0) VdaaGold.copy(alpha = 0.7f) else VdaaOutline.copy(alpha = 0.5f)
                    ),
                    modifier = Modifier
                        .height(34.dp)
                        .testTag("room_inbox_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        BadgedBox(
                            badge = {
                                if (unreadInboxCount > 0) {
                                    Badge(containerColor = VdaaAccent, contentColor = Color.White) {
                                        Text(unreadInboxCount.coerceAtMost(99).toString())
                                    }
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ChatBubble,
                                contentDescription = "Open Inbox while staying in room",
                                tint = if (unreadInboxCount > 0) VdaaGold else VdaaTeal,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        Text(
                            text = "Inbox",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
                            color = VdaaTextPrimary,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
        item(key = "clear_chat") {
            Surface(
                onClick = onOpenClearChat,
                color = VdaaSurfaceElevated.copy(alpha = 0.9f),
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.dp, VdaaOutline.copy(alpha = 0.5f)),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .height(34.dp)
                    .testTag("room_clear_chat_btn")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteSweep,
                        contentDescription = "Clear room chat on your device",
                        tint = VdaaTextSecondary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Clear Chat",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
                        color = VdaaTextPrimary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
        item(key = "emoji_divider") {
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(20.dp)
                    .background(VdaaOutline.copy(alpha = 0.5f))
            )
        }
        items(VdaaCatalog.quickEmojis, key = { "quick_$it" }) { emoji ->
            Surface(
                color = VdaaSurface.copy(alpha = 0.88f),
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(0.75.dp, VdaaOutline.copy(alpha = 0.4f)),
                modifier = Modifier
                    .height(34.dp)
                    .clickable { onQuickEmoji(emoji) }
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 10.dp)
                ) {
                    Text(
                        text = emoji,
                        fontSize = 14.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun SpeakerSeatNode(
    seat: RoomSeat,
    isMe: Boolean,
    isActivelySpeaking: Boolean,
    audioLevel: Float,
    compactMode: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val avatarSize = if (compactMode) 28.dp else 38.dp
    val emptyCircleSize = if (compactMode) 28.dp else 38.dp
    val badgeSize = if (compactMode) 12.dp else 15.dp
    val badgeIconSize = if (compactMode) 7.5.dp else 9.dp

    val micShakeX: Float
    val micShakeY: Float
    val micShakeRotation: Float
    val micPulseScale: Float
    val micHaloProgress: Float
    if (isActivelySpeaking) {
        val vibTransition = rememberInfiniteTransition(label = "mic_vibrate_${seat.seatNumber}")
        val ampBoost = 1f + audioLevel.coerceIn(0f, 1f) * 0.45f
        val shakeX by vibTransition.animateFloat(
            initialValue = -2.6f,
            targetValue = 2.6f,
            animationSpec = infiniteRepeatable(tween(65, easing = LinearEasing), RepeatMode.Reverse),
            label = "mic_shake_x"
        )
        val shakeY by vibTransition.animateFloat(
            initialValue = -1.2f,
            targetValue = 1.2f,
            animationSpec = infiniteRepeatable(tween(90, easing = LinearEasing), RepeatMode.Reverse),
            label = "mic_shake_y"
        )
        val rot by vibTransition.animateFloat(
            initialValue = -16f,
            targetValue = 16f,
            animationSpec = infiniteRepeatable(tween(65, easing = LinearEasing), RepeatMode.Reverse),
            label = "mic_shake_rot"
        )
        val scale by vibTransition.animateFloat(
            initialValue = 1.04f,
            targetValue = 1.24f,
            animationSpec = infiniteRepeatable(tween(130, easing = LinearEasing), RepeatMode.Reverse),
            label = "mic_pulse_scale"
        )
        val halo by vibTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(750, easing = LinearEasing), RepeatMode.Restart),
            label = "mic_badge_halo"
        )
        micShakeX = shakeX * ampBoost
        micShakeY = shakeY * ampBoost
        micShakeRotation = rot * ampBoost
        micPulseScale = scale
        micHaloProgress = halo
    } else {
        micShakeX = 0f
        micShakeY = 0f
        micShakeRotation = 0f
        micPulseScale = 1f
        micHaloProgress = 0f
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .padding(horizontal = 1.dp)
            .clickable(onClick = onClick)
            .padding(vertical = if (compactMode) 1.dp else 2.dp, horizontal = 1.dp)
            .testTag("speaker_seat_${seat.seatNumber}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(avatarSize + 6.dp),
            contentAlignment = Alignment.Center
        ) {
            if (seat.occupied) {
                Box(contentAlignment = Alignment.Center) {
                    AvatarBubble(
                        name = seat.occupantName,
                        size = avatarSize,
                        isSpeaking = isActivelySpeaking,
                        audioLevel = audioLevel,
                        isPremium = seat.occupantPremium,
                        speakingColor = VdaaGreen
                    )
                    if (isActivelySpeaking) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(badgeSize)
                                .graphicsLayer {
                                    val haloScale = 1.0f + micHaloProgress * 0.95f
                                    scaleX = haloScale
                                    scaleY = haloScale
                                    alpha = (1f - micHaloProgress) * 0.85f
                                }
                                .border(1.5.dp, VdaaGreen, CircleShape)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(badgeSize)
                            .graphicsLayer {
                                translationX = micShakeX
                                translationY = micShakeY
                                rotationZ = micShakeRotation
                                scaleX = micPulseScale
                                scaleY = micPulseScale
                            }
                            .clip(CircleShape)
                            .background(if (isActivelySpeaking) VdaaGreen else VdaaMidnightDeep)
                            .border(
                                1.2.dp,
                                when {
                                    isActivelySpeaking -> Color.White
                                    seat.canSpeak -> VdaaTeal
                                    else -> VdaaError
                                },
                                CircleShape
                            )
                            .then(
                                if (isActivelySpeaking) {
                                    Modifier.testTag("speaker_seat_speaking_${seat.seatNumber}")
                                } else {
                                    Modifier
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (seat.canSpeak) Icons.Rounded.Mic else Icons.Rounded.MicOff,
                            contentDescription = if (isActivelySpeaking) {
                                "Speaking live"
                            } else {
                                MicPrecedence.labelForPermission(seat.micPermission)
                            },
                            tint = when {
                                isActivelySpeaking -> Color.White
                                seat.canSpeak -> VdaaTeal
                                else -> VdaaError
                            },
                            modifier = Modifier.size(badgeIconSize)
                        )
                    }
                }
                // Upper-right corner: Frozen/Locked seat badge
                if (seat.occupantLocked) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(badgeSize)
                            .clip(CircleShape)
                            .background(VdaaMidnightDeep)
                            .border(1.dp, VdaaGold, CircleShape)
                            .testTag("seat_locked_badge_${seat.seatNumber}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = "User locked on seat",
                            tint = VdaaGold,
                            modifier = Modifier.size(badgeIconSize)
                        )
                    }
                }
                // Upper-left corner of the seat: live vote counter (1/5 .. 4/5; auto-removed at 5/5)
                // Visible to everyone in the room including the seated user themselves.
                if (seat.voteCount > 0) {
                    Surface(
                        color = VdaaError,
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.9f)),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .testTag("seat_vote_badge_${seat.seatNumber}")
                    ) {
                        Text(
                            text = "${seat.voteCount}/${RoomSeat.AUTO_UNSEAT_VOTE_THRESHOLD}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = if (compactMode) 8.sp else 9.sp,
                                fontFeatureSettings = "tnum"
                            ),
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .size(emptyCircleSize)
                        .clip(CircleShape)
                        .background(VdaaSurfaceElevated.copy(alpha = 0.85f))
                        .border(
                            width = 1.dp,
                            color = if (seat.seatLocked) VdaaGold.copy(alpha = 0.75f) else VdaaOutline.copy(alpha = 0.75f),
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (seat.seatLocked) Icons.Rounded.Lock else Icons.Rounded.Hearing,
                        contentDescription = if (seat.seatLocked) "Seat locked" else "Open seat ${seat.seatNumber}",
                        tint = if (seat.seatLocked) VdaaGold else VdaaTextSecondary,
                        modifier = Modifier.size(if (compactMode) 13.dp else 16.dp)
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(1.dp))
        val seatDisplayLabel = when {
            !seat.occupied -> "Seat ${seat.seatNumber}"
            isMe -> {
                val myName = seat.occupantName.trim()
                if (myName.isNotEmpty()) "$myName(you)" else "You"
            }
            else -> seat.occupantName
        }
        Text(
            text = seatDisplayLabel,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = if (compactMode) 9.sp else 10.sp,
                lineHeight = if (compactMode) 11.sp else 12.sp
            ),
            color = when {
                isActivelySpeaking -> VdaaGreen
                isMe -> VdaaAccent
                seat.occupied -> VdaaTextPrimary
                else -> VdaaTextSecondary
            },
            fontWeight = if (isActivelySpeaking || isMe || seat.occupied) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun RoomChatBubble(
    message: RoomMessage,
    onSenderClick: (() -> Unit)? = null
) {
    val isDark = LocalVdaaDarkTheme.current
    val isGift = message.messageType == "gift"
    val isSystem = message.messageType == "system"
    val roleBadge = when (message.senderRole) {
        "safety_admin" -> "BIG BOSS" to VdaaGold
        "owner" -> "OWNER" to VdaaAccent
        "admin" -> "ADMIN" to VdaaTeal
        "member" -> "MEMBER" to VdaaGold
        else -> null
    }
    val bubbleBg = when {
        isGift -> if (isDark) Color(0xFF2B2110).copy(alpha = 0.96f) else VdaaGoldContainer.copy(alpha = 0.96f)
        isSystem -> if (isDark) Color(0xFF0D2B2D).copy(alpha = 0.96f) else VdaaTealContainer.copy(alpha = 0.96f)
        else -> VdaaSurface.copy(alpha = 0.94f)
    }
    val bubbleBorder = when {
        isGift -> BorderStroke(1.dp, VdaaGold.copy(alpha = 0.75f))
        isSystem -> BorderStroke(1.dp, VdaaTeal.copy(alpha = 0.6f))
        else -> BorderStroke(0.75.dp, VdaaOutline.copy(alpha = 0.5f))
    }
    Surface(
        color = bubbleBg,
        shape = RoundedCornerShape(10.dp),
        border = bubbleBorder,
        modifier = if (onSenderClick != null) Modifier.clickable(onClick = onSenderClick) else Modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!isSystem) {
                Surface(
                    color = VdaaSurfaceElevated,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = "L${message.senderLevel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isDark) Color(0xFFFDE68A) else Color(0xFF92400E),
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                roleBadge?.let { (roleLabel, roleColor) ->
                    Surface(
                        color = roleColor.copy(alpha = 0.18f),
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, roleColor.copy(alpha = 0.5f))
                    ) {
                        Text(
                            text = roleLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = roleColor,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                }
            }
            val rawText = if (isSystem) message.content else "${message.senderName}: ${message.content}"
            val baseColor = when {
                isGift -> if (isDark) Color(0xFFFDE68A) else Color(0xFF78350F)
                isSystem -> if (isDark) Color(0xFF99F6E4) else Color(0xFF115E59)
                else -> VdaaTextPrimary
            }
            val styledText = remember(rawText, isGift, isSystem) {
                buildAnnotatedString {
                    if (isSystem || isGift) {
                        append(rawText)
                    } else {
                        val mentionRegex = Regex("@[A-Za-z0-9_.-]+")
                        var cursor = 0
                        for (match in mentionRegex.findAll(rawText)) {
                            if (match.range.first > cursor) {
                                append(rawText.substring(cursor, match.range.first))
                            }
                            withStyle(
                                SpanStyle(
                                    color = VdaaTeal,
                                    fontWeight = FontWeight.Bold
                                )
                            ) {
                                append(match.value)
                            }
                            cursor = match.range.last + 1
                        }
                        if (cursor < rawText.length) {
                            append(rawText.substring(cursor))
                        }
                    }
                }
            }
            Text(
                text = styledText,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp, lineHeight = 16.sp),
                fontWeight = if (isGift) FontWeight.SemiBold else FontWeight.Normal,
                color = baseColor
            )
        }
    }
}

@Composable
internal fun RoomMentionSuggestionBar(
    candidates: List<Pair<String, String>>,
    onSelectHandle: (String) -> Unit
) {
    val isDark = LocalVdaaDarkTheme.current
    Surface(
        color = if (isDark) VdaaMidnightDeep.copy(alpha = 0.94f) else VdaaSurfaceElevated.copy(alpha = 0.98f),
        border = BorderStroke(0.75.dp, VdaaTeal.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("room_mention_suggestions")
    ) {
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items(candidates, key = { it.first }) { (uid, handle) ->
                Surface(
                    onClick = { onSelectHandle(handle) },
                    color = VdaaTeal.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, VdaaTeal.copy(alpha = 0.55f)),
                    modifier = Modifier.testTag("mention_suggestion_$uid")
                ) {
                    Text(
                        text = "@$handle",
                        style = MaterialTheme.typography.labelMedium,
                        color = VdaaTeal,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}

internal fun extractActiveMentionQuery(draft: String): String? {
    val match = Regex("(?:^|\\s)@([A-Za-z0-9_.-]*)$").find(draft) ?: return null
    return match.groupValues[1]
}

internal fun insertMentionToken(draft: String, handle: String): String {
    val cleanHandle = handle.trim().replace(" ", "_")
    val match = Regex("(?:^|\\s)@([A-Za-z0-9_.-]*)$").find(draft) ?: return "$draft@$cleanHandle "
    val atIndex = draft.indexOf('@', startIndex = match.range.first)
    if (atIndex < 0) return "$draft@$cleanHandle "
    return (draft.substring(0, atIndex) + "@$cleanHandle ").take(300)
}

@Composable
internal fun RoomControlDock(
    mySeat: RoomSeat?,
    speakerphoneOn: Boolean,
    deafened: Boolean = false,
    pushToTalkEnabled: Boolean = false,
    showEmojiPicker: Boolean = false,
    chatDraft: String,
    onChatDraftChange: (String) -> Unit,
    onSendChat: () -> Unit,
    onToggleEmojiPicker: () -> Unit = {},
    onToggleMic: () -> Unit,
    onPushToTalkPressChange: (Boolean) -> Unit = {},
    onToggleSpeaker: () -> Unit,
    onToggleDeafen: () -> Unit = {},
    onOpenGifts: () -> Unit,
    isMyMicSpeaking: Boolean = false,
    myMicLevel: Float = 0f
) {
    val isDark = LocalVdaaDarkTheme.current
    Surface(
        color = if (isDark) VdaaMidnightDeep.copy(alpha = 0.94f) else VdaaSurface.copy(alpha = 0.98f),
        border = BorderStroke(0.75.dp, VdaaOutline.copy(alpha = if (isDark) 0.52f else 0.72f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (mySeat != null) {
                val dockMicShakeX: Float
                val dockMicRot: Float
                val dockMicWave: Float
                if (isMyMicSpeaking) {
                    val dockTransition = rememberInfiniteTransition(label = "dock_mic_vibrate")
                    val sx by dockTransition.animateFloat(
                        initialValue = -2.2f,
                        targetValue = 2.2f,
                        animationSpec = infiniteRepeatable(tween(70, easing = LinearEasing), RepeatMode.Reverse),
                        label = "dock_mic_shake_x"
                    )
                    val sr by dockTransition.animateFloat(
                        initialValue = -12f,
                        targetValue = 12f,
                        animationSpec = infiniteRepeatable(tween(70, easing = LinearEasing), RepeatMode.Reverse),
                        label = "dock_mic_rot"
                    )
                    val sw by dockTransition.animateFloat(
                        initialValue = 0f,
                        targetValue = 1f,
                        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart),
                        label = "dock_mic_wave"
                    )
                    dockMicShakeX = sx
                    dockMicRot = sr
                    dockMicWave = sw
                } else {
                    dockMicShakeX = 0f
                    dockMicRot = 0f
                    dockMicWave = 0f
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(48.dp)
                ) {
                    if (isMyMicSpeaking) {
                        val boost = myMicLevel.coerceIn(0f, 1f) * 0.16f
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .graphicsLayer {
                                    val s = 1.0f + dockMicWave * (0.28f + boost)
                                    scaleX = s
                                    scaleY = s
                                    alpha = (1f - dockMicWave) * 0.85f
                                }
                                .border(2.dp, VdaaGreen, CircleShape)
                        )
                    }
                    val micBgColor = when {
                        isMyMicSpeaking -> VdaaGreen
                        mySeat.canSpeak -> VdaaTeal
                        pushToTalkEnabled -> VdaaSurfaceElevated
                        else -> VdaaErrorContainer
                    }
                    val micIconTint = when {
                        isMyMicSpeaking -> Color.White
                        mySeat.canSpeak -> VdaaMidnightDeep
                        pushToTalkEnabled -> VdaaGold
                        else -> VdaaError
                    }
                    if (pushToTalkEnabled) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(micBgColor)
                                .border(1.5.dp, if (mySeat.canSpeak) VdaaGreen else VdaaGold, CircleShape)
                                .pointerInput(mySeat.seatNumber, mySeat.micPermission, pushToTalkEnabled) {
                                    detectTapGestures(
                                        onPress = {
                                            onPushToTalkPressChange(true)
                                            try {
                                                tryAwaitRelease()
                                            } finally {
                                                onPushToTalkPressChange(false)
                                            }
                                        }
                                    )
                                }
                                .testTag("room_mic_toggle")
                        ) {
                            Icon(
                                imageVector = if (mySeat.canSpeak) Icons.Rounded.Mic else Icons.Rounded.MicOff,
                                contentDescription = "Hold to speak microphone",
                                tint = micIconTint,
                                modifier = Modifier
                                    .size(20.dp)
                                    .graphicsLayer {
                                        translationX = dockMicShakeX
                                        rotationZ = dockMicRot
                                    }
                            )
                            Text(
                                text = "HOLD",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 7.sp, lineHeight = 8.sp),
                                color = if (mySeat.canSpeak) VdaaMidnightDeep else VdaaGold,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = 3.dp)
                            )
                        }
                    } else {
                        IconButton(
                            onClick = onToggleMic,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(micBgColor)
                                .testTag("room_mic_toggle")
                        ) {
                            Icon(
                                imageVector = if (mySeat.canSpeak) Icons.Rounded.Mic else Icons.Rounded.MicOff,
                                contentDescription = stringResource(id = R.string.cd_mic_toggle),
                                tint = micIconTint,
                                modifier = Modifier.graphicsLayer {
                                    translationX = dockMicShakeX
                                    rotationZ = dockMicRot
                                }
                            )
                        }
                    }
                }
            }

            IconButton(
                onClick = onToggleSpeaker,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(VdaaSurface)
                    .testTag("room_speaker_toggle")
            ) {
                Icon(
                    imageVector = if (speakerphoneOn) Icons.AutoMirrored.Rounded.VolumeUp else Icons.Rounded.Hearing,
                    contentDescription = if (speakerphoneOn) "Switch to earpiece" else "Switch to loudspeaker",
                    tint = if (speakerphoneOn) VdaaAccent else VdaaTeal
                )
            }

            IconButton(
                onClick = onToggleDeafen,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(if (deafened) VdaaErrorContainer else VdaaSurface)
                    .testTag("room_deafen_toggle")
            ) {
                Icon(
                    imageVector = if (deafened) Icons.Rounded.HeadsetOff else Icons.Rounded.Headset,
                    contentDescription = if (deafened) "Undeafen audio" else "Deafen room audio",
                    tint = if (deafened) VdaaError else VdaaTextSecondary
                )
            }

            OutlinedTextField(
                value = chatDraft,
                onValueChange = { onChatDraftChange(it.take(300)) },
                placeholder = {
                    Text(
                        text = if (mySeat == null) "Chat or tap a seat..." else "Say something...",
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(
                    onSend = {
                        if (chatDraft.isNotBlank()) onSendChat()
                    }
                ),
                shape = RoundedCornerShape(24.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = VdaaSurface,
                    unfocusedContainerColor = VdaaSurface,
                    focusedBorderColor = VdaaAccent,
                    unfocusedBorderColor = VdaaOutline.copy(alpha = 0.4f)
                ),
                leadingIcon = {
                    IconButton(
                        onClick = onToggleEmojiPicker,
                        modifier = Modifier.testTag("room_emoji_toggle_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EmojiEmotions,
                            contentDescription = "Open full emoji picker",
                            tint = if (showEmojiPicker) VdaaGold else VdaaTextSecondary
                        )
                    }
                },
                trailingIcon = {
                    if (chatDraft.isNotBlank()) {
                        IconButton(onClick = onSendChat, modifier = Modifier.testTag("room_send_chat")) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = stringResource(id = R.string.cd_send_message),
                                tint = VdaaAccent
                            )
                        }
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("room_chat_input")
            )

            IconButton(
                onClick = onOpenGifts,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(VdaaGold.copy(alpha = 0.16f))
                    .testTag("room_gift_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.CardGiftcard,
                    contentDescription = stringResource(id = R.string.cd_gift_store),
                    tint = VdaaGold
                )
            }
        }
    }
}

private data class InspectedRoomUser(
    val uid: String,
    val displayName: String,
    val roleSubtitle: String,
    val startWithReport: Boolean
)

