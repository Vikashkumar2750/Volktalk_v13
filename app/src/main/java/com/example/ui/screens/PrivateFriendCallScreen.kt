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
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ScreenShare
import androidx.compose.material.icons.rounded.StopScreenShare
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.VisibilityOff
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ads.AdManager
import com.example.data.jitsi.CallMediaAudioSync
import com.example.data.jitsi.JitsiBridgeState
import com.example.data.jitsi.JitsiSessionPhase
import com.example.data.model.CallSession
import com.example.data.model.GiftItem
import androidx.compose.ui.draw.drawBehind
import com.example.ui.components.CallRoundActionControl
import com.example.ui.components.CallAudioPanel
import com.example.ui.components.AdMobCompactBanner
import com.example.ui.components.AvatarBubble
import com.example.ui.components.GiftOverlayComponent
import com.example.ui.components.ProtectedScreenFallbackCurtain
import com.example.ui.components.VdaaLiveBadge
import com.example.ui.theme.VdaaAccent
import com.example.ui.theme.VdaaCorners
import com.example.ui.theme.VdaaError
import com.example.ui.theme.VdaaGold
import com.example.ui.theme.VdaaGreen
import com.example.ui.theme.VdaaInk
import com.example.ui.theme.VdaaInkSurface
import com.example.ui.theme.VdaaLiveOnInk
import com.example.ui.theme.VdaaMidnight
import com.example.ui.theme.VdaaMidnightDeep
import com.example.ui.theme.VdaaOnAccent
import com.example.ui.theme.VdaaOnError
import com.example.ui.theme.VdaaSurface
import com.example.ui.theme.VdaaSurfaceElevated
import com.example.ui.theme.VdaaTeal
import com.example.ui.theme.VdaaTextMuted
import com.example.ui.theme.VdaaTextPrimary
import com.example.ui.theme.VdaaTextSecondary
import com.example.ui.viewmodel.GiftEffectEvent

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
        PrivateCallStage.INCOMING_RINGING -> VdaaAccent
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
        val hudSurface = VdaaInk
        val hudSurfaceElevated = VdaaInkSurface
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
                        shape = VdaaCorners.medium,
                        border = BorderStroke(
                            1.dp,
                            if (isRemoteScreenProtected) VdaaGold.copy(alpha = 0.65f) else VdaaAccent.copy(alpha = 0.55f)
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
                                    color = VdaaLiveOnInk,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .clip(VdaaCorners.small)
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
                            shape = VdaaCorners.large,
                            border = BorderStroke(1.dp, VdaaLiveOnInk.copy(alpha = 0.60f)),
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
                                    tint = if (sharedMediaMuted) Color(0xFF94A3B8) else VdaaLiveOnInk,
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
                                        thumbColor = VdaaLiveOnInk,
                                        activeTrackColor = VdaaLiveOnInk,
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
                                            tint = if (sharedMediaMuted) Color(0xFFFF8FA3) else VdaaLiveOnInk,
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
                            shape = VdaaCorners.pill,
                            border = BorderStroke(1.dp, VdaaLiveOnInk.copy(alpha = 0.55f)),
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
                                border = BorderStroke(1.dp, VdaaLiveOnInk.copy(alpha = 0.50f)),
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
                                        tint = VdaaLiveOnInk,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }

                            Surface(
                                color = hudSurface.copy(alpha = 0.90f),
                                shape = VdaaCorners.pill,
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f)),
                                modifier = Modifier
                                    .clip(VdaaCorners.pill)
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
                        shape = VdaaCorners.extraLarge,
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
                                containerColor = if (isMicMuted) VdaaError else VdaaLiveOnInk.copy(alpha = 0.22f),
                                contentColor = if (isMicMuted) VdaaOnError else VdaaLiveOnInk,
                                labelColor = Color.White,
                                buttonSize = 48.dp,
                                onClick = onToggleMic,
                                testTag = "private_call_mic_btn"
                            )
                            CallRoundActionControl(
                                icon = Icons.AutoMirrored.Rounded.VolumeUp,
                                label = "Speaker",
                                containerColor = if (speakerphoneOn) VdaaLiveOnInk else hudSurfaceElevated,
                                contentColor = if (speakerphoneOn) hudSurface else Color.White,
                                labelColor = Color.White,
                                buttonSize = 48.dp,
                                onClick = { onSelectSpeaker(true) },
                                testTag = "private_call_speaker_btn"
                            )
                            CallRoundActionControl(
                                icon = Icons.Rounded.Hearing,
                                label = "Earpiece",
                                containerColor = if (!speakerphoneOn) VdaaLiveOnInk else hudSurfaceElevated,
                                contentColor = if (!speakerphoneOn) hudSurface else Color.White,
                                labelColor = Color.White,
                                buttonSize = 48.dp,
                                onClick = { onSelectSpeaker(false) },
                                testTag = "private_call_earpiece_btn"
                            )
                            CallRoundActionControl(
                                icon = if (isLocalScreenSharing) Icons.Rounded.StopScreenShare else Icons.Rounded.ScreenShare,
                                label = if (isLocalScreenSharing) "Stop" else "Share",
                                containerColor = if (isLocalScreenSharing) VdaaAccent else VdaaLiveOnInk.copy(alpha = 0.20f),
                                contentColor = if (isLocalScreenSharing) VdaaOnAccent else VdaaLiveOnInk,
                                labelColor = Color.White,
                                buttonSize = 48.dp,
                                onClick = onToggleScreenShare,
                                testTag = "private_call_screen_share_btn"
                            )
                            CallRoundActionControl(
                                icon = Icons.Rounded.CallEnd,
                                label = "End",
                                containerColor = VdaaError,
                                contentColor = VdaaOnError,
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
                            shape = VdaaCorners.pill,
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
            .background(VdaaMidnight)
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = VdaaTextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Private call",
                        style = MaterialTheme.typography.titleSmall,
                        color = VdaaTextSecondary
                    )
                }

                VdaaLiveBadge(
                    label = when (stage) {
                        PrivateCallStage.DIALING_OUTGOING -> "Ringing · ${pendingSecondsLeft}s"
                        PrivateCallStage.INCOMING_RINGING -> "Incoming call · ${pendingSecondsLeft}s"
                        PrivateCallStage.CONNECTED -> when (jitsiState.phase) {
                            JitsiSessionPhase.CONNECTED -> "Connected · $audioOutputLabel"
                            JitsiSessionPhase.CONNECTING -> "Connecting audio"
                            JitsiSessionPhase.ERROR -> "Audio interrupted"
                            JitsiSessionPhase.TERMINATED -> "Reconnecting audio"
                            else -> "Connecting audio"
                        }
                    },
                    color = when (stage) {
                        PrivateCallStage.CONNECTED -> when (jitsiState.phase) {
                            JitsiSessionPhase.CONNECTED -> VdaaGreen
                            JitsiSessionPhase.ERROR -> VdaaError
                            else -> VdaaTextSecondary
                        }
                        PrivateCallStage.INCOMING_RINGING -> VdaaAccent
                        PrivateCallStage.DIALING_OUTGOING -> VdaaAccent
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
                val haloScale = if (stage == PrivateCallStage.CONNECTED) {
                    1.0f + (micLevel.coerceIn(0f, 1f) * 0.24f)
                } else {
                    outerPulse
                }
                val haloAlpha = if (stage == PrivateCallStage.CONNECTED) {
                    0.16f + (micLevel.coerceIn(0f, 1f) * 0.30f)
                } else {
                    outerAlpha
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(196.dp)
                        .drawBehind {
                            drawCircle(
                                color = ringColor.copy(alpha = haloAlpha),
                                radius = 78.dp.toPx() * haloScale
                            )
                        }
                ) {
                    AvatarBubble(
                        name = partnerName.ifBlank { "Friend" },
                        size = 124.dp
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
                        PrivateCallStage.DIALING_OUTGOING -> "Waiting for an answer"
                        PrivateCallStage.INCOMING_RINGING -> "is calling you"
                        PrivateCallStage.CONNECTED -> formattedDuration
                    },
                    style = if (stage == PrivateCallStage.CONNECTED) {
                        MaterialTheme.typography.headlineSmall
                    } else {
                        MaterialTheme.typography.bodyMedium
                    },
                    color = VdaaTextSecondary,
                    fontWeight = if (stage == PrivateCallStage.CONNECTED) FontWeight.Bold else FontWeight.Medium,
                    modifier = Modifier.testTag("private_call_status_text")
                )

                if (stage == PrivateCallStage.CONNECTED && isLocalScreenSharing) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            color = VdaaAccent.copy(alpha = 0.16f),
                            shape = VdaaCorners.pill,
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
                                    tint = VdaaAccent,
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
                                    shape = VdaaCorners.pill,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = VdaaError,
                                        contentColor = VdaaOnError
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
                            shape = VdaaCorners.pill,
                            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VdaaSurfaceElevated,
                                contentColor = VdaaTextPrimary
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("private_call_open_private_browser_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Tv,
                                contentDescription = "Open share-safe private browser TV",
                                tint = VdaaAccent,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Private browser (YouTube with sound)",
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
                        shape = VdaaCorners.pill,
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VdaaSurfaceElevated,
                            contentColor = VdaaTextPrimary
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("private_call_open_private_browser_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tv,
                            contentDescription = "Open share-safe private browser TV",
                            tint = VdaaAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Private browser",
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
                        shape = VdaaCorners.pill,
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
                        shape = VdaaCorners.pill,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VdaaAccent,
                            contentColor = VdaaOnAccent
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
                            text = "Watch ${remoteScreenSharingName.ifBlank { partnerName }}'s screen",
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
                        shape = VdaaCorners.pill
                    ) {
                        TextButton(
                            onClick = onReconnectAudio,
                            modifier = Modifier.testTag("private_call_reconnect_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Reconnect call audio",
                                tint = VdaaAccent,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Reconnect audio", color = VdaaAccent, fontWeight = FontWeight.SemiBold)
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
                    CallAudioPanel(
                        volume = masterVolume,
                        onVolumeChange = onSetMasterVolume,
                        voiceBoostEnabled = farFieldVoiceBoostEnabled,
                        onToggleVoiceBoost = onToggleFarFieldVoiceBoost,
                        volumeTestTag = "private_call_volume_slider",
                        voiceBoostTestTag = "private_call_voice_boost_toggle",
                        minVolume = 0.02f
                    )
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
                            contentColor = VdaaOnError,
                            buttonSize = 68.dp,
                            onClick = onDeclineOrCancel,
                            testTag = "private_call_decline_btn"
                        )
                        CallRoundActionControl(
                            icon = Icons.Rounded.PhoneInTalk,
                            label = "Answer",
                            containerColor = VdaaGreen,
                            contentColor = VdaaMidnightDeep,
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
                        color = VdaaSurface,
                        shape = VdaaCorners.extraLarge,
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
                                label = if (isMicMuted) "Muted" else "Mic on",
                                containerColor = if (isMicMuted) VdaaSurfaceElevated else VdaaTeal.copy(alpha = 0.18f),
                                contentColor = if (isMicMuted) VdaaError else VdaaTeal,
                                buttonSize = deckButtonSize,
                                onClick = onToggleMic,
                                testTag = "private_call_mic_btn"
                            )

                            // 2. Speaker (Loudspeaker)
                            CallRoundActionControl(
                                icon = Icons.AutoMirrored.Rounded.VolumeUp,
                                label = "Speaker",
                                containerColor = if (speakerphoneOn) VdaaAccent else VdaaSurfaceElevated,
                                contentColor = if (speakerphoneOn) VdaaOnAccent else VdaaTextPrimary,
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
                                containerColor = if (!speakerphoneOn) VdaaAccent else VdaaSurfaceElevated,
                                contentColor = if (!speakerphoneOn) VdaaOnAccent else VdaaTextPrimary,
                                buttonSize = deckButtonSize,
                                onClick = { onSelectSpeaker(false) },
                                testTag = "private_call_earpiece_btn"
                            )

                            // 4. Friends-Only Screen Share (strictly hidden unless connected 1-to-1 with a friend)
                            if (showShareControl) {
                                CallRoundActionControl(
                                    icon = if (isLocalScreenSharing) Icons.Rounded.StopScreenShare else Icons.Rounded.ScreenShare,
                                    label = if (isLocalScreenSharing) "Stop" else "Share",
                                    containerColor = if (isLocalScreenSharing) VdaaAccent else VdaaSurfaceElevated,
                                    contentColor = when {
                                        isLocalScreenSharing -> VdaaOnAccent
                                        jitsiState.phase == JitsiSessionPhase.CONNECTED -> VdaaTextPrimary
                                        else -> VdaaTextMuted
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
                        label = if (stage == PrivateCallStage.DIALING_OUTGOING) "Cancel" else "End call",
                        containerColor = VdaaError,
                        contentColor = VdaaOnError,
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
