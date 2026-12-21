package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ScreenShare
import androidx.compose.material.icons.rounded.StopScreenShare
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.VolumeDown
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ads.AdManager
import com.example.data.jitsi.CallMediaAudioSync
import com.example.data.jitsi.JitsiBridgeState
import com.example.data.jitsi.JitsiSessionPhase
import com.example.data.model.CallSession
import com.example.data.model.GiftItem
import com.example.ui.components.AdMobCompactBanner
import com.example.ui.components.AvatarBubble
import com.example.ui.components.GiftOverlayComponent
import com.example.ui.components.ProtectedScreenFallbackCurtain
import com.example.ui.components.VdaaLiveBadge
import com.example.ui.theme.VdaaAccent
import com.example.ui.theme.VdaaError
import com.example.ui.theme.VdaaGold
import com.example.ui.theme.VdaaGreen
import com.example.ui.theme.VdaaMidnight
import com.example.ui.theme.VdaaMidnightDeep
import com.example.ui.theme.VdaaOutline
import com.example.ui.theme.VdaaSurface
import com.example.ui.theme.VdaaSurfaceElevated
import com.example.ui.theme.VdaaTeal
import com.example.ui.theme.VdaaTextMuted
import com.example.ui.theme.VdaaTextPrimary
import com.example.ui.theme.VdaaTextSecondary
import com.example.ui.viewmodel.GiftEffectEvent
import kotlin.math.roundToInt

enum class PrivateCallStage {
    DIALING_OUTGOING,
    INCOMING_RINGING,
    CONNECTED
}

