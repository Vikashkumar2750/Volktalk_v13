package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.data.model.GiftItem
import com.example.ui.theme.VdaaAccent
import com.example.ui.theme.VdaaCorners
import com.example.ui.theme.VdaaGold
import com.example.ui.theme.VdaaInk
import com.example.ui.theme.VdaaInkSurface
import com.example.ui.theme.VdaaLiveOnInk
import com.example.ui.theme.VdaaMidnightDeep
import com.example.ui.theme.VdaaSurface
import com.example.ui.theme.VdaaTeal
import com.example.ui.viewmodel.GiftEffectEvent
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private data class GiftParticleSeed(
    val xNorm: Float,
    val yNorm: Float,
    val speed: Float,
    val sizeDp: Float,
    val angleRad: Float,
    val spinRate: Float,
    val phaseOffset: Float,
    val colorIndex: Int
)

private fun buildGiftParticleSeeds(seedKey: Int, count: Int): List<GiftParticleSeed> {
    val rng = Random(seedKey)
    return List(count) {
        GiftParticleSeed(
            xNorm = rng.nextFloat(),
            yNorm = rng.nextFloat(),
            speed = 0.55f + rng.nextFloat() * 0.9f,
            sizeDp = 5f + rng.nextFloat() * 14f,
            angleRad = rng.nextFloat() * (2f * PI.toFloat()),
            spinRate = (rng.nextFloat() - 0.5f) * 720f,
            phaseOffset = rng.nextFloat(),
            colorIndex = rng.nextInt(0, 6)
        )
    }
}

/**
 * Full-screen Compose Canvas animation overlay rendered whenever a free or premium gift event
 * is received in a voice room.
 */
