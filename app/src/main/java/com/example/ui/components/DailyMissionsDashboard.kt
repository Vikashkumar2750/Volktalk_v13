package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.firebase.UiState
import com.example.data.model.DailyMissionCatalog
import com.example.data.model.DailyMissionDefinition
import com.example.data.model.DailyMissionProgress
import com.example.ui.theme.VdaaAccent
import com.example.ui.theme.VdaaError
import com.example.ui.theme.VdaaErrorContainer
import com.example.ui.theme.VdaaGold
import com.example.ui.theme.VdaaGoldContainer
import com.example.ui.theme.VdaaMidnight
import com.example.ui.theme.VdaaMidnightDeep
import com.example.ui.theme.VdaaOutline
import com.example.ui.theme.VdaaSurface
import com.example.ui.theme.VdaaSurfaceElevated
import com.example.ui.theme.VdaaTeal
import com.example.ui.theme.VdaaTealContainer
import com.example.ui.theme.VdaaTextMuted
import com.example.ui.theme.VdaaTextPrimary
import com.example.ui.theme.VdaaTextSecondary
import kotlinx.coroutines.delay

@Composable
private fun rememberShimmerAlpha(): Float {
    val transition = rememberInfiniteTransition(label = "vdaa_skeleton_shimmer")
    val alpha by transition.animateFloat(
        initialValue = 0.28f,
        targetValue = 0.62f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "shimmer_alpha"
    )
    return alpha
}

/**
 * Compact, high-density Daily Missions summary card for HomeDiscoverScreen & ProfileAdminScreen.
 * Explicitly implements Loading (skeleton shimmer), Error (recoverable), and Populated states.
 */
@Composable
fun DailyMissionsEntryCard(
    missionsState: UiState<DailyMissionProgress>,
    onOpenDashboard: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    when (missionsState) {
        is UiState.Loading -> {
            val shimmer = rememberShimmerAlpha()
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = VdaaSurface),
                border = BorderStroke(1.dp, VdaaOutline.copy(alpha = 0.4f)),
                modifier = modifier
                    .fillMaxWidth()
                    .testTag("daily_missions_entry_loading")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .width(148.dp)
                                .height(16.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(VdaaSurfaceElevated.copy(alpha = shimmer))
                        )
                        Box(
                            modifier = Modifier
                                .width(72.dp)
                                .height(22.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(VdaaSurfaceElevated.copy(alpha = shimmer))
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(VdaaSurfaceElevated.copy(alpha = shimmer))
                    )
                    Box(
                        modifier = Modifier
                            .width(210.dp)
                            .height(12.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(VdaaSurfaceElevated.copy(alpha = shimmer))
                    )
                }
            }
        }

        is UiState.Error -> {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = VdaaSurface),
                border = BorderStroke(1.dp, VdaaError.copy(alpha = 0.45f)),
                modifier = modifier
                    .fillMaxWidth()
                    .testTag("daily_missions_entry_error")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = "Daily missions sync error",
                            tint = VdaaError,
                            modifier = Modifier.size(20.dp)
                        )
                        Column {
                            Text(
                                text = "Daily Missions unavailable",
                                style = MaterialTheme.typography.titleSmall,
                                color = VdaaTextPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = missionsState.message,
                                style = MaterialTheme.typography.labelSmall,
                                color = VdaaTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    OutlinedButton(
                        onClick = onRetry,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, VdaaError.copy(alpha = 0.6f)),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("daily_missions_entry_retry_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Retry loading missions",
                            tint = VdaaError,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Retry", color = VdaaTextPrimary, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        is UiState.Success -> {
            val doc = missionsState.data
            val totalMissions = DailyMissionCatalog.missions.size
            val completed = DailyMissionCatalog.completedCount(doc)
            val claimable = DailyMissionCatalog.claimableCount(doc)
            val earnedXp = DailyMissionCatalog.earnedXpToday(doc)
            val maxXp = DailyMissionCatalog.maxDailyMissionXp
            val progressFraction by animateFloatAsState(
                targetValue = (completed.toFloat() / totalMissions.toFloat()).coerceIn(0f, 1f),
                animationSpec = tween(durationMillis = 450),
                label = "daily_missions_entry_progress"
            )

            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = VdaaSurface),
                border = BorderStroke(
                    1.dp,
                    if (claimable > 0) VdaaGold.copy(alpha = 0.65f) else VdaaOutline.copy(alpha = 0.5f)
                ),
                modifier = modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenDashboard)
                    .testTag("daily_missions_entry_card")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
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
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (claimable > 0) VdaaGoldContainer else VdaaTealContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.EmojiEvents,
                                    contentDescription = "Daily Missions",
                                    tint = if (claimable > 0) VdaaGold else VdaaTeal,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "Daily Missions",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = VdaaTextPrimary,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (claimable > 0) {
                                        Surface(
                                            color = VdaaGold,
                                            shape = RoundedCornerShape(999.dp)
                                        ) {
                                            Text(
                                                text = "$claimable Ready",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = VdaaMidnightDeep,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = "$completed/$totalMissions done · $earnedXp/$maxXp XP",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = VdaaTextSecondary
                                )
                            }
                        }

                        Surface(
                            color = if (claimable > 0) VdaaAccent else VdaaSurfaceElevated,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(
                                1.dp,
                                if (claimable > 0) VdaaAccent else VdaaOutline.copy(alpha = 0.55f)
                            ),
                            modifier = Modifier
                                .heightIn(min = 36.dp)
                                .testTag("open_daily_missions_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = if (claimable > 0) "Claim" else "View",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (claimable > 0) Color.White else VdaaTextPrimary,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = "Open Daily Missions dashboard",
                                    tint = if (claimable > 0) Color.White else VdaaTextPrimary,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }

                    LinearProgressIndicator(
                        progress = { progressFraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = if (claimable > 0) VdaaGold else VdaaTeal,
                        trackColor = VdaaMidnightDeep,
                        strokeCap = StrokeCap.Round
                    )
                }
            }
        }
    }
}