@Composable
fun PrivateFriendCallScreen(
    partnerId: String,
    partnerName: String,
    stage: PrivateCallStage,
    activeSession: CallSession?,
    pendingSecondsLeft: Int,
    callTimerSeconds: Long,
    isMicMuted: Boolean,
    micLevel: Float,
    speakerphoneOn: Boolean,
    audioOutputLabel: String,
    masterVolume: Float,
    jitsiState: JitsiBridgeState,
    coinBalance: Long,
    isSafetyAdmin: Boolean,
    activeGiftEffect: GiftEffectEvent?,
    onToggleMic: () -> Unit,
    onSelectSpeaker: (Boolean) -> Unit,
    onSetMasterVolume: (Float) -> Unit,
    onAcceptIncoming: () -> Unit,
    onDeclineOrCancel: () -> Unit,
    onEndCall: () -> Unit,
    onReconnectAudio: () -> Unit,
    onSendGift: (GiftItem) -> Unit,
    onDismissGiftEffect: (String) -> Unit,
    isSelfHosted: Boolean = false,
    canShareScreen: Boolean = false,
    isLocalScreenSharing: Boolean = false,
    remoteScreenSharingName: String? = null,
    isRemoteScreenViewerMinimized: Boolean = false,
    isRemoteScreenProtected: Boolean = false,
    isRemoteScreenInitialLoading: Boolean = false,
    onToggleScreenShare: () -> Unit = {},
    onSetRemoteScreenViewerMinimized: (Boolean) -> Unit = {},
    onRefreshRemoteScreen: () -> Unit = {},
    onOpenPrivateBrowser: () -> Unit = {},
    remoteCallMediaAudio: CallMediaAudioSync? = null,
    sharedMediaMuted: Boolean = false,
    sharedMediaVolume: Float = 1.0f,
    onToggleSharedMediaMuted: () -> Unit = {},
    onSetSharedMediaVolume: (Float) -> Unit = {},
    onResyncSharedMedia: () -> Unit = {},
    noiseCancellationEnabled: Boolean = true,
    farFieldVoiceBoostEnabled: Boolean = true,
    onToggleNoiseCancellation: (Boolean) -> Unit = {},
    onToggleFarFieldVoiceBoost: (Boolean) -> Unit = {},
    feedbackMessage: String? = null,
    adsEnabled: Boolean = true,
    modifier: Modifier = Modifier
) {

    // Prevent accidental back press from leaving a live private call without ending cleanly
    BackHandler {
        if (stage == PrivateCallStage.DIALING_OUTGOING || stage == PrivateCallStage.INCOMING_RINGING) {
            onDeclineOrCancel()
        }
    }

    val pulseTransition = rememberInfiniteTransition(label = "private_call_pulse")
    val outerPulse by pulseTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.22f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200),
            repeatMode = RepeatMode.Reverse
        ),
        label = "outer_pulse"
    )
    val outerAlpha by pulseTransition.animateFloat(
        initialValue = 0.36f,
        targetValue = 0.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200),
            repeatMode = RepeatMode.Reverse
        ),
        label = "outer_alpha"
    )

    val formattedDuration = remember(callTimerSeconds) {
        val mins = callTimerSeconds / 60L
        val secs = callTimerSeconds % 60L
        "%02d:%02d".format(mins, secs)
    }

    val ringColor = when (stage) {
        PrivateCallStage.CONNECTED -> VdaaTeal
        PrivateCallStage.INCOMING_RINGING -> VdaaGold
        PrivateCallStage.DIALING_OUTGOING -> VdaaAccent
    }

    val showLiveRemoteScreenViewer = stage == PrivateCallStage.CONNECTED &&
        canShareScreen &&
        !remoteScreenSharingName.isNullOrBlank() &&
        !isRemoteScreenViewerMinimized

    if (showLiveRemoteScreenViewer) {
        var showViewerHud by remember(remoteScreenSharingName) { mutableStateOf(true) }
        val sharerLabel = remoteScreenSharingName?.ifBlank { partnerName.ifBlank { "Friend" } } ?: "Friend"
        // Always use dark obsidian glass for video viewer HUD so buttons/labels stay crisp in
        // BOTH Light and Dark mode, and dock controls at the bottom so the sharer's top bar
        // (Private Browser URL bar, Stop button, YouTube header) is 100% unobstructed.
        val hudSurface = Color(0xFF333333)
        val hudSurfaceElevated = Color(0xFF3D3D3D)
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(Color.Transparent)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { showViewerHud = !showViewerHud }
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .testTag("private_friend_screen_share_viewer")
        ) {
            // Unified Bottom Translucent HUD Dock (top & center video viewport stay 100% unobstructed)
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .widthIn(max = 540.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (isRemoteScreenInitialLoading || isRemoteScreenProtected) {
                    Surface(
                        color = hudSurface.copy(alpha = 0.90f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(
                            1.dp,
                            if (isRemoteScreenProtected) VdaaGold.copy(alpha = 0.65f) else VdaaTeal.copy(alpha = 0.55f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("remote_screen_status_banner")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (isRemoteScreenProtected) {
                                    "Protected app detected — ask $sharerLabel to use Private Browser"
                                } else {
                                    "Syncing $sharerLabel's HD screen..."
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.94f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (isRemoteScreenProtected) {
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Refresh",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF5EEAD4),
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable(onClick = onRefreshRemoteScreen)
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                        .testTag("protected_curtain_refresh_btn")
                                )
                            }
                        }
                    }
                }

                if (showViewerHud) {
                    // Synced YouTube Song Audio Bar (when friend is playing YouTube in Private Browser)
                    if (remoteCallMediaAudio != null) {
                        val effectiveVol = if (sharedMediaMuted) 0f else sharedMediaVolume.coerceIn(0f, 1f)
                        Surface(
                            color = hudSurface.copy(alpha = 0.92f),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, Color(0xFF2DD4BF).copy(alpha = 0.60f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("remote_screen_synced_audio_bar")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MusicNote,
                                    contentDescription = "Synced song audio",
                                    tint = if (sharedMediaMuted) Color(0xFF94A3B8) else Color(0xFF5EEAD4),
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = remoteCallMediaAudio.title.ifBlank { "Song Audio" },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.widthIn(max = 110.dp)
                                )
                                Slider(
                                    value = effectiveVol,
                                    onValueChange = onSetSharedMediaVolume,
                                    valueRange = 0f..1f,
                                    colors = SliderDefaults.colors(
                                        thumbColor = Color(0xFF2DD4BF),
                                        activeTrackColor = Color(0xFF2DD4BF),
                                        inactiveTrackColor = Color.White.copy(alpha = 0.24f)
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(28.dp)
                                        .testTag("remote_screen_song_volume_slider")
                                )
                                Surface(
                                    onClick = onToggleSharedMediaMuted,
                                    color = if (sharedMediaMuted) VdaaError.copy(alpha = 0.28f) else hudSurfaceElevated,
                                    shape = CircleShape,
                                    modifier = Modifier
                                        .size(34.dp)
                                        .testTag("remote_screen_song_mute_btn")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = if (sharedMediaMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                                            contentDescription = if (sharedMediaMuted) "Unmute synced song" else "Mute synced song",
                                            tint = if (sharedMediaMuted) Color(0xFFFF8FA3) else Color(0xFF5EEAD4),
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }
                                }
                                Surface(
                                    onClick = onResyncSharedMedia,
                                    color = hudSurfaceElevated,
                                    shape = CircleShape,
                                    modifier = Modifier
                                        .size(34.dp)
                                        .testTag("remote_screen_song_resync_btn")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.Refresh,
                                            contentDescription = "Re-sync song audio",
                                            tint = Color.White,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Viewer Status + Refresh + Audio View Strip (neatly stacked right above call controls)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = hudSurface.copy(alpha = 0.90f),
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(1.dp, Color(0xFF2DD4BF).copy(alpha = 0.55f)),
                            modifier = Modifier.weight(1f, fill = false)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ScreenShare,
                                    contentDescription = "Live screen share",
                                    tint = VdaaGreen,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "$sharerLabel's Screen · $formattedDuration",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = hudSurface.copy(alpha = 0.90f),
                                shape = CircleShape,
                                border = BorderStroke(1.dp, Color(0xFF2DD4BF).copy(alpha = 0.50f)),
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .clickable(onClick = onRefreshRemoteScreen)
                                    .testTag("private_call_refresh_screen_share_btn")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = "Refresh shared screen",
                                        tint = Color(0xFF5EEAD4),
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }

                            Surface(
                                color = hudSurface.copy(alpha = 0.90f),
                                shape = RoundedCornerShape(999.dp),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f)),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable { onSetRemoteScreenViewerMinimized(true) }
                                    .testTag("private_call_minimize_screen_share_btn")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.VisibilityOff,
                                        contentDescription = "Switch to audio view",
                                        tint = Color.White,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = "Audio View",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }

                    // Primary 5-Button Call Deck
                    Surface(
                        color = hudSurface.copy(alpha = 0.92f),
                        shape = RoundedCornerShape(28.dp),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CallRoundActionControl(
                                icon = if (isMicMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                                label = if (isMicMuted) "Muted" else "Mic",
                                containerColor = if (isMicMuted) VdaaError else Color(0xFF2DD4BF).copy(alpha = 0.22f),
                                contentColor = if (isMicMuted) Color.White else Color(0xFF5EEAD4),
                                borderColor = if (isMicMuted) VdaaError else Color(0xFF2DD4BF).copy(alpha = 0.70f),
                                labelColor = Color.White,
                                buttonSize = 48.dp,
                                onClick = onToggleMic,
                                testTag = "private_call_mic_btn"
                            )
                            CallRoundActionControl(
                                icon = Icons.AutoMirrored.Rounded.VolumeUp,
                                label = "Speaker",
                                containerColor = if (speakerphoneOn) Color(0xFF2DD4BF) else hudSurfaceElevated,
                                contentColor = if (speakerphoneOn) hudSurface else Color.White,
                                borderColor = if (speakerphoneOn) Color(0xFF2DD4BF) else Color.White.copy(alpha = 0.22f),
                                labelColor = Color.White,
                                buttonSize = 48.dp,
                                onClick = { onSelectSpeaker(true) },
                                testTag = "private_call_speaker_btn"
                            )
                            CallRoundActionControl(
                                icon = Icons.Rounded.Hearing,
                                label = "Earpiece",
                                containerColor = if (!speakerphoneOn) Color(0xFF2DD4BF) else hudSurfaceElevated,
                                contentColor = if (!speakerphoneOn) hudSurface else Color.White,
                                borderColor = if (!speakerphoneOn) Color(0xFF2DD4BF) else Color.White.copy(alpha = 0.22f),
                                labelColor = Color.White,
                                buttonSize = 48.dp,
                                onClick = { onSelectSpeaker(false) },
                                testTag = "private_call_earpiece_btn"
                            )
                            CallRoundActionControl(
                                icon = if (isLocalScreenSharing) Icons.Rounded.StopScreenShare else Icons.Rounded.ScreenShare,
                                label = if (isLocalScreenSharing) "Stop" else "Share",
                                containerColor = if (isLocalScreenSharing) VdaaAccent else Color(0xFF2DD4BF).copy(alpha = 0.20f),
                                contentColor = if (isLocalScreenSharing) Color.White else Color(0xFF5EEAD4),
                                borderColor = if (isLocalScreenSharing) VdaaAccent else Color(0xFF2DD4BF).copy(alpha = 0.65f),
                                labelColor = Color.White,
                                buttonSize = 48.dp,
                                onClick = onToggleScreenShare,
                                testTag = "private_call_screen_share_btn"
                            )
                            CallRoundActionControl(
                                icon = Icons.Rounded.CallEnd,
                                label = "End",
                                containerColor = VdaaError,
                                contentColor = Color.White,
                                borderColor = VdaaError,
                                labelColor = Color.White,
                                buttonSize = 48.dp,
                                onClick = onEndCall,
                                testTag = "private_call_end_btn"
                            )
                        }
                    }
                } else {
                    // Minimal non-intrusive pill when HUD is hidden — tap anywhere to restore controls
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Surface(
                            color = hudSurface.copy(alpha = 0.72f),
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f))
                        ) {
                            Text(
                                text = "LIVE · $formattedDuration · Tap for controls",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.9f),
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }

            GiftOverlayComponent(
                giftEvent = activeGiftEffect,
                onFinished = onDismissGiftEffect
            )
        }
        return
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        VdaaMidnightDeep,
                        VdaaMidnight,
                        VdaaMidnightDeep
                    )
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("private_friend_call_screen")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .align(Alignment.Center)
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Status Header
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    color = VdaaSurface.copy(alpha = 0.85f),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, VdaaOutline.copy(alpha = 0.4f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = VdaaTeal,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "PRIVATE 1-TO-1 VOICE CALL",
                            style = MaterialTheme.typography.labelSmall,
                            color = VdaaTextSecondary,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.6.sp
                        )
                    }
                }

                VdaaLiveBadge(
                    label = when (stage) {
                        PrivateCallStage.DIALING_OUTGOING -> "RINGING · ${pendingSecondsLeft}s"
                        PrivateCallStage.INCOMING_RINGING -> "INCOMING CALL · ${pendingSecondsLeft}s"
                        PrivateCallStage.CONNECTED -> when (jitsiState.phase) {
                            JitsiSessionPhase.CONNECTED -> "CONNECTED · ${audioOutputLabel.uppercase()}"
                            JitsiSessionPhase.CONNECTING -> "CONNECTING AUDIO..."
                            JitsiSessionPhase.ERROR -> "AUDIO INTERRUPTED"
                            JitsiSessionPhase.TERMINATED -> "AUDIO RECONNECTING"
                            else -> "CONNECTING AUDIO..."
                        }
                    },
                    color = when (stage) {
                        PrivateCallStage.CONNECTED -> when (jitsiState.phase) {
                            JitsiSessionPhase.CONNECTED -> VdaaGreen
                            JitsiSessionPhase.ERROR -> VdaaError
                            else -> VdaaGold
                        }
                        PrivateCallStage.INCOMING_RINGING -> VdaaGold
                        PrivateCallStage.DIALING_OUTGOING -> VdaaTeal
                    }
                )

                if (stage == PrivateCallStage.CONNECTED || stage == PrivateCallStage.DIALING_OUTGOING) {
                    // Slim 50dp horizontal banner (hidden during INCOMING_RINGING to prevent accidental clicks)
                    AdMobCompactBanner(
                        adsEnabled = adsEnabled,
                        adUnitId = AdManager.callBannerAdUnitId,
                        placementTag = "admob_private_call_banner",
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }

            // Center Friend Avatar + Ringing/Voice Wave + Name & Timer
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(176.dp)
                ) {
                    val dynamicScale = if (stage == PrivateCallStage.CONNECTED) {
                        1.0f + (micLevel.coerceIn(0f, 1f) * 0.24f)
                    } else {
                        outerPulse
                    }
                    val dynamicAlpha = if (stage == PrivateCallStage.CONNECTED) {
                        0.16f + (micLevel.coerceIn(0f, 1f) * 0.30f)
                    } else {
                        outerAlpha
                    }
                    Box(
                        modifier = Modifier
                            .size(156.dp)
                            .graphicsLayer {
                                scaleX = dynamicScale
                                scaleY = dynamicScale
                                alpha = dynamicAlpha
                            }
                            .clip(CircleShape)
                            .background(ringColor)
                    )
                    Box(
                        modifier = Modifier
                            .size(134.dp)
                            .clip(CircleShape)
                            .background(ringColor.copy(alpha = 0.16f))
                    )
                    AvatarBubble(
                        name = partnerName.ifBlank { "Friend" },
                        size = 112.dp
                    )
                }

                Text(
                    text = partnerName.ifBlank { "Friend" },
                    style = MaterialTheme.typography.headlineMedium,
                    color = VdaaTextPrimary,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("private_call_partner_name")
                )

                Text(
                    text = when (stage) {
                        PrivateCallStage.DIALING_OUTGOING -> "Calling friend... waiting for answer"
                        PrivateCallStage.INCOMING_RINGING -> "Private voice call from your friend"
                        PrivateCallStage.CONNECTED -> formattedDuration
                    },
                    style = if (stage == PrivateCallStage.CONNECTED) {
                        MaterialTheme.typography.headlineSmall
                    } else {
                        MaterialTheme.typography.bodyMedium
                    },
                    color = if (stage == PrivateCallStage.CONNECTED) VdaaTeal else VdaaTextSecondary,
                    fontWeight = if (stage == PrivateCallStage.CONNECTED) FontWeight.Bold else FontWeight.Medium,
                    modifier = Modifier.testTag("private_call_status_text")
                )

                if (stage == PrivateCallStage.CONNECTED && isLocalScreenSharing) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            color = VdaaTeal.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(1.dp, VdaaTeal.copy(alpha = 0.65f)),
                            modifier = Modifier.testTag("private_call_local_screen_share_banner")
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ScreenShare,
                                    contentDescription = "Screen sharing active",
                                    tint = VdaaTeal,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Sharing your screen",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = VdaaTextPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Button(
                                    onClick = onToggleScreenShare,
                                    shape = RoundedCornerShape(999.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = VdaaError,
                                        contentColor = Color.White
                                    ),
                                    modifier = Modifier.testTag("private_call_stop_local_share_btn")
                                ) {
                                    Text(
                                        text = "Stop",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        Button(
                            onClick = onOpenPrivateBrowser,
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VdaaTeal.copy(alpha = 0.18f),
                                contentColor = VdaaTextPrimary
                            ),
                            border = BorderStroke(1.25.dp, VdaaTeal.copy(alpha = 0.75f)),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("private_call_open_private_browser_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Tv,
                                contentDescription = "Open share-safe private browser TV",
                                tint = VdaaTeal,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Private Browser (YouTube + Audio)",
                                style = MaterialTheme.typography.labelLarge,
                                color = VdaaTextPrimary,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                } else if (stage == PrivateCallStage.CONNECTED && canShareScreen) {
                    Button(
                        onClick = onOpenPrivateBrowser,
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VdaaSurfaceElevated,
                            contentColor = VdaaTextPrimary
                        ),
                        border = BorderStroke(1.25.dp, VdaaTeal.copy(alpha = 0.70f)),
                        elevation = ButtonDefaults.buttonElevation(defaultElevation = 2.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("private_call_open_private_browser_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tv,
                            contentDescription = "Open share-safe private browser TV",
                            tint = VdaaTeal,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Private Browser (Share-Safe)",
                            style = MaterialTheme.typography.labelLarge,
                            color = VdaaTextPrimary,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (!feedbackMessage.isNullOrBlank() && stage == PrivateCallStage.CONNECTED) {
                    Surface(
                        color = VdaaSurfaceElevated.copy(alpha = 0.92f),
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, VdaaTeal.copy(alpha = 0.45f)),
                        modifier = Modifier.testTag("private_call_feedback_pill")
                    ) {
                        Text(
                            text = feedbackMessage,
                            style = MaterialTheme.typography.labelSmall,
                            color = VdaaTextPrimary,
                            fontWeight = FontWeight.Medium,
                            maxLines = 2,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        )
                    }
                }

                if (stage == PrivateCallStage.CONNECTED && canShareScreen && !remoteScreenSharingName.isNullOrBlank() && isRemoteScreenViewerMinimized) {
                    Button(
                        onClick = { onSetRemoteScreenViewerMinimized(false) },
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VdaaTeal,
                            contentColor = VdaaMidnightDeep
                        ),
                        modifier = Modifier.testTag("private_call_expand_screen_share_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ScreenShare,
                            contentDescription = "Watch friend's shared screen",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Watch ${remoteScreenSharingName.ifBlank { partnerName }}'s Screen",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (stage == PrivateCallStage.CONNECTED &&
                    (jitsiState.phase == JitsiSessionPhase.ERROR || jitsiState.phase == JitsiSessionPhase.TERMINATED)
                ) {
                    Surface(
                        color = VdaaSurfaceElevated,
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, VdaaGold.copy(alpha = 0.55f))
                    ) {
                        TextButton(
                            onClick = onReconnectAudio,
                            modifier = Modifier.testTag("private_call_reconnect_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Reconnect call audio",
                                tint = VdaaGold,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Reconnect Audio", color = VdaaGold, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            // Bottom Controls Section
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                if (stage == PrivateCallStage.CONNECTED) {
                    // Noise Cancellation & Far-Field Voice Boost Quick Toggles
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            onClick = { onToggleFarFieldVoiceBoost(!farFieldVoiceBoostEnabled) },
                            color = if (farFieldVoiceBoostEnabled) VdaaGold.copy(alpha = 0.20f) else VdaaSurface.copy(alpha = 0.88f),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(
                                1.dp,
                                if (farFieldVoiceBoostEnabled) VdaaGold.copy(alpha = 0.78f) else VdaaOutline.copy(alpha = 0.4f)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("private_call_voice_boost_toggle")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.RecordVoiceOver,
                                    contentDescription = if (farFieldVoiceBoostEnabled) "Voice boost on" else "Voice boost off",
                                    tint = if (farFieldVoiceBoostEnabled) VdaaGold else VdaaTextMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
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

                    // Compact Call Volume Slider
                    Surface(
                        color = VdaaSurface.copy(alpha = 0.88f),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, VdaaOutline.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = when {
                                    masterVolume <= 0.02f -> Icons.Rounded.VolumeOff
                                    masterVolume < 0.45f -> Icons.Rounded.VolumeDown
                                    else -> Icons.AutoMirrored.Rounded.VolumeUp
                                },
                                contentDescription = "Call volume",
                                tint = VdaaTeal,
                                modifier = Modifier.size(20.dp)
                            )
                            Slider(
                                value = masterVolume,
                                onValueChange = onSetMasterVolume,
                                valueRange = 0.02f..1f,
                                colors = SliderDefaults.colors(
                                    thumbColor = VdaaTeal,
                                    activeTrackColor = VdaaTeal,
                                    inactiveTrackColor = VdaaMidnightDeep
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("private_call_volume_slider")
                            )
                            Text(
                                text = "${(masterVolume * 100).roundToInt()}%",
                                style = MaterialTheme.typography.labelMedium,
                                color = VdaaTextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                if (stage == PrivateCallStage.INCOMING_RINGING) {
                    // Incoming Call Action Row: Decline & Answer
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CallRoundActionControl(
                            icon = Icons.Rounded.CallEnd,
                            label = "Decline",
                            containerColor = VdaaError,
                            contentColor = Color.White,
                            borderColor = VdaaError,
                            buttonSize = 68.dp,
                            onClick = onDeclineOrCancel,
                            testTag = "private_call_decline_btn"
                        )
                        CallRoundActionControl(
                            icon = Icons.Rounded.PhoneInTalk,
                            label = "Answer",
                            containerColor = VdaaGreen,
                            contentColor = Color.White,
                            borderColor = VdaaGreen,
                            buttonSize = 68.dp,
                            onClick = onAcceptIncoming,
                            testTag = "private_call_answer_btn"
                        )
                    }
                } else {
                    // Outgoing & Connected Full Calling Control Deck: Mic, Speaker, Earpiece (+ Friends-Only Screen Share when connected)
                    val showShareControl = stage == PrivateCallStage.CONNECTED && canShareScreen
                    val deckButtonSize = if (showShareControl) 52.dp else 56.dp
                    Surface(
                        color = VdaaSurface.copy(alpha = 0.9f),
                        shape = RoundedCornerShape(24.dp),
                        border = BorderStroke(1.dp, VdaaOutline.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 16.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // 1. Mic Mute / Unmute on click
                            CallRoundActionControl(
                                icon = if (isMicMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                                label = if (isMicMuted) "Muted" else "Mic",
                                containerColor = if (isMicMuted) VdaaError else VdaaTeal.copy(alpha = 0.18f),
                                contentColor = if (isMicMuted) Color.White else VdaaTeal,
                                borderColor = if (isMicMuted) VdaaError else VdaaTeal.copy(alpha = 0.65f),
                                buttonSize = deckButtonSize,
                                onClick = onToggleMic,
                                testTag = "private_call_mic_btn"
                            )

                            // 2. Speaker (Loudspeaker)
                            CallRoundActionControl(
                                icon = Icons.AutoMirrored.Rounded.VolumeUp,
                                label = "Speaker",
                                containerColor = if (speakerphoneOn) VdaaTeal else VdaaSurfaceElevated,
                                contentColor = if (speakerphoneOn) VdaaMidnightDeep else VdaaTextSecondary,
                                borderColor = if (speakerphoneOn) VdaaTeal else VdaaOutline.copy(alpha = 0.45f),
                                buttonSize = deckButtonSize,
                                onClick = { onSelectSpeaker(true) },
                                testTag = "private_call_speaker_btn"
                            )

                            // 3. Earpiece / Earphones / Bluetooth
                            val headsetOrEarpieceLabel = when (audioOutputLabel) {
                                "Bluetooth" -> "Bluetooth"
                                "Earphones", "Headset" -> "Earphones"
                                else -> "Earpiece"
                            }
                            CallRoundActionControl(
                                icon = Icons.Rounded.Hearing,
                                label = headsetOrEarpieceLabel,
                                containerColor = if (!speakerphoneOn) VdaaTeal else VdaaSurfaceElevated,
                                contentColor = if (!speakerphoneOn) VdaaMidnightDeep else VdaaTextSecondary,
                                borderColor = if (!speakerphoneOn) VdaaTeal else VdaaOutline.copy(alpha = 0.45f),
                                buttonSize = deckButtonSize,
                                onClick = { onSelectSpeaker(false) },
                                testTag = "private_call_earpiece_btn"
                            )

                            // 4. Friends-Only Screen Share (strictly hidden unless connected 1-to-1 with a friend)
                            if (showShareControl) {
                                CallRoundActionControl(
                                    icon = if (isLocalScreenSharing) Icons.Rounded.StopScreenShare else Icons.Rounded.ScreenShare,
                                    label = if (isLocalScreenSharing) "Stop" else "Share",
                                    containerColor = when {
                                        isLocalScreenSharing -> VdaaAccent
                                        jitsiState.phase == JitsiSessionPhase.CONNECTED -> VdaaTeal.copy(alpha = 0.18f)
                                        else -> VdaaSurfaceElevated
                                    },
                                    contentColor = when {
                                        isLocalScreenSharing -> Color.White
                                        jitsiState.phase == JitsiSessionPhase.CONNECTED -> VdaaTeal
                                        else -> VdaaTextMuted
                                    },
                                    borderColor = when {
                                        isLocalScreenSharing -> VdaaAccent
                                        jitsiState.phase == JitsiSessionPhase.CONNECTED -> VdaaTeal.copy(alpha = 0.65f)
                                        else -> VdaaOutline.copy(alpha = 0.45f)
                                    },
                                    buttonSize = deckButtonSize,
                                    onClick = onToggleScreenShare,
                                    testTag = "private_call_screen_share_btn"
                                )
                            }
                        }
                    }

                    // Prominent Hang-Up / Cancel Call Button
                    CallRoundActionControl(
                        icon = Icons.Rounded.CallEnd,
                        label = if (stage == PrivateCallStage.DIALING_OUTGOING) "Cancel" else "End Call",
                        containerColor = VdaaError,
                        contentColor = Color.White,
                        borderColor = VdaaError,
                        buttonSize = 68.dp,
                        onClick = {
                            if (stage == PrivateCallStage.CONNECTED) onEndCall() else onDeclineOrCancel()
                        },
                        testTag = "private_call_end_btn"
                    )
                }
            }
        }

        GiftOverlayComponent(
            giftEvent = activeGiftEffect,
            onFinished = onDismissGiftEffect
        )
    }
}

@Composable
private fun CallRoundActionControl(
    icon: ImageVector,
    label: String,
    containerColor: Color,
    contentColor: Color,
    borderColor: Color,
    labelColor: Color = VdaaTextPrimary,
    buttonSize: androidx.compose.ui.unit.Dp = 56.dp,
    onClick: () -> Unit,
    testTag: String
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Surface(
            color = containerColor,
            shape = CircleShape,
            border = BorderStroke(1.25.dp, borderColor),
            modifier = Modifier
                .size(buttonSize)
                .clip(CircleShape)
                .clickable(onClick = onClick)
                .testTag(testTag)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = contentColor,
                    modifier = Modifier.size(if (buttonSize >= 64.dp) 30.dp else 24.dp)
                )
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = labelColor,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            softWrap = false
        )
    }
}