@Composable
fun GiftOverlayComponent(
    giftEvent: GiftEffectEvent?,
    onFinished: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = giftEvent != null,
        enter = fadeIn(tween(220)) + scaleIn(
            initialScale = 0.92f,
            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy)
        ),
        exit = fadeOut(tween(320)),
        modifier = modifier
            .fillMaxSize()
            .zIndex(50f)
    ) {
        if (giftEvent != null) {
            val progress = remember(giftEvent.id) { Animatable(0f) }
            LaunchedEffect(giftEvent.id) {
                progress.snapTo(0f)
                progress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 3400, easing = LinearEasing)
                )
                onFinished(giftEvent.id)
            }

            val seeds = remember(giftEvent.id) {
                buildGiftParticleSeeds(giftEvent.gift.id.hashCode(), 52)
            }
            val palette = remember(giftEvent.gift.id) { giftPalette(giftEvent.gift) }
            val p = progress.value
            val heroAlpha = if (p > 0.82f) {
                ((1f - p) / 0.18f).coerceIn(0f, 1f)
            } else {
                1f
            }
            val heroScale = if (p < 0.18f) {
                0.72f + 0.28f * FastOutSlowInEasing.transform((p / 0.18f).coerceIn(0f, 1f))
            } else {
                1f + 0.04f * sin(p * PI.toFloat() * 4f)
            }

            // Always use a deep cinematic dark scrim regardless of app Light/Dark mode so
            // animated Canvas particles pop and overlay typography maintains WCAG AAA contrast.
            val stageScrimDark = VdaaInk
            val stageCardSurface = VdaaInkSurface
            val stageAccent = if (giftEvent.gift.isFree) VdaaLiveOnInk else Color(0xFFFBBF24)
            val stageAccentText = if (giftEvent.gift.isFree) VdaaLiveOnInk else Color(0xFFFDE68A)

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                stageScrimDark.copy(alpha = 0.62f * heroAlpha),
                                stageScrimDark.copy(alpha = 0.78f * heroAlpha),
                                stageScrimDark.copy(alpha = 0.90f * heroAlpha)
                            )
                        )
                    )
                    .testTag("full_screen_gift_effect_overlay")
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("gift_effect_style_${giftEvent.gift.id}")
                ) {
                    drawGiftCanvasEffect(
                        gift = giftEvent.gift,
                        progress = p,
                        seeds = seeds,
                        palette = palette
                    )
                }

                Surface(
                    color = stageCardSurface.copy(alpha = 0.92f),
                    shape = CircleShape,
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .padding(14.dp)
                        .size(48.dp)
                ) {
                    IconButton(
                        onClick = { onFinished(giftEvent.id) },
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("gift_effect_skip_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Dismiss gift effect",
                            tint = Color.White
                        )
                    }
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 24.dp)
                        .alpha(heroAlpha)
                        .scale(heroScale)
                ) {
                    Surface(
                        color = stageCardSurface.copy(alpha = 0.94f),
                        shape = VdaaCorners.pill,
                        border = BorderStroke(1.4.dp, stageAccent)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                        ) {
                            Icon(
                                imageVector = if (giftEvent.gift.isFree) Icons.Rounded.AutoAwesome else Icons.Rounded.WorkspacePremium,
                                contentDescription = null,
                                tint = stageAccentText,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (giftEvent.gift.isFree) {
                                    "FREE GIFT · ${giftEvent.gift.effectTagline.uppercase().ifBlank { "LIVE BURST" }}"
                                } else {
                                    "PREMIUM GIFT · ${giftEvent.gift.coins} COINS"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = stageAccentText,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(132.dp)
                            .background(
                                brush = Brush.radialGradient(
                                    listOf(
                                        palette.first().copy(alpha = 0.55f),
                                        palette[1].copy(alpha = 0.22f),
                                        Color.Transparent
                                    )
                                ),
                                shape = CircleShape
                            )
                    ) {
                        Text(
                            text = giftEvent.gift.emoji,
                            fontSize = 72.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Surface(
                        color = stageCardSurface.copy(alpha = 0.92f),
                        shape = VdaaCorners.extraLarge,
                        border = BorderStroke(1.dp, stageAccent.copy(alpha = 0.55f))
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(horizontal = 22.dp, vertical = 12.dp)
                        ) {
                            Text(
                                text = giftEvent.gift.name,
                                style = MaterialTheme.typography.headlineMedium,
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.testTag("gift_effect_title")
                            )

                            if (giftEvent.gift.effectTagline.isNotBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = giftEvent.gift.effectTagline,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = stageAccentText,
                                    fontWeight = FontWeight.SemiBold,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Surface(
                        color = stageCardSurface.copy(alpha = 0.96f),
                        shape = VdaaCorners.large,
                        border = BorderStroke(1.2.dp, stageAccent.copy(alpha = 0.85f))
                    ) {
                        Text(
                            text = "${giftEvent.senderName}  →  ${giftEvent.recipientName}  (+${giftEvent.gift.xpBonus} XP)",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
                        )
                    }
                }
            }
        }
    }
}

private fun giftPalette(gift: GiftItem): List<Color> = when (gift.id) {
    "gift_clap" -> listOf(Color(0xFFFFD166), Color(0xFFFF9F1C), Color(0xFFFFF3B0), Color(0xFF06D6A0))
    "gift_fire" -> listOf(Color(0xFFFF595E), Color(0xFFFF924C), Color(0xFFFFCA3A), Color(0xFFFF2A54))
    "gift_heart" -> listOf(Color(0xFFFF4D8D), Color(0xFFFF85B3), Color(0xFFFF1E56), Color(0xFFFFB3C6))
    "gift_confetti" -> listOf(Color(0xFF00F5D4), Color(0xFFFFBE0B), Color(0xFFFF006E), Color(0xFF8338EC), Color(0xFF3A86FF))
    "gift_wave" -> listOf(Color(0xFF2EC4B6), Color(0xFF3A86FF), Color(0xFF9B5DE5), Color(0xFF00F5D4))
    "gift_rose" -> listOf(Color(0xFFE63946), Color(0xFFFF4D6D), Color(0xFFFF758F), Color(0xFFC9184A))
    "gift_mic" -> listOf(Color(0xFFFFD166), Color(0xFF2EC4B6), Color(0xFFFFFFFF), Color(0xFFFF9F1C))
    "gift_crown" -> listOf(Color(0xFFFFD700), Color(0xFFFFB703), Color(0xFF72EFDD), Color(0xFFFFF8DC))
    "gift_galaxy" -> listOf(Color(0xFFB5179E), Color(0xFF7209B7), Color(0xFF4CC9F0), Color(0xFFFFD166))
    else -> listOf(VdaaGold, VdaaTeal, VdaaAccent, Color.White)
}

private fun DrawScope.drawGiftCanvasEffect(
    gift: GiftItem,
    progress: Float,
    seeds: List<GiftParticleSeed>,
    palette: List<Color>
) {
    when (gift.id) {
        "gift_clap" -> drawThunderApplause(progress, seeds, palette)
        "gift_fire" -> drawStageFlame(progress, seeds, palette)
        "gift_heart" -> drawNeonHeartbeat(progress, seeds, palette)
        "gift_confetti" -> drawPartyConfetti(progress, seeds, palette)
        "gift_wave" -> drawAuroraEqualizer(progress, seeds, palette)
        "gift_rose" -> drawNeonRosePetals(progress, seeds, palette)
        "gift_mic" -> drawConcertSpotlight(progress, seeds, palette)
        "gift_crown" -> drawRoyalCrown(progress, seeds, palette)
        "gift_galaxy" -> drawStarlightGalaxy(progress, seeds, palette)
        else -> drawPartyConfetti(progress, seeds, palette)
    }
}

private fun DrawScope.drawThunderApplause(
    p: Float,
    seeds: List<GiftParticleSeed>,
    palette: List<Color>
) {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val maxR = size.maxDimension * 0.72f

    for (ring in 0 until 4) {
        val rp = ((p * 2.2f) - ring * 0.28f).mod(1f)
        val radius = rp * maxR
        val alpha = (1f - rp) * 0.75f
        drawCircle(
            color = palette[ring % palette.size].copy(alpha = alpha),
            radius = radius,
            center = Offset(cx, cy),
            style = Stroke(width = (8f * (1f - rp) + 2f).dp.toPx())
        )
    }

    seeds.forEach { s ->
        val dist = ((p * s.speed) + s.phaseOffset * 0.25f).coerceIn(0f, 1.2f) * maxR
        val x = cx + cos(s.angleRad) * dist
        val y = cy + sin(s.angleRad) * dist
        val alpha = (1f - p).coerceIn(0f, 1f) * 0.9f
        drawCircle(
            color = palette[s.colorIndex % palette.size].copy(alpha = alpha),
            radius = s.sizeDp.dp.toPx() * 0.55f,
            center = Offset(x, y)
        )
    }
}

private fun DrawScope.drawStageFlame(
    p: Float,
    seeds: List<GiftParticleSeed>,
    palette: List<Color>
) {
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                Color.Transparent,
                palette[0].copy(alpha = 0.24f),
                palette[1].copy(alpha = 0.55f)
            ),
            startY = size.height * 0.25f,
            endY = size.height
        )
    )

    for (i in 0 until 7) {
        val baseX = size.width * ((i + 0.5f) / 7f)
        val sway = sin(p * PI.toFloat() * 5f + i) * 42f.dp.toPx()
        val tipY = size.height * (0.28f + 0.14f * sin(p * 8f + i))
        val flamePath = Path().apply {
            moveTo(baseX - 55f.dp.toPx(), size.height)
            quadraticTo(baseX - 30f.dp.toPx() + sway * 0.5f, size.height * 0.65f, baseX + sway, tipY)
            quadraticTo(baseX + 30f.dp.toPx() + sway * 0.5f, size.height * 0.65f, baseX + 55f.dp.toPx(), size.height)
            close()
        }
        drawPath(
            path = flamePath,
            color = palette[i % palette.size].copy(alpha = 0.32f)
        )
    }

    seeds.forEach { s ->
        val travel = (p * s.speed * 1.4f + s.phaseOffset) % 1f
        val x = s.xNorm * size.width + sin(travel * 9f + s.angleRad) * 28f.dp.toPx()
        val y = size.height * (1.05f - travel * 1.15f)
        val alpha = (1f - travel) * 0.92f
        drawCircle(
            color = palette[s.colorIndex % palette.size].copy(alpha = alpha),
            radius = s.sizeDp.dp.toPx() * 0.48f,
            center = Offset(x, y)
        )
    }
}