/**
 * Full Daily Missions Dashboard modal.
 * Covers all 4 UI states (Loading shimmer, Error with retry, Fresh/Empty guidance, Populated).
 */
@Composable
fun DailyMissionsDashboardDialog(
    missionsState: UiState<DailyMissionProgress>,
    claimingMissionId: String?,
    onClaimMission: (missionId: String, dateKey: String) -> Unit,
    onClaimAllClearBonus: (dateKey: String) -> Unit,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
    feedbackMessage: String? = null,
    isFeedbackError: Boolean = false,
    onDismissFeedback: () -> Unit = {}
) {
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000L)
            nowMs = System.currentTimeMillis()
        }
    }
    val resetCountdown = remember(nowMs) { DailyMissionCatalog.utcResetCountdownLabel(nowMs) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = VdaaMidnight,
            border = BorderStroke(1.dp, VdaaOutline.copy(alpha = 0.65f)),
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .widthIn(max = 560.dp)
                .heightIn(max = 720.dp)
                .testTag("daily_missions_dashboard_dialog")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(VdaaMidnightDeep)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(VdaaGoldContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.EmojiEvents,
                                contentDescription = "Daily Missions Dashboard",
                                tint = VdaaGold,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "Daily Missions",
                                style = MaterialTheme.typography.titleLarge,
                                color = VdaaTextPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Schedule,
                                    contentDescription = "Reset countdown",
                                    tint = VdaaTeal,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = "Resets in $resetCountdown (UTC) · Up to +${DailyMissionCatalog.maxDailyMissionXp} XP",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = VdaaTextSecondary
                                )
                            }
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("close_daily_missions_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close Daily Missions",
                            tint = VdaaTextSecondary
                        )
                    }
                }

                // Body
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (!feedbackMessage.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isFeedbackError) VdaaErrorContainer else VdaaTealContainer,
                            border = BorderStroke(
                                1.dp,
                                if (isFeedbackError) VdaaError.copy(alpha = 0.65f) else VdaaTeal.copy(alpha = 0.65f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("daily_missions_feedback_banner")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (isFeedbackError) Icons.Rounded.ErrorOutline else Icons.Rounded.CheckCircle,
                                    contentDescription = if (isFeedbackError) "Claim error" else "Claim success",
                                    tint = if (isFeedbackError) VdaaError else VdaaTeal,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = feedbackMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = VdaaTextPrimary,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = onDismissFeedback,
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Dismiss claim status",
                                        tint = VdaaTextSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }

                    when (missionsState) {
                        is UiState.Loading -> {
                            DailyMissionsSkeletonBody()
                        }

                        is UiState.Error -> {
                            DailyMissionsErrorBody(
                                message = missionsState.message,
                                onRetry = onRetry
                            )
                        }

                        is UiState.Success -> {
                            val doc = missionsState.data
                            val completed = DailyMissionCatalog.completedCount(doc)
                            val totalMissions = DailyMissionCatalog.missions.size
                            val earnedXp = DailyMissionCatalog.earnedXpToday(doc)
                            val maxXp = DailyMissionCatalog.maxDailyMissionXp
                            val hasAnyActivity = DailyMissionCatalog.missions.any {
                                DailyMissionCatalog.progressFor(it, doc) > 0L
                            }

                            // Summary KPI Strip
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = VdaaSurface,
                                border = BorderStroke(1.dp, VdaaOutline.copy(alpha = 0.5f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text(
                                                text = "TODAY'S BONUS XP",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = VdaaTextMuted,
                                                letterSpacing = 0.8.sp
                                            )
                                            Text(
                                                text = "$earnedXp / $maxXp XP",
                                                style = MaterialTheme.typography.headlineSmall.copy(
                                                    fontFeatureSettings = "tnum"
                                                ),
                                                color = VdaaGold,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(
                                                text = "MISSIONS CLEARED",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = VdaaTextMuted,
                                                letterSpacing = 0.8.sp
                                            )
                                            Text(
                                                text = "$completed / $totalMissions",
                                                style = MaterialTheme.typography.headlineSmall.copy(
                                                    fontFeatureSettings = "tnum"
                                                ),
                                                color = VdaaTeal,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                    val barProgress by animateFloatAsState(
                                        targetValue = (completed.toFloat() / totalMissions.toFloat()).coerceIn(0f, 1f),
                                        animationSpec = tween(450),
                                        label = "missions_header_bar"
                                    )
                                    LinearProgressIndicator(
                                        progress = { barProgress },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(7.dp)
                                            .clip(RoundedCornerShape(999.dp)),
                                        color = VdaaTeal,
                                        trackColor = VdaaMidnightDeep,
                                        strokeCap = StrokeCap.Round
                                    )
                                }
                            }

                            // Educational Fresh-Day / Empty Guidance Banner when no actions logged today
                            if (!hasAnyActivity) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = VdaaTealContainer.copy(alpha = 0.55f),
                                    border = BorderStroke(1.dp, VdaaTeal.copy(alpha = 0.45f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("daily_missions_empty_guide")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.AutoAwesome,
                                            contentDescription = "How daily missions work",
                                            tint = VdaaTeal,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = "Fresh day! Progress tracks automatically as you share rooms, join lounges, chat, take seats, and send gifts.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = VdaaTextPrimary
                                        )
                                    }
                                }
                            }

                            // 5 Daily Mission Rows
                            DailyMissionCatalog.missions.forEach { mission ->
                                DailyMissionRowCard(
                                    mission = mission,
                                    doc = doc,
                                    isClaiming = claimingMissionId == mission.id,
                                    onClaim = { onClaimMission(mission.id, doc.dateKey) }
                                )
                            }

                            // All-Clear Mastery Bonus Card
                            val allDone = DailyMissionCatalog.allCompleted(doc)
                            val bonusClaimed = doc.bonusClaimed
                            val isClaimingBonus = claimingMissionId == DailyMissionCatalog.ALL_CLEAR_BONUS_ID
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (allDone && !bonusClaimed) VdaaGoldContainer else VdaaSurface,
                                border = BorderStroke(
                                    1.dp,
                                    when {
                                        bonusClaimed -> VdaaTeal.copy(alpha = 0.6f)
                                        allDone -> VdaaGold
                                        else -> VdaaOutline.copy(alpha = 0.5f)
                                    }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("daily_missions_all_clear_card")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "All-Clear Daily Mastery",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = if (allDone) VdaaGold else VdaaTextPrimary,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "Finish all 5 missions for +${DailyMissionCatalog.ALL_CLEAR_BONUS_XP} XP & +${DailyMissionCatalog.ALL_CLEAR_BONUS_COINS} Coins",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = VdaaTextSecondary
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    when {
                                        bonusClaimed -> {
                                            Surface(
                                                color = VdaaTealContainer,
                                                shape = RoundedCornerShape(999.dp),
                                                border = BorderStroke(1.dp, VdaaTeal.copy(alpha = 0.6f))
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.CheckCircle,
                                                        contentDescription = "Bonus claimed",
                                                        tint = VdaaTeal,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                    Text(
                                                        text = "Claimed",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = VdaaTeal,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }
                                        }

                                        allDone -> {
                                            Button(
                                                onClick = { onClaimAllClearBonus(doc.dateKey) },
                                                enabled = !isClaimingBonus,
                                                shape = RoundedCornerShape(8.dp),
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = VdaaGold,
                                                    contentColor = VdaaMidnightDeep
                                                ),
                                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("claim_all_clear_bonus_btn")
                                            ) {
                                                if (isClaimingBonus) {
                                                    CircularProgressIndicator(
                                                        modifier = Modifier.size(16.dp),
                                                        strokeWidth = 2.dp,
                                                        color = VdaaMidnightDeep
                                                    )
                                                } else {
                                                    Text(
                                                        text = "Claim Bonus",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }
                                        }

                                        else -> {
                                            Surface(
                                                color = VdaaMidnightDeep,
                                                shape = RoundedCornerShape(8.dp),
                                                border = BorderStroke(1.dp, VdaaOutline.copy(alpha = 0.4f))
                                            ) {
                                                Text(
                                                    text = "$completed / $totalMissions",
                                                    style = MaterialTheme.typography.labelMedium.copy(
                                                        fontFeatureSettings = "tnum"
                                                    ),
                                                    color = VdaaTextMuted,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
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

@Composable
private fun DailyMissionRowCard(
    mission: DailyMissionDefinition,
    doc: DailyMissionProgress,
    isClaiming: Boolean,
    onClaim: () -> Unit
) {
    val current = DailyMissionCatalog.progressFor(mission, doc)
    val clamped = current.coerceAtMost(mission.targetCount)
    val completed = DailyMissionCatalog.isCompleted(mission, doc)
    val claimed = DailyMissionCatalog.isClaimed(mission, doc)
    val fraction by animateFloatAsState(
        targetValue = (clamped.toFloat() / mission.targetCount.toFloat()).coerceIn(0f, 1f),
        animationSpec = tween(400),
        label = "mission_row_progress_${mission.id}"
    )

    val icon: ImageVector = when (mission.id) {
        DailyMissionCatalog.MISSION_SHARE_ROOM_3 -> Icons.Rounded.Share
        DailyMissionCatalog.MISSION_JOIN_ROOMS_5 -> Icons.Rounded.Explore
        DailyMissionCatalog.MISSION_ROOM_CHAT_10 -> Icons.Rounded.ChatBubble
        DailyMissionCatalog.MISSION_TAKE_SEAT_2 -> Icons.Rounded.Mic
        else -> Icons.Rounded.CardGiftcard
    }
    val accentColor = when {
        claimed -> VdaaTeal
        completed -> VdaaGold
        else -> VdaaAccent
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = VdaaSurface,
        border = BorderStroke(
            1.dp,
            when {
                completed && !claimed -> VdaaGold.copy(alpha = 0.7f)
                claimed -> VdaaTeal.copy(alpha = 0.45f)
                else -> VdaaOutline.copy(alpha = 0.45f)
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("daily_mission_row_${mission.id}")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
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
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(accentColor.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = mission.categoryTag,
                            tint = accentColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = mission.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = VdaaTextPrimary,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Surface(
                                color = VdaaGoldContainer,
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Text(
                                    text = "+${mission.xpReward} XP",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = VdaaGold,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = mission.description,
                            style = MaterialTheme.typography.labelSmall,
                            color = VdaaTextSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                when {
                    claimed -> {
                        Surface(
                            color = VdaaTealContainer,
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(1.dp, VdaaTeal.copy(alpha = 0.55f)),
                            modifier = Modifier.testTag("mission_claimed_badge_${mission.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = "Mission claimed",
                                    tint = VdaaTeal,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "Claimed",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VdaaTeal,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    completed -> {
                        Button(
                            onClick = onClaim,
                            enabled = !isClaiming,
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VdaaGold,
                                contentColor = VdaaMidnightDeep
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("claim_mission_${mission.id}")
                        ) {
                            if (isClaiming) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = VdaaMidnightDeep
                                )
                            } else {
                                Text(
                                    text = "Claim",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    else -> {
                        Surface(
                            color = VdaaMidnightDeep,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, VdaaOutline.copy(alpha = 0.4f))
                        ) {
                            Text(
                                text = "$clamped/${mission.targetCount}",
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                color = VdaaTextSecondary,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LinearProgressIndicator(
                    progress = { fraction },
                    modifier = Modifier
                        .weight(1f)
                        .height(5.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = accentColor,
                    trackColor = VdaaMidnightDeep,
                    strokeCap = StrokeCap.Round
                )
                Text(
                    text = "$clamped / ${mission.targetCount}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = VdaaTextMuted
                )
            }
        }
    }
}

@Composable
private fun DailyMissionsSkeletonBody() {
    val shimmer = rememberShimmerAlpha()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("daily_missions_loading_skeleton"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Summary strip skeleton
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = VdaaSurface,
            border = BorderStroke(1.dp, VdaaOutline.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Box(
                        Modifier
                            .width(110.dp)
                            .height(26.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(VdaaSurfaceElevated.copy(alpha = shimmer))
                    )
                    Box(
                        Modifier
                            .width(72.dp)
                            .height(26.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(VdaaSurfaceElevated.copy(alpha = shimmer))
                    )
                }
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(VdaaSurfaceElevated.copy(alpha = shimmer))
                )
            }
        }
        repeat(5) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = VdaaSurface,
                border = BorderStroke(1.dp, VdaaOutline.copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(VdaaSurfaceElevated.copy(alpha = shimmer))
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth(0.68f)
                                .height(14.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(VdaaSurfaceElevated.copy(alpha = shimmer))
                        )
                        Box(
                            Modifier
                                .fillMaxWidth(0.9f)
                                .height(10.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(VdaaSurfaceElevated.copy(alpha = shimmer))
                        )
                    }
                    Box(
                        Modifier
                            .width(58.dp)
                            .height(30.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(VdaaSurfaceElevated.copy(alpha = shimmer))
                    )
                }
            }
        }
    }
}

@Composable
private fun DailyMissionsErrorBody(
    message: String,
    onRetry: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = VdaaErrorContainer.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, VdaaError.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("daily_missions_error_state")
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(VdaaError.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.ErrorOutline,
                    contentDescription = "Sync error",
                    tint = VdaaError,
                    modifier = Modifier.size(24.dp)
                )
            }
            Text(
                text = "Could not load Daily Missions",
                style = MaterialTheme.typography.titleMedium,
                color = VdaaTextPrimary,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = message.ifBlank { "Check your internet connection and retry syncing your daily progress." },
                style = MaterialTheme.typography.bodySmall,
                color = VdaaTextSecondary
            )
            Surface(
                color = VdaaMidnightDeep,
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, VdaaError.copy(alpha = 0.4f))
            ) {
                Text(
                    text = "ERR_DAILY_MISSIONS_SYNC",
                    style = MaterialTheme.typography.labelSmall,
                    color = VdaaError,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
            Button(
                onClick = onRetry,
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(containerColor = VdaaAccent),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("retry_daily_missions_btn")
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Retry", modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Retry Sync", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
