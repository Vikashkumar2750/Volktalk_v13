package com.example.ui.components

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.data.model.VoiceRoom
import com.example.data.youtube.YouTubeRoomService
import com.example.data.youtube.YouTubeSearchResult
import com.example.ui.theme.LocalVdaaDarkTheme
import com.example.ui.theme.VdaaAccent
import com.example.ui.theme.VdaaError
import com.example.ui.theme.VdaaErrorContainer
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

// Platform accent containment: YouTube crimson restricted strictly to 16-20dp icon/pill badge.
private val YouTubeBrandBadgeRed = Color(0xFFDC2626)

// Strictly embed-only hosts allowed inside the YouTube stage WebView (never m.youtube.com watch pages)
private val ALLOWED_EMBED_HOSTS = setOf(
    "www.youtube-nocookie.com",
    "youtube-nocookie.com",
    "www.youtube.com",
    "youtube.com"
)

/**
 * 16:9 YouTube Watch-Together Stage displayed strictly between Room Details and the 10 Speaker Seats
 * whenever the Room Owner has enabled YouTube playback in Room Settings.
 * Playback controls (play, pause, stop, restart, change song) are strictly gated to
 * Room Owner / Room Admin seated on Seat #1 (plus BIG BOSS Safety Admin override).
 */
@Composable
fun RoomYouTubeStage(
    room: VoiceRoom,
    canControlYouTube: Boolean,
    isOwnerOrRoomAdmin: Boolean = false,
    localMuted: Boolean,
    localVolume: Float = 1.0f,
    boostEnabled: Boolean = true,
    compactKeyboardMode: Boolean = false,
    collapsedToMiniBar: Boolean = false,
    onToggleCollapsed: () -> Unit = {},
    accentColor: Color,
    onOpenPicker: () -> Unit,
    onTogglePlayPause: (currentSeconds: Long) -> Unit,
    onSeekTo: (targetSeconds: Long) -> Unit = {},
    onRestartVideo: () -> Unit,
    onStopVideo: () -> Unit,
    onToggleLocalMute: () -> Unit,
    onVolumeChange: (Float) -> Unit = {},
    onToggleBoost: () -> Unit = {},
    queuedCount: Int = 0,
    onPlayNextQueued: (() -> Unit)? = null,
    onVideoEnded: (() -> Unit)? = null,
    onVideoDurationKnown: ((videoId: String, durationSeconds: Long) -> Unit)? = null,
    onAutoSwitchWorkingVersion: ((failedVideoId: String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val isDark = LocalVdaaDarkTheme.current
    val hasVideo = room.hasActiveYouTubeVideo
    val isMiniBarActive = hasVideo && collapsedToMiniBar
    val isLiveKeyboardMini = hasVideo && compactKeyboardMode && !isMiniBarActive
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var currentPlaybackSec by remember(room.youtubeVideoId) {
        mutableLongStateOf(room.computeCurrentYouTubePositionSeconds().coerceAtLeast(0L))
    }
    var totalDurationSec by remember(room.youtubeVideoId) { mutableLongStateOf(0L) }
    var isScrubbing by remember(room.youtubeVideoId) { mutableStateOf(false) }
    var scrubPreviewSec by remember(room.youtubeVideoId) { mutableFloatStateOf(0f) }

    LaunchedEffect(room.youtubePositionSeconds, room.youtubeUpdatedAtEpochMs, room.youtubePlaying, room.youtubeVideoId) {
        if (!isScrubbing && hasVideo) {
            currentPlaybackSec = room.computeCurrentYouTubePositionSeconds().coerceAtLeast(0L)
        }
    }

    val liveMiniHeight = 68.dp
    val liveMiniWidth = 120.dp

    val surfaceBg = if (isLiveKeyboardMini) {
        Color(0xFF121826)
    } else if (isDark) {
        VdaaMidnightDeep.copy(alpha = 0.94f)
    } else {
        VdaaSurface
    }

    Surface(
        color = surfaceBg,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(
            0.75.dp,
            if (isLiveKeyboardMini) accentColor.copy(alpha = 0.45f)
            else if (isDark) accentColor.copy(alpha = 0.34f)
            else VdaaOutline.copy(alpha = 0.7f)
        ),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 2.dp)
            .testTag("room_youtube_stage")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Single persistent YouTube viewport container:
            // Smoothly animates (200ms) between strict 16:9 cinema stage (max 210dp)
            // and sticky 68dp live mini-player preview WITHOUT unmounting the WebView!
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (isMiniBarActive) Modifier.height(1.dp)
                        else Modifier
                    )
            ) {
                val expandedHeight = minOf(maxWidth * 9f / 16f, 210.dp)
                val targetVideoWidth = when {
                    isMiniBarActive -> 1.dp
                    isLiveKeyboardMini -> liveMiniWidth
                    else -> maxWidth
                }
                val targetVideoHeight = when {
                    isMiniBarActive -> 1.dp
                    isLiveKeyboardMini -> liveMiniHeight
                    else -> expandedHeight
                }
                val animatedVideoWidth by animateDpAsState(
                    targetValue = targetVideoWidth,
                    animationSpec = tween(durationMillis = 200),
                    label = "yt_live_mini_width"
                )
                val animatedVideoHeight by animateDpAsState(
                    targetValue = targetVideoHeight,
                    animationSpec = tween(durationMillis = 200),
                    label = "yt_live_mini_height"
                )
                val animatedStartPad by animateDpAsState(
                    targetValue = if (isLiveKeyboardMini) 8.dp else 0.dp,
                    animationSpec = tween(durationMillis = 200),
                    label = "yt_live_mini_start_pad"
                )
                val animatedVertPad by animateDpAsState(
                    targetValue = if (isLiveKeyboardMini) 6.dp else 0.dp,
                    animationSpec = tween(durationMillis = 200),
                    label = "yt_live_mini_vert_pad"
                )
                val animatedCorner by animateDpAsState(
                    targetValue = if (isLiveKeyboardMini) 8.dp else 0.dp,
                    animationSpec = tween(durationMillis = 200),
                    label = "yt_live_mini_corner"
                )

                val containerHeight by animateDpAsState(
                    targetValue = when {
                        isMiniBarActive -> 1.dp
                        isLiveKeyboardMini -> liveMiniHeight + 12.dp
                        else -> expandedHeight
                    },
                    animationSpec = tween(durationMillis = 200),
                    label = "yt_container_height"
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(containerHeight)
                        .background(if (isLiveKeyboardMini) Color(0xFF333333) else Color(0xFF2B2B2B))
                ) {
                    val viewportModifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = animatedStartPad, top = animatedVertPad, bottom = animatedVertPad)
                        .width(animatedVideoWidth)
                        .height(animatedVideoHeight)
                        .clip(RoundedCornerShape(animatedCorner))
                        .then(if (isMiniBarActive) Modifier.alpha(0f) else Modifier)

                    Box(
                        modifier = viewportModifier
                            .background(Color(0xFF2B2B2B))
                            .testTag("room_youtube_viewport_16_9"),
                        contentAlignment = Alignment.Center
                    ) {
                if (hasVideo) {
                    var playerErrorCode by remember(room.youtubeVideoId, room.youtubeUpdatedAtEpochMs) { mutableStateOf<Int?>(null) }
                    var autoSwitchTriggered by remember(room.youtubeVideoId, room.youtubeUpdatedAtEpochMs) { mutableStateOf(false) }
                    var autoNextTriggered by remember(room.youtubeVideoId, room.youtubeUpdatedAtEpochMs) { mutableStateOf(false) }
                    var isActuallyPlaying by remember(room.youtubeVideoId, room.youtubeUpdatedAtEpochMs) { mutableStateOf(false) }
                    var tapFeedbackTick by remember(room.youtubeVideoId) { mutableIntStateOf(0) }
                    var tapFeedbackTargetPlaying by remember(room.youtubeVideoId) { mutableStateOf(room.youtubePlaying) }
                    var showTapFeedback by remember(room.youtubeVideoId) { mutableStateOf(false) }

                    LaunchedEffect(tapFeedbackTick) {
                        if (tapFeedbackTick > 0) {
                            showTapFeedback = true
                            delay(650L)
                            showTapFeedback = false
                        }
                    }

                    val triggerSynchronizedPlayPause: () -> Unit = {
                        val wv = webViewRef
                        if (room.youtubePlaying && !isActuallyPlaying && wv != null) {
                            // Room is already set to playing in Firestore, but WebView is still waiting to start:
                            // kick playback immediately instead of toggling Firestore to paused.
                            wv.evaluateJavascript("window.voktalkForcePlay && window.voktalkForcePlay();", null)
                            tapFeedbackTargetPlaying = true
                            tapFeedbackTick += 1
                        } else {
                            val nextPlaying = !room.youtubePlaying
                            val volumePercent = (localVolume.coerceIn(0f, 1f) * 100f).roundToInt()
                            val safeId = room.youtubeVideoId.replace("'", "")
                            tapFeedbackTargetPlaying = nextPlaying
                            tapFeedbackTick += 1
                            if (wv != null) {
                                wv.evaluateJavascript("window.voktalkGetCurrentSeconds()") { raw ->
                                    val parsed = raw?.trim()?.trim('"')?.toDoubleOrNull()?.toLong()
                                    val pos = parsed ?: currentPlaybackSec.coerceAtLeast(room.computeCurrentYouTubePositionSeconds())
                                    wv.evaluateJavascript(
                                        "window.voktalkSyncYouTube && window.voktalkSyncYouTube('$safeId', $nextPlaying, $pos, $localMuted, false, $volumePercent);",
                                        null
                                    )
                                    onTogglePlayPause(pos)
                                }
                            } else {
                                onTogglePlayPause(currentPlaybackSec.coerceAtLeast(room.computeCurrentYouTubePositionSeconds()))
                            }
                        }
                    }

                    YouTubeIFrameWebView(
                        videoId = room.youtubeVideoId,
                        isPlaying = room.youtubePlaying,
                        positionSeconds = room.youtubePositionSeconds,
                        updatedAtEpochMs = room.youtubeUpdatedAtEpochMs,
                        localMuted = localMuted,
                        localVolume = localVolume,
                        showControls = false,
                        onWebViewReady = { webViewRef = it },
                        onPlayerError = { code ->
                            playerErrorCode = code
                            isActuallyPlaying = false
                            if (canControlYouTube && !autoSwitchTriggered && onAutoSwitchWorkingVersion != null) {
                                autoSwitchTriggered = true
                                onAutoSwitchWorkingVersion(room.youtubeVideoId)
                            }
                        },
                        onPlayerPlaying = {
                            playerErrorCode = null
                            isActuallyPlaying = true
                        },
                        onPlayerPaused = {
                            isActuallyPlaying = false
                        },
                        onPlayerEnded = {
                            isActuallyPlaying = false
                            if (canControlYouTube && !autoNextTriggered && onVideoEnded != null) {
                                autoNextTriggered = true
                                onVideoEnded()
                            }
                        },
                        onViewportTap = {
                            if (canControlYouTube && playerErrorCode == null) {
                                triggerSynchronizedPlayPause()
                            } else if (!canControlYouTube && room.youtubePlaying && !isActuallyPlaying) {
                                // Allow listener to kick-start local playback if WebView autoplay was held by OS
                                webViewRef?.evaluateJavascript("window.voktalkForcePlay && window.voktalkForcePlay();", null)
                            }
                        },
                        onPlayerProgress = { curSec, durSec ->
                            if (!isScrubbing) {
                                currentPlaybackSec = curSec.coerceAtLeast(0L)
                            }
                            if (durSec > 0L) {
                                if (totalDurationSec != durSec) {
                                    onVideoDurationKnown?.invoke(room.youtubeVideoId, durSec)
                                }
                                totalDurationSec = durSec
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )

                    // On-screen centered Play/Pause tap control (visible when paused OR briefly on host tap)
                    val showCenterPlayPauseBadge = playerErrorCode == null && (
                        !room.youtubePlaying ||
                            (showTapFeedback && canControlYouTube)
                        )
                    androidx.compose.animation.AnimatedVisibility(
                        visible = showCenterPlayPauseBadge,
                        enter = fadeIn(animationSpec = tween(120)),
                        exit = fadeOut(animationSpec = tween(220)),
                        modifier = Modifier.align(Alignment.Center)
                    ) {
                        val iconToShow = when {
                            showTapFeedback -> if (tapFeedbackTargetPlaying) Icons.Rounded.PlayArrow else Icons.Rounded.Pause
                            else -> Icons.Rounded.PlayArrow
                        }
                        Surface(
                            color = Color(0xB8090D16),
                            shape = CircleShape,
                            border = BorderStroke(1.25.dp, Color.White.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .size(48.dp)
                                .then(
                                    if (canControlYouTube) {
                                        Modifier.clickable(onClick = triggerSynchronizedPlayPause)
                                    } else {
                                        Modifier
                                    }
                                )
                                .testTag("youtube_viewport_play_pause_overlay")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = iconToShow,
                                    contentDescription = if (room.youtubePlaying) "Pause video" else "Play video",
                                    tint = Color.White,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }
                    }

                    if (playerErrorCode != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color(0xEB090D16))
                                .padding(horizontal = 18.dp, vertical = 14.dp)
                                .testTag("room_youtube_embed_error_overlay"),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ErrorOutline,
                                    contentDescription = "Playback restricted",
                                    tint = VdaaGold,
                                    modifier = Modifier.size(28.dp)
                                )
                                Text(
                                    text = "This upload restricts in-app playback",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = if (canControlYouTube) {
                                        "Pick another official or lyrical upload of this song from Search."
                                    } else {
                                        "Waiting for the Seat #1 host to pick another upload of this song."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF94A3B8),
                                    textAlign = TextAlign.Center,
                                    maxLines = 2
                                )
                                if (canControlYouTube) {
                                    Button(
                                        onClick = onOpenPicker,
                                        shape = RoundedCornerShape(10.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = VdaaAccent,
                                            contentColor = Color.White
                                        ),
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                        modifier = Modifier
                                            .height(36.dp)
                                            .testTag("youtube_try_another_version_btn")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Search,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Pick Another Version",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Subtle top-left status badge (hidden when shrunk into 120x68dp live mini preview)
                    if (!isLiveKeyboardMini) {
                        Surface(
                            color = Color(0xCC090D16),
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SmartDisplay,
                                    contentDescription = "YouTube",
                                    tint = YouTubeBrandBadgeRed,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = if (room.youtubePlaying) "SYNC LIVE" else "PAUSED",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (room.youtubePlaying) VdaaGreen else VdaaGold,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                } else {
                    // Educational standby/empty state inside the stage viewport
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color(0xFF3D3D3D),
                                        Color(0xFF333333)
                                    )
                                )
                            )
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Surface(
                                color = YouTubeBrandBadgeRed.copy(alpha = 0.14f),
                                shape = CircleShape,
                                border = BorderStroke(1.dp, YouTubeBrandBadgeRed.copy(alpha = 0.4f)),
                                modifier = Modifier.size(30.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.SmartDisplay,
                                        contentDescription = "YouTube stage ready",
                                        tint = YouTubeBrandBadgeRed,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }
                            Text(
                                text = if (canControlYouTube) "YouTube Stage Ready" else "YouTube Stage Enabled",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (canControlYouTube) {
                                    "Search songs or paste any YouTube link to play together."
                                } else if (isOwnerOrRoomAdmin) {
                                    "Sit on Seat #1 to play, pause, stop, or change songs."
                                } else {
                                    "Only Room Owner or Admin seated on Seat #1 can control songs."
                                },
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                                color = Color(0xFF94A3B8),
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (canControlYouTube) {
                                Button(
                                    onClick = onOpenPicker,
                                    shape = RoundedCornerShape(8.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = VdaaAccent,
                                        contentColor = Color.White
                                    ),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                    modifier = Modifier
                                        .height(30.dp)
                                        .testTag("youtube_open_picker_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Search,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = "Search or Paste YouTube Link",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
                    }

                    // Live Keyboard Mini-Player HUD beside the resized live WebView preview
                    if (isLiveKeyboardMini) {
                        val miniProgress = if (totalDurationSec > 0L) {
                            (currentPlaybackSec.toFloat() / totalDurationSec.toFloat()).coerceIn(0f, 1f)
                        } else 0f
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(start = liveMiniWidth + 18.dp, end = 6.dp, top = 6.dp, bottom = 6.dp)
                                .testTag("youtube_live_keyboard_mini_bar"),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (room.youtubePlaying) "YouTube · Live / Playing" else "YouTube · Paused",
                                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.5.sp),
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = buildString {
                                            append(formatYouTubeTimestamp(currentPlaybackSec))
                                            append(" / ")
                                            append(if (totalDurationSec > 0L) formatYouTubeTimestamp(totalDurationSec) else "--:--")
                                            if (room.youtubeVideoTitle.isNotBlank()) {
                                                append(" · ")
                                                append(room.youtubeVideoTitle)
                                            }
                                        },
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 10.sp,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = Color(0xFFA8B6CC),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                LinearProgressIndicator(
                                    progress = { miniProgress },
                                    color = VdaaAccent,
                                    trackColor = Color.White.copy(alpha = 0.2f),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(3.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                )
                                if (canControlYouTube) {
                                    IconButton(
                                        onClick = {
                                            val nextPlaying = !room.youtubePlaying
                                            val volumePercent = (localVolume.coerceIn(0f, 1f) * 100f).roundToInt()
                                            val safeId = room.youtubeVideoId.replace("'", "")
                                            val wv = webViewRef
                                            if (wv != null) {
                                                wv.evaluateJavascript("window.voktalkGetCurrentSeconds()") { raw ->
                                                    val parsed = raw?.trim()?.trim('"')?.toDoubleOrNull()?.toLong()
                                                    val pos = parsed ?: currentPlaybackSec.coerceAtLeast(room.computeCurrentYouTubePositionSeconds())
                                                    wv.evaluateJavascript(
                                                        "window.voktalkSyncYouTube && window.voktalkSyncYouTube('$safeId', $nextPlaying, $pos, $localMuted, false, $volumePercent);",
                                                        null
                                                    )
                                                    onTogglePlayPause(pos)
                                                }
                                            } else {
                                                onTogglePlayPause(currentPlaybackSec.coerceAtLeast(room.computeCurrentYouTubePositionSeconds()))
                                            }
                                        },
                                        modifier = Modifier
                                            .size(32.dp)
                                            .testTag("youtube_live_mini_play_pause_btn")
                                    ) {
                                        Icon(
                                            imageVector = if (room.youtubePlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                            contentDescription = if (room.youtubePlaying) "Pause video" else "Play video",
                                            tint = Color.White,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = onToggleLocalMute,
                                    modifier = Modifier
                                        .size(32.dp)
                                        .testTag("youtube_live_mini_mute_btn")
                                ) {
                                    Icon(
                                        imageVector = if (localMuted) {
                                            Icons.AutoMirrored.Rounded.VolumeOff
                                        } else {
                                            Icons.AutoMirrored.Rounded.VolumeUp
                                        },
                                        contentDescription = if (localMuted) "Unmute YouTube" else "Mute YouTube",
                                        tint = if (localMuted) VdaaError else Color.White,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                                IconButton(
                                    onClick = onToggleCollapsed,
                                    modifier = Modifier
                                        .size(32.dp)
                                        .testTag("youtube_live_mini_toggle_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Fullscreen,
                                        contentDescription = "Minimize to audio strip",
                                        tint = Color.White,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Sleek 44dp Mini Music Strip when collapsed (keeps WebView audio running cleanly)
            if (isMiniBarActive) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .background(if (isDark) VdaaSurface.copy(alpha = 0.96f) else VdaaSurfaceElevated)
                        .clickable(onClick = onToggleCollapsed)
                        .padding(horizontal = 10.dp)
                        .testTag("youtube_mini_music_bar"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        color = YouTubeBrandBadgeRed.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.size(22.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.MusicNote,
                                contentDescription = "YouTube music playing",
                                tint = if (room.youtubePlaying) VdaaGreen else YouTubeBrandBadgeRed,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = room.youtubeVideoTitle.ifBlank { "YouTube Audio" },
                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.5.sp),
                            color = VdaaTextPrimary,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (room.youtubePlaying) {
                                "Playing · ${formatYouTubeTimestamp(currentPlaybackSec)} · Tap to expand video"
                            } else {
                                "Paused · Tap to expand video"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                            color = if (room.youtubePlaying) VdaaTeal else VdaaTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = onToggleLocalMute,
                        modifier = Modifier
                            .size(32.dp)
                            .testTag("youtube_mini_mute_btn")
                    ) {
                        Icon(
                            imageVector = if (localMuted) {
                                Icons.AutoMirrored.Rounded.VolumeOff
                            } else {
                                Icons.AutoMirrored.Rounded.VolumeUp
                            },
                            contentDescription = if (localMuted) "Unmute YouTube" else "Mute YouTube",
                            tint = if (localMuted) VdaaError else VdaaTeal,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                    if (canControlYouTube) {
                        IconButton(
                            onClick = {
                                val nextPlaying = !room.youtubePlaying
                                val volumePercent = (localVolume.coerceIn(0f, 1f) * 100f).roundToInt()
                                val safeId = room.youtubeVideoId.replace("'", "")
                                val wv = webViewRef
                                if (wv != null) {
                                    wv.evaluateJavascript("window.voktalkGetCurrentSeconds()") { raw ->
                                        val parsed = raw?.trim()?.trim('"')?.toDoubleOrNull()?.toLong()
                                        val pos = parsed ?: currentPlaybackSec.coerceAtLeast(room.computeCurrentYouTubePositionSeconds())
                                        wv.evaluateJavascript(
                                            "window.voktalkSyncYouTube && window.voktalkSyncYouTube('$safeId', $nextPlaying, $pos, $localMuted, false, $volumePercent);",
                                            null
                                        )
                                        onTogglePlayPause(pos)
                                    }
                                } else {
                                    onTogglePlayPause(currentPlaybackSec.coerceAtLeast(room.computeCurrentYouTubePositionSeconds()))
                                }
                            },
                            modifier = Modifier
                                .size(32.dp)
                                .testTag("youtube_mini_play_pause_btn")
                        ) {
                            Icon(
                                imageVector = if (room.youtubePlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (room.youtubePlaying) "Pause video" else "Play video",
                                tint = VdaaTextPrimary,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        if (queuedCount > 0 && onPlayNextQueued != null) {
                            IconButton(
                                onClick = onPlayNextQueued,
                                modifier = Modifier
                                    .size(32.dp)
                                    .testTag("youtube_mini_skip_next_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SkipNext,
                                    contentDescription = "Play next queued song ($queuedCount waiting)",
                                    tint = VdaaGold,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }
                    IconButton(
                        onClick = onToggleCollapsed,
                        modifier = Modifier
                            .size(32.dp)
                            .testTag("youtube_mini_expand_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ExpandMore,
                            contentDescription = "Expand YouTube video",
                            tint = VdaaTextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // Synchronized Timeline Seek Bar & -10s / +10s Skip Strip beneath the 16:9 viewport
            if (hasVideo && !isMiniBarActive && !isLiveKeyboardMini) {
                val maxDurSec = if (totalDurationSec > 0L) {
                    totalDurationSec
                } else {
                    maxOf(currentPlaybackSec + 30L, 180L)
                }
                val displayedSec = if (isScrubbing) {
                    scrubPreviewSec.roundToInt().toLong().coerceIn(0L, maxDurSec)
                } else {
                    currentPlaybackSec.coerceIn(0L, maxDurSec)
                }
                val performSeek: (Long) -> Unit = { target ->
                    val clamped = target.coerceIn(0L, maxDurSec)
                    currentPlaybackSec = clamped
                    webViewRef?.evaluateJavascript("window.voktalkSeekTo && window.voktalkSeekTo($clamped);", null)
                    onSeekTo(clamped)
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(if (isDark) Color(0xFF333333) else VdaaSurfaceElevated)
                        .padding(horizontal = 6.dp, vertical = 1.dp)
                        .testTag("youtube_timeline_seek_bar"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    if (canControlYouTube) {
                        IconButton(
                            onClick = { performSeek(displayedSec - 10L) },
                            modifier = Modifier
                                .size(26.dp)
                                .testTag("youtube_rewind_10s_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Replay10,
                                contentDescription = "Rewind 10 seconds",
                                tint = VdaaTextPrimary,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }

                    Text(
                        text = formatYouTubeTimestamp(displayedSec),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontFeatureSettings = "tnum"),
                        color = VdaaTextPrimary,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )

                    if (canControlYouTube) {
                        Slider(
                            value = displayedSec.toFloat().coerceIn(0f, maxDurSec.toFloat().coerceAtLeast(1f)),
                            onValueChange = { next ->
                                isScrubbing = true
                                scrubPreviewSec = next
                            },
                            onValueChangeFinished = {
                                val target = scrubPreviewSec.roundToInt().toLong()
                                isScrubbing = false
                                performSeek(target)
                            },
                            valueRange = 0f..maxDurSec.toFloat().coerceAtLeast(1f),
                            colors = SliderDefaults.colors(
                                thumbColor = VdaaAccent,
                                activeTrackColor = VdaaAccent,
                                inactiveTrackColor = VdaaOutline.copy(alpha = 0.45f)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(20.dp)
                                .testTag("youtube_seek_slider")
                        )
                    } else {
                        val progressFraction = if (totalDurationSec > 0L) {
                            (displayedSec.toFloat() / totalDurationSec.toFloat()).coerceIn(0f, 1f)
                        } else {
                            0f
                        }
                        LinearProgressIndicator(
                            progress = { progressFraction },
                            color = VdaaAccent,
                            trackColor = VdaaOutline.copy(alpha = 0.35f),
                            modifier = Modifier
                                .weight(1f)
                                .height(3.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .testTag("youtube_readonly_progress_bar")
                        )
                    }

                    Text(
                        text = if (totalDurationSec > 0L) formatYouTubeTimestamp(totalDurationSec) else "--:--",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontFeatureSettings = "tnum"),
                        color = VdaaTextSecondary,
                        maxLines = 1
                    )

                    if (canControlYouTube) {
                        IconButton(
                            onClick = { performSeek(displayedSec + 10L) },
                            modifier = Modifier
                                .size(26.dp)
                                .testTag("youtube_forward_10s_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Forward10,
                                contentDescription = "Forward 10 seconds",
                                tint = VdaaTextPrimary,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = VdaaOutline.copy(alpha = 0.3f)
                )
            }

            // Compact Control Strip beneath the viewport (hidden when collapsed to mini bar or live keyboard mini-player)
            if (!isMiniBarActive && !isLiveKeyboardMini) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(if (isDark) VdaaSurface.copy(alpha = 0.94f) else VdaaSurfaceElevated)
                    .padding(horizontal = 8.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Surface(
                    color = YouTubeBrandBadgeRed.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(5.dp),
                    modifier = Modifier.size(19.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.SmartDisplay,
                            contentDescription = "YouTube",
                            tint = YouTubeBrandBadgeRed,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (hasVideo) {
                            room.youtubeVideoTitle.ifBlank { "YouTube Video" }
                        } else {
                            "YouTube Watch Together"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp, lineHeight = 14.sp),
                        color = VdaaTextPrimary,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (hasVideo) {
                            buildString {
                                append(room.youtubeChannelTitle.ifBlank { "YouTube" })
                                if (room.youtubeStartedBy.isNotBlank()) {
                                    append(" · Host: ")
                                    append(room.youtubeStartedBy)
                                }
                            }
                        } else if (canControlYouTube) {
                            "Seat #1 Host controls active"
                        } else if (isOwnerOrRoomAdmin) {
                            "Sit on Seat #1 to control songs"
                        } else {
                            "Owner/Admin on Seat #1 only"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, lineHeight = 12.sp),
                        color = VdaaTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Local mute/unmute & 1-tap Mini-Bar collapse buttons available to ALL listeners
                if (hasVideo) {
                    IconButton(
                        onClick = onToggleCollapsed,
                        modifier = Modifier
                            .size(30.dp)
                            .testTag("youtube_collapse_mini_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ExpandLess,
                            contentDescription = "Collapse video to mini music bar",
                            tint = VdaaTextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = onToggleLocalMute,
                        modifier = Modifier
                            .size(30.dp)
                            .testTag("youtube_local_mute_btn")
                    ) {
                        Icon(
                            imageVector = if (localMuted) {
                                Icons.AutoMirrored.Rounded.VolumeOff
                            } else {
                                Icons.AutoMirrored.Rounded.VolumeUp
                            },
                            contentDescription = if (localMuted) "Unmute YouTube audio" else "Mute YouTube audio",
                            tint = if (localMuted) VdaaError else VdaaTeal,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }

                // Strictly Room Owner / Admin on Seat #1 controls
                if (canControlYouTube) {
                    if (hasVideo) {
                        IconButton(
                            onClick = {
                                val nextPlaying = !room.youtubePlaying
                                val volumePercent = (localVolume.coerceIn(0f, 1f) * 100f).roundToInt()
                                val safeId = room.youtubeVideoId.replace("'", "")
                                val wv = webViewRef
                                if (wv != null) {
                                    wv.evaluateJavascript("window.voktalkGetCurrentSeconds()") { raw ->
                                        val parsed = raw?.trim()?.trim('"')?.toDoubleOrNull()?.toLong()
                                        val pos = parsed ?: currentPlaybackSec.coerceAtLeast(room.computeCurrentYouTubePositionSeconds())
                                        wv.evaluateJavascript(
                                            "window.voktalkSyncYouTube && window.voktalkSyncYouTube('$safeId', $nextPlaying, $pos, $localMuted, false, $volumePercent);",
                                            null
                                        )
                                        onTogglePlayPause(pos)
                                    }
                                } else {
                                    onTogglePlayPause(currentPlaybackSec.coerceAtLeast(room.computeCurrentYouTubePositionSeconds()))
                                }
                            },
                            modifier = Modifier
                                .size(34.dp)
                                .testTag("youtube_play_pause_btn")
                        ) {
                            Icon(
                                imageVector = if (room.youtubePlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (room.youtubePlaying) "Pause video for room" else "Play video for room",
                                tint = VdaaTextPrimary,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        if (queuedCount > 0 && onPlayNextQueued != null) {
                            IconButton(
                                onClick = onPlayNextQueued,
                                modifier = Modifier
                                    .size(34.dp)
                                    .testTag("youtube_skip_next_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SkipNext,
                                    contentDescription = "Play next queued song ($queuedCount waiting)",
                                    tint = VdaaGold,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                        IconButton(
                            onClick = onRestartVideo,
                            modifier = Modifier
                                .size(30.dp)
                                .testTag("youtube_restart_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Replay,
                                contentDescription = "Restart video from beginning",
                                tint = VdaaTextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        IconButton(
                            onClick = onOpenPicker,
                            modifier = Modifier
                                .size(30.dp)
                                .testTag("youtube_change_video_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = "Search or change YouTube video",
                                tint = VdaaAccent,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                        IconButton(
                            onClick = onStopVideo,
                            modifier = Modifier
                                .size(30.dp)
                                .testTag("youtube_stop_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Stop,
                                contentDescription = "Stop and clear video",
                                tint = VdaaError,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    } else {
                        OutlinedButton(
                            onClick = onOpenPicker,
                            border = BorderStroke(1.dp, VdaaAccent.copy(alpha = 0.65f)),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            shape = RoundedCornerShape(7.dp),
                            modifier = Modifier
                                .height(28.dp)
                                .testTag("youtube_pick_video_bar_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = VdaaAccent,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Play Video",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                                color = VdaaAccent,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
            }

            // Dedicated Song Volume & Loudness Boost Control Strip (compact 24dp row; hidden while typing or mini-bar)
            if (hasVideo && !compactKeyboardMode && !isMiniBarActive) {
                val effectiveVolume = if (localMuted) 0f else localVolume.coerceIn(0f, 1f)
                val volumePercent = (effectiveVolume * 100f).roundToInt()
                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = VdaaOutline.copy(alpha = 0.3f)
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(if (isDark) VdaaMidnightDeep.copy(alpha = 0.85f) else VdaaSurface)
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                        .testTag("youtube_song_volume_bar"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MusicNote,
                        contentDescription = "Song volume",
                        tint = if (localMuted) VdaaTextMuted else VdaaTeal,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Song",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = VdaaTextSecondary,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                    Slider(
                        value = effectiveVolume,
                        onValueChange = { next -> onVolumeChange(next) },
                        valueRange = 0f..1f,
                        colors = SliderDefaults.colors(
                            thumbColor = if (localMuted) VdaaTextMuted else VdaaTeal,
                            activeTrackColor = if (localMuted) VdaaTextMuted else VdaaTeal,
                            inactiveTrackColor = VdaaOutline.copy(alpha = 0.45f)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(20.dp)
                            .testTag("youtube_volume_slider")
                    )
                    Text(
                        text = "$volumePercent%",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontFeatureSettings = "tnum"),
                        color = if (localMuted) VdaaTextMuted else VdaaTextPrimary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                    Surface(
                        onClick = onToggleBoost,
                        shape = RoundedCornerShape(999.dp),
                        color = if (boostEnabled && !localMuted) {
                            VdaaGold.copy(alpha = 0.18f)
                        } else {
                            VdaaSurfaceElevated
                        },
                        border = BorderStroke(
                            0.75.dp,
                            if (boostEnabled && !localMuted) VdaaGold.copy(alpha = 0.7f) else VdaaOutline.copy(alpha = 0.45f)
                        ),
                        modifier = Modifier.testTag("youtube_boost_toggle")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = if (boostEnabled) "Song volume boost on" else "Song volume boost off",
                                tint = if (boostEnabled && !localMuted) VdaaGold else VdaaTextSecondary,
                                modifier = Modifier.size(11.dp)
                            )
                            Text(
                                text = if (boostEnabled) "Boost" else "Normal",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = if (boostEnabled && !localMuted) VdaaGold else VdaaTextSecondary,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
@Composable
private fun YouTubeIFrameWebView(
    videoId: String,
    isPlaying: Boolean,
    positionSeconds: Long,
    updatedAtEpochMs: Long,
    localMuted: Boolean,
    localVolume: Float,
    showControls: Boolean,
    onWebViewReady: (WebView?) -> Unit,
    onPlayerError: (Int) -> Unit = {},
    onPlayerPlaying: () -> Unit = {},
    onPlayerPaused: () -> Unit = {},
    onPlayerEnded: () -> Unit = {},
    onViewportTap: () -> Unit = {},
    onPlayerProgress: (Long, Long) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val appOrigin = remember(context) {
        val pkg = context.packageName.trim()
        if (pkg.isNotEmpty()) "https://$pkg" else YouTubeRoomService.DEFAULT_APP_ORIGIN
    }
    val currentOnError by rememberUpdatedState(onPlayerError)
    val currentOnPlaying by rememberUpdatedState(onPlayerPlaying)
    val currentOnPaused by rememberUpdatedState(onPlayerPaused)
    val currentOnEnded by rememberUpdatedState(onPlayerEnded)
    val currentOnViewportTap by rememberUpdatedState(onViewportTap)
    val currentOnProgress by rememberUpdatedState(onPlayerProgress)
    var webViewInstance by remember { mutableStateOf<WebView?>(null) }
    var loadedInitialVideoId by remember { mutableStateOf("") }
    val volumePercent = (localVolume.coerceIn(0f, 1f) * 100f).roundToInt()

    DisposableEffect(Unit) {
        onDispose {
            webViewInstance?.let { wv ->
                runCatching {
                    wv.removeJavascriptInterface("VoktalkYtBridge")
                    wv.onPause()
                    wv.loadUrl("about:blank")
                    wv.stopLoading()
                    wv.destroy()
                }
            }
            webViewInstance = null
            onWebViewReady(null)
        }
    }

    LaunchedEffect(videoId, isPlaying, positionSeconds, updatedAtEpochMs) {
        val wv = webViewInstance ?: return@LaunchedEffect
        val syncedPos = YouTubeRoomService.computeSyncedPositionSeconds(
            basePositionSeconds = positionSeconds,
            updatedAtEpochMs = updatedAtEpochMs,
            isPlaying = isPlaying
        )
        // Reload clean self-contained full-viewport 16:9 embed HTML whenever the videoId changes
        // so song #2, #3, #N always render edge-to-edge identically to song #1 (never as a browser page).
        if (loadedInitialVideoId != videoId && YouTubeRoomService.isValidVideoId(videoId)) {
            loadedInitialVideoId = videoId
            val html = YouTubeRoomService.buildEmbedHtml(
                videoId = videoId,
                startSeconds = syncedPos,
                autoplay = isPlaying,
                muted = localMuted,
                showControls = false,
                initialVolume = volumePercent,
                embedOrigin = appOrigin
            )
            wv.onResume()
            wv.stopLoading()
            wv.loadDataWithBaseURL(
                appOrigin,
                html,
                "text/html",
                "UTF-8",
                appOrigin
            )
        } else if (loadedInitialVideoId.isNotBlank()) {
            val safeId = videoId.replace("'", "")
            val js = "window.voktalkSyncYouTube && window.voktalkSyncYouTube('$safeId', $isPlaying, $syncedPos, $localMuted, true, $volumePercent);"
            wv.evaluateJavascript(js, null)
        }
    }

    // Fast path: dragging the song volume slider or toggling mute updates YT volume immediately without seeking
    LaunchedEffect(volumePercent, localMuted) {
        val wv = webViewInstance ?: return@LaunchedEffect
        if (loadedInitialVideoId.isNotBlank()) {
            wv.evaluateJavascript("window.voktalkSetVolume && window.voktalkSetVolume($volumePercent, $localMuted);", null)
        }
    }

    AndroidView(
        factory = { ctx ->
            WebView(ctx).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                setLayerType(View.LAYER_TYPE_HARDWARE, null)
                setBackgroundColor(AndroidColor.parseColor("#090D16"))
                isFocusable = false
                isFocusableInTouchMode = false
                isClickable = false
                isLongClickable = false
                // Native View-level touch handler: blocks external YouTube logo/link clicks while
                // routing clean single taps on the video screen to our synchronized Play/Pause handler.
                var downX = 0f
                var downY = 0f
                var downTimeMs = 0L
                val maxTapSlopPx = 28f * ctx.resources.displayMetrics.density
                setOnTouchListener { _, event ->
                    when (event.actionMasked) {
                        MotionEvent.ACTION_DOWN -> {
                            downX = event.x
                            downY = event.y
                            downTimeMs = event.eventTime
                        }
                        MotionEvent.ACTION_UP -> {
                            val dx = abs(event.x - downX)
                            val dy = abs(event.y - downY)
                            val dt = event.eventTime - downTimeMs
                            if (dx <= maxTapSlopPx && dy <= maxTapSlopPx && dt <= 450L) {
                                post { currentOnViewportTap() }
                            }
                        }
                    }
                    true
                }
                settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    mediaPlaybackRequiresUserGesture = false
                    useWideViewPort = false
                    loadWithOverviewMode = false
                    cacheMode = WebSettings.LOAD_DEFAULT
                    allowFileAccess = false
                    allowContentAccess = false
                    setSupportZoom(false)
                    builtInZoomControls = false
                    displayZoomControls = false
                    mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                    // Strip "; wv)" Android WebView marker so YouTube serves full mobile HTML5 video embeds
                    val defaultUa = userAgentString.orEmpty()
                    userAgentString = if (defaultUa.isNotBlank()) {
                        defaultUa.replace("; wv)", ")").replace("Version/4.0 ", "")
                    } else {
                        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
                    }
                }
                runCatching {
                    val cm = CookieManager.getInstance()
                    cm.setAcceptCookie(true)
                    cm.setAcceptThirdPartyCookies(this, true)
                }
                addJavascriptInterface(
                    object {
                        @JavascriptInterface
                        fun onPlayerError(code: Int) {
                            post { currentOnError(code) }
                        }

                        @JavascriptInterface
                        fun onPlayerPlaying() {
                            post { currentOnPlaying() }
                        }

                        @JavascriptInterface
                        fun onPlayerPaused() {
                            post { currentOnPaused() }
                        }

                        @JavascriptInterface
                        fun onPlayerEnded() {
                            post { currentOnEnded() }
                        }

                        @JavascriptInterface
                        fun onPlayerProgress(currentSec: Int, durationSec: Int) {
                            post { currentOnProgress(currentSec.toLong(), durationSec.toLong()) }
                        }
                    },
                    "VoktalkYtBridge"
                )
                webChromeClient = object : WebChromeClient() {
                    // Return a 1x1 transparent bitmap so Android's opaque grey/black default video poster
                    // never covers the playing YouTube HTML5 video surface.
                    override fun getDefaultVideoPoster(): Bitmap {
                        return Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
                    }
                }
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(
                        view: WebView?,
                        request: WebResourceRequest?
                    ): Boolean {
                        val uri = request?.url ?: return true
                        // Never allow top-level navigation out of our full-viewport embed wrapper
                        if (request.isForMainFrame) return true
                        val host = uri.host?.lowercase().orEmpty()
                        val path = uri.path?.lowercase().orEmpty()
                        // Strictly allow ONLY iframe /embed/ sub-loads; block m.youtube.com, /watch, /results, etc.
                        val isEmbedPath = host in ALLOWED_EMBED_HOSTS && path.startsWith("/embed/")
                        return !isEmbedPath
                    }
                }
                onResume()
                webViewInstance = this
                onWebViewReady(this)
                if (YouTubeRoomService.isValidVideoId(videoId)) {
                    loadedInitialVideoId = videoId
                    val syncedPos = YouTubeRoomService.computeSyncedPositionSeconds(
                        basePositionSeconds = positionSeconds,
                        updatedAtEpochMs = updatedAtEpochMs,
                        isPlaying = isPlaying
                    )
                    val html = YouTubeRoomService.buildEmbedHtml(
                        videoId = videoId,
                        startSeconds = syncedPos,
                        autoplay = isPlaying,
                        muted = localMuted,
                        showControls = false,
                        initialVolume = volumePercent,
                        embedOrigin = appOrigin
                    )
                    loadDataWithBaseURL(
                        appOrigin,
                        html,
                        "text/html",
                        "UTF-8",
                        appOrigin
                    )
                }
            }
        },
        modifier = modifier
    )
}

/**
 * Full-screen Room Owner modal for playing YouTube videos either by:
 * 1. Keyword Search (real YouTube search results with thumbnails, duration, channel)
 * 2. Direct YouTube Link (youtube.com/watch?v=, youtu.be/, /shorts/, /live/, /embed/, or 11-char ID)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoomYouTubePickerDialog(
    searchQuery: String,
    searchResults: List<YouTubeSearchResult>,
    isSearching: Boolean,
    isResolvingLink: Boolean,
    searchError: String?,
    currentVideoId: String,
    canControlYouTube: Boolean = true,
    currentUserId: String = "",
    queueItems: List<com.example.data.model.RoomYouTubeQueueItem> = emptyList(),
    onSearchQueryChange: (String) -> Unit,
    onSubmitSearch: (String) -> Unit,
    onPlaySearchResult: (YouTubeSearchResult) -> Unit,
    onPlayByLink: (String, onDone: (Boolean) -> Unit) -> Unit,
    onSuggestSearchResult: ((YouTubeSearchResult) -> Unit)? = null,
    onSuggestByLink: ((String, onDone: (Boolean) -> Unit) -> Unit)? = null,
    onToggleQueueUpvote: ((String) -> Unit)? = null,
    onApproveQueueItem: ((String) -> Unit)? = null,
    onPlayQueueItem: ((com.example.data.model.RoomYouTubeQueueItem) -> Unit)? = null,
    onRemoveQueueItem: ((String) -> Unit)? = null,
    onDismiss: () -> Unit,
    adsEnabled: Boolean = true
) {
    var activeTab by remember { mutableIntStateOf(if (!canControlYouTube && queueItems.isNotEmpty()) 2 else 0) } // 0 = Search, 1 = Link, 2 = Queue
    var linkDraft by remember { mutableStateOf("") }
    var linkError by remember { mutableStateOf<String?>(null) }
    val extractedPreviewId = remember(linkDraft) { YouTubeRoomService.extractVideoId(linkDraft) }

    val quickQueries = remember {
        listOf(
            "Arijit Singh Songs",
            "Punjabi Hit Songs",
            "Haryanvi Hit Songs",
            "Bhojpuri Hit Songs",
            "Lo-fi Chill Beats",
            "Bollywood Acoustic"
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .testTag("youtube_picker_dialog"),
            containerColor = VdaaMidnight,
            topBar = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(VdaaMidnightDeep)
                        .windowInsetsPadding(
                            WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
                        )
                ) {
                    TopAppBar(
                        title = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    color = YouTubeBrandBadgeRed.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.SmartDisplay,
                                            contentDescription = "YouTube",
                                            tint = YouTubeBrandBadgeRed,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                Column {
                                    Text(
                                        text = if (canControlYouTube) "Play & Queue YouTube" else "YouTube Song Queue",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = VdaaTextPrimary,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (canControlYouTube) {
                                            "Seat #1 Host · Play now or approve community queue"
                                        } else {
                                            "Suggest songs & upvote — Host approves and plays"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = VdaaTextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        },
                        navigationIcon = {
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("youtube_picker_back_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Back to room",
                                    tint = VdaaTextPrimary
                                )
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = VdaaMidnightDeep,
                            titleContentColor = VdaaTextPrimary
                        )
                    )
                    HorizontalDivider(thickness = 0.75.dp, color = VdaaOutline.copy(alpha = 0.35f))
                }
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Mode Switcher Pills (Search / Link / Queue)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = activeTab == 0,
                        onClick = { activeTab = 0 },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                        },
                        label = {
                            Text(
                                text = "Search",
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = VdaaAccent.copy(alpha = 0.18f),
                            selectedLabelColor = VdaaAccent,
                            selectedLeadingIconColor = VdaaAccent
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("youtube_tab_search")
                    )
                    FilterChip(
                        selected = activeTab == 1,
                        onClick = { activeTab = 1 },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Link,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                        },
                        label = {
                            Text(
                                text = "Link",
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = VdaaAccent.copy(alpha = 0.18f),
                            selectedLabelColor = VdaaAccent,
                            selectedLeadingIconColor = VdaaAccent
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("youtube_tab_link")
                    )
                    FilterChip(
                        selected = activeTab == 2,
                        onClick = { activeTab = 2 },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.QueueMusic,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                        },
                        label = {
                            Text(
                                text = if (queueItems.isNotEmpty()) "Queue (${queueItems.size})" else "Queue",
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = VdaaTeal.copy(alpha = 0.2f),
                            selectedLabelColor = VdaaTeal,
                            selectedLeadingIconColor = VdaaTeal
                        ),
                        modifier = Modifier
                            .weight(1.1f)
                            .testTag("youtube_tab_queue")
                    )
                }

                if (activeTab == 0) {
                    // Keyword Search Input Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = onSearchQueryChange,
                            placeholder = { Text("Search songs, podcasts, videos...") },
                            singleLine = true,
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { onSearchQueryChange("") }) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Clear search",
                                            tint = VdaaTextMuted,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            },
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(
                                onSearch = {
                                    if (searchQuery.isNotBlank()) onSubmitSearch(searchQuery)
                                }
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("youtube_search_input")
                        )
                        Button(
                            onClick = { onSubmitSearch(searchQuery) },
                            enabled = searchQuery.trim().isNotEmpty() && !isSearching,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VdaaAccent,
                                contentColor = Color.White
                            ),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                            modifier = Modifier
                                .height(54.dp)
                                .testTag("youtube_search_submit_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = "Search YouTube",
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    // Quick Keyword Chips
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(quickQueries) { suggestion ->
                            Surface(
                                color = VdaaSurface,
                                shape = RoundedCornerShape(999.dp),
                                border = BorderStroke(1.dp, VdaaOutline.copy(alpha = 0.45f)),
                                modifier = Modifier.clickable {
                                    onSearchQueryChange(suggestion)
                                    onSubmitSearch(suggestion)
                                }
                            ) {
                                Text(
                                    text = suggestion,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = VdaaTextSecondary,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }

                    // Policy-safe YouTube Picker Banner (placed in Search/Picker UI, NEVER over active YouTube video viewport)
                    AdMobCompactBanner(
                        adsEnabled = adsEnabled,
                        adUnitId = com.example.data.ads.AdManager.youtubePickerBannerAdUnitId,
                        placementTag = "admob_youtube_picker_banner"
                    )

                    // 4 Explicit UI States: Loading Skeleton, Error + Retry, Empty, Populated
                    when {
                        isSearching -> {
                            YouTubeSearchSkeletonList(modifier = Modifier.weight(1f))
                        }

                        searchError != null -> {
                            Surface(
                                color = VdaaErrorContainer,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, VdaaError.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("youtube_search_error_state")
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ErrorOutline,
                                            contentDescription = "Search error",
                                            tint = VdaaError,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Surface(
                                            color = VdaaError.copy(alpha = 0.16f),
                                            shape = RoundedCornerShape(999.dp)
                                        ) {
                                            val isSafetyBlock = searchError.contains("blocked", ignoreCase = true)
                                            Text(
                                                text = if (isSafetyBlock) "SAFE SEARCH BLOCKED" else "YT_SEARCH_ERR",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = VdaaError,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = searchError,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = VdaaTextPrimary
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            onClick = { onSubmitSearch(searchQuery) },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = VdaaAccent,
                                                contentColor = Color.White
                                            ),
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier.testTag("youtube_search_retry_btn")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Refresh,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Retry Search", fontWeight = FontWeight.Bold)
                                        }
                                        OutlinedButton(
                                            onClick = { activeTab = 1 },
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Text("Paste Link Instead", color = VdaaTextPrimary)
                                        }
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.weight(1f))
                        }

                        searchResults.isEmpty() -> {
                            Surface(
                                color = VdaaSurface,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, VdaaOutline.copy(alpha = 0.4f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("youtube_search_empty_state")
                            ) {
                                Column(
                                    modifier = Modifier.padding(20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Surface(
                                        color = YouTubeBrandBadgeRed.copy(alpha = 0.14f),
                                        shape = CircleShape,
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Rounded.SmartDisplay,
                                                contentDescription = null,
                                                tint = YouTubeBrandBadgeRed,
                                                modifier = Modifier.size(26.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = if (searchQuery.isBlank()) {
                                            "Search YouTube Videos"
                                        } else {
                                            "No Videos Found"
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                        color = VdaaTextPrimary,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = if (searchQuery.isBlank()) {
                                            "Type keywords above or pick a quick topic to find videos to stream synchronously on the 16:9 room screen."
                                        } else {
                                            "No playable YouTube videos matched \"$searchQuery\". Try broader keywords or paste a direct video link."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = VdaaTextSecondary,
                                        textAlign = TextAlign.Center
                                    )
                                    OutlinedButton(
                                        onClick = { activeTab = 1 },
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.testTag("youtube_empty_switch_to_link_btn")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Link,
                                            contentDescription = null,
                                            tint = VdaaAccent,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Paste a YouTube Link", color = VdaaAccent, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.weight(1f))
                        }

                        else -> {
                            LazyColumn(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .testTag("youtube_search_results_list"),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                contentPadding = PaddingValues(bottom = 12.dp)
                            ) {
                                items(searchResults, key = { it.videoId }) { item ->
                                    val isCurrentlyPlaying = item.videoId == currentVideoId
                                    YouTubeResultCard(
                                        item = item,
                                        isCurrentlyPlaying = isCurrentlyPlaying,
                                        canPlayDirect = canControlYouTube,
                                        onAddToQueue = if (onSuggestSearchResult != null) {
                                            { onSuggestSearchResult(item) }
                                        } else {
                                            null
                                        },
                                        onClick = {
                                            if (canControlYouTube) {
                                                onPlaySearchResult(item)
                                                onDismiss()
                                            } else {
                                                onSuggestSearchResult?.invoke(item)
                                                activeTab = 2
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                } else if (activeTab == 1) {
                    // Tab 1: Paste Direct YouTube Video Link
                    Surface(
                        color = VdaaSurface,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, VdaaOutline.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "Play from YouTube Link",
                                style = MaterialTheme.typography.titleSmall,
                                color = VdaaTextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Supports youtube.com/watch?v=..., youtu.be/..., Shorts, Live streams, or a direct 11-character video ID.",
                                style = MaterialTheme.typography.bodySmall,
                                color = VdaaTextSecondary
                            )
                            OutlinedTextField(
                                value = linkDraft,
                                onValueChange = {
                                    linkDraft = it.take(300)
                                    linkError = null
                                },
                                label = { Text("YouTube Video URL or ID") },
                                placeholder = { Text("https://youtu.be/dQw4w9WgXcQ") },
                                singleLine = true,
                                trailingIcon = {
                                    if (linkDraft.isNotEmpty()) {
                                        IconButton(onClick = {
                                            linkDraft = ""
                                            linkError = null
                                        }) {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = "Clear link",
                                                tint = VdaaTextMuted,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("youtube_link_input")
                            )

                            if (extractedPreviewId != null) {
                                Surface(
                                    color = VdaaMidnightDeep,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, VdaaGreen.copy(alpha = 0.45f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        AsyncImage(
                                            model = YouTubeRoomService.thumbnailUrlFor(extractedPreviewId),
                                            contentDescription = "Video thumbnail preview",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .width(96.dp)
                                                .aspectRatio(16f / 9f)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(Color(0xFF2B2B2B))
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Valid YouTube Link Detected",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = VdaaGreen,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "Video ID: $extractedPreviewId",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = VdaaTextSecondary
                                            )
                                        }
                                    }
                                }
                            } else if (linkDraft.isNotBlank()) {
                                Text(
                                    text = "Enter a valid youtube.com or youtu.be link (11-character video ID).",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VdaaGold
                                )
                            }

                            if (linkError != null) {
                                Surface(
                                    color = VdaaErrorContainer,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, VdaaError.copy(alpha = 0.45f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = linkError.orEmpty(),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = VdaaError,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }

                            Button(
                                onClick = {
                                    if (extractedPreviewId == null) {
                                        linkError = "Please paste a valid YouTube link or 11-character video ID."
                                        return@Button
                                    }
                                    linkError = null
                                    if (canControlYouTube) {
                                        onPlayByLink(linkDraft.trim()) { ok ->
                                            if (ok) {
                                                onDismiss()
                                            } else {
                                                linkError = "Could not load this YouTube link. Please check the URL and try again."
                                            }
                                        }
                                    } else {
                                        onSuggestByLink?.invoke(linkDraft.trim()) { ok ->
                                            if (ok) {
                                                linkDraft = ""
                                                activeTab = 2
                                            } else {
                                                linkError = "Could not add this link to the song queue."
                                            }
                                        }
                                    }
                                },
                                enabled = extractedPreviewId != null && !isResolvingLink,
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (canControlYouTube) VdaaAccent else VdaaTeal,
                                    contentColor = if (canControlYouTube) Color.White else VdaaMidnightDeep
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("youtube_play_link_btn")
                            ) {
                                if (isResolvingLink) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        color = if (canControlYouTube) Color.White else VdaaMidnightDeep,
                                        strokeWidth = 2.dp
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Loading Video...", fontWeight = FontWeight.Bold)
                                } else {
                                    Icon(
                                        imageVector = if (canControlYouTube) Icons.Rounded.PlayArrow else Icons.Rounded.Add,
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (canControlYouTube) "Play on Room Screen" else "Suggest to Song Queue",
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.weight(1f))
                } else {
                    // Tab 2: Collaborative Song Request Queue & Upvotes
                    if (queueItems.isEmpty()) {
                        Surface(
                            color = VdaaSurface,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, VdaaOutline.copy(alpha = 0.4f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("youtube_queue_empty_state")
                        ) {
                            Column(
                                modifier = Modifier.padding(22.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.QueueMusic,
                                    contentDescription = null,
                                    tint = VdaaTeal,
                                    modifier = Modifier.size(34.dp)
                                )
                                Text(
                                    text = "Room Song Queue is Empty",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = VdaaTextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Search any song or paste a YouTube link to suggest it for the room. Listeners can upvote their favorites!",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = VdaaTextSecondary,
                                    textAlign = TextAlign.Center
                                )
                                OutlinedButton(
                                    onClick = { activeTab = 0 },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.testTag("youtube_queue_suggest_cta_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Search,
                                        contentDescription = null,
                                        tint = VdaaAccent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Find a Song to Suggest", color = VdaaAccent, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                        Spacer(modifier = Modifier.weight(1f))
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .testTag("youtube_queue_list"),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(bottom = 12.dp)
                        ) {
                            items(queueItems, key = { it.id }) { qItem ->
                                val hasUpvoted = currentUserId.isNotBlank() && currentUserId in qItem.upvoteUids
                                val isApproved = qItem.status == com.example.data.model.RoomYouTubeQueueItem.STATUS_APPROVED
                                val canDelete = canControlYouTube || (currentUserId.isNotBlank() && qItem.requestedByUid == currentUserId)
                                Surface(
                                    color = if (isApproved) VdaaTeal.copy(alpha = 0.08f) else VdaaSurface,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(
                                        1.dp,
                                        if (isApproved) VdaaTeal.copy(alpha = 0.55f) else VdaaOutline.copy(alpha = 0.4f)
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("youtube_queue_item_${qItem.id}")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            AsyncImage(
                                                model = qItem.thumbnailUrl.ifBlank { YouTubeRoomService.thumbnailUrlFor(qItem.videoId) },
                                                contentDescription = qItem.title,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .width(88.dp)
                                                    .aspectRatio(16f / 9f)
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(Color(0xFF2B2B2B))
                                            )
                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(2.dp)
                                            ) {
                                                Text(
                                                    text = qItem.title,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = VdaaTextPrimary,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "Requested by ${qItem.requestedByName.ifBlank { "Listener" }}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = VdaaTextSecondary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                if (isApproved) {
                                                    Text(
                                                        text = "APPROVED NEXT",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = VdaaTeal,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }
                                            Surface(
                                                onClick = { onToggleQueueUpvote?.invoke(qItem.id) },
                                                color = if (hasUpvoted) VdaaGold.copy(alpha = 0.2f) else VdaaMidnightDeep,
                                                shape = RoundedCornerShape(10.dp),
                                                border = BorderStroke(
                                                    1.dp,
                                                    if (hasUpvoted) VdaaGold.copy(alpha = 0.7f) else VdaaOutline.copy(alpha = 0.45f)
                                                ),
                                                modifier = Modifier.testTag("youtube_queue_upvote_${qItem.id}")
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.ThumbUp,
                                                        contentDescription = "Upvote song",
                                                        tint = if (hasUpvoted) VdaaGold else VdaaTextSecondary,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                    Text(
                                                        text = qItem.upvoteCount.toString(),
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = if (hasUpvoted) VdaaGold else VdaaTextPrimary,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }
                                        }
                                        if (canControlYouTube || canDelete) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                if (canControlYouTube) {
                                                    Button(
                                                        onClick = {
                                                            onPlayQueueItem?.invoke(qItem)
                                                            onDismiss()
                                                        },
                                                        colors = ButtonDefaults.buttonColors(
                                                            containerColor = VdaaAccent,
                                                            contentColor = Color.White
                                                        ),
                                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                                        shape = RoundedCornerShape(8.dp),
                                                        modifier = Modifier
                                                            .height(34.dp)
                                                            .testTag("youtube_queue_play_${qItem.id}")
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.PlayArrow,
                                                            contentDescription = null,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                        Spacer(modifier = Modifier.width(4.dp))
                                                        Text("Play Now", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                                    }
                                                    if (!isApproved) {
                                                        OutlinedButton(
                                                            onClick = { onApproveQueueItem?.invoke(qItem.id) },
                                                            border = BorderStroke(1.dp, VdaaTeal.copy(alpha = 0.7f)),
                                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                                            shape = RoundedCornerShape(8.dp),
                                                            modifier = Modifier
                                                                .height(34.dp)
                                                                .testTag("youtube_queue_approve_${qItem.id}")
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Rounded.Check,
                                                                contentDescription = null,
                                                                tint = VdaaTeal,
                                                                modifier = Modifier.size(15.dp)
                                                            )
                                                            Spacer(modifier = Modifier.width(4.dp))
                                                            Text("Approve", style = MaterialTheme.typography.labelSmall, color = VdaaTeal, fontWeight = FontWeight.Bold)
                                                        }
                                                    }
                                                }
                                                Spacer(modifier = Modifier.weight(1f))
                                                if (canDelete) {
                                                    IconButton(
                                                        onClick = { onRemoveQueueItem?.invoke(qItem.id) },
                                                        modifier = Modifier
                                                            .size(34.dp)
                                                            .testTag("youtube_queue_remove_${qItem.id}")
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.DeleteOutline,
                                                            contentDescription = "Remove from queue",
                                                            tint = VdaaError,
                                                            modifier = Modifier.size(18.dp)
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
                }
            }
        }
    }
}

@Composable
private fun YouTubeResultCard(
    item: YouTubeSearchResult,
    isCurrentlyPlaying: Boolean,
    canPlayDirect: Boolean = true,
    onAddToQueue: (() -> Unit)? = null,
    onClick: () -> Unit
) {
    Surface(
        color = if (isCurrentlyPlaying) VdaaAccent.copy(alpha = 0.12f) else VdaaSurface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(
            1.dp,
            if (isCurrentlyPlaying) VdaaAccent else VdaaOutline.copy(alpha = 0.4f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("youtube_result_${item.videoId}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(108.dp)
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFF2B2B2B))
            ) {
                AsyncImage(
                    model = item.thumbnailUrl,
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                if (item.durationText.isNotBlank()) {
                    Surface(
                        color = Color(0xCC333333),
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(4.dp)
                    ) {
                        Text(
                            text = item.durationText,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = VdaaTextPrimary,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = item.channelTitle.ifBlank { "YouTube" },
                    style = MaterialTheme.typography.labelSmall,
                    color = VdaaTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (isCurrentlyPlaying) {
                    Surface(
                        color = VdaaGreen.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = "NOW ON STAGE",
                            style = MaterialTheme.typography.labelSmall,
                            color = VdaaGreen,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            if (canPlayDirect && onAddToQueue != null) {
                Surface(
                    onClick = onAddToQueue,
                    color = VdaaTeal.copy(alpha = 0.14f),
                    shape = CircleShape,
                    modifier = Modifier
                        .size(34.dp)
                        .testTag("youtube_result_queue_${item.videoId}")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.QueueMusic,
                            contentDescription = "Add ${item.title} to queue",
                            tint = VdaaTeal,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
            Surface(
                color = if (canPlayDirect) VdaaAccent.copy(alpha = 0.14f) else VdaaTeal.copy(alpha = 0.16f),
                shape = CircleShape,
                modifier = Modifier.size(36.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (canPlayDirect) Icons.Rounded.PlayArrow else Icons.Rounded.Add,
                        contentDescription = if (canPlayDirect) "Play ${item.title}" else "Suggest ${item.title}",
                        tint = if (canPlayDirect) VdaaAccent else VdaaTeal,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun YouTubeSearchSkeletonList(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "yt_skeleton_shimmer")
    val alpha by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.65f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "yt_skeleton_alpha"
    )

    LazyColumn(
        modifier = modifier
            .fillMaxWidth()
            .testTag("youtube_search_loading_skeleton"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(5) {
            Surface(
                color = VdaaSurface,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, VdaaOutline.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .width(116.dp)
                            .aspectRatio(16f / 9f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(VdaaOutline.copy(alpha = alpha))
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.9f)
                                .height(14.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(VdaaOutline.copy(alpha = alpha))
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.65f)
                                .height(12.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(VdaaOutline.copy(alpha = alpha * 0.8f))
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.4f)
                                .height(10.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(VdaaOutline.copy(alpha = alpha * 0.65f))
                        )
                    }
                }
            }
        }
    }
}

private fun formatYouTubeTimestamp(totalSeconds: Long): String {
    val safe = totalSeconds.coerceAtLeast(0L)
    val hours = safe / 3600L
    val minutes = (safe % 3600L) / 60L
    val seconds = safe % 60L
    return if (hours > 0L) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%d:%02d".format(minutes, seconds)
    }
}