private fun DrawScope.drawNeonHeartbeat(
    p: Float,
    seeds: List<GiftParticleSeed>,
    palette: List<Color>
) {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val beat = 0.5f + 0.5f * sin(p * PI.toFloat() * 6f)

    drawCircle(
        brush = Brush.radialGradient(
            listOf(
                palette[0].copy(alpha = 0.42f * beat),
                palette[2].copy(alpha = 0.18f),
                Color.Transparent
            ),
            center = Offset(cx, cy),
            radius = size.maxDimension * (0.45f + 0.15f * beat)
        ),
        radius = size.maxDimension * 0.6f,
        center = Offset(cx, cy)
    )

    seeds.take(30).forEach { s ->
        val travel = (p * s.speed * 1.15f + s.phaseOffset) % 1f
        val hx = s.xNorm * size.width + sin(travel * 7f + s.angleRad) * 24f.dp.toPx()
        val hy = size.height * (1.08f - travel * 1.2f)
        val heartSize = (s.sizeDp + 10f).dp.toPx()
        val alpha = (1f - travel * 0.85f).coerceIn(0f, 1f)
        drawHeartVector(
            center = Offset(hx, hy),
            sizePx = heartSize,
            color = palette[s.colorIndex % palette.size].copy(alpha = alpha)
        )
    }
}

