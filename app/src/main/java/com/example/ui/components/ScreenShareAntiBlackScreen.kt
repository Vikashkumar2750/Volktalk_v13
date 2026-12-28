package com.example.ui.components

import androidx.compose.material3.FilledTonalButton
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.view.SurfaceView
import android.view.TextureView
import android.view.View
import android.view.ViewGroup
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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.ui.theme.VdaaOnAccent
import com.example.ui.theme.VdaaAccent
import com.example.ui.theme.VdaaCorners
import com.example.ui.theme.VdaaGold
import com.example.ui.theme.VdaaMidnight
import com.example.ui.theme.VdaaMidnightDeep
import com.example.ui.theme.VdaaSurface
import com.example.ui.theme.VdaaSurfaceElevated
import com.example.ui.theme.VdaaTextPrimary
import com.example.ui.theme.VdaaTextSecondary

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
                shape = VdaaCorners.extraLarge,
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
                                .background(VdaaAccent.copy(alpha = 0.16f))
                        )
                        AvatarBubble(
                            name = sharerName.ifBlank { "Friend" },
                            size = 64.dp
                        )
                        Surface(
                            color = VdaaSurfaceElevated,
                            shape = CircleShape,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(30.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Shield,
                                    contentDescription = "Privacy protected screen",
                                    tint = VdaaAccent,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }

                    Text(
                        text = if (isInitialLoading) {
                            "Loading $sharerName's screen"
                        } else {
                            "$sharerName's screen is hidden"
                        },
                        style = MaterialTheme.typography.titleLarge,
                        color = VdaaTextPrimary,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )

                    Text(
                        text = if (isInitialLoading) {
                            "You can keep talking while it loads."
                        } else {
                            "Android hides private tabs, banking apps and some video apps while a screen is shared. You can still hear $sharerName."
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
                        FilledTonalButton(
                            onClick = onRefreshStream,
                            shape = VdaaCorners.pill,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("protected_curtain_refresh_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Refresh screen video",
                                tint = VdaaAccent,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Refresh",
                                color = VdaaAccent,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }

                        Button(
                            onClick = onSwitchToAudioView,
                            shape = VdaaCorners.pill,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VdaaAccent,
                                contentColor = VdaaOnAccent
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
