package com.example.ui.components

import android.content.Intent
import android.net.Uri
import android.widget.VideoView
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.model.PlatformAd
import com.example.ui.theme.VdaaGold
import com.example.ui.theme.VdaaMidnight
import com.example.ui.theme.VdaaMidnightDeep
import com.example.ui.theme.VdaaSurface
import com.example.ui.theme.VdaaSurfaceElevated
import com.example.ui.theme.VdaaTextMuted
import com.example.ui.theme.VdaaTextPrimary
import com.example.ui.theme.VdaaTextSecondary

fun parseAccentHexSafe(hex: String, fallback: Color = VdaaGold): Color {
    return try {
        val cleaned = hex.trim()
        if (cleaned.startsWith("#") && (cleaned.length == 7 || cleaned.length == 9)) {
            Color(android.graphics.Color.parseColor(cleaned))
        } else {
            fallback
        }
    } catch (_: Exception) {
        fallback
    }
}

/**
 * Renders active BIG BOSS platform ads matching [placement] ("home" or "room")
 * in their designated style: Banner, Video, or In-Style.
 */
@Composable
fun PlatformAdFeed(
    ads: List<PlatformAd>,
    placement: String,
    modifier: Modifier = Modifier,
    compactInRoom: Boolean = false
) {
    var dismissedIds by remember { mutableStateOf(setOf<String>()) }
    val matchingAds = remember(ads, placement, dismissedIds) {
        ads.filter { ad ->
            ad.active &&
                ad.id !in dismissedIds &&
                (ad.placement == "all" || ad.placement == placement)
        }.take(if (compactInRoom) 2 else 4)
    }
    if (matchingAds.isEmpty()) return

    val context = LocalContext.current
    val openUrl: (String) -> Unit = { rawUrl ->
        val clean = rawUrl.trim()
        if (clean.startsWith("https://", ignoreCase = true) || clean.startsWith("http://", ignoreCase = true)) {
            try {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(clean)))
            } catch (_: Exception) {
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("platform_ad_feed_$placement"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        matchingAds.forEach { ad ->
            val accent = parseAccentHexSafe(ad.accentHex, VdaaGold)
            when (ad.adType) {
                "video" -> VideoPlatformAdCard(
                    ad = ad,
                    accent = accent,
                    compact = compactInRoom,
                    onCtaClick = { openUrl(ad.ctaUrl) },
                    onDismiss = { dismissedIds = dismissedIds + ad.id }
                )
                "in_style" -> InStylePlatformAdCard(
                    ad = ad,
                    accent = accent,
                    onCtaClick = { openUrl(ad.ctaUrl) },
                    onDismiss = { dismissedIds = dismissedIds + ad.id }
                )
                else -> BannerPlatformAdCard(
                    ad = ad,
                    accent = accent,
                    onCtaClick = { openUrl(ad.ctaUrl) },
                    onDismiss = { dismissedIds = dismissedIds + ad.id }
                )
            }
        }
    }
}

@Composable
private fun BannerPlatformAdCard(
    ad: PlatformAd,
    accent: Color,
    onCtaClick: () -> Unit,
    onDismiss: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("platform_ad_banner_${ad.id}"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = VdaaSurface),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.65f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        listOf(accent.copy(alpha = 0.18f), Color.Transparent)
                    )
                )
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = accent.copy(alpha = 0.22f),
                modifier = Modifier.size(38.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Campaign,
                        contentDescription = "Sponsored Banner",
                        tint = accent,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = accent.copy(alpha = 0.2f)
                    ) {
                        Text(
                            text = "AD • BANNER",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = accent,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = ad.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = VdaaTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (ad.subtitle.isNotBlank()) {
                    Text(
                        text = ad.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = VdaaTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (ad.ctaUrl.isNotBlank()) {
                Button(
                    onClick = onCtaClick,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent,
                        contentColor = VdaaMidnightDeep
                    )
                ) {
                    Text(
                        text = ad.ctaLabel.ifBlank { "Open" },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Dismiss Ad",
                    tint = VdaaTextMuted,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun VideoPlatformAdCard(
    ad: PlatformAd,
    accent: Color,
    compact: Boolean,
    onCtaClick: () -> Unit,
    onDismiss: () -> Unit
) {
    val hasValidVideoUrl = ad.mediaUrl.trim().startsWith("https://", ignoreCase = true) ||
        ad.mediaUrl.trim().startsWith("http://", ignoreCase = true)
    var isPlaying by remember { mutableStateOf(false) }
    var videoError by remember { mutableStateOf(false) }

    val pulseTransition = rememberInfiniteTransition(label = "video_ad_shimmer")
    val glowAlpha by pulseTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.65f,
        animationSpec = infiniteRepeatable(
            animation = tween(1600, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow_alpha"
    )

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("platform_ad_video_${ad.id}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = VdaaSurface),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.7f))
    ) {
        Column {
            // Video Viewport
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (compact) 136.dp else 176.dp)
                    .background(
                        Brush.linearGradient(
                            listOf(
                                VdaaMidnightDeep,
                                accent.copy(alpha = glowAlpha * 0.45f),
                                VdaaMidnight
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (hasValidVideoUrl && isPlaying && !videoError) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            VideoView(ctx).apply {
                                setVideoURI(Uri.parse(ad.mediaUrl.trim()))
                                setOnPreparedListener { mp ->
                                    mp.isLooping = true
                                    start()
                                }
                                setOnErrorListener { _, _, _ ->
                                    videoError = true
                                    isPlaying = false
                                    true
                                }
                            }
                        },
                        update = { view ->
                            if (isPlaying && !view.isPlaying) {
                                view.start()
                            } else if (!isPlaying && view.isPlaying) {
                                view.pause()
                            }
                        }
                    )
                } else {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Surface(
                            onClick = {
                                if (hasValidVideoUrl) {
                                    videoError = false
                                    isPlaying = true
                                } else {
                                    onCtaClick()
                                }
                            },
                            shape = CircleShape,
                            color = accent,
                            modifier = Modifier
                                .size(52.dp)
                                .testTag("video_ad_play_${ad.id}")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = "Play Video Ad",
                                    tint = VdaaMidnightDeep,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                        }
                        Text(
                            text = if (hasValidVideoUrl && !videoError) {
                                "Tap to play video spotlight"
                            } else {
                                ad.title
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = VdaaTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Top badges overlay
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = VdaaMidnightDeep.copy(alpha = 0.85f),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.6f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Videocam,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = "VIDEO AD",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = accent
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (hasValidVideoUrl && isPlaying) {
                        Surface(
                            onClick = { isPlaying = false },
                            shape = CircleShape,
                            color = VdaaMidnightDeep.copy(alpha = 0.8f),
                            modifier = Modifier.size(32.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Pause,
                                    contentDescription = "Pause Video",
                                    tint = VdaaTextPrimary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                    Surface(
                        onClick = onDismiss,
                        shape = CircleShape,
                        color = VdaaMidnightDeep.copy(alpha = 0.8f),
                        modifier = Modifier.size(32.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Dismiss Video Ad",
                                tint = VdaaTextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            // Bottom details & CTA
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = ad.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = VdaaTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (ad.subtitle.isNotBlank()) {
                        Text(
                            text = ad.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = VdaaTextSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (ad.ctaUrl.isNotBlank()) {
                    Spacer(Modifier.width(10.dp))
                    Button(
                        onClick = onCtaClick,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accent,
                            contentColor = VdaaMidnightDeep
                        )
                    ) {
                        Text(ad.ctaLabel.ifBlank { "Watch" }, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun InStylePlatformAdCard(
    ad: PlatformAd,
    accent: Color,
    onCtaClick: () -> Unit,
    onDismiss: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("platform_ad_instyle_${ad.id}"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = VdaaSurfaceElevated),
        border = BorderStroke(
            width = 1.5.dp,
            brush = Brush.horizontalGradient(listOf(accent, accent.copy(alpha = 0.3f), accent))
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(accent.copy(alpha = 0.22f), VdaaSurface.copy(alpha = 0.95f))
                    )
                )
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = accent.copy(alpha = 0.22f),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.6f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "BIG BOSS SPOTLIGHT • IN-STYLE",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = accent
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Dismiss Spotlight Ad",
                        tint = VdaaTextMuted,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Text(
                text = ad.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = VdaaTextPrimary
            )
            if (ad.subtitle.isNotBlank()) {
                Text(
                    text = ad.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = VdaaTextSecondary
                )
            }
            if (ad.ctaUrl.isNotBlank() || ad.ctaLabel.isNotBlank()) {
                Button(
                    onClick = onCtaClick,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent,
                        contentColor = VdaaMidnightDeep
                    )
                ) {
                    Text(
                        text = ad.ctaLabel.ifBlank { "Explore Now" },
                        fontWeight = FontWeight.ExtraBold
                    )
                    if (ad.ctaUrl.isNotBlank()) {
                        Spacer(Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}
