package com.example.ui.screens

import com.example.ui.components.CallReportSheet
import androidx.compose.material.icons.rounded.Flag
import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.audio.VoiceCommandAction
import com.example.data.audio.VoiceCommandController
import com.example.data.jitsi.JitsiBridgeState
import com.example.data.jitsi.JitsiSessionPhase
import com.example.data.model.CallSession
import com.example.data.model.Friendship
import com.example.data.model.VdaaCatalog
import com.example.data.model.filterEligibleCallHistory
import androidx.compose.animation.core.LinearEasing
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.ui.theme.VdaaGreen
import com.example.ui.components.VoiceRingCover
import com.example.ui.components.SettingsSwitchRow
import com.example.ui.components.CallRoundActionControl
import com.example.ui.components.CallAudioPanel
import com.example.ui.components.AvatarBubble
import com.example.ui.components.GiftOverlayComponent
import com.example.ui.components.ThemeModeToggleButton
import com.example.ui.components.VdaaEmptyStateCard
import com.example.ui.components.VdaaPrimaryButton
import com.example.ui.components.VdaaLiveBadge
import com.example.ui.components.VdaaSectionHeader
import com.example.ui.components.VdaaStudioCard
import com.example.ui.theme.VdaaAccent
import com.example.ui.theme.VdaaCorners
import com.example.ui.theme.VdaaError
import com.example.ui.theme.VdaaMidnight
import com.example.ui.theme.VdaaMidnightDeep
import com.example.ui.theme.VdaaOnAccent
import com.example.ui.theme.VdaaOnError
import com.example.ui.theme.VdaaSurface
import com.example.ui.theme.VdaaSurfaceElevated
import com.example.ui.theme.VdaaTextMuted
import com.example.ui.theme.VdaaTextPrimary
import com.example.ui.theme.VdaaTextSecondary
import com.example.ui.viewmodel.RandomCallViewModel
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RandomCallScreen(
    viewModel: RandomCallViewModel,
    currentUserId: String,
    friendships: List<Friendship> = emptyList(),
    isSelfHosted: Boolean = false,
    onCallEndedWithSummary: ((CallEndedSummaryData) -> Unit)? = null,
    onOpenRemoteScreenViewer: () -> Unit = {},
    isInActiveRoom: Boolean = false,
    activeRoomTitle: String? = null,
    onExitRoomFirst: (() -> Unit)? = null,
    onReturnToRoom: (() -> Unit)? = null,
    adsEnabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val friendIds = remember(friendships, currentUserId) {
        friendships.filter { it.isMutualFollow() }
            .map { if (it.user1Id == currentUserId) it.user2Id else it.user1Id }
            .toSet()
    }
    val selectedLanguage by viewModel.selectedLanguage.collectAsStateWithLifecycle()
    val selectedInterests by viewModel.selectedInterests.collectAsStateWithLifecycle()
    val queueEntry by viewModel.queueEntry.collectAsStateWithLifecycle()
    val isRandomSearchActive by viewModel.isRandomSearchActive.collectAsStateWithLifecycle()
    val callSessions by viewModel.callSessions.collectAsStateWithLifecycle()
    val acceptingCallId by viewModel.acceptingSessionIdFlow.collectAsStateWithLifecycle()
    val callTimer by viewModel.callTimerSeconds.collectAsStateWithLifecycle()
    val isMicMuted by viewModel.isMicMuted.collectAsStateWithLifecycle()
    val micLevel by viewModel.micLevel.collectAsStateWithLifecycle()
    val speakerOn by viewModel.speakerphoneOn.collectAsStateWithLifecycle()
    val audioOutputLabel by viewModel.audioOutputLabel.collectAsStateWithLifecycle()
    val masterVolume by viewModel.masterVolume.collectAsStateWithLifecycle()
    val jitsiState by viewModel.jitsiState.collectAsStateWithLifecycle()
    val jitsiConfig by viewModel.jitsiConfig.collectAsStateWithLifecycle()
    val feedback by viewModel.feedback.collectAsStateWithLifecycle()
    val pendingSecondsLeft by viewModel.pendingSecondsLeft.collectAsStateWithLifecycle()
    val walletState by viewModel.walletState.collectAsStateWithLifecycle()
    val activeGiftEffect by viewModel.activeGiftEffect.collectAsStateWithLifecycle()
    val hardwareVolumeHudTick by viewModel.hardwareVolumeHudTick.collectAsStateWithLifecycle()
    val callAudioPrefs by viewModel.callAudioPrefs.collectAsStateWithLifecycle()
    val vmFriendIds by viewModel.friendIds.collectAsStateWithLifecycle()
    val lastRandomCaller by viewModel.lastRandomCaller.collectAsStateWithLifecycle()
    val isWaitingToReconnect by viewModel.isWaitingToReconnectLastCaller.collectAsStateWithLifecycle()
    val isLastCallerTryingToReconnect by viewModel.isLastCallerTryingToReconnect.collectAsStateWithLifecycle()
    val vmIsInActiveRoom by viewModel.isInActiveRoom.collectAsStateWithLifecycle()
    val vmActiveRoomTitle by viewModel.activeRoomTitle.collectAsStateWithLifecycle()
    val inRoomGuardActive = isInActiveRoom || vmIsInActiveRoom
    val resolvedRoomTitle = (activeRoomTitle ?: vmActiveRoomTitle)?.takeIf { it.isNotBlank() }
    val combinedFriendIds = remember(friendIds, vmFriendIds) { friendIds + vmFriendIds }

    var showGiftDialog by remember { mutableStateOf(false) }
    var showCallSettingsDialog by remember { mutableStateOf(false) }
    var showVolumeHud by remember { mutableStateOf(false) }
    LaunchedEffect(hardwareVolumeHudTick) {
        if (hardwareVolumeHudTick > 0L) {
            showVolumeHud = true
            delay(2000L)
            showVolumeHud = false
        }
    }

    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> hasAudioPermission = granted }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(feedback) {
        feedback?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearFeedback()
        }
    }

    LaunchedEffect(Unit) {
        viewModel.prewarmForCall()
    }

    val activeCall = remember(callSessions, acceptingCallId) {
        callSessions.firstOrNull { it.status == "active" }
            ?: acceptingCallId?.let { id ->
                callSessions.firstOrNull { it.id == id && it.status == "pending" }
            }
    }
    val pendingCall = remember(callSessions, activeCall?.id) {
        callSessions
            .filter { it.status == "pending" && it.id != activeCall?.id }
            .maxByOrNull { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
    }
    val historyCalls = remember(callSessions, currentUserId, combinedFriendIds) {
        filterEligibleCallHistory(
            sessions = callSessions,
            currentUserId = currentUserId,
            friendIds = combinedFriendIds
        )
    }

    val isLiveCallVoiceReady = activeCall != null && hasAudioPermission
    DisposableEffect(isLiveCallVoiceReady, activeCall?.id, viewModel) {
        if (!isLiveCallVoiceReady) {
            viewModel.setVoiceCommandPcmConsumer(null)
            viewModel.setVoiceCommandPipeActive(false)
            onDispose { }
        } else {
            val controller = VoiceCommandController(
                context = context,
                onCommand = { action ->
                    viewModel.setMicMuted(
                        muted = action == VoiceCommandAction.MUTE_SELF,
                        hasPermission = true,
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

    LaunchedEffect(hasAudioPermission) {
        if (activeCall != null && hasAudioPermission) {
            viewModel.syncActiveCall(activeCall, true, jitsiConfig)
        }
    }

    val haptics = LocalHapticFeedback.current
    Box(modifier = modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = VdaaMidnight,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(snackbarHostState) }
        ) { innerPadding ->
            val topHeader: @Composable () -> Unit = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Calls",
                            style = MaterialTheme.typography.headlineMedium,
                            color = VdaaTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Meet someone new, one to one",
                            style = MaterialTheme.typography.bodySmall,
                            color = VdaaTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        IconButton(
                            onClick = { showCallSettingsDialog = true },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(48.dp)
                                .testTag("call_settings_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = "Call sound settings",
                                tint = VdaaTextPrimary
                            )
                        }
                        ThemeModeToggleButton(compactIconOnly = true)
                    }
                }
            }

            fun LazyListScope.addRoomGuardSection() {
                if (inRoomGuardActive && activeCall == null) {
                    item(key = "active_room_guard_banner") {
                        VdaaStudioCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("random_call_room_guard_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "You're in ${resolvedRoomTitle ?: "a voice room"}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = VdaaTextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Leave the room to start a random call.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = VdaaTextSecondary
                                )
                                if (onExitRoomFirst != null || onReturnToRoom != null) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 8.dp)
                                    ) {
                                        if (onExitRoomFirst != null) {
                                            VdaaPrimaryButton(
                                                text = "Leave room",
                                                onClick = onExitRoomFirst,
                                                modifier = Modifier.weight(1f),
                                                testTag = "random_call_exit_room_btn"
                                            )
                                        }
                                        if (onReturnToRoom != null) {
                                            VdaaPrimaryButton(
                                                text = "Back to room",
                                                onClick = onReturnToRoom,
                                                tonal = true,
                                                modifier = Modifier.weight(1f),
                                                testTag = "random_call_return_room_btn"
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            fun LazyListScope.addPrimaryStageSection() {
                if (activeCall != null) {
                    item(key = "active_call_stage") {
                        val activePartnerId = if (activeCall.callerId == currentUserId) activeCall.calleeId else activeCall.callerId
                        val canShareScreen = remember(activeCall, currentUserId, combinedFriendIds) {
                            RandomCallViewModel.canShareScreenInCall(activeCall, currentUserId, combinedFriendIds)
                        }
                        ActiveCallStageCard(
                            session = activeCall,
                            currentUserId = currentUserId,
                            timerSeconds = callTimer,
                            isMicMuted = isMicMuted,
                            micLevel = micLevel,
                            speakerOn = speakerOn,
                            audioOutputLabel = audioOutputLabel,
                            masterVolume = masterVolume,
                            isAlreadyFriend = activePartnerId in combinedFriendIds,
                            canShareScreen = canShareScreen,
                            isLocalScreenSharing = jitsiState.isLocalScreenSharing,
                            remoteScreenSharingName = if (canShareScreen && jitsiState.remoteScreenSharingActive) {
                                jitsiState.remoteScreenSharingName ?: activeCall.partnerNameFor(currentUserId).ifBlank { "Friend" }
                            } else {
                                null
                            },
                            coinBalance = walletState.coinBalance,
                            isSafetyAdmin = viewModel.isSafetyAdmin,
                            jitsiState = jitsiState,
                            isSelfHosted = isSelfHosted || jitsiConfig.isSelfHosted,
                            onToggleScreenShare = {
                                viewModel.toggleScreenShare(activeCall, combinedFriendIds)
                            },
                            onOpenRemoteScreenViewer = onOpenRemoteScreenViewer,
                            adsEnabled = adsEnabled,
                            onToggleMic = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                val permGranted = hasAudioPermission ||
                                    ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                                    PackageManager.PERMISSION_GRANTED
                                if (!permGranted) {
                                    permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                } else {
                                    if (!hasAudioPermission) hasAudioPermission = true
                                    viewModel.toggleMic(true)
                                }
                            },
                            onToggleSpeaker = viewModel::toggleSpeaker,
                            onSelectSpeakerphone = viewModel::setSpeakerphone,
                            onSetMasterVolume = viewModel::setMasterVolume,
                            noiseCancellationEnabled = callAudioPrefs.noiseCancellationEnabled,
                            farFieldVoiceBoostEnabled = callAudioPrefs.farFieldVoiceBoostEnabled,
                            onToggleNoiseCancellation = viewModel::setNoiseCancellationEnabled,
                            onToggleFarFieldVoiceBoost = viewModel::setFarFieldVoiceBoostEnabled,
                            onOpenGiftStore = { showGiftDialog = true },
                            onAddFriend = {
                                val partnerId = if (activeCall.callerId == currentUserId) activeCall.calleeId else activeCall.callerId
                                val partnerName = if (activeCall.callerId == currentUserId) activeCall.calleeName else activeCall.callerName
                                viewModel.sendFriendRequest(partnerId, partnerName)
                            },
                            onReport = { reason ->
                                val partnerId = if (activeCall.callerId == currentUserId) activeCall.calleeId else activeCall.callerId
                                viewModel.reportUser(partnerId, "Voice call: $reason")
                            },
                            onBlock = {
                                val partnerId = if (activeCall.callerId == currentUserId) activeCall.calleeId else activeCall.callerId
                                val partnerName = if (activeCall.callerId == currentUserId) activeCall.calleeName else activeCall.callerName
                                viewModel.blockUser(partnerId, partnerName)
                                onCallEndedWithSummary?.invoke(
                                    CallEndedSummaryData(
                                        title = partnerName.ifBlank { "Voice Match" },
                                        partnerId = if (activeCall.callerId == currentUserId) activeCall.calleeId else activeCall.callerId,
                                        subtitle = "1-to-1 Random Voice Call",
                                        durationSeconds = callTimer,
                                        isVoiceRoom = false
                                    )
                                )
                                viewModel.endCall(activeCall.id)
                            },
                            onReconnectJitsi = {
                                val permGranted = hasAudioPermission ||
                                    ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                                    PackageManager.PERMISSION_GRANTED
                                if (!permGranted) {
                                    permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                } else {
                                    if (!hasAudioPermission) hasAudioPermission = true
                                    viewModel.reconnectJitsi(activeCall, true, jitsiConfig)
                                }
                            },
                            onEndCall = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                val partnerName = if (activeCall.callerId == currentUserId) activeCall.calleeName else activeCall.callerName
                                onCallEndedWithSummary?.invoke(
                                    CallEndedSummaryData(
                                        title = partnerName.ifBlank { "Voice Match" },
                                        partnerId = if (activeCall.callerId == currentUserId) activeCall.calleeId else activeCall.callerId,
                                        subtitle = "1-to-1 Random Voice Call",
                                        durationSeconds = callTimer,
                                        isVoiceRoom = false
                                    )
                                )
                                viewModel.endCall(activeCall.id)
                            }
                        )
                    }
                } else if (pendingCall != null) {
                    item(key = "pending_call_stage") {
                        PendingMatchCard(
                            session = pendingCall,
                            currentUserId = currentUserId,
                            secondsLeft = pendingSecondsLeft,
                            acceptBlockedByRoom = inRoomGuardActive && pendingCall.callType != "group",
                            onAccept = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                if (!hasAudioPermission) permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                viewModel.acceptMatch(pendingCall, hasAudioPermission, jitsiConfig)
                            },
                            onReject = { viewModel.rejectMatch(pendingCall.id) }
                        )
                    }
                } else if (isRandomSearchActive) {
                    item(key = "searching_radar_stage") {
                        SearchingRadarCard(
                            language = queueEntry?.language?.takeIf { it.isNotBlank() } ?: selectedLanguage,
                            onCancel = viewModel::cancelMatching
                        )
                    }
                } else {
                    item(key = "find_call_card") {
                        FindCallCard(
                            enabled = !inRoomGuardActive,
                            onFind = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                if (!hasAudioPermission) {
                                    permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                                viewModel.startMatching()
                            }
                        )
                    }
                    lastRandomCaller?.let { caller ->
                        item(key = "reconnect_last_caller") {
                            LastCallerCard(
                                callerName = caller.partnerName.ifBlank { "Last caller" },
                                isWaiting = isWaitingToReconnect,
                                callerIsWaiting = isLastCallerTryingToReconnect,
                                enabled = !inRoomGuardActive,
                                onTap = {
                                    if (!hasAudioPermission) {
                                        permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                    if (isWaitingToReconnect) {
                                        viewModel.cancelReconnectLastCaller()
                                    } else {
                                        viewModel.requestReconnectLastCaller()
                                    }
                                }
                            )
                        }
                    }
                    item(key = "match_preferences_card") {
                        VdaaStudioCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Who do you want to talk to?",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = VdaaTextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text("Language", style = MaterialTheme.typography.labelLarge, color = VdaaTextSecondary)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    VdaaCatalog.matchLanguages.forEach { (code, label) ->
                                        MatchChip(
                                            label = label,
                                            selected = selectedLanguage == code,
                                            onClick = { viewModel.setLanguage(code) }
                                        )
                                    }
                                }
                                Text("Interests (pick 1 to 5)", style = MaterialTheme.typography.labelLarge, color = VdaaTextSecondary)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    VdaaCatalog.matchInterests.forEach { interest ->
                                        MatchChip(
                                            label = interest,
                                            selected = interest in selectedInterests,
                                            onClick = { viewModel.toggleInterest(interest) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            fun LazyListScope.addCallHistorySection() {
                item(key = "call_history_header") {
                    VdaaSectionHeader(
                        title = "Recent calls",
                        badgeText = historyCalls.size.takeIf { it > 0 }?.toString(),
                        badgeColor = VdaaTextSecondary
                    )
                }

                if (historyCalls.isEmpty()) {
                    item(key = "call_history_empty") {
                        VdaaEmptyStateCard(
                            icon = Icons.Rounded.History,
                            title = "No call history yet",
                            subtitle = "A random call shows up here once you both become friends.",
                            accentColor = VdaaAccent
                        )
                    }
                } else {
                    items(historyCalls, key = { it.id }) { session ->
                        val isCaller = session.callerId == currentUserId
                        val partnerId = if (isCaller) session.calleeId else session.callerId
                        val partnerName = if (isCaller) session.calleeName else session.callerName
                        VdaaStudioCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    AvatarBubble(name = partnerName, size = 44.dp)
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            text = partnerName,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = VdaaTextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = callHistoryLine(session),
                                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                            color = VdaaTextSecondary
                                        )
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (partnerId.isNotBlank()) {
                                        IconButton(
                                            onClick = { viewModel.callPartnerAgain(partnerId, partnerName) },
                                            modifier = Modifier
                                                .size(48.dp)
                                                .testTag("history_call_again_${session.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.PhoneInTalk,
                                                contentDescription = "Call $partnerName again",
                                                tint = VdaaAccent
                                            )
                                        }
                                        if (partnerId in combinedFriendIds) {
                                            Text(
                                                text = "Friends",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = VdaaTextSecondary,
                                                modifier = Modifier
                                                    .padding(start = 4.dp, end = 10.dp)
                                                    .testTag("history_friends_badge_${session.id}")
                                            )
                                        } else {
                                            IconButton(
                                                onClick = { viewModel.sendFriendRequest(partnerId, partnerName) },
                                                modifier = Modifier
                                                    .size(48.dp)
                                                    .testTag("history_add_friend_${session.id}")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.PersonAdd,
                                                    contentDescription = "Add $partnerName as friend",
                                                    tint = VdaaTextPrimary
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                val useTwoPane = maxWidth >= 720.dp
                if (useTwoPane) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 1040.dp)
                            .align(Alignment.TopCenter)
                            .padding(horizontal = 20.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        topHeader()
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.spacedBy(18.dp)
                        ) {
                            LazyColumn(
                                modifier = Modifier
                                    .weight(1.08f)
                                    .fillMaxHeight(),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                addRoomGuardSection()
                                addPrimaryStageSection()
                            }
                            LazyColumn(
                                modifier = Modifier
                                    .weight(0.92f)
                                    .fillMaxHeight(),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                addCallHistorySection()
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 680.dp)
                            .align(Alignment.TopCenter),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        item(key = "random_call_header") { topHeader() }
                        addRoomGuardSection()
                        addPrimaryStageSection()
                        addCallHistorySection()
                    }
                }
            }
        }

        if (showGiftDialog && activeCall != null) {
            val isCaller = activeCall.callerId == currentUserId
            val partnerId = if (isCaller) activeCall.calleeId else activeCall.callerId
            val partnerName = if (isCaller) activeCall.calleeName else activeCall.callerName
            GiftStoreDialog(
                coinBalance = walletState.coinBalance,
                speakers = emptyList(),
                hostId = partnerId,
                hostName = partnerName,
                isSafetyAdmin = viewModel.isSafetyAdmin,
                onDismiss = { showGiftDialog = false },
                onSendGift = { _, _, gift ->
                    showGiftDialog = false
                    viewModel.sendGiftToCallPartner(activeCall, gift)
                }
            )
        }

        // Transient Hardware Volume HUD (shows fine-grained % down to 2%)
        AnimatedVisibility(
            visible = showVolumeHud && activeCall != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 56.dp)
        ) {
            Surface(
                color = VdaaSurface.copy(alpha = 0.96f),
                shape = VdaaCorners.pill,
                modifier = Modifier.testTag("call_hardware_volume_hud")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = when {
                            masterVolume <= 0.005f -> Icons.AutoMirrored.Rounded.VolumeOff
                            masterVolume < 0.4f -> Icons.AutoMirrored.Rounded.VolumeDown
                            else -> Icons.AutoMirrored.Rounded.VolumeUp
                        },
                        contentDescription = "Hardware call volume",
                        tint = VdaaAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Call volume ${(masterVolume * 100).roundToInt()}%",
                        style = MaterialTheme.typography.labelLarge,
                        color = VdaaTextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        if (showCallSettingsDialog) {
            CallSoundSettingsDialog(
                callingSoundEnabled = callAudioPrefs.callingSoundEnabled,
                receivingToneEnabled = callAudioPrefs.receivingToneEnabled,
                noiseCancellationEnabled = callAudioPrefs.noiseCancellationEnabled,
                farFieldVoiceBoostEnabled = callAudioPrefs.farFieldVoiceBoostEnabled,
                onToggleCallingSound = viewModel::setCallingSoundEnabled,
                onToggleReceivingTone = viewModel::setReceivingToneEnabled,
                onToggleNoiseCancellation = viewModel::setNoiseCancellationEnabled,
                onToggleFarFieldVoiceBoost = viewModel::setFarFieldVoiceBoostEnabled,
                onDismiss = { showCallSettingsDialog = false }
            )
        }

        GiftOverlayComponent(
            giftEvent = activeGiftEffect,
            onFinished = viewModel::dismissCurrentGiftEffect
        )
    }
}

@Composable
internal fun CallSoundSettingsDialog(
    callingSoundEnabled: Boolean,
    receivingToneEnabled: Boolean,
    noiseCancellationEnabled: Boolean = true,
    farFieldVoiceBoostEnabled: Boolean = true,
    onToggleCallingSound: (Boolean) -> Unit,
    onToggleReceivingTone: (Boolean) -> Unit,
    onToggleNoiseCancellation: (Boolean) -> Unit = {},
    onToggleFarFieldVoiceBoost: (Boolean) -> Unit = {},
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = VdaaSurface,
        title = {
            Text(
                text = "Call settings",
                style = MaterialTheme.typography.titleLarge,
                color = VdaaTextPrimary,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .testTag("call_settings_dialog")
            ) {
                CallSettingSwitch(
                    icon = Icons.Rounded.GraphicEq,
                    title = "Noise cancellation",
                    subtitle = "Reduces fan, AC and background noise",
                    checked = noiseCancellationEnabled,
                    onCheckedChange = onToggleNoiseCancellation,
                    testTag = "toggle_call_noise_cancellation_switch"
                )
                CallSettingSwitch(
                    icon = Icons.Rounded.RecordVoiceOver,
                    title = "Voice boost",
                    subtitle = "Makes distant and quiet voices clearer",
                    checked = farFieldVoiceBoostEnabled,
                    onCheckedChange = onToggleFarFieldVoiceBoost,
                    testTag = "toggle_call_voice_boost_switch"
                )
                CallSettingSwitch(
                    icon = Icons.Rounded.PhoneInTalk,
                    title = "Calling sound",
                    subtitle = "Plays while you search or ring a friend",
                    checked = callingSoundEnabled,
                    onCheckedChange = onToggleCallingSound,
                    testTag = "toggle_calling_sound_switch"
                )
                CallSettingSwitch(
                    icon = Icons.Rounded.NotificationsActive,
                    title = "Incoming ringtone",
                    subtitle = "Plays when a friend calls you",
                    checked = receivingToneEnabled,
                    onCheckedChange = onToggleReceivingTone,
                    testTag = "toggle_receiving_tone_switch"
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("close_call_settings_btn")
            ) {
                Text("Done", color = VdaaAccent, fontWeight = FontWeight.Bold)
            }
        }
    )
}

/** Drops the row's side padding, because the dialog already has its own. */
@Composable
private fun CallSettingSwitch(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    SettingsSwitchRow(
        icon = icon,
        title = title,
        subtitle = subtitle,
        checked = checked,
        onCheckedChange = onCheckedChange,
        contentPadding = PaddingValues(vertical = 8.dp),
        testTag = testTag
    )
}

@Composable
private fun FindCallCard(enabled: Boolean, onFind: () -> Unit) {
    Box(modifier = Modifier.fillMaxWidth().clip(VdaaCorners.extraLarge)) {
        VoiceRingCover(seed = "random-call", modifier = Modifier.matchParentSize(), centerY = 0.08f, reach = 0.42f)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, top = 56.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "Talk to someone new",
                style = MaterialTheme.typography.headlineSmall,
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "We match you by language and interests. Calls last up to 60 minutes.",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.86f)
            )
            Spacer(modifier = Modifier.height(10.dp))
            VdaaPrimaryButton(
                text = "Find a call",
                onClick = onFind,
                enabled = enabled,
                modifier = Modifier.fillMaxWidth(),
                testTag = "find_random_call_button"
            )
        }
    }
}

@Composable
private fun LastCallerCard(
    callerName: String,
    isWaiting: Boolean,
    callerIsWaiting: Boolean,
    enabled: Boolean,
    onTap: () -> Unit
) {
    VdaaStudioCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AvatarBubble(name = callerName, size = 44.dp)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = callerName,
                    style = MaterialTheme.typography.titleMedium,
                    color = VdaaTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = when {
                        isWaiting -> "Waiting for them to tap Reconnect"
                        callerIsWaiting -> "Wants to talk to you again"
                        else -> "Your last call. Connects if you both tap."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (callerIsWaiting && !isWaiting) VdaaAccent else VdaaTextSecondary
                )
            }
            Button(
                onClick = onTap,
                enabled = enabled,
                shape = VdaaCorners.pill,
                contentPadding = PaddingValues(horizontal = 16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (callerIsWaiting && !isWaiting) VdaaAccent else VdaaSurfaceElevated,
                    contentColor = if (callerIsWaiting && !isWaiting) VdaaOnAccent else VdaaTextPrimary
                ),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("reconnect_last_caller_button")
            ) {
                Text(if (isWaiting) "Cancel" else "Reconnect", maxLines = 1, softWrap = false)
            }
        }
    }
}

@Composable
private fun MatchChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        shape = VdaaCorners.pill,
        label = { Text(text = label, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = VdaaAccent,
            selectedLabelColor = VdaaOnAccent,
            containerColor = VdaaSurfaceElevated,
            labelColor = VdaaTextPrimary
        ),
        border = null
    )
}

private fun callHistoryLine(session: CallSession): String {
    val length = if (session.durationSeconds >= 60) "${session.durationSeconds / 60} min" else "${session.durationSeconds} sec"
    val status = session.status.replace('_', ' ').replaceFirstChar { it.uppercase() }
    return "$status, $length"
}

@Composable
internal fun SearchingRadarCard(
    language: String,
    onCancel: () -> Unit
) {
    val transition = rememberInfiniteTransition(label = "radar")
    val spread by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Restart),
        label = "radar_spread"
    )
    val languageName = VdaaCatalog.matchLanguages.firstOrNull { it.first == language }?.second ?: language.replaceFirstChar { it.uppercase() }
    VdaaStudioCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val ringColor = VdaaAccent
            Box(
                modifier = Modifier
                    .size(176.dp)
                    .testTag("searching_random_loader")
                    .drawBehind {
                        repeat(3) { ring ->
                            val progress = (spread + ring / 3f) % 1f
                            drawCircle(
                                color = ringColor.copy(alpha = 0.45f * (1f - progress)),
                                radius = 36.dp.toPx() + (size.minDimension / 2f - 36.dp.toPx()) * progress,
                                style = Stroke(width = 2.dp.toPx())
                            )
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Surface(color = VdaaAccent, shape = CircleShape, modifier = Modifier.size(72.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.PhoneInTalk,
                            contentDescription = "Searching for match",
                            tint = VdaaOnAccent,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }
            }
            Text(
                text = "Finding someone for you",
                style = MaterialTheme.typography.titleLarge,
                color = VdaaTextPrimary,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Language: $languageName",
                style = MaterialTheme.typography.bodyMedium,
                color = VdaaTextSecondary
            )
            Spacer(modifier = Modifier.height(10.dp))
            VdaaPrimaryButton(
                text = "Cancel",
                onClick = onCancel,
                tonal = true,
                modifier = Modifier.fillMaxWidth(),
                testTag = "cancel_random_match_btn"
            )
        }
    }
}

@Composable
internal fun PendingMatchCard(
    session: CallSession,
    currentUserId: String,
    secondsLeft: Int = 30,
    acceptBlockedByRoom: Boolean = false,
    onAccept: () -> Unit,
    onReject: () -> Unit
) {
    val partnerName = if (session.callerId == currentUserId) session.calleeName else session.callerName
    val iAccepted = if (session.callerId == currentUserId) session.callerAccepted else session.calleeAccepted
    val isDirectCall = session.callType == "group"
    VdaaStudioCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            VdaaLiveBadge(
                label = if (isDirectCall) "Friend call" else "Match found",
                color = VdaaAccent
            )
            Spacer(modifier = Modifier.height(4.dp))
            AvatarBubble(name = partnerName, size = 96.dp)
            Text(
                text = partnerName,
                style = MaterialTheme.typography.headlineMedium,
                color = VdaaTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = when {
                    acceptBlockedByRoom -> "Leave your voice room to take this call"
                    iAccepted -> "Ringing $partnerName..."
                    else -> "Accept to start talking"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = VdaaTextSecondary
            )
            Text(
                text = "Expires in ${secondsLeft}s",
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                color = VdaaTextMuted,
                modifier = Modifier.testTag("pending_match_countdown")
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                VdaaPrimaryButton(
                    text = if (iAccepted) "Cancel call" else "Decline",
                    onClick = onReject,
                    tonal = true,
                    modifier = Modifier.weight(1f),
                    testTag = "pending_reject_call_btn"
                )
                if (!iAccepted) {
                    Button(
                        onClick = onAccept,
                        enabled = !acceptBlockedByRoom,
                        shape = VdaaCorners.pill,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VdaaGreen,
                            contentColor = VdaaMidnightDeep,
                            disabledContainerColor = VdaaSurfaceElevated,
                            disabledContentColor = VdaaTextMuted
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 50.dp)
                            .testTag("pending_accept_call_btn")
                    ) {
                        Text(
                            text = "Accept",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun ActiveCallStageCard(
    session: CallSession,
    currentUserId: String,
    timerSeconds: Long,
    isMicMuted: Boolean,
    micLevel: Float,
    speakerOn: Boolean,
    audioOutputLabel: String = if (speakerOn) "Loudspeaker" else "Earpiece",
    masterVolume: Float = 0.8f,
    isAlreadyFriend: Boolean = false,
    canShareScreen: Boolean = false,
    isLocalScreenSharing: Boolean = false,
    remoteScreenSharingName: String? = null,
    coinBalance: Long = 0L,
    isSafetyAdmin: Boolean = false,
    jitsiState: JitsiBridgeState,
    isSelfHosted: Boolean = false,
    onToggleScreenShare: () -> Unit = {},
    onOpenRemoteScreenViewer: () -> Unit = {},
    onToggleMic: () -> Unit,
    onToggleSpeaker: () -> Unit,
    onSelectSpeakerphone: (Boolean) -> Unit = { onToggleSpeaker() },
    onSetMasterVolume: (Float) -> Unit = {},
    noiseCancellationEnabled: Boolean = true,
    farFieldVoiceBoostEnabled: Boolean = true,
    onToggleNoiseCancellation: (Boolean) -> Unit = {},
    onToggleFarFieldVoiceBoost: (Boolean) -> Unit = {},
    onOpenGiftStore: () -> Unit = {},
    onAddFriend: () -> Unit,
    onBlock: () -> Unit,
    onReport: (reason: String) -> Unit = {},
    onReconnectJitsi: () -> Unit = {},
    onEndCall: () -> Unit,
    adsEnabled: Boolean = true
) {
    val partnerName = if (session.callerId == currentUserId) session.calleeName else session.callerName
    val mins = timerSeconds / 60
    val secs = timerSeconds % 60
    val formatted = "%02d:%02d".format(mins, secs)

    var reporting by remember(session.id) { mutableStateOf(false) }
    if (reporting) {
        CallReportSheet(onSubmit = onReport, onDismiss = { reporting = false })
    }

    VdaaStudioCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            VdaaLiveBadge(
                label = when (jitsiState.phase) {
                    JitsiSessionPhase.CONNECTED -> "Connected · $formatted"
                    JitsiSessionPhase.ERROR -> "Audio interrupted · $formatted"
                    else -> "Connecting audio · $formatted"
                },
                color = when (jitsiState.phase) {
                    JitsiSessionPhase.CONNECTED -> VdaaGreen
                    JitsiSessionPhase.ERROR -> VdaaError
                    else -> VdaaTextSecondary
                }
            )
            com.example.ui.components.AdMobCompactBanner(
                adsEnabled = adsEnabled,
                adUnitId = com.example.data.ads.AdManager.callBannerAdUnitId,
                placementTag = "admob_random_call_banner",
                modifier = Modifier.padding(top = 8.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))
            AvatarBubble(
                name = partnerName,
                size = 96.dp,
                isSpeaking = !isMicMuted,
                audioLevel = micLevel
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = partnerName,
                style = MaterialTheme.typography.headlineSmall,
                color = VdaaTextPrimary,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (jitsiState.phase != JitsiSessionPhase.CONNECTED && jitsiState.phase != JitsiSessionPhase.ERROR) {
                    CircularProgressIndicator(
                        color = VdaaAccent,
                        strokeWidth = 2.dp,
                        modifier = Modifier
                            .size(14.dp)
                            .testTag("connecting_call_loader")
                    )
                }
                if (jitsiState.statusDetail != "Standby") {
                    Text(
                        text = jitsiState.statusDetail,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (jitsiState.phase == JitsiSessionPhase.ERROR) VdaaError else VdaaTextSecondary
                    )
                }
            }
            if (session.callType == "random") {
                val remainingSec = (CallSession.MAX_RANDOM_CALL_SECONDS - timerSeconds).coerceAtLeast(0L)
                Text(
                    text = "%02d:%02d left of 60 minutes".format(remainingSec / 60L, remainingSec % 60L),
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = if (remainingSec <= 300L) VdaaError else VdaaTextMuted,
                    modifier = Modifier.testTag("random_call_time_limit_notice")
                )
            }
            if (jitsiState.phase == JitsiSessionPhase.ERROR || jitsiState.phase == JitsiSessionPhase.TERMINATED) {
                TextButton(
                    onClick = onReconnectJitsi,
                    modifier = Modifier.testTag("reconnect_jitsi_call_btn")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        tint = VdaaAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Reconnect audio", color = VdaaAccent)
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.Top
            ) {
                CallRoundActionControl(
                    icon = if (isMicMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                    label = if (isMicMuted) "Muted" else "Mic on",
                    contentDescription = "Toggle mic",
                    containerColor = if (isMicMuted) VdaaSurfaceElevated else VdaaGreen.copy(alpha = 0.18f),
                    contentColor = if (isMicMuted) VdaaError else VdaaGreen,
                    onClick = onToggleMic,
                    testTag = "active_call_mic_btn"
                )
                if (isAlreadyFriend) {
                    Box(modifier = Modifier.height(56.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = "Friends ✓",
                            style = MaterialTheme.typography.labelLarge,
                            color = VdaaTextSecondary,
                            modifier = Modifier.testTag("active_call_friends_badge")
                        )
                    }
                } else {
                    CallRoundActionControl(
                        icon = Icons.Rounded.PersonAdd,
                        label = "Add friend",
                        onClick = onAddFriend,
                        testTag = "active_call_add_friend_btn"
                    )
                }
                CallRoundActionControl(
                    icon = Icons.Rounded.Flag,
                    label = "Report",
                    contentDescription = "Report $partnerName",
                    onClick = { reporting = true },
                    testTag = "active_call_report_btn"
                )
                CallRoundActionControl(
                    icon = Icons.Rounded.Block,
                    label = "Block",
                    contentDescription = "Block user",
                    onClick = onBlock,
                    testTag = "active_call_block_btn"
                )
                CallRoundActionControl(
                    icon = Icons.Rounded.CallEnd,
                    label = "End",
                    contentDescription = "End call",
                    containerColor = VdaaError,
                    contentColor = VdaaOnError,
                    onClick = onEndCall,
                    testTag = "end_random_call_button"
                )
            }
            Spacer(modifier = Modifier.height(18.dp))
            Surface(
                color = VdaaSurfaceElevated,
                shape = VdaaCorners.pill,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.padding(4.dp)) {
                    // The first option also covers a connected headset, so it takes the live route's name.
                    AudioRouteOption(
                        icon = Icons.Rounded.Hearing,
                        label = audioOutputLabel.takeIf { !speakerOn && it.isNotBlank() } ?: "Earpiece",
                        selected = !speakerOn,
                        onClick = { onSelectSpeakerphone(false) },
                        testTag = "call_earpiece_btn",
                        modifier = Modifier.weight(1f)
                    )
                    AudioRouteOption(
                        icon = Icons.AutoMirrored.Rounded.VolumeUp,
                        label = "Speaker",
                        selected = speakerOn,
                        onClick = { onSelectSpeakerphone(true) },
                        testTag = "call_speaker_btn",
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            CallAudioPanel(
                volume = masterVolume,
                onVolumeChange = onSetMasterVolume,
                voiceBoostEnabled = farFieldVoiceBoostEnabled,
                onToggleVoiceBoost = onToggleFarFieldVoiceBoost,
                volumeTestTag = "call_volume_slider",
                voiceBoostTestTag = "call_voice_boost_toggle",
                containerColor = VdaaSurfaceElevated
            )
            if (canShareScreen) {
                Spacer(modifier = Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!remoteScreenSharingName.isNullOrBlank()) {
                        VdaaPrimaryButton(
                            text = "Watch $remoteScreenSharingName's screen",
                            onClick = onOpenRemoteScreenViewer,
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "active_call_watch_screen_btn"
                        )
                    }
                    VdaaPrimaryButton(
                        text = if (isLocalScreenSharing) "Stop sharing" else "Share my screen",
                        onClick = onToggleScreenShare,
                        tonal = !isLocalScreenSharing,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "active_call_screen_share_btn"
                    )
                }
            }
        }
    }
}

@Composable
private fun AudioRouteOption(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onClick,
        shape = VdaaCorners.pill,
        elevation = null,
        contentPadding = PaddingValues(horizontal = 8.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (selected) VdaaAccent else Color.Transparent,
            contentColor = if (selected) VdaaOnAccent else VdaaTextPrimary
        ),
        modifier = modifier
            .height(48.dp)
            .testTag(testTag)
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text(text = label, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
