package com.example.ui.screens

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
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ScreenShare
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.StopScreenShare
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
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
import com.example.ui.components.AvatarBubble
import com.example.ui.components.GiftOverlayComponent
import com.example.ui.components.ThemeModeToggleButton
import com.example.ui.components.VdaaEmptyStateCard
import com.example.ui.components.VdaaGradientButton
import com.example.ui.components.VdaaLiveBadge
import com.example.ui.components.VdaaSectionHeader
import com.example.ui.components.VdaaStudioCard
import com.example.ui.theme.LocalVdaaDarkTheme
import com.example.ui.theme.VdaaAccent
import com.example.ui.theme.VdaaError
import com.example.ui.theme.VdaaGold
import com.example.ui.theme.VdaaMidnight
import com.example.ui.theme.VdaaMidnightDeep
import com.example.ui.theme.VdaaOutline
import com.example.ui.theme.VdaaSurface
import com.example.ui.theme.VdaaSurfaceElevated
import com.example.ui.theme.VdaaTeal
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
    onOpenPrivateBrowser: () -> Unit = {},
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
                            text = "1-to-1 Voice",
                            style = MaterialTheme.typography.headlineMedium,
                            color = VdaaTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Random & friend calls",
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
                            accentBorder = VdaaGold.copy(alpha = 0.72f),
                            containerColor = VdaaGold.copy(alpha = 0.12f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("random_call_room_guard_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Surface(
                                        color = VdaaGold.copy(alpha = 0.2f),
                                        shape = CircleShape,
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Rounded.Groups,
                                                contentDescription = "Active voice room",
                                                tint = VdaaGold,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Voice Room Active",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = VdaaGold,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "You're staying in ${resolvedRoomTitle ?: "a voice room"}. Exit the room first before starting a random call.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = VdaaTextPrimary
                                        )
                                    }
                                }
                                if (onExitRoomFirst != null || onReturnToRoom != null) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        if (onExitRoomFirst != null) {
                                            Button(
                                                onClick = onExitRoomFirst,
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = VdaaGold,
                                                    contentColor = VdaaMidnightDeep
                                                ),
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(48.dp)
                                                    .testTag("random_call_exit_room_btn")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Rounded.ExitToApp,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = "Exit Room",
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                            }
                                        }
                                        if (onReturnToRoom != null) {
                                            OutlinedButton(
                                                onClick = onReturnToRoom,
                                                border = BorderStroke(1.dp, VdaaGold.copy(alpha = 0.65f)),
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(48.dp)
                                                    .testTag("random_call_return_room_btn")
                                            ) {
                                                Text(
                                                    text = "Back to Room",
                                                    color = VdaaTextPrimary,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    softWrap = false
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
                            onOpenPrivateBrowser = onOpenPrivateBrowser,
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
                            onBlock = {
                                val partnerId = if (activeCall.callerId == currentUserId) activeCall.calleeId else activeCall.callerId
                                val partnerName = if (activeCall.callerId == currentUserId) activeCall.calleeName else activeCall.callerName
                                viewModel.blockUser(partnerId, partnerName)
                                onCallEndedWithSummary?.invoke(
                                    CallEndedSummaryData(
                                        title = partnerName.ifBlank { "Voice Match" },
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
                    item(key = "match_preferences_card") {
                        VdaaStudioCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = "Match Preferences",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = VdaaTextPrimary,
                                    fontWeight = FontWeight.Bold
                                )

                                Text("Preferred Language", style = MaterialTheme.typography.labelLarge, color = VdaaTextSecondary)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    VdaaCatalog.matchLanguages.forEach { (code, label) ->
                                        val selected = selectedLanguage == code
                                        FilterChip(
                                            selected = selected,
                                            onClick = { viewModel.setLanguage(code) },
                                            shape = RoundedCornerShape(999.dp),
                                            label = {
                                                Text(
                                                    text = label,
                                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                                )
                                            },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = VdaaTeal,
                                                selectedLabelColor = Color.White,
                                                containerColor = VdaaSurfaceElevated,
                                                labelColor = VdaaTextSecondary
                                            ),
                                            border = FilterChipDefaults.filterChipBorder(
                                                enabled = true,
                                                selected = selected,
                                                borderColor = Color.Transparent,
                                                selectedBorderColor = Color.Transparent
                                            )
                                        )
                                    }
                                }

                                Text("Interests (1–5)", style = MaterialTheme.typography.labelLarge, color = VdaaTextSecondary)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    VdaaCatalog.matchInterests.forEach { interest ->
                                        val selected = interest in selectedInterests
                                        FilterChip(
                                            selected = selected,
                                            onClick = { viewModel.toggleInterest(interest) },
                                            shape = RoundedCornerShape(999.dp),
                                            label = {
                                                Text(
                                                    text = interest,
                                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                                )
                                            },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = VdaaAccent,
                                                selectedLabelColor = Color.White,
                                                containerColor = VdaaSurfaceElevated,
                                                labelColor = VdaaTextSecondary
                                            ),
                                            border = FilterChipDefaults.filterChipBorder(
                                                enabled = true,
                                                selected = selected,
                                                borderColor = Color.Transparent,
                                                selectedBorderColor = Color.Transparent
                                            )
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(4.dp))
                                VdaaGradientButton(
                                    text = if (inRoomGuardActive) "Exit Room First" else "Find Random Call",
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        if (!hasAudioPermission) {
                                            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                        }
                                        viewModel.startMatching()
                                    },
                                    enabled = !inRoomGuardActive,
                                    modifier = Modifier.fillMaxWidth(),
                                    testTag = "find_random_call_button"
                                )

                                if (lastRandomCaller != null) {
                                    val callerName = lastRandomCaller?.partnerName ?: "Last Caller"
                                    OutlinedButton(
                                        onClick = {
                                            if (!hasAudioPermission) {
                                                permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                            }
                                            if (isWaitingToReconnect) {
                                                viewModel.cancelReconnectLastCaller()
                                            } else {
                                                viewModel.requestReconnectLastCaller()
                                            }
                                        },
                                        enabled = !inRoomGuardActive,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("reconnect_last_caller_button"),
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(
                                            1.25.dp,
                                            when {
                                                isLastCallerTryingToReconnect -> VdaaTeal
                                                isWaitingToReconnect -> VdaaGold
                                                else -> VdaaOutline
                                            }
                                        ),
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            containerColor = when {
                                                isLastCallerTryingToReconnect -> VdaaTeal.copy(alpha = 0.16f)
                                                isWaitingToReconnect -> VdaaGold.copy(alpha = 0.12f)
                                                else -> Color.Transparent
                                            }
                                        )
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Refresh,
                                            contentDescription = null,
                                            tint = when {
                                                isLastCallerTryingToReconnect -> VdaaTeal
                                                isWaitingToReconnect -> VdaaGold
                                                else -> VdaaTextPrimary
                                            },
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = when {
                                                isWaitingToReconnect -> "Waiting for $callerName… (Tap to Cancel)"
                                                isLastCallerTryingToReconnect -> "$callerName wants to reconnect! Tap Now"
                                                else -> "Reconnect Last Caller"
                                            },
                                            style = MaterialTheme.typography.labelLarge,
                                            color = when {
                                                isLastCallerTryingToReconnect -> VdaaTeal
                                                isWaitingToReconnect -> VdaaGold
                                                else -> VdaaTextPrimary
                                            },
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = "Reconnects with $callerName only if both of you tap Reconnect.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isLastCallerTryingToReconnect) VdaaTeal else VdaaTextMuted
                                    )
                                }
                            }
                        }
                    }
                }
            }

            fun LazyListScope.addCallHistorySection() {
                item(key = "call_history_header") {
                    VdaaSectionHeader(
                        title = "Call History",
                        badgeText = historyCalls.size.takeIf { it > 0 }?.toString(),
                        badgeColor = VdaaTeal
                    )
                }

                if (historyCalls.isEmpty()) {
                    item(key = "call_history_empty") {
                        VdaaEmptyStateCard(
                            icon = Icons.Rounded.History,
                            title = "No call history yet",
                            subtitle = "Random calls appear here only after both users become friends.",
                            accentColor = VdaaTeal
                        )
                    }
                } else {
                    items(historyCalls, key = { it.id }) { session ->
                        val isCaller = session.callerId == currentUserId
                        val partnerId = if (isCaller) session.calleeId else session.callerId
                        val partnerName = if (isCaller) session.calleeName else session.callerName
                        VdaaStudioCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    AvatarBubble(name = partnerName, size = 38.dp)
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
                                            text = "${session.status.uppercase()} · ${session.durationSeconds}s",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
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
                                                tint = VdaaTeal
                                            )
                                        }
                                        if (partnerId in combinedFriendIds) {
                                            Surface(
                                                color = VdaaTeal.copy(alpha = 0.14f),
                                                shape = RoundedCornerShape(999.dp),
                                                border = BorderStroke(0.75.dp, VdaaTeal.copy(alpha = 0.5f)),
                                                modifier = Modifier.testTag("history_friends_badge_${session.id}")
                                            ) {
                                                Text(
                                                    text = "Friends ✓",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = VdaaTeal,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                )
                                            }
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
                                                    tint = VdaaGold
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
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, VdaaTeal.copy(alpha = 0.7f)),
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
                        tint = VdaaTeal,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Call Vol ${(masterVolume * 100).roundToInt()}%",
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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.Settings, contentDescription = null, tint = VdaaTeal)
                Text(
                    text = "Call Settings",
                    style = MaterialTheme.typography.titleLarge,
                    color = VdaaTextPrimary,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .testTag("call_settings_dialog"),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    color = VdaaSurfaceElevated,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, VdaaOutline.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = null,
                                tint = VdaaTeal,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Noise Cancellation",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = VdaaTextPrimary,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Suppresses fan, AC & background noise on earphones & speaker",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VdaaTextSecondary
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = noiseCancellationEnabled,
                            onCheckedChange = onToggleNoiseCancellation,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = VdaaTeal
                            ),
                            modifier = Modifier.testTag("toggle_call_noise_cancellation_switch")
                        )
                    }
                }
                Surface(
                    color = VdaaSurfaceElevated,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, VdaaOutline.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.RecordVoiceOver,
                                contentDescription = null,
                                tint = VdaaGold,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Far-Field Voice Boost",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = VdaaTextPrimary,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Amplifies distant & quiet speech cleanly",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VdaaTextSecondary
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = farFieldVoiceBoostEnabled,
                            onCheckedChange = onToggleFarFieldVoiceBoost,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = VdaaGold
                            ),
                            modifier = Modifier.testTag("toggle_call_voice_boost_switch")
                        )
                    }
                }
                Surface(
                    color = VdaaSurfaceElevated,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, VdaaOutline.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PhoneInTalk,
                                contentDescription = null,
                                tint = VdaaTeal,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Calling & Ringback Sound",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = VdaaTextPrimary,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Random call background sound & outgoing friend ringtone",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VdaaTextSecondary
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = callingSoundEnabled,
                            onCheckedChange = onToggleCallingSound,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = VdaaTeal
                            ),
                            modifier = Modifier.testTag("toggle_calling_sound_switch")
                        )
                    }
                }
                Surface(
                    color = VdaaSurfaceElevated,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, VdaaOutline.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsActive,
                                contentDescription = null,
                                tint = VdaaAccent,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Incoming Call Ringtone",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = VdaaTextPrimary,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Play receiving ringtone when a friend calls you",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VdaaTextSecondary
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = receivingToneEnabled,
                            onCheckedChange = onToggleReceivingTone,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = VdaaAccent
                            ),
                            modifier = Modifier.testTag("toggle_receiving_tone_switch")
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("close_call_settings_btn")
            ) {
                Text("Done", color = VdaaTeal, fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Composable
internal fun SearchingRadarCard(
    language: String,
    onCancel: () -> Unit
) {
    val transition = rememberInfiniteTransition(label = "radar")
    val outerPulse by transition.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.24f,
        animationSpec = infiniteRepeatable(tween(1100), RepeatMode.Reverse),
        label = "radar_outer_scale"
    )
    val innerPulse by transition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.14f,
        animationSpec = infiniteRepeatable(tween(780), RepeatMode.Reverse),
        label = "radar_inner_scale"
    )
    VdaaStudioCard(
        accentBorder = VdaaTeal.copy(alpha = 0.55f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier.size(104.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(96.dp)
                        .scale(outerPulse)
                        .clip(CircleShape)
                        .background(VdaaTeal.copy(alpha = 0.10f))
                )
                CircularProgressIndicator(
                    color = VdaaTeal,
                    trackColor = VdaaTeal.copy(alpha = 0.20f),
                    strokeWidth = 3.5.dp,
                    modifier = Modifier
                        .size(88.dp)
                        .testTag("searching_random_loader")
                )
                Box(
                    modifier = Modifier
                        .size(68.dp)
                        .scale(innerPulse)
                        .clip(CircleShape)
                        .background(VdaaTeal.copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PhoneInTalk,
                        contentDescription = "Searching for match",
                        tint = VdaaTeal,
                        modifier = Modifier.size(32.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "Searching for a compatible voice...",
                style = MaterialTheme.typography.titleLarge,
                color = VdaaTextPrimary,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Language filter: ${language.uppercase()}",
                style = MaterialTheme.typography.bodyMedium,
                color = VdaaTextSecondary
            )
            Spacer(modifier = Modifier.height(16.dp))
            OutlinedButton(
                onClick = onCancel,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(0.75.dp, VdaaAccent.copy(alpha = 0.6f)),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("cancel_random_match_btn")
            ) {
                Text("Cancel Queue", color = VdaaAccent, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
            }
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
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = VdaaSurfaceElevated),
        border = BorderStroke(1.dp, VdaaGold),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            VdaaLiveBadge(
                label = if (isDirectCall) "DIRECT VOICE CALL · ${secondsLeft}s" else "MATCH FOUND · ${secondsLeft}s",
                color = VdaaGold
            )
            Spacer(modifier = Modifier.height(12.dp))
            AvatarBubble(name = partnerName, size = 60.dp)
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = partnerName,
                style = MaterialTheme.typography.headlineMedium,
                color = VdaaTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = when {
                    acceptBlockedByRoom -> "Exit your current voice room first to join"
                    iAccepted -> "Ringing $partnerName..."
                    else -> "Accept to start 1-to-1 voice call"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = if (acceptBlockedByRoom) VdaaGold else VdaaTextSecondary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Expires in ${secondsLeft}s",
                style = MaterialTheme.typography.labelSmall,
                color = VdaaGold,
                modifier = Modifier.testTag("pending_match_countdown")
            )
            Spacer(modifier = Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = onReject,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("pending_reject_call_btn"),
                    border = BorderStroke(1.dp, VdaaError)
                ) {
                    Text(
                        text = if (iAccepted) "Cancel Call" else "Decline",
                        color = VdaaError,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (!iAccepted) {
                    Button(
                        onClick = onAccept,
                        enabled = !acceptBlockedByRoom,
                        colors = ButtonDefaults.buttonColors(containerColor = VdaaTeal, contentColor = VdaaMidnightDeep),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("pending_accept_call_btn")
                    ) {
                        Text(
                            text = if (acceptBlockedByRoom) "Exit Room First" else "Accept Call",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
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
    onOpenPrivateBrowser: () -> Unit = {},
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
    onReconnectJitsi: () -> Unit = {},
    onEndCall: () -> Unit,
    adsEnabled: Boolean = true
) {
    val partnerName = if (session.callerId == currentUserId) session.calleeName else session.callerName
    val mins = timerSeconds / 60
    val secs = timerSeconds % 60
    val formatted = "%02d:%02d".format(mins, secs)

    val isDark = LocalVdaaDarkTheme.current
    val onTeal = if (isDark) VdaaMidnightDeep else Color.White

    VdaaStudioCard(
        accentBorder = VdaaTeal.copy(alpha = 0.72f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        if (isDark) listOf(VdaaMidnightDeep, VdaaSurface)
                        else listOf(VdaaSurfaceElevated.copy(alpha = 0.5f), VdaaSurface)
                    )
                )
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            VdaaLiveBadge(
                label = when (jitsiState.phase) {
                    JitsiSessionPhase.CONNECTED -> "CONNECTED · $formatted"
                    JitsiSessionPhase.ERROR -> "AUDIO INTERRUPTED · $formatted"
                    else -> "CONNECTING AUDIO... · $formatted"
                },
                color = when (jitsiState.phase) {
                    JitsiSessionPhase.CONNECTED -> VdaaTeal
                    JitsiSessionPhase.ERROR -> VdaaError
                    else -> VdaaGold
                }
            )
            if (session.callType == "random") {
                val remainingSec = (CallSession.MAX_RANDOM_CALL_SECONDS - timerSeconds).coerceAtLeast(0L)
                val remMin = remainingSec / 60L
                val remSec = remainingSec % 60L
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    color = if (remainingSec <= 300L) VdaaError.copy(alpha = 0.16f) else VdaaGold.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(
                        0.75.dp,
                        if (remainingSec <= 300L) VdaaError.copy(alpha = 0.6f) else VdaaGold.copy(alpha = 0.55f)
                    ),
                    modifier = Modifier.testTag("random_call_time_limit_notice")
                ) {
                    Text(
                        text = "This call ends after 60 min · %02d:%02d left".format(remMin, remSec),
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = if (remainingSec <= 300L) VdaaError else VdaaGold,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            com.example.ui.components.AdMobCompactBanner(
                adsEnabled = adsEnabled,
                adUnitId = com.example.data.ads.AdManager.callBannerAdUnitId,
                placementTag = "admob_random_call_banner"
            )
            Spacer(modifier = Modifier.height(8.dp))
            AvatarBubble(
                name = partnerName,
                size = 62.dp,
                isSpeaking = !isMicMuted,
                audioLevel = micLevel
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = partnerName,
                style = MaterialTheme.typography.titleLarge,
                color = VdaaTextPrimary,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (jitsiState.phase != JitsiSessionPhase.CONNECTED && jitsiState.phase != JitsiSessionPhase.ERROR) {
                    CircularProgressIndicator(
                        color = VdaaGold,
                        strokeWidth = 2.dp,
                        modifier = Modifier
                            .size(14.dp)
                            .testTag("connecting_call_loader")
                    )
                }
                Text(
                    text = jitsiState.statusDetail,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (jitsiState.phase == JitsiSessionPhase.ERROR) VdaaError else VdaaTextSecondary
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
                        tint = VdaaTeal,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Reconnect Audio", color = VdaaTeal)
                }
            }
            Spacer(modifier = Modifier.height(10.dp))

            // Earpiece <-> Loudspeaker Switcher
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { onSelectSpeakerphone(false) },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .testTag("call_earpiece_btn"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (!speakerOn) VdaaTeal else VdaaSurfaceElevated,
                        contentColor = if (!speakerOn) Color.White else VdaaTextPrimary
                    )
                ) {
                    Icon(Icons.Rounded.Hearing, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "Earpiece",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Button(
                    onClick = { onSelectSpeakerphone(true) },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .testTag("call_speaker_btn"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (speakerOn) VdaaAccent else VdaaSurfaceElevated,
                        contentColor = if (speakerOn) Color.White else VdaaTextPrimary
                    )
                ) {
                    Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "Loudspeaker",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Noise Cancellation & Far-Field Voice Boost toggles (earphones + speaker)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    onClick = { onToggleFarFieldVoiceBoost(!farFieldVoiceBoostEnabled) },
                    color = if (farFieldVoiceBoostEnabled) VdaaGold.copy(alpha = 0.20f) else VdaaSurfaceElevated,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(
                        1.dp,
                        if (farFieldVoiceBoostEnabled) VdaaGold.copy(alpha = 0.8f) else VdaaOutline.copy(alpha = 0.45f)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("call_voice_boost_toggle")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.RecordVoiceOver,
                            contentDescription = if (farFieldVoiceBoostEnabled) "Voice boost on" else "Voice boost off",
                            tint = if (farFieldVoiceBoostEnabled) VdaaGold else VdaaTextMuted,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = if (farFieldVoiceBoostEnabled) "Voice Boost ON" else "Voice Boost OFF",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (farFieldVoiceBoostEnabled) VdaaGold else VdaaTextSecondary,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Fine-Grained Call Volume Slider (0%..100%)
            Surface(
                color = VdaaSurfaceElevated,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = when {
                                    masterVolume <= 0.005f -> Icons.AutoMirrored.Rounded.VolumeOff
                                    masterVolume < 0.4f -> Icons.AutoMirrored.Rounded.VolumeDown
                                    else -> Icons.AutoMirrored.Rounded.VolumeUp
                                },
                                contentDescription = "Call volume",
                                tint = if (masterVolume <= 0.005f) VdaaError else VdaaTeal,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Call Volume · $audioOutputLabel",
                                style = MaterialTheme.typography.labelMedium,
                                color = VdaaTextPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Text(
                            text = if (masterVolume <= 0.005f) "Muted (0%)" else "${(masterVolume * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            color = if (masterVolume <= 0.005f) VdaaError else VdaaGold,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Slider(
                        value = masterVolume,
                        onValueChange = onSetMasterVolume,
                        valueRange = 0f..1f,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(34.dp)
                            .testTag("call_volume_slider"),
                        colors = SliderDefaults.colors(
                            thumbColor = VdaaTeal,
                            activeTrackColor = VdaaTeal,
                            inactiveTrackColor = VdaaOutline.copy(alpha = 0.45f)
                        )
                    )
                }
            }

            if (canShareScreen) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onToggleScreenShare,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isLocalScreenSharing) VdaaAccent else VdaaTeal.copy(alpha = 0.18f),
                            contentColor = if (isLocalScreenSharing) Color.White else VdaaTeal
                        ),
                        border = BorderStroke(
                            1.dp,
                            if (isLocalScreenSharing) VdaaAccent else VdaaTeal.copy(alpha = 0.65f)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("active_call_screen_share_btn")
                    ) {
                        Icon(
                            imageVector = if (isLocalScreenSharing) Icons.Rounded.StopScreenShare else Icons.Rounded.ScreenShare,
                            contentDescription = if (isLocalScreenSharing) "Stop sharing screen" else "Share screen with friend",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isLocalScreenSharing) "Stop Sharing" else "Share Screen",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (!remoteScreenSharingName.isNullOrBlank()) {
                        Button(
                            onClick = onOpenRemoteScreenViewer,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VdaaTeal,
                                contentColor = VdaaMidnightDeep
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("active_call_watch_screen_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ScreenShare,
                                contentDescription = "Watch friend's shared screen",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Watch Screen",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedButton(
                    onClick = onOpenPrivateBrowser,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, VdaaTeal.copy(alpha = 0.55f)),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .testTag("active_call_private_browser_btn")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Public,
                        contentDescription = "Open share-safe private browser",
                        tint = VdaaTeal,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Private Browser (No Black Screen)",
                        style = MaterialTheme.typography.labelMedium,
                        color = VdaaTextPrimary,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onToggleMic,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(if (isMicMuted) VdaaSurfaceElevated else VdaaTeal)
                ) {
                    Icon(
                        imageVector = if (isMicMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                        contentDescription = "Toggle mic",
                        tint = if (isMicMuted) VdaaError else onTeal
                    )
                }
                IconButton(
                    onClick = onToggleSpeaker,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(VdaaSurfaceElevated)
                ) {
                    Icon(
                        imageVector = if (speakerOn) Icons.AutoMirrored.Rounded.VolumeUp else Icons.Rounded.Hearing,
                        contentDescription = "Switch speaker or earpiece",
                        tint = if (speakerOn) VdaaAccent else VdaaTeal
                    )
                }
                if (!isAlreadyFriend) {
                    Button(
                        onClick = onAddFriend,
                        shape = RoundedCornerShape(999.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VdaaTeal.copy(alpha = 0.2f),
                            contentColor = VdaaTeal
                        ),
                        border = BorderStroke(1.dp, VdaaTeal.copy(alpha = 0.65f)),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("active_call_add_friend_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PersonAdd,
                            contentDescription = "Add friend",
                            tint = VdaaTeal,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Add Friend",
                            style = MaterialTheme.typography.labelMedium,
                            color = VdaaTeal,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                } else {
                    Surface(
                        color = VdaaTeal.copy(alpha = 0.15f),
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, VdaaTeal.copy(alpha = 0.55f)),
                        modifier = Modifier.testTag("active_call_friends_badge")
                    ) {
                        Text(
                            text = "Friends ✓",
                            style = MaterialTheme.typography.labelSmall,
                            color = VdaaTeal,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        )
                    }
                }
                IconButton(
                    onClick = onBlock,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(VdaaSurfaceElevated)
                ) {
                    Icon(Icons.Rounded.Block, contentDescription = "Block user", tint = VdaaTextMuted)
                }
                IconButton(
                    onClick = onEndCall,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(VdaaError)
                        .testTag("end_random_call_button")
                ) {
                    Icon(Icons.Rounded.CallEnd, contentDescription = "End call", tint = Color.White)
                }
            }
        }
    }
}
