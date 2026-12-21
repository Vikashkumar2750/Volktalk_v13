package com.example.ui.components

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.view.SurfaceView
import android.view.TextureView
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ScreenShare
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.StopScreenShare
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.runtime.LaunchedEffect
import com.example.data.jitsi.CallMediaAudioSync
import com.example.data.youtube.YouTubeRoomService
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import org.json.JSONObject
import java.net.URI
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Monitors the active WebRTC video surface inside JitsiMeetView during remote screen sharing
 * so if Android SurfaceFlinger blacks out a FLAG_SECURE window (e.g. Chrome Incognito, banking,
 * UPI, DRM) or while a video frame is re-negotiating, the viewer never stares at a dead black screen.
 */
object ScreenShareBlackFrameMonitor {
    private const val SAMPLE_SIZE = 16
    private const val PIXEL_DARK_LUMA_THRESHOLD = 14
    private const val PEAK_DARK_LUMA_THRESHOLD = 24
    private const val BLACK_PIXEL_RATIO_THRESHOLD = 0.96f
    const val CONSECUTIVE_BLACK_SAMPLES_TO_ACTIVATE = 2

    private val mainHandler: Handler by lazy { Handler(Looper.getMainLooper()) }

    /**
     * Pure pixel luminance classifier (unit-testable).
     * Returns true ONLY when virtually every sampled pixel is solid/near-solid black
     * (matching Android FLAG_SECURE blackout or an uninitialized black WebRTC surface),
     * while preserving genuine dark-mode app screens that have visible text/UI highlights.
     */
    fun isFrameVisiblyBlack(pixels: IntArray): Boolean {
        if (pixels.isEmpty()) return true
        var darkCount = 0
        var maxLuma = 0
        for (argb in pixels) {
            val r = (argb shr 16) and 0xFF
            val g = (argb shr 8) and 0xFF
            val b = argb and 0xFF
            // Rec.601 integer luminance approximation (0..255)
            val luma = (r * 77 + g * 150 + b * 29) shr 8
            if (luma <= PIXEL_DARK_LUMA_THRESHOLD) {
                darkCount += 1
            }
            if (luma > maxLuma) {
                maxLuma = luma
            }
        }
        val darkRatio = darkCount.toFloat() / pixels.size.toFloat()
        return darkRatio >= BLACK_PIXEL_RATIO_THRESHOLD && maxLuma <= PEAK_DARK_LUMA_THRESHOLD
    }

    /**
     * Hysteresis state transition:
     * - Requires [CONSECUTIVE_BLACK_SAMPLES_TO_ACTIVATE] consecutive black samples before raising
     *   the protected-screen curtain (prevents flicker during brief app-switch transitions).
     * - Drops the curtain IMMEDIATELY on the very first non-black frame (consecutiveBlackSamples == 0).
     */
    fun evaluateBlackScreenTransition(
        consecutiveBlackSamples: Int,
        isCurrentlyProtected: Boolean
    ): Boolean {
        if (consecutiveBlackSamples <= 0) return false
        if (consecutiveBlackSamples >= CONSECUTIVE_BLACK_SAMPLES_TO_ACTIVATE) return true
        return isCurrentlyProtected
    }