private fun DrawScope.drawHeartVector(center: Offset, sizePx: Float, color: Color) {
    val half = sizePx / 2f
    val path = Path().apply {
        moveTo(center.x, center.y + half * 0.75f)
        cubicTo(
            center.x - sizePx, center.y + half * 0.1f,
            center.x - half, center.y - sizePx * 0.65f,
            center.x, center.y - half * 0.25f
        )
        cubicTo(
            center.x + half, center.y - sizePx * 0.65f,
            center.x + sizePx, center.y + half * 0.1f,
            center.x, center.y + half * 0.75f
        )
        close()
    }
    drawPath(path = path, color = color)
}

private fun DrawScope.drawPartyConfetti(
    p: Float,
    seeds: List<GiftParticleSeed>,
    palette: List<Color>
) {
    seeds.forEach { s ->
        val fall = (p * s.speed * 1.25f + s.phaseOffset * 0.35f) % 1.1f
        val x = s.xNorm * size.width + sin(fall * 8f + s.angleRad) * 32f.dp.toPx()
        val y = -30f.dp.toPx() + fall * (size.height + 60f.dp.toPx())
        val w = (s.sizeDp * 0.9f).dp.toPx()
        val h = (s.sizeDp * 0.45f).dp.toPx()
        rotate(degrees = s.spinRate * p, pivot = Offset(x, y)) {
            drawRoundRect(
                color = palette[s.colorIndex % palette.size].copy(alpha = 0.92f),
                topLeft = Offset(x - w / 2f, y - h / 2f),
                size = Size(w, h),
                cornerRadius = CornerRadius(3f, 3f)
            )
        }
    }
}

