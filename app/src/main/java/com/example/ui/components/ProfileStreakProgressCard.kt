package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.UserProfile
import com.example.data.model.VdaaProgression
import com.example.ui.theme.VdaaAccent
import com.example.ui.theme.VdaaGold
import com.example.ui.theme.VdaaGoldContainer
import com.example.ui.theme.VdaaOutline
import com.example.ui.theme.VdaaSurface
import com.example.ui.theme.VdaaSurfaceElevated
import com.example.ui.theme.VdaaTeal
import com.example.ui.theme.VdaaTealContainer
import com.example.ui.theme.VdaaTextMuted
import com.example.ui.theme.VdaaTextPrimary
import com.example.ui.theme.VdaaTextSecondary

/**
 * Unified Profile Streak, Daily Login Claim & Level Progression card.
 * Consolidates 30-day streak gauge, total XP, level progress, earned badges, and the
 * daily check-in reward claim CTA into one crisp card so Profile/Settings has zero duplication.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileStreakProgressCard(
    profile: UserProfile,
    isSafetyAdmin: Boolean,
    isNormalFeatureUnlocked: Boolean = false,
    isClaimingDailyExp: Boolean = false,
    onClaimDailyExp: (() -> Unit)? = null,
    showEarnedBadges: Boolean = true,
    modifier: Modifier = Modifier
) {
    val streakDays = profile.dailyStreak.coerceAtLeast(0L)
    val cappedCycleDays = streakDays.coerceAtMost(30L)
    val streakFraction = (cappedCycleDays.toFloat() / 30f).coerceIn(0f, 1f)
    val today = VdaaProgression.todayUtcDateString()
    val yesterday = VdaaProgression.yesterdayUtcDateString()
    val claimedToday = profile.lastCheckInDate == today
    val (xpInLevel, xpForNext) = VdaaProgression.xpIntoCurrentLevel(profile.totalXp)
    val xpRemaining = (xpForNext - xpInLevel).coerceAtLeast(0L)
    val daysTo30 = (30L - cappedCycleDays).coerceAtLeast(0L)
    val badges = VdaaProgression.badgesForLevel(profile.level, profile.premiumMember)

    val previewNextStreak = when {
        claimedToday -> profile.dailyStreak.coerceAtLeast(1L)
        profile.lastCheckInDate == yesterday -> profile.dailyStreak + 1L
        else -> 1L
    }
    val todayReward = VdaaProgression.calculateDailyLoginReward(previewNextStreak)
    val cycleDay = if (claimedToday) {
        ((profile.dailyStreak.coerceAtLeast(1L) - 1L) % 30L) + 1L
    } else {
        todayReward.dayNumber
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("profile_streak_progress_card")
            .semantics {
                contentDescription = "Login streak $cappedCycleDays of 30 days, total ${profile.totalXp} experience points, Level ${profile.level}"
            },
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = VdaaSurface),
        border = BorderStroke(
            width = 1.dp,
            color = if (isSafetyAdmin) VdaaGold.copy(alpha = 0.65f) else VdaaOutline.copy(alpha = 0.55f)
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header row — weight(1f) prevents text clipping on narrow screens
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = VdaaGoldContainer,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.LocalFireDepartment,
                                contentDescription = "Login Streak",
                                tint = VdaaGold,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Text(
                        text = "Streak & Level",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = VdaaTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (isSafetyAdmin) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = VdaaGoldContainer,
                        border = BorderStroke(1.dp, VdaaGold.copy(alpha = 0.7f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = VdaaGold,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = "ADMIN",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = VdaaGold,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Center visual: Circular 30-day streak gauge + Total XP & Level stats
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(96.dp)
                        .testTag("profile_streak_ring"),
                    contentAlignment = Alignment.Center
                ) {
                    val trackColor = VdaaSurfaceElevated
                    val goldColor = VdaaGold
                    val accentColor = VdaaAccent
                    val tealColor = VdaaTeal
                    Canvas(modifier = Modifier.size(96.dp)) {
                        val strokeWidth = 9.dp.toPx()
                        val inset = strokeWidth / 2f
                        val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
                        val topLeft = Offset(inset, inset)

                        drawArc(
                            color = trackColor,
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                        )
                        val sweep = (360f * streakFraction).coerceAtLeast(if (cappedCycleDays > 0L) 12f else 0f)
                        drawArc(
                            brush = Brush.sweepGradient(
                                colors = listOf(goldColor, accentColor, tealColor, goldColor)
                            ),
                            startAngle = -90f,
                            sweepAngle = sweep,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "$cappedCycleDays/30",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = VdaaGold,
                            maxLines = 1
                        )
                        Text(
                            text = "DAYS",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = VdaaTextSecondary,
                            maxLines = 1
                        )
                    }
                }

                // Right-side KPI stack
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = VdaaSurfaceElevated,
                        border = BorderStroke(1.dp, VdaaOutline.copy(alpha = 0.45f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Total XP",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VdaaTextMuted,
                                    maxLines = 1
                                )
                                Text(
                                    text = "${profile.totalXp} XP",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = VdaaTeal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.testTag("profile_total_xp_text")
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = VdaaTealContainer
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = VdaaTeal,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = "Lv.${profile.level}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = VdaaTeal,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp),
                            color = VdaaSurfaceElevated
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                                Text(
                                    text = "Check-Ins",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VdaaTextMuted,
                                    maxLines = 1
                                )
                                Text(
                                    text = "${profile.totalCheckIns}d",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = VdaaTextPrimary,
                                    maxLines = 1
                                )
                            }
                        }
                        Surface(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp),
                            color = VdaaSurfaceElevated
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                                Text(
                                    text = "Next Level",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VdaaTextMuted,
                                    maxLines = 1
                                )
                                Text(
                                    text = "+$xpRemaining XP",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = VdaaGold,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            // 30-Day Engagement Progress Bar
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "30-Day Goal",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = VdaaTextSecondary,
                        maxLines = 1
                    )
                    Text(
                        text = when {
                            daysTo30 == 0L -> "Level 30 Unlocked"
                            isNormalFeatureUnlocked -> "Room Host Unlocked"
                            else -> "$daysTo30 days left"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (daysTo30 == 0L || isNormalFeatureUnlocked) VdaaTeal else VdaaGold,
                        maxLines = 1,
                        softWrap = false
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(VdaaSurfaceElevated)
                        .testTag("profile_streak_progress_bar")
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(fraction = streakFraction.coerceAtLeast(if (cappedCycleDays > 0L) 0.04f else 0f))
                            .height(10.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(VdaaGold, VdaaAccent, VdaaTeal)
                                )
                            )
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    listOf(
                        7L to "7d",
                        14L to "14d",
                        21L to "21d",
                        30L to "30d"
                    ).forEach { (dayTarget, label) ->
                        val reached = streakDays >= dayTarget
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = if (reached) Icons.Rounded.CheckCircle else Icons.Rounded.WorkspacePremium,
                                contentDescription = null,
                                tint = if (reached) VdaaTeal else VdaaTextMuted,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (reached) FontWeight.Bold else FontWeight.Normal,
                                color = if (reached) VdaaTeal else VdaaTextMuted,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Badges intentionally omitted to keep Profile Streak & Level card clean and uncluttered.

            // Integrated Daily Claim Action (replaces duplicate DailyCheckInCard in Profile/Settings)
            if (onClaimDailyExp != null) {
                if (claimedToday) {
                    val tomorrowReward = VdaaProgression.calculateDailyLoginReward(profile.dailyStreak + 1L)
                    Surface(
                        color = VdaaTeal.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, VdaaTeal.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("daily_checkin_card")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = VdaaTeal,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Day $cycleDay Claimed",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = VdaaTextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Tomorrow +${tomorrowReward.totalXp} XP · +${tomorrowReward.totalCoins}c",
                                style = MaterialTheme.typography.labelSmall,
                                color = VdaaTeal,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                } else {
                    Button(
                        onClick = onClaimDailyExp,
                        enabled = !isClaimingDailyExp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("daily_checkin_claim_btn"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VdaaGold,
                            contentColor = Color(0xFF0A0F1A)
                        )
                    ) {
                        if (isClaimingDailyExp) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = Color(0xFF0A0F1A)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Claiming...", fontWeight = FontWeight.Bold, maxLines = 1)
                        } else {
                            Icon(
                                imageVector = if (todayReward.milestoneCoins > 0L) Icons.Rounded.WorkspacePremium else Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            val coinSuffix = if (todayReward.totalCoins > 0L) " + ${todayReward.totalCoins}c" else ""
                            Text(
                                text = "Claim Day ${todayReward.dayNumber} · +${todayReward.totalXp} XP$coinSuffix",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