    /**
     * Samples the primary visible video SurfaceView / TextureView inside [rootView] into a tiny
     * 16x16 bitmap and invokes [onResult] with true ONLY when PixelCopy succeeds and confirms
     * a genuinely solid-black frame. Never returns true on PixelCopy errors or unavailable
     * hardware surfaces so OEM GPU limitations never hide live remote screen sharing.
     */
    fun sampleViewSurface(rootView: View?, onResult: (isBlack: Boolean) -> Unit) {
        if (rootView == null || !rootView.isAttachedToWindow) {
            onResult(false)
            return
        }
        val surfaces = mutableListOf<View>()
        collectVideoSurfaces(rootView, surfaces)
        if (surfaces.isEmpty()) {
            onResult(false)
            return
        }
        // Pick the largest visible video surface (the remote stage screen-share renderer)
        val primary = surfaces.maxByOrNull { it.width * it.height }
        if (primary == null || primary.width <= 0 || primary.height <= 0) {
            onResult(false)
            return
        }
        when (primary) {
            is TextureView -> {
                try {
                    if (!primary.isAvailable) {
                        onResult(false)
                        return
                    }
                    val bmp = primary.getBitmap(SAMPLE_SIZE, SAMPLE_SIZE)
                    if (bmp == null) {
                        onResult(false)
                        return
                    }
                    val pixels = IntArray(bmp.width * bmp.height)
                    bmp.getPixels(pixels, 0, bmp.width, 0, 0, bmp.width, bmp.height)
                    bmp.recycle()
                    onResult(isFrameVisiblyBlack(pixels))
                } catch (_: Throwable) {
                    onResult(false)
                }
            }
            is SurfaceView -> {
                try {
                    val surface = primary.holder?.surface
                    if (surface == null || !surface.isValid) {
                        onResult(false)
                        return
                    }
                    val bmp = Bitmap.createBitmap(SAMPLE_SIZE, SAMPLE_SIZE, Bitmap.Config.ARGB_8888)
                    PixelCopy.request(
                        primary,
                        bmp,
                        { copyResult ->
                            try {
                                if (copyResult == PixelCopy.SUCCESS) {
                                    val pixels = IntArray(bmp.width * bmp.height)
                                    bmp.getPixels(pixels, 0, bmp.width, 0, 0, bmp.width, bmp.height)
                                    onResult(isFrameVisiblyBlack(pixels))
                                } else {
                                    // Hardware SurfaceViewRenderer often rejects PixelCopy on OEM devices;
                                    // never falsely treat a PixelCopy error as a privacy-protected black screen.
                                    onResult(false)
                                }
                            } catch (_: Throwable) {
                                onResult(false)
                            } finally {
                                try {
                                    bmp.recycle()
                                } catch (_: Throwable) {
                                }
                            }
                        },
                        mainHandler
                    )
                } catch (_: Throwable) {
                    onResult(false)
                }
            }
            else -> onResult(false)
        }
    }

    private fun collectVideoSurfaces(view: View, out: MutableList<View>) {
        if (view.visibility != View.VISIBLE) return
        if (view is SurfaceView || view is TextureView) {
            if (view.width >= 32 && view.height >= 32) {
                out.add(view)
            }
            return
        }
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) {
                collectVideoSurfaces(view.getChildAt(i), out)
            }
        }
    }
}

/**
 * Hardened URL sanitizer for the in-call Shareable Private Browser.
 * Blocks unsafe schemes (javascript:, file:, content:, data:, intent:) and private/loopback
 * SSRF targets while seamlessly converting plain search phrases into HTTPS Google searches.
 */
object PrivateBrowserUrlResolver {
    const val DEFAULT_HOME_URL = "https://www.google.com/"

    private val BLOCKED_SCHEMES = setOf("javascript", "file", "content", "data", "intent", "blob", "about", "chrome")

    fun resolveSafeUrl(rawInput: String): String? {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return null
        val lower = trimmed.lowercase()

        // Explicitly block dangerous schemes
        val schemePrefix = lower.substringBefore(':', missingDelimiterValue = "")
        if (schemePrefix.isNotEmpty() && trimmed.contains(':') && schemePrefix in BLOCKED_SCHEMES) {
            return null
        }

        val candidate = when {
            lower.startsWith("https://") || lower.startsWith("http://") -> trimmed
            !trimmed.contains(' ') && trimmed.contains('.') -> "https://$trimmed"
            else -> {
                val encoded = URLEncoder.encode(trimmed, StandardCharsets.UTF_8.name())
                "https://www.google.com/search?q=$encoded"
            }
        }

        val uri = try {
            URI(candidate)
        } catch (_: Exception) {
            return null
        }
        val scheme = uri.scheme?.lowercase() ?: return null
        if (scheme != "https" && scheme != "http") return null
        val host = extractHost(uri)
        if (host.isEmpty() || isPrivateOrLoopbackHost(host)) return null
        return candidate
    }