private fun DrawScope.drawAuroraEqualizer(
    p: Float,
    seeds: List<GiftParticleSeed>,
    palette: List<Color>
) {
    for (waveIdx in 0 until 3) {
        val path = Path()
        val baseY = size.height * (0.28f + waveIdx * 0.22f)
        val amp = (36f + waveIdx * 16f).dp.toPx()
        val phase = p * PI.toFloat() * (4f + waveIdx * 2f)
        var x = 0f
        path.moveTo(0f, baseY)
        while (x <= size.width + 24f) {
            val normX = x / size.width.coerceAtLeast(1f)
            val y = baseY + sin(normX * PI.toFloat() * 4f + phase) * amp
            path.lineTo(x, y)
            x += 24f
        }
        drawPath(
            path = path,
            color = palette[waveIdx % palette.size].copy(alpha = 0.55f),
            style = Stroke(width = (8f - waveIdx * 1.5f).dp.toPx(), cap = StrokeCap.Round)
        )
    }

    val barCount = 22
    val barWidth = size.width / (barCount * 1.5f)
    val step = size.width / barCount
    for (i in 0 until barCount) {
        val hNorm = 0.12f + 0.18f * (0.5f + 0.5f * sin(p * PI.toFloat() * 10f + i * 0.65f))
        val barH = size.height * hNorm
        val bx = i * step + (step - barWidth) / 2f
        drawRoundRect(
            color = palette[i % palette.size].copy(alpha = 0.52f),
            topLeft = Offset(bx, size.height - barH),
            size = Size(barWidth, barH),
            cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
        )
    }

    seeds.take(20).forEach { s ->
        val cx = s.xNorm * size.width
        val cy = (1f - ((p * s.speed + s.phaseOffset) % 1f)) * size.height
        drawCircle(
            color = palette[s.colorIndex % palette.size].copy(alpha = 0.65f),
            radius = s.sizeDp.dp.toPx() * 0.35f,
            center = Offset(cx, cy)
        )
    }
}

private fun DrawScope.drawNeonRosePetals(
    p: Float,
    seeds: List<GiftParticleSeed>,
    palette: List<Color>
) {
    val cx = size.width / 2f
    val cy = size.height / 2f
    drawCircle(
        brush = Brush.radialGradient(
            listOf(palette[1].copy(alpha = 0.42f), Color.Transparent)
        ),
        radius = size.maxDimension * (0.35f + 0.25f * p),
        center = Offset(cx, cy)
    )

    seeds.forEach { s ->
        val progress = (p * s.speed + s.phaseOffset) % 1.15f
        val px = ((s.xNorm * size.width + progress * 140f.dp.toPx()) % (size.width + 60f.dp.toPx())) - 30f.dp.toPx()
        val py = progress * (size.height + 80f.dp.toPx()) - 40f.dp.toPx()
        val petalW = (s.sizeDp * 1.1f).dp.toPx()
        val petalH = (s.sizeDp * 0.65f).dp.toPx()
        rotate(degrees = s.spinRate * 0.45f * p + s.colorIndex * 30f, pivot = Offset(px, py)) {
            drawOval(
                color = palette[s.colorIndex % palette.size].copy(alpha = 0.85f),
                topLeft = Offset(px - petalW / 2f, py - petalH / 2f),
                size = Size(petalW, petalH)
            )
        }
    }
}

private fun DrawScope.drawConcertSpotlight(
    p: Float,
    seeds: List<GiftParticleSeed>,
    palette: List<Color>
) {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val sweepLeftX = cx + sin(p * PI.toFloat() * 4f) * size.width * 0.36f
    val sweepRightX = cx - sin(p * PI.toFloat() * 4f) * size.width * 0.36f

    val leftBeam = Path().apply {
        moveTo(0f, 0f)
        lineTo(sweepLeftX - 110f.dp.toPx(), size.height)
        lineTo(sweepLeftX + 110f.dp.toPx(), size.height)
        close()
    }
    val rightBeam = Path().apply {
        moveTo(size.width, 0f)
        lineTo(sweepRightX - 110f.dp.toPx(), size.height)
        lineTo(sweepRightX + 110f.dp.toPx(), size.height)
        close()
    }
    drawPath(leftBeam, color = palette[0].copy(alpha = 0.22f))
    drawPath(rightBeam, color = palette[1].copy(alpha = 0.22f))

    for (i in 0 until 3) {
        val rp = (p * 3f - i * 0.33f).mod(1f)
        drawCircle(
            color = palette[i % palette.size].copy(alpha = (1f - rp) * 0.7f),
            radius = (70f + rp * 220f).dp.toPx(),
            center = Offset(cx, cy),
            style = Stroke(width = 3.5.dp.toPx())
        )
    }

    seeds.take(28).forEach { s ->
        val twinkle = 0.5f + 0.5f * sin(p * PI.toFloat() * 12f + s.angleRad)
        drawCircle(
            color = palette[s.colorIndex % palette.size].copy(alpha = twinkle * 0.9f),
            radius = (s.sizeDp * 0.32f * twinkle).dp.toPx(),
            center = Offset(s.xNorm * size.width, s.yNorm * size.height)
        )
    }
}

