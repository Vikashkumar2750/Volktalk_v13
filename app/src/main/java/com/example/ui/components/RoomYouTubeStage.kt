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
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.model.VoiceRoom
import com.example.data.youtube.YouTubeRoomService
import com.example.ui.theme.VdaaAccent
import com.example.ui.theme.VdaaCorners
import com.example.ui.theme.VdaaGold
import com.example.ui.theme.VdaaInkDeep
import com.example.ui.theme.VdaaOnAccent
import com.example.ui.theme.VdaaSurface
import com.example.ui.theme.VdaaSurfaceElevated
import com.example.ui.theme.VdaaTextPrimary
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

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

    val volumePercent = (localVolume.coerceIn(0f, 1f) * 100f).roundToInt()
    val togglePlayback: () -> Unit = {
        val nextPlaying = !room.youtubePlaying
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
    }

    val liveMiniHeight = 68.dp
    val liveMiniWidth = 120.dp

    Surface(
        color = VdaaSurface,
        shape = VdaaCorners.large,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .testTag("room_youtube_stage")
    ) {
        if (!hasVideo) {
            YouTubeEmptyStage(
                canControlYouTube = canControlYouTube,
                isOwnerOrRoomAdmin = isOwnerOrRoomAdmin,
                compact = compactKeyboardMode,
                onOpenPicker = onOpenPicker
            )
            return@Surface
        }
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
                        .background(if (isLiveKeyboardMini || isMiniBarActive) Color.Transparent else VdaaInkDeep)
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
                            .background(VdaaInkDeep)
                            .testTag("room_youtube_viewport_16_9"),
                        contentAlignment = Alignment.Center
                    ) {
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
                            tapFeedbackTargetPlaying = !room.youtubePlaying
                            tapFeedbackTick += 1
                            togglePlayback()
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
                            color = VdaaInkDeep.copy(alpha = 0.72f),
                            shape = CircleShape,
                            modifier = Modifier
                                .size(56.dp)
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
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                        }
                    }

                    if (playerErrorCode != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(VdaaInkDeep.copy(alpha = 0.94f))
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
                                    text = "This video can't play inside the app",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = if (canControlYouTube) {
                                        "Choose another upload of the same song."
                                    } else {
                                        "The host on seat 1 can choose another upload."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.72f),
                                    textAlign = TextAlign.Center,
                                    maxLines = 2
                                )
                                if (canControlYouTube) {
                                    Button(
                                        onClick = onOpenPicker,
                                        shape = VdaaCorners.pill,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = VdaaAccent,
                                            contentColor = VdaaOnAccent
                                        ),
                                        contentPadding = PaddingValues(horizontal = 18.dp),
                                        modifier = Modifier
                                            .height(40.dp)
                                            .testTag("youtube_try_another_version_btn")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Search,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Choose another video",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Hidden in the small preview, where it would cover the video.
                    if (!isLiveKeyboardMini) {
                        YouTubeSyncBadge(
                            playing = room.youtubePlaying,
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(10.dp)
                        )
                    }
                    }

                    if (isLiveKeyboardMini) {
                        YouTubeKeyboardMiniControls(
                            title = room.youtubeVideoTitle,
                            playing = room.youtubePlaying,
                            canControlYouTube = canControlYouTube,
                            localMuted = localMuted,
                            onTogglePlayback = togglePlayback,
                            onToggleLocalMute = onToggleLocalMute,
                            onToggleCollapsed = onToggleCollapsed,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(start = liveMiniWidth + 20.dp, end = 4.dp, top = 6.dp, bottom = 6.dp)
                        )
                    }
                }
            }

            val timelineSeconds = if (totalDurationSec > 0L) totalDurationSec else maxOf(currentPlaybackSec + 30L, 180L)
            when {
                isMiniBarActive -> YouTubeMiniBar(
                    title = room.youtubeVideoTitle,
                    playing = room.youtubePlaying,
                    positionSeconds = currentPlaybackSec,
                    durationSeconds = totalDurationSec,
                    canControlYouTube = canControlYouTube,
                    localMuted = localMuted,
                    queuedCount = queuedCount,
                    onTogglePlayback = togglePlayback,
                    onPlayNextQueued = onPlayNextQueued,
                    onToggleLocalMute = onToggleLocalMute,
                    onExpand = onToggleCollapsed
                )

                !isLiveKeyboardMini -> {
                    val shownSeconds = (if (isScrubbing) scrubPreviewSec.roundToInt().toLong() else currentPlaybackSec)
                        .coerceIn(0L, timelineSeconds)
                    val seekTo: (Long) -> Unit = { target ->
                        val clamped = target.coerceIn(0L, timelineSeconds)
                        currentPlaybackSec = clamped
                        webViewRef?.evaluateJavascript("window.voktalkSeekTo && window.voktalkSeekTo($clamped);", null)
                        onSeekTo(clamped)
                    }
                    Column(modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp)) {
                        YouTubeTitleRow(
                            title = room.youtubeVideoTitle,
                            channel = room.youtubeChannelTitle,
                            startedBy = room.youtubeStartedBy,
                            canControlYouTube = canControlYouTube,
                            boostEnabled = boostEnabled,
                            onOpenPicker = onOpenPicker,
                            onToggleBoost = onToggleBoost,
                            onRestartVideo = onRestartVideo,
                            onStopVideo = onStopVideo,
                            onCollapse = onToggleCollapsed
                        )
                        YouTubeTimeline(
                            shownSeconds = shownSeconds,
                            timelineSeconds = timelineSeconds,
                            durationSeconds = totalDurationSec,
                            canSeek = canControlYouTube,
                            onScrub = {
                                isScrubbing = true
                                scrubPreviewSec = it
                            },
                            onScrubFinished = {
                                isScrubbing = false
                                seekTo(scrubPreviewSec.roundToInt().toLong())
                            },
                            modifier = Modifier.padding(end = 8.dp)
                        )
                        if (canControlYouTube) {
                            YouTubeHostControls(
                                playing = room.youtubePlaying,
                                localMuted = localMuted,
                                localVolume = localVolume,
                                canSkipToNext = queuedCount > 0 && onPlayNextQueued != null,
                                queuedCount = queuedCount,
                                onTogglePlayback = togglePlayback,
                                onRewind = { seekTo(shownSeconds - 10L) },
                                onForward = { seekTo(shownSeconds + 10L) },
                                onPlayNext = { onPlayNextQueued?.invoke() },
                                onToggleLocalMute = onToggleLocalMute,
                                onVolumeChange = onVolumeChange
                            )
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                YouTubeVolumeRow(
                                    localMuted = localMuted,
                                    localVolume = localVolume,
                                    onToggleLocalMute = onToggleLocalMute,
                                    onVolumeChange = onVolumeChange,
                                    modifier = Modifier.weight(1f)
                                )
                                Button(
                                    onClick = onOpenPicker,
                                    shape = VdaaCorners.pill,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = VdaaSurfaceElevated,
                                        contentColor = VdaaTextPrimary
                                    ),
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    modifier = Modifier
                                        .padding(end = 8.dp)
                                        .height(40.dp)
                                        .testTag("youtube_suggest_song_btn")
                                ) {
                                    Text("Suggest a song", style = MaterialTheme.typography.labelLarge, maxLines = 1)
                                }
                            }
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