    fun isAllowedNavigationUrl(rawUrl: String?): Boolean {
        if (rawUrl.isNullOrBlank()) return false
        val trimmed = rawUrl.trim()
        val uri = try {
            URI(trimmed)
        } catch (_: Exception) {
            return false
        }
        val scheme = uri.scheme?.lowercase() ?: return false
        if (scheme != "https" && scheme != "http") return false
        val host = extractHost(uri)
        if (host.isEmpty() || isPrivateOrLoopbackHost(host)) return false
        return true
    }

    private fun extractHost(uri: URI): String {
        val direct = uri.host?.trim()?.lowercase()
        if (!direct.isNullOrEmpty()) return direct
        val authority = uri.rawAuthority?.trim()?.lowercase().orEmpty()
        if (authority.isEmpty()) return ""
        val withoutUserInfo = authority.substringAfterLast('@')
        return if (withoutUserInfo.startsWith("[")) {
            withoutUserInfo.substringAfter("[").substringBefore("]")
        } else {
            withoutUserInfo.substringBefore(':')
        }
    }

    internal fun isPrivateOrLoopbackHost(host: String): Boolean {
        val clean = host.trim().lowercase().removePrefix("[").removeSuffix("]")
        if (clean == "localhost" || clean == "::1" || clean == "0.0.0.0" || clean.endsWith(".local")) {
            return true
        }
        val ipv4Parts = clean.split('.')
        if (ipv4Parts.size == 4 && ipv4Parts.all { it.toIntOrNull() in 0..255 }) {
            val a = ipv4Parts[0].toInt()
            val b = ipv4Parts[1].toInt()
            if (a == 10) return true
            if (a == 127) return true
            if (a == 169 && b == 254) return true
            if (a == 192 && b == 168) return true
            if (a == 172 && b in 16..31) return true
            if (a == 0) return true
        }
        return false
    }
}

/**
 * Branded non-black overlay shown automatically to the screen-share viewer whenever the underlying
 * WebRTC surface is black (e.g., sharer opened Chrome Incognito, banking/UPI, DRM, or video frame
 * is re-negotiating). Disappears instantly as soon as live visible frames resume.
 */