private fun DrawScope.drawRoyalCrown(
    p: Float,
    seeds: List<GiftParticleSeed>,
    palette: List<Color>
) {
    val cx = size.width / 2f
    val cy = size.height / 2f

    rotate(degrees = p * 90f, pivot = Offset(cx, cy)) {
        for (i in 0 until 12) {
            val angle = (i * 30f) * (PI.toFloat() / 180f)
            val spread = 0.11f
            val r = size.maxDimension
            val rayPath = Path().apply {
                moveTo(cx, cy)
                lineTo(cx + cos(angle - spread) * r, cy + sin(angle - spread) * r)
                lineTo(cx + cos(angle + spread) * r, cy + sin(angle + spread) * r)
                close()
            }
            drawPath(rayPath, color = palette[0].copy(alpha = 0.14f))
        }
    }

    seeds.forEach { s ->
        val fall = (p * s.speed * 1.15f + s.phaseOffset) % 1.1f
        val dx = s.xNorm * size.width
        val dy = fall * (size.height + 60f.dp.toPx()) - 30f.dp.toPx()
        val r = (s.sizeDp * 0.6f).dp.toPx()
        val diamond = Path().apply {
            moveTo(dx, dy - r)
            lineTo(dx + r * 0.75f, dy)
            lineTo(dx, dy + r)
            lineTo(dx - r * 0.75f, dy)
            close()
        }
        drawPath(diamond, color = palette[s.colorIndex % palette.size].copy(alpha = 0.85f))
    }
}

private fun DrawScope.drawStarlightGalaxy(
    p: Float,
    seeds: List<GiftParticleSeed>,
    palette: List<Color>
) {
    val cx = size.width / 2f
    val cy = size.height / 2f

    for (orbit in 0 until 2) {
        val tilt = if (orbit == 0) 28f else -28f
        rotate(degrees = tilt + p * (if (orbit == 0) 140f else -140f), pivot = Offset(cx, cy)) {
            drawOval(
                color = palette[orbit % palette.size].copy(alpha = 0.55f),
                topLeft = Offset(cx - 170f.dp.toPx(), cy - 68f.dp.toPx()),
                size = Size(340f.dp.toPx(), 136f.dp.toPx()),
                style = Stroke(width = 3.dp.toPx())
            )
        }
    }

    for (m in 0 until 6) {
        val mp = (p * 1.8f + m * 0.18f) % 1f
        val startX = size.width * (0.15f + (m * 0.15f))
        val endX = startX - mp * size.width * 0.55f
        val startY = size.height * (0.08f + (m % 3) * 0.18f)
        val endY = startY + mp * size.height * 0.45f
        drawLine(
            color = palette[m % palette.size].copy(alpha = (1f - mp) * 0.9f),
            start = Offset(endX, endY),
            end = Offset(endX + 46f.dp.toPx(), endY - 36f.dp.toPx()),
            strokeWidth = 3.5.dp.toPx(),
            cap = StrokeCap.Round
        )
    }

    seeds.forEach { s ->
        val twinkle = 0.35f + 0.65f * sin(p * PI.toFloat() * 10f + s.angleRad)
        drawCircle(
            color = palette[s.colorIndex % palette.size].copy(alpha = twinkle),
            radius = (s.sizeDp * 0.36f).dp.toPx(),
            center = Offset(s.xNorm * size.width, s.yNorm * size.height)
        )
    }
}
