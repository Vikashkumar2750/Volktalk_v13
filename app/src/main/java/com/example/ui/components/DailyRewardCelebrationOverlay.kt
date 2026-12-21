package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.model.DailyCheckInOutcome
import com.example.ui.theme.VdaaAccent
import com.example.ui.theme.VdaaGold
import com.example.ui.theme.VdaaMidnightDeep
import com.example.ui.theme.VdaaSurface
import com.example.ui.theme.VdaaSurfaceElevated
import com.example.ui.theme.VdaaTeal
import com.example.ui.theme.VdaaTextSecondary
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.delay

private data class ConfettiParticle(
    val angleRad: Float,
    val speed: Float,
    val sizePx: Float,
    val aspect: Float,
    val color: Color,
    val spinDegPerSec: Float,
    val isCircle: Boolean,
    val startDelaySec: Float
)

/**
 * Full-screen celebratory Jetpack Compose animation overlay that plays when
 * a user successfully claims their daily login EXP reward.
 * Features physics-driven 64-particle confetti burst, rotating golden sunburst,
 * spring-bounced trophy badge, animated XP counter, streak pill, and milestone chest callout.
 */
@Composable
fun DailyRewardCelebrationOverlay(
    outcome: DailyCheckInOutcome?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = outcome != null,
        enter = fadeIn(animationSpec = tween(220)),
        exit = fadeOut(animationSpec = tween(260)),
        modifier = modifier
    ) {
        if (outcome == null) return@AnimatedVisibility

        val cardScale = remember(outcome) { Animatable(0.65f) }
        val trophyScale = remember(outcome) { Animatable(0.2f) }
        val xpCounter = remember(outcome) { Animatable(0f) }
        val coinsCounter = remember(outcome) { Animatable(0f) }
        var elapsedSec by remember(outcome) { mutableFloatStateOf(0f) }

        val particles = remember(outcome) {
            val palette = listOf(
                VdaaGold,
                VdaaTeal,
                VdaaAccent,
                Color(0xFFFF6B9D),
                Color(0xFF34D399),
                Color(0xFFFDE047),
                Color(0xFF60A5FA)
            )
            val rng = Random(outcome.newTotalXp.toInt() * 31 + outcome.newStreak.toInt())
            List(68) { idx ->
                val spreadAngle = (rng.nextFloat() * 360f) * (Math.PI.toFloat() / 180f)
                ConfettiParticle(
                    angleRad = spreadAngle,
                    speed = 260f + rng.nextFloat() * 540f,
                    sizePx = 10f + rng.nextFloat() * 14f,
                    aspect = 0.45f + rng.nextFloat() * 0.55f,
                    color = palette[idx % palette.size],
                    spinDegPerSec = (if (rng.nextBoolean()) 1f else -1f) * (140f + rng.nextFloat() * 280f),
                    isCircle = idx % 4 == 0,
                    startDelaySec = (idx % 6) * 0.035f
                )
            }
        }

        val infiniteTransition = rememberInfiniteTransition(label = "celebration_rays")
        val sunburstRotation by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 12000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "sunburst_rotation"
        )
        val badgePulse by infiniteTransition.animateFloat(
            initialValue = 0.96f,
            targetValue = 1.06f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "badge_pulse"
        )

        LaunchedEffect(outcome) {
            cardScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }

        LaunchedEffect(outcome) {
            trophyScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioLowBouncy,
                    stiffness = Spring.StiffnessLow
                )
            )
        }

        LaunchedEffect(outcome) {
            xpCounter.animateTo(
                targetValue = outcome.reward.totalXp.toFloat(),
                animationSpec = tween(durationMillis = 750, easing = FastOutSlowInEasing)
            )
        }

        LaunchedEffect(outcome) {
            coinsCounter.animateTo(
                targetValue = outcome.reward.totalCoins.toFloat(),
                animationSpec = tween(durationMillis = 850, easing = FastOutSlowInEasing)
            )
        }

        LaunchedEffect(outcome) {
            val startNanos = withFrameNanos { it }
            while (elapsedSec < 5.5f) {
                val now = withFrameNanos { it }
                elapsedSec = ((now - startNanos) / 1_000_000_000f).coerceAtLeast(0f)
            }
        }

        LaunchedEffect(outcome) {
            delay(5200L)
            onDismiss()
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .testTag("daily_reward_celebration_overlay")
                .semantics {
                    contentDescription = "Daily reward claimed celebration: +${outcome.reward.totalXp} XP and +${outcome.reward.totalCoins} coins, Day ${outcome.reward.dayNumber} streak"
                },
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xCC060914))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss
                    )
            )
            // Physics-driven confetti burst & golden glow rays Canvas
            Canvas(modifier = Modifier.fillMaxSize()) {
                val origin = Offset(size.width * 0.5f, size.height * 0.42f)

                // Soft radial golden aura behind card
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            VdaaGold.copy(alpha = 0.28f),
                            VdaaAccent.copy(alpha = 0.14f),
                            Color.Transparent
                        ),
                        center = origin,
                        radius = size.minDimension * 0.52f
                    ),
                    radius = size.minDimension * 0.52f,
                    center = origin
                )

                // Rotating sunburst rays
                rotate(degrees = sunburstRotation, pivot = origin) {
                    val rayCount = 12
                    val maxLen = size.minDimension * 0.46f
                    for (i in 0 until rayCount) {
                        val deg = i * (360f / rayCount)
                        val rad = deg * (Math.PI.toFloat() / 180f)
                        val end = Offset(
                            x = origin.x + cos(rad) * maxLen,
                            y = origin.y + sin(rad) * maxLen
                        )
                        drawLine(
                            brush = Brush.linearGradient(
                                colors = listOf(VdaaGold.copy(alpha = 0.22f), Color.Transparent),
                                start = origin,
                                end = end
                            ),
                            start = origin,
                            end = end,
                            strokeWidth = 16f
                        )
                    }
                }

                // Confetti particles with burst impulse + gravity + air drag + tumble
                val gravity = 640f
                for (p in particles) {
                    val t = (elapsedSec - p.startDelaySec).coerceAtLeast(0f)
                    if (t <= 0f) continue
                    val drag = 1f / (1f + 0.65f * t)
                    val x = origin.x + cos(p.angleRad) * p.speed * t * drag
                    val y = origin.y + sin(p.angleRad) * p.speed * t * drag + 0.5f * gravity * t * t
                    val alpha = (1f - (t / 3.8f)).coerceIn(0f, 1f)
                    if (alpha <= 0.01f) continue

                    if (p.isCircle) {
                        drawCircle(
                            color = p.color.copy(alpha = alpha),
                            radius = p.sizePx * 0.42f,
                            center = Offset(x, y)
                        )
                    } else {
                        rotate(degrees = p.spinDegPerSec * t, pivot = Offset(x, y)) {
                            val w = p.sizePx
                            val h = p.sizePx * p.aspect
                            drawRect(
                                color = p.color.copy(alpha = alpha),
                                topLeft = Offset(x - w / 2f, y - h / 2f),
                                size = Size(w, h)
                            )
                        }
                    }
                }
            }

            // Celebration Card
            Card(
                shape = RoundedCornerShape(26.dp),
                colors = CardDefaults.cardColors(containerColor = VdaaSurface),
                border = BorderStroke(1.5.dp, VdaaGold.copy(alpha = 0.85f)),
                modifier = Modifier
                    .padding(horizontal = 24.dp)
                    .widthIn(max = 380.dp)
                    .fillMaxWidth()
                    .scale(cardScale.value)
                    .pointerInput(Unit) { detectTapGestures { } }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    VdaaGold.copy(alpha = 0.16f),
                                    VdaaSurface,
                                    VdaaMidnightDeep
                                )
                            )
                        )
                        .padding(horizontal = 18.dp, vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Spring-animated glowing trophy medallion
                    Box(
                        modifier = Modifier
                            .size(68.dp)
                            .scale(trophyScale.value * badgePulse)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    listOf(VdaaGold, Color(0xFFD97706))
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (outcome.leveledUp) Icons.Rounded.EmojiEvents else Icons.Rounded.AutoAwesome,
                            contentDescription = "Daily reward trophy",
                            tint = VdaaMidnightDeep,
                            modifier = Modifier.size(36.dp)
                        )
                    }

                    // Streak pill
                    Surface(
                        color = VdaaGold.copy(alpha = 0.18f),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, VdaaGold.copy(alpha = 0.7f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocalFireDepartment,
                                contentDescription = null,
                                tint = VdaaGold,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "DAY ${outcome.reward.dayNumber} / 30 STREAK CLAIMED",
                                style = MaterialTheme.typography.labelMedium,
                                color = VdaaGold,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }

                    Text(
                        text = if (outcome.leveledUp) "LEVEL UP! LV.${outcome.newLevel}" else "Daily Reward Claimed!",
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold,
                        textAlign = TextAlign.Center
                    )

                    // Animated XP & Virtual Coins Gain Banner
                    Surface(
                        color = VdaaSurfaceElevated,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, VdaaTeal.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "+${xpCounter.value.roundToInt()} XP",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = VdaaTeal,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                                Text(
                                    text = "Daily XP",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VdaaTextSecondary,
                                    maxLines = 1
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "+${coinsCounter.value.roundToInt()}c",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = VdaaGold,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.testTag("celebration_coins_earned")
                                )
                                Text(
                                    text = "Gift Coins",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VdaaTextSecondary,
                                    maxLines = 1
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "${outcome.newTotalXp} XP",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                                Text(
                                    text = "Total XP",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VdaaTextSecondary,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    // Milestone Chest Coins Pill (Days 7 / 14 / 21 / 30)
                    if (outcome.reward.milestoneCoins > 0L) {
                        Surface(
                            color = VdaaAccent.copy(alpha = 0.2f),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, VdaaAccent),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MonetizationOn,
                                    contentDescription = null,
                                    tint = VdaaGold,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "${outcome.reward.milestoneLabel ?: "Milestone Chest"}: +${outcome.reward.milestoneCoins} Coins!",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    val daysLeft = (30L - outcome.newStreak.coerceAtMost(30L)).coerceAtLeast(0L)
                    Text(
                        text = if (daysLeft == 0L) {
                            "30-Day Streak Mastered! Spend your coins on gifts during voice calls & rooms."
                        } else {
                            "Spend your coins on call & room gifts · $daysLeft day${if (daysLeft == 1L) "" else "s"} to Level 30!"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = VdaaTextSecondary,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(2.dp))

                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VdaaGold,
                            contentColor = VdaaMidnightDeep
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("celebration_dismiss_btn")
                    ) {
                        Text(
                            text = "Awesome! Keep Going",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }
    }
}