@Composable
fun ProtectedScreenFallbackCurtain(
    visible: Boolean,
    sharerName: String,
    isInitialLoading: Boolean,
    onRefreshStream: () -> Unit,
    onSwitchToAudioView: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pulseTransition = rememberInfiniteTransition(label = "protected_screen_pulse")
    val haloScale by pulseTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.14f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1300),
            repeatMode = RepeatMode.Reverse
        ),
        label = "protected_halo_scale"
    )

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(animationSpec = tween(220)),
        exit = fadeOut(animationSpec = tween(180)),
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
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
                .testTag("remote_screen_protected_curtain"),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                color = VdaaSurface.copy(alpha = 0.92f),
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.dp, VdaaTeal.copy(alpha = 0.45f)),
                modifier = Modifier
                    .widthIn(max = 420.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.size(96.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(86.dp)
                                .graphicsLayer {
                                    scaleX = haloScale
                                    scaleY = haloScale
                                }
                                .clip(CircleShape)
                                .background(VdaaTeal.copy(alpha = 0.16f))
                        )
                        AvatarBubble(
                            name = sharerName.ifBlank { "Friend" },
                            size = 64.dp
                        )
                        Surface(
                            color = VdaaMidnightDeep,
                            shape = CircleShape,
                            border = BorderStroke(1.5.dp, VdaaTeal),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(30.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Shield,
                                    contentDescription = "Privacy protected screen",
                                    tint = VdaaTeal,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }

                    Text(
                        text = if (isInitialLoading) {
                            "Loading $sharerName's Screen..."
                        } else {
                            "$sharerName's Screen Is Privacy-Protected"
                        },
                        style = MaterialTheme.typography.titleLarge,
                        color = VdaaTextPrimary,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )

                    Text(
                        text = if (isInitialLoading) {
                            "Connecting high-definition screen video stream. Voice audio stays live while the first frame arrives."
                        } else {
                            "Android blocks external Incognito tabs, banking, and DRM apps during screen sharing. Ask $sharerName to use the call's built-in Private Browser for uninterrupted private browsing without a black screen."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = VdaaTextSecondary,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onRefreshStream,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, VdaaTeal.copy(alpha = 0.65f)),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("protected_curtain_refresh_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Refresh screen video",
                                tint = VdaaTeal,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Refresh",
                                color = VdaaTeal,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }

                        Button(
                            onClick = onSwitchToAudioView,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VdaaTeal,
                                contentColor = VdaaMidnightDeep
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("protected_curtain_audio_view_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.VisibilityOff,
                                contentDescription = "Switch to audio view",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Audio View",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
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

private data class PrivateQuickLink(val label: String, val url: String)

private val PRIVATE_BROWSER_QUICK_LINKS = listOf(
    PrivateQuickLink("Google", "https://www.google.com/"),
    PrivateQuickLink("YouTube", "https://m.youtube.com/"),
    PrivateQuickLink("Wikipedia", "https://en.m.wikipedia.org/"),
    PrivateQuickLink("News", "https://news.google.com/")
)

/**
 * Ephemeral in-call Private Browser rendered inside MainActivity's non-FLAG_SECURE window.
 * Gives users true zero-history, zero-cookie incognito browsing that Android MediaProjection
 * captures cleanly in full HD with ZERO black screen for the remote friend on the call.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun ShareablePrivateBrowserOverlay(
    partnerName: String,
    isMicMuted: Boolean,
    isLocalScreenSharing: Boolean,
    onToggleMic: () -> Unit,
    onToggleScreenShare: () -> Unit,
    onClose: () -> Unit,
    speakerphoneOn: Boolean = true,
    onSelectSpeaker: ((Boolean) -> Unit)? = null,
    onYouTubeMediaStateChanged: (videoId: String?, playing: Boolean, positionSeconds: Long, title: String) -> Unit = { _, _, _, _ -> },
    statusMessage: String? = null,
    adsEnabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var currentUrl by remember { mutableStateOf(PrivateBrowserUrlResolver.DEFAULT_HOME_URL) }
    var addressInput by remember { mutableStateOf(PrivateBrowserUrlResolver.DEFAULT_HOME_URL) }
    var loadProgress by remember { mutableIntStateOf(0) }
    var canGoBack by remember { mutableStateOf(false) }
    var canGoForward by remember { mutableStateOf(false) }
    var urlError by remember { mutableStateOf<String?>(null) }
    var activeSyncedSongTitle by remember { mutableStateOf<String?>(null) }

    fun clearEphemeralData(view: WebView?) {
        try {
            val cm = CookieManager.getInstance()
            cm.removeAllCookies(null)
            cm.flush()
        } catch (_: Throwable) {
        }
        try {
            WebStorage.getInstance().deleteAllData()
        } catch (_: Throwable) {
        }
        try {
            view?.clearHistory()
            view?.clearCache(true)
            view?.clearFormData()
        } catch (_: Throwable) {
        }
    }

    fun navigateToInput(raw: String) {
        val safeUrl = PrivateBrowserUrlResolver.resolveSafeUrl(raw)
        if (safeUrl == null) {
            urlError = "Blocked unsafe or local-network URL. Enter a public website or search term."
            return
        }
        urlError = null
        currentUrl = safeUrl
        addressInput = safeUrl
        focusManager.clearFocus()
        webViewRef?.loadUrl(safeUrl)
    }

    // Real-time YouTube audio sync bridge: detects SPA watch/shorts URL + HTML5 <video>
    // playback position & play/pause state so the friend watching the shared screen receives
    // synchronized stereo song audio over Jitsi's WebRTC data channel.
    LaunchedEffect(webViewRef, isLocalScreenSharing) {
        if (!isLocalScreenSharing) {
            activeSyncedSongTitle = null
            onYouTubeMediaStateChanged(null, false, 0L, "")
            return@LaunchedEffect
        }
        var lastVideoId: String? = null
        var lastPlaying = false
        var lastSentPos = -1L
        var lastSentWallMs = 0L
        val probeJs = """
            (function() {
              try {
                var href = window.location.href || '';
                var v = document.querySelector('video');
                var t = (document.title || '').replace(/\s*-\s*YouTube\s*$/i, '').trim();
                var playing = !!(v && !v.paused && !v.ended && v.readyState >= 2);
                var pos = v && isFinite(v.currentTime) ? Math.floor(v.currentTime) : 0;
                return JSON.stringify({ href: href, playing: playing, pos: pos, title: t });
              } catch (e) {
                return '';
              }
            })();
        """.trimIndent()

        while (isActive) {
            val wv = webViewRef
            if (wv != null) {
                wv.evaluateJavascript(probeJs) { rawResult ->
                    if (rawResult.isNullOrBlank() || rawResult == "null") return@evaluateJavascript
                    try {
                        // evaluateJavascript returns a JSON-encoded string literal; unwrap outer quotes
                        val unwrapped = JSONObject("{\"v\":$rawResult}").optString("v", "")
                        if (unwrapped.isBlank()) return@evaluateJavascript
                        val payload = JSONObject(unwrapped)
                        val href = payload.optString("href", "")
                        val videoId = YouTubeRoomService.extractVideoId(href)
                        val playing = payload.optBoolean("playing", false)
                        val pos = payload.optLong("pos", 0L).coerceIn(0L, 86_400L)
                        val title = payload.optString("title", "").trim().take(120)
                        val nowMs = System.currentTimeMillis()

                        if (videoId == null) {
                            if (lastVideoId != null) {
                                lastVideoId = null
                                lastPlaying = false
                                lastSentPos = -1L
                                activeSyncedSongTitle = null
                                onYouTubeMediaStateChanged(null, false, 0L, "")
                            }
                        } else {
                            val expectedPos = if (lastPlaying && lastSentPos >= 0L) {
                                lastSentPos + ((nowMs - lastSentWallMs) / 1000L)
                            } else {
                                lastSentPos
                            }
                            val jumped = lastSentPos < 0L || abs(pos - expectedPos) >= 3L
                            val heartbeatDue = playing && (nowMs - lastSentWallMs) >= 3_500L
                            val stateChanged = videoId != lastVideoId || playing != lastPlaying
                            if (stateChanged || jumped || heartbeatDue) {
                                lastVideoId = videoId
                                lastPlaying = playing
                                lastSentPos = pos
                                lastSentWallMs = nowMs
                                activeSyncedSongTitle = if (playing) title.ifBlank { "YouTube Audio" } else null
                                onYouTubeMediaStateChanged(videoId, playing, pos, title)
                            }
                        }
                    } catch (_: Throwable) {
                    }
                }
            }
            delay(1_000L)
        }
    }

    DisposableEffect(Unit) {
        clearEphemeralData(null)
        onDispose {
            onYouTubeMediaStateChanged(null, false, 0L, "")
            val view = webViewRef
            clearEphemeralData(view)
            try {
                view?.stopLoading()
                view?.loadUrl("about:blank")
                view?.destroy()
            } catch (_: Throwable) {
            }
            webViewRef = null
        }
    }

    BackHandler {
        val view = webViewRef
        if (view != null && view.canGoBack()) {
            view.goBack()
        } else {
            onClose()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(VdaaMidnightDeep)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("shareable_private_browser_overlay")
    ) {
        // 1. Live Call + Share-Safe Private Status Bar
        Surface(
            color = VdaaSurface,
            border = BorderStroke(1.dp, VdaaOutline.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        color = VdaaTeal.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, VdaaTeal.copy(alpha = 0.55f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = "Share-safe private browser",
                                tint = VdaaTeal,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = if (isLocalScreenSharing) {
                                    "Private · Sharing Live"
                                } else {
                                    "Private Browser"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isLocalScreenSharing) VdaaGreen else VdaaTeal,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Text(
                        text = partnerName.ifBlank { "Call" },
                        style = MaterialTheme.typography.labelSmall,
                        color = VdaaTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    IconButton(
                        onClick = onToggleMic,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(if (isMicMuted) VdaaError.copy(alpha = 0.22f) else VdaaTeal.copy(alpha = 0.16f))
                            .testTag("private_browser_mic_btn")
                    ) {
                        Icon(
                            imageVector = if (isMicMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                            contentDescription = if (isMicMuted) "Unmute microphone" else "Mute microphone",
                            tint = if (isMicMuted) VdaaError else VdaaTeal,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    if (onSelectSpeaker != null) {
                        IconButton(
                            onClick = { onSelectSpeaker(true) },
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(if (speakerphoneOn) VdaaTeal else VdaaSurfaceElevated)
                                .testTag("private_browser_speaker_btn")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                contentDescription = "Switch call audio to Speaker",
                                tint = if (speakerphoneOn) VdaaMidnightDeep else VdaaTextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(
                            onClick = { onSelectSpeaker(false) },
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(if (!speakerphoneOn) VdaaTeal else VdaaSurfaceElevated)
                                .testTag("private_browser_earpiece_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Hearing,
                                contentDescription = "Switch call audio to Earpiece",
                                tint = if (!speakerphoneOn) VdaaMidnightDeep else VdaaTextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Button(
                        onClick = {
                            focusManager.clearFocus(force = true)
                            keyboardController?.hide()
                            webViewRef?.clearFocus()
                            onToggleScreenShare()
                        },
                        shape = RoundedCornerShape(999.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isLocalScreenSharing) VdaaError else VdaaTeal,
                            contentColor = if (isLocalScreenSharing) Color.White else VdaaMidnightDeep
                        ),
                        modifier = Modifier
                            .height(40.dp)
                            .testTag("private_browser_share_btn")
                    ) {
                        Icon(
                            imageVector = if (isLocalScreenSharing) Icons.Rounded.StopScreenShare else Icons.Rounded.ScreenShare,
                            contentDescription = if (isLocalScreenSharing) "Stop screen sharing" else "Share screen",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (isLocalScreenSharing) "Stop" else "Share",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }

                    IconButton(
                        onClick = onClose,
                        modifier = Modifier
                            .size(38.dp)
                            .testTag("private_browser_close_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close private browser and clear session",
                            tint = VdaaTextPrimary
                        )
                    }
                }
            }
        }

        if (!activeSyncedSongTitle.isNullOrBlank() && isLocalScreenSharing) {
            Surface(
                color = VdaaGreen.copy(alpha = 0.16f),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("private_browser_audio_sync_banner")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MusicNote,
                        contentDescription = "Synced audio active",
                        tint = VdaaGreen,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Audio synced live to ${partnerName.ifBlank { "Friend" }} · ${activeSyncedSongTitle.orEmpty()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = VdaaGreen,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        } else if (!statusMessage.isNullOrBlank()) {
            Surface(
                color = if (isLocalScreenSharing) VdaaGreen.copy(alpha = 0.16f) else VdaaTeal.copy(alpha = 0.14f),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("private_browser_status_banner")
            ) {
                Text(
                    text = statusMessage,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isLocalScreenSharing) VdaaGreen else VdaaTeal,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                )
            }
        }

        // 2. Address / Search Bar + Navigation Controls
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(VdaaMidnight)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            IconButton(
                onClick = { webViewRef?.goBack() },
                enabled = canGoBack,
                modifier = Modifier
                    .size(40.dp)
                    .testTag("private_browser_back_btn")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Navigate back",
                    tint = if (canGoBack) VdaaTextPrimary else VdaaTextMuted,
                    modifier = Modifier.size(19.dp)
                )
            }
            IconButton(
                onClick = { webViewRef?.goForward() },
                enabled = canGoForward,
                modifier = Modifier
                    .size(40.dp)
                    .testTag("private_browser_forward_btn")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = "Navigate forward",
                    tint = if (canGoForward) VdaaTextPrimary else VdaaTextMuted,
                    modifier = Modifier.size(19.dp)
                )
            }

            OutlinedTextField(
                value = addressInput,
                onValueChange = {
                    addressInput = it
                    urlError = null
                },
                placeholder = {
                    Text(
                        text = "Search or enter URL (no history saved)",
                        style = MaterialTheme.typography.bodySmall,
                        color = VdaaTextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodySmall.copy(color = VdaaTextPrimary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { navigateToInput(addressInput) }),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = VdaaTeal,
                    unfocusedBorderColor = VdaaOutline.copy(alpha = 0.55f),
                    focusedContainerColor = VdaaSurface,
                    unfocusedContainerColor = VdaaSurface
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("private_browser_url_input")
            )

            IconButton(
                onClick = {
                    if (addressInput.trim() != currentUrl) {
                        navigateToInput(addressInput)
                    } else {
                        webViewRef?.reload()
                    }
                },
                modifier = Modifier
                    .size(40.dp)
                    .testTag("private_browser_reload_btn")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = "Load or reload page",
                    tint = VdaaTeal,
                    modifier = Modifier.size(19.dp)
                )
            }
        }

        // Quick bookmark chips
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .background(VdaaMidnight)
                .padding(horizontal = 10.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(PRIVATE_BROWSER_QUICK_LINKS) { link ->
                Surface(
                    color = VdaaSurfaceElevated,
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, VdaaOutline.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .clickable { navigateToInput(link.url) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Public,
                            contentDescription = null,
                            tint = VdaaTeal,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = link.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = VdaaTextPrimary,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }

        if (!urlError.isNullOrBlank()) {
            Surface(
                color = VdaaError.copy(alpha = 0.16f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = urlError.orEmpty(),
                    style = MaterialTheme.typography.labelSmall,
                    color = VdaaError,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }

        if (loadProgress in 1..99) {
            LinearProgressIndicator(
                progress = { loadProgress / 100f },
                color = VdaaTeal,
                trackColor = VdaaSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp)
            )
        }

        // 3. Ephemeral WebView (renders inside non-FLAG_SECURE Activity window -> 100% visible over screen share)
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(Color.White)
        ) {
            AndroidView(
                factory = { ctx ->
                    WebView(ctx).apply {
                        setBackgroundColor(AndroidColor.WHITE)
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.cacheMode = WebSettings.LOAD_NO_CACHE
                        settings.allowFileAccess = false
                        settings.allowContentAccess = false
                        settings.setSupportZoom(true)
                        settings.builtInZoomControls = true
                        settings.displayZoomControls = false
                        settings.mediaPlaybackRequiresUserGesture = false
                        settings.useWideViewPort = true
                        settings.loadWithOverviewMode = true
                        @Suppress("DEPRECATION")
                        settings.saveFormData = false
                        try {
                            CookieManager.getInstance().setAcceptCookie(true)
                            CookieManager.getInstance().setAcceptThirdPartyCookies(this, false)
                        } catch (_: Throwable) {
                        }
                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                loadProgress = newProgress
                            }
                        }
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): Boolean {
                                val nextUrl = request?.url?.toString()
                                return !PrivateBrowserUrlResolver.isAllowedNavigationUrl(nextUrl)
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                super.onPageFinished(view, url)
                                if (!url.isNullOrBlank() && url != "about:blank") {
                                    currentUrl = url
                                    addressInput = url
                                }
                                canGoBack = view?.canGoBack() == true
                                canGoForward = view?.canGoForward() == true
                            }
                        }
                        webViewRef = this
                        loadUrl(PrivateBrowserUrlResolver.DEFAULT_HOME_URL)
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        }

        // 4. Policy-safe slim horizontal banner strictly outside the WebView viewport
        AdMobCompactBanner(
            adsEnabled = adsEnabled,
            adUnitId = com.example.data.ads.AdManager.browserBannerAdUnitId,
            placementTag = "admob_private_browser_banner",
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
        )
    }
}

/**
 * Invisible 1dp companion YouTube audio receiver mounted on the remote friend's device whenever
 * the screen sharer plays a YouTube video inside the in-call Private Browser. Synchronizes play,
 * pause, seek position, and volume in real time over Jitsi's WebRTC data channel so the viewer
 * hears crystal-clear stereo song audio alongside the live shared screen video.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun SyncedCallYouTubeAudioPlayer(
    mediaSync: CallMediaAudioSync?,
    localMuted: Boolean,
    localVolume: Float,
    resyncNonce: Int = 0,
    onActiveStateChanged: (active: Boolean, muted: Boolean) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val activeSync = mediaSync?.takeIf { YouTubeRoomService.isValidVideoId(it.videoId) }
    val volumePercent = (localVolume.coerceIn(0f, 1f) * 100f).roundToInt()

    DisposableEffect(activeSync != null, localMuted) {
        onActiveStateChanged(activeSync != null, localMuted)
        onDispose {
            onActiveStateChanged(false, false)
        }
    }

    if (activeSync == null) return

    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var loadedVideoId by remember { mutableStateOf("") }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.let { wv ->
                runCatching {
                    wv.onPause()
                    wv.loadUrl("about:blank")
                    wv.stopLoading()
                    wv.destroy()
                }
            }
            webViewRef = null
        }
    }

    LaunchedEffect(
        activeSync.videoId,
        activeSync.playing,
        activeSync.positionSeconds,
        activeSync.updatedAtEpochMs,
        resyncNonce
    ) {
        val wv = webViewRef ?: return@LaunchedEffect
        val syncedPos = YouTubeRoomService.computeSyncedPositionSeconds(
            basePositionSeconds = activeSync.positionSeconds,
            updatedAtEpochMs = activeSync.updatedAtEpochMs,
            isPlaying = activeSync.playing
        )
        if (loadedVideoId.isBlank()) {
            loadedVideoId = activeSync.videoId
            val html = YouTubeRoomService.buildEmbedHtml(
                videoId = activeSync.videoId,
                startSeconds = syncedPos,
                autoplay = activeSync.playing,
                muted = localMuted,
                showControls = false,
                initialVolume = volumePercent
            )
            wv.loadDataWithBaseURL(
                "https://www.youtube-nocookie.com",
                html,
                "text/html",
                "UTF-8",
                null
            )
        } else {
            val safeId = activeSync.videoId.replace("'", "")
            val js = "window.voktalkSyncYouTube && window.voktalkSyncYouTube('$safeId', ${activeSync.playing}, $syncedPos, $localMuted, true, $volumePercent);"
            wv.evaluateJavascript(js, null)
        }
    }

    LaunchedEffect(volumePercent, localMuted) {
        val wv = webViewRef ?: return@LaunchedEffect
        if (loadedVideoId.isNotBlank()) {
            wv.evaluateJavascript("window.voktalkSetVolume && window.voktalkSetVolume($volumePercent, $localMuted);", null)
        }
    }

    Box(
        modifier = modifier
            .size(1.dp)
            .testTag("synced_call_youtube_audio_player")
    ) {
        AndroidView(
            factory = { ctx ->
                WebView(ctx).apply {
                    isFocusable = false
                    isFocusableInTouchMode = false
                    setBackgroundColor(AndroidColor.TRANSPARENT)
                    settings.apply {
                        javaScriptEnabled = true
                        domStorageEnabled = true
                        mediaPlaybackRequiresUserGesture = false
                        cacheMode = WebSettings.LOAD_DEFAULT
                        allowFileAccess = false
                        allowContentAccess = false
                        mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                    }
                    webChromeClient = WebChromeClient()
                    webViewClient = WebViewClient()
                    webViewRef = this
                    loadedVideoId = activeSync.videoId
                    val syncedPos = YouTubeRoomService.computeSyncedPositionSeconds(
                        basePositionSeconds = activeSync.positionSeconds,
                        updatedAtEpochMs = activeSync.updatedAtEpochMs,
                        isPlaying = activeSync.playing
                    )
                    val html = YouTubeRoomService.buildEmbedHtml(
                        videoId = activeSync.videoId,
                        startSeconds = syncedPos,
                        autoplay = activeSync.playing,
                        muted = localMuted,
                        showControls = false,
                        initialVolume = volumePercent
                    )
                    loadDataWithBaseURL(
                        "https://www.youtube-nocookie.com",
                        html,
                        "text/html",
                        "UTF-8",
                        null
                    )
                }
            },
            modifier = Modifier.size(1.dp)
        )
    }
}

