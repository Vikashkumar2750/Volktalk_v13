package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.UserProfile
import com.example.data.model.VdaaProgression
import com.example.ui.theme.VdaaAccent
import com.example.ui.theme.VdaaGold
import com.example.ui.theme.VdaaMidnightDeep
import com.example.ui.theme.VdaaOutline
import com.example.ui.theme.VdaaSurface
import com.example.ui.theme.VdaaSurfaceElevated
import com.example.ui.theme.VdaaTeal
import com.example.ui.theme.VdaaTextMuted
import com.example.ui.theme.VdaaTextPrimary
import com.example.ui.theme.VdaaTextSecondary

@Composable
fun DailyCheckInCard(
    profile: UserProfile,
    isClaiming: Boolean,
    onClaimDailyExp: () -> Unit,
    modifier: Modifier = Modifier
) {
    val today = VdaaProgression.todayUtcDateString()
    val yesterday = VdaaProgression.yesterdayUtcDateString()
    val claimedToday = profile.lastCheckInDate == today

    val previewNextStreak = when {
        claimedToday -> profile.dailyStreak.coerceAtLeast(1L)
        profile.lastCheckInDate == yesterday -> profile.dailyStreak + 1L
        else -> 1L
    }
    val todayReward = VdaaProgression.calculateDailyLoginReward(previewNextStreak)
    val level30XpTarget = VdaaProgression.cumulativeXpForLevel(30L)
    val progressToLevel30 = (profile.totalXp.toFloat() / level30XpTarget.toFloat()).coerceIn(0f, 1f)
    val cycleDay = if (claimedToday) {
        ((profile.dailyStreak.coerceAtLeast(1L) - 1L) % 30L) + 1L
    } else {
        todayReward.dayNumber
    }

    val isDark = com.example.ui.theme.LocalVdaaDarkTheme.current
    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("daily_checkin_card"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = VdaaSurface),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isDark) 0.dp else 2.dp),
        border = BorderStroke(
            width = 0.75.dp,
            color = if (claimedToday) VdaaTeal.copy(alpha = 0.35f) else VdaaGold.copy(alpha = 0.40f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            VdaaSurface,
                            if (claimedToday) VdaaTeal.copy(alpha = 0.06f) else VdaaGold.copy(alpha = 0.08f)
                        )
                    )
                )
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(
                                if (claimedToday) VdaaTeal.copy(alpha = 0.14f) else VdaaGold.copy(alpha = 0.14f)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (claimedToday) Icons.Rounded.CheckCircle else Icons.Rounded.LocalFireDepartment,
                            contentDescription = "Daily Login EXP",
                            tint = if (claimedToday) VdaaTeal else VdaaGold,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Daily Check-In",
                            style = MaterialTheme.typography.titleMedium,
                            color = VdaaTextPrimary,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Streak bonus · XP & Coins",
                            style = MaterialTheme.typography.labelSmall,
                            color = VdaaTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))

                Surface(
                    color = VdaaGold.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text(
                        text = "Day ${profile.dailyStreak.coerceAtLeast(0L)}/30",
                        style = MaterialTheme.typography.labelSmall,
                        color = VdaaGold,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            // Sleek slim Road to Level 30 Progress Bar
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (profile.level >= 30L) {
                            "Level ${profile.level} · Room Founder"
                        } else {
                            "Lv.${profile.level} -> Lv.30"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (profile.level >= 30L) VdaaTeal else VdaaTextMuted,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "${profile.totalXp} / $level30XpTarget XP",
                        style = MaterialTheme.typography.labelSmall,
                        color = VdaaTextSecondary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                LinearProgressIndicator(
                    progress = { progressToLevel30 },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = if (profile.level >= 30L) VdaaTeal else VdaaGold,
                    trackColor = VdaaSurfaceElevated
                )
            }

            // Claim CTA or Claimed Today Status
            if (claimedToday) {
                Surface(
                    color = VdaaTeal.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = VdaaTeal,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Day $cycleDay Claimed",
                                style = MaterialTheme.typography.labelLarge,
                                color = VdaaTextPrimary,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        val tomorrowReward = VdaaProgression.calculateDailyLoginReward(profile.dailyStreak + 1L)
                        Text(
                            text = "Next: +${tomorrowReward.totalXp} XP · +${tomorrowReward.totalCoins}c",
                            style = MaterialTheme.typography.labelSmall,
                            color = VdaaTeal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            } else {
                Button(
                    onClick = onClaimDailyExp,
                    enabled = !isClaiming,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                        .testTag("daily_checkin_claim_btn"),
                    shape = RoundedCornerShape(14.dp),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VdaaGold,
                        contentColor = Color(0xFF1A1204)
                    )
                ) {
                    if (isClaiming) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = Color(0xFF1A1204)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Claiming...", fontWeight = FontWeight.Bold)
                    } else {
                        Icon(
                            imageVector = if (todayReward.milestoneCoins > 0L) Icons.Rounded.WorkspacePremium else Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(7.dp))
                        val coinSuffix = if (todayReward.totalCoins > 0L) " + ${todayReward.totalCoins} Coins" else ""
                        Text(
                            text = "Claim Day ${todayReward.dayNumber}: +${todayReward.totalXp} XP$coinSuffix",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
