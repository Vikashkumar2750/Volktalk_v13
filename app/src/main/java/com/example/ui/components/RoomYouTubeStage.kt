package com.example.ui.components

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.model.VoiceRoom
import com.example.data.youtube.YouTubeRoomService
import com.example.ui.theme.VdaaCorners
import com.example.ui.theme.VdaaInkDeep
import com.example.ui.theme.VdaaSurface
import kotlin.math.roundToInt

// Strictly embed-only hosts allowed inside the YouTube stage WebView (never m.youtube.com watch pages)
private val ALLOWED_EMBED_HOSTS = setOf(
    "www.youtube-nocookie.com",
    "youtube-nocookie.com",
    "www.youtube.com",
    "youtube.com"
)

private fun isYouTubeHost(host: String) =
    host == "youtu.be" || host == "youtube.com" || host.endsWith(".youtube.com")

/**
 * The video everyone in the room watches together. The owner or an admin on seat 1 controls it.
 *
 * YouTube's rules decide the layout: nothing of ours covers the player, it is never smaller than
 * 200 by 200 dp, and it does not play while it is hidden or the app is in the background.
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
    val isHidden = hasVideo && collapsedToMiniBar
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

    var playerErrorCode by remember(room.youtubeVideoId, room.youtubeUpdatedAtEpochMs) { mutableStateOf<Int?>(null) }
    var autoSwitchTriggered by remember(room.youtubeVideoId, room.youtubeUpdatedAtEpochMs) { mutableStateOf(false) }
    var autoNextTriggered by remember(room.youtubeVideoId, room.youtubeUpdatedAtEpochMs) { mutableStateOf(false) }
    // True when this person paused the video by tapping it. The room keeps playing.
    var pausedHere by remember(room.youtubeVideoId, isHidden) { mutableStateOf(false) }
    val playOrPauseForRoom: () -> Unit = {
        if (room.youtubePlaying && pausedHere) {
            webViewRef?.evaluateJavascript("window.voktalkForcePlay && window.voktalkForcePlay();", null)
        } else {
            togglePlayback()
        }
    }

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
        if (isHidden) {
            YouTubeMiniBar(
                title = room.youtubeVideoTitle,
                playing = room.youtubePlaying,
                canControlYouTube = canControlYouTube,
                queuedCount = queuedCount,
                onTogglePlayback = togglePlayback,
                onPlayNextQueued = onPlayNextQueued,
                onExpand = onToggleCollapsed
            )
            return@Surface
        }
        Column(modifier = Modifier.fillMaxWidth()) {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val videoWidth =
                    if (compactKeyboardMode) maxOf(maxWidth - TypingControlsWidth, MinPlayerSize) else maxWidth
                val videoHeight =
                    if (compactKeyboardMode) MinPlayerSize else (maxWidth * 9f / 16f).coerceIn(MinPlayerSize, 210.dp)
                Box(
                    modifier = Modifier
                        .size(width = videoWidth, height = videoHeight)
                        .background(VdaaInkDeep)
                        .testTag("room_youtube_viewport_16_9")
                ) {
                    YouTubeIFrameWebView(
                        videoId = room.youtubeVideoId,
                        isPlaying = room.youtubePlaying,
                        positionSeconds = room.youtubePositionSeconds,
                        updatedAtEpochMs = room.youtubeUpdatedAtEpochMs,
                        localMuted = localMuted,
                        localVolume = localVolume,
                        onWebViewReady = { webViewRef = it },
                        onPlayerError = { code ->
                            playerErrorCode = code
                            if (canControlYouTube && !autoSwitchTriggered && onAutoSwitchWorkingVersion != null) {
                                autoSwitchTriggered = true
                                onAutoSwitchWorkingVersion(room.youtubeVideoId)
                            }
                        },
                        onPlayerPlaying = {
                            playerErrorCode = null
                            if (pausedHere) {
                                pausedHere = false
                                // Catch up with the room after a pause on this phone.
                                val roomSeconds = room.computeCurrentYouTubePositionSeconds().coerceAtLeast(0L)
                                webViewRef?.evaluateJavascript(
                                    "window.voktalkSeekTo && window.voktalkSeekTo($roomSeconds);",
                                    null
                                )
                            }
                        },
                        onPlayerPaused = { pausedHere = room.youtubePlaying },
                        onPlayerEnded = {
                            if (canControlYouTube && !autoNextTriggered && onVideoEnded != null) {
                                autoNextTriggered = true
                                onVideoEnded()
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
                }
                if (compactKeyboardMode) {
                    YouTubeTypingControls(
                        title = room.youtubeVideoTitle,
                        playing = room.youtubePlaying && !pausedHere,
                        canControlYouTube = canControlYouTube,
                        localMuted = localMuted,
                        onTogglePlayback = playOrPauseForRoom,
                        onToggleLocalMute = onToggleLocalMute,
                        onHide = onToggleCollapsed,
                        buttonSize = minOf((maxWidth - videoWidth) / 3, 44.dp),
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .size(width = maxWidth - videoWidth, height = videoHeight)
                    )
                }
            }
            if (!compactKeyboardMode) {
                if (playerErrorCode != null) {
                    YouTubeErrorRow(canControlYouTube = canControlYouTube, onOpenPicker = onOpenPicker)
                }
                val timelineSeconds =
                    if (totalDurationSec > 0L) totalDurationSec else maxOf(currentPlaybackSec + 30L, 180L)
                val shownSeconds = (if (isScrubbing) scrubPreviewSec.roundToInt().toLong() else currentPlaybackSec)
                    .coerceIn(0L, timelineSeconds)
                val seekTo: (Long) -> Unit = { target ->
                    val clamped = target.coerceIn(0L, timelineSeconds)
                    currentPlaybackSec = clamped
                    webViewRef?.evaluateJavascript("window.voktalkSeekTo && window.voktalkSeekTo($clamped);", null)
                    onSeekTo(clamped)
                }
                YouTubeControlRow(
                    title = room.youtubeVideoTitle,
                    status = listOfNotNull(
                        "Paused".takeIf { !room.youtubePlaying },
                        room.youtubeChannelTitle.ifBlank { "Watching together" },
                        room.youtubeStartedBy.takeIf { it.isNotBlank() }?.let { "played by $it" }
                    ).joinToString(" · "),
                    playing = room.youtubePlaying && !pausedHere,
                    canControlYouTube = canControlYouTube,
                    shownSeconds = shownSeconds,
                    timelineSeconds = timelineSeconds,
                    durationSeconds = totalDurationSec,
                    localMuted = localMuted,
                    localVolume = localVolume,
                    boostEnabled = boostEnabled,
                    queuedCount = if (onPlayNextQueued != null) queuedCount else 0,
                    onOpenPicker = onOpenPicker,
                    onToggleBoost = onToggleBoost,
                    onRestartVideo = onRestartVideo,
                    onStopVideo = onStopVideo,
                    onHide = onToggleCollapsed,
                    onTogglePlayback = playOrPauseForRoom,
                    onRewind = { seekTo(shownSeconds - 10L) },
                    onForward = { seekTo(shownSeconds + 10L) },
                    onPlayNext = { onPlayNextQueued?.invoke() },
                    onScrub = {
                        isScrubbing = true
                        scrubPreviewSec = it
                    },
                    onScrubFinished = {
                        isScrubbing = false
                        seekTo(scrubPreviewSec.roundToInt().toLong())
                    },
                    onToggleLocalMute = onToggleLocalMute,
                    onVolumeChange = onVolumeChange
                )
            }
        }
    }
}

/** YouTube does not allow a smaller player. */
private val MinPlayerSize = 200.dp
private val TypingControlsWidth = 140.dp

@SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
@Composable
private fun YouTubeIFrameWebView(
    videoId: String,
    isPlaying: Boolean,
    positionSeconds: Long,
    updatedAtEpochMs: Long,
    localMuted: Boolean,
    localVolume: Float,
    onWebViewReady: (WebView?) -> Unit,
    onPlayerError: (Int) -> Unit = {},
    onPlayerPlaying: () -> Unit = {},
    onPlayerPaused: () -> Unit = {},
    onPlayerEnded: () -> Unit = {},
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
    val currentOnProgress by rememberUpdatedState(onPlayerProgress)
    var webViewInstance by remember { mutableStateOf<WebView?>(null) }
    var loadedInitialVideoId by remember { mutableStateOf("") }
    val volumePercent = (localVolume.coerceIn(0f, 1f) * 100f).roundToInt()

    // Stops the song when the app goes to the background and catches up with the room on return.
    val currentIsPlaying by rememberUpdatedState(isPlaying)
    val currentPosition by rememberUpdatedState(positionSeconds)
    val currentUpdatedAt by rememberUpdatedState(updatedAtEpochMs)
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            val wv = webViewInstance ?: return@LifecycleEventObserver
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    wv.evaluateJavascript("window.voktalkSetInBackground && window.voktalkSetInBackground(true, 0, false);", null)
                    wv.onPause()
                }
                Lifecycle.Event.ON_START -> {
                    wv.onResume()
                    val syncedPos = YouTubeRoomService.computeSyncedPositionSeconds(
                        basePositionSeconds = currentPosition,
                        updatedAtEpochMs = currentUpdatedAt,
                        isPlaying = currentIsPlaying
                    )
                    wv.evaluateJavascript(
                        "window.voktalkSetInBackground && window.voktalkSetInBackground(false, $syncedPos, $currentIsPlaying);",
                        null
                    )
                }
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }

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
                isLongClickable = false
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
                        val host = uri.host?.lowercase().orEmpty()
                        // The page never leaves the player. A tap on YouTube's own logo or title opens YouTube.
                        if (request.isForMainFrame) {
                            if (request.hasGesture() && uri.scheme == "https" && isYouTubeHost(host)) {
                                runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                            }
                            return true
                        }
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
