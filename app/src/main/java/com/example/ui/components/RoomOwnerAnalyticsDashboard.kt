package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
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
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Login
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import com.example.data.model.RoomSeat
import com.example.data.model.VoiceRoom
import com.example.data.model.formatDurationCompact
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
private fun rememberAnalyticsShimmerAlpha(): Float {
    val transition = rememberInfiniteTransition(label = "analytics_skeleton_shimmer")
    val alpha by transition.animateFloat(
        initialValue = 0.28f,
        targetValue = 0.62f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "analytics_shimmer_alpha"
    )
    return alpha
}

/**
 * Real-time Room Owner Statistics Dashboard Dialog.
 * Displays Peak Concurrent Listeners, Average Time Spent on Seat (live-ticking with active speakers),
 * Audience Capacity, Stage Utilization, Total Room Joins, Chat & Gift telemetry, Live Speaker Timers,
 * and deterministic Growth Insights.
 */
@Composable
fun RoomOwnerAnalyticsDialog(
    room: VoiceRoom?,
    seats: List<RoomSeat>,
    isLoading: Boolean = false,
    errorMessage: String? = null,
    onRetry: (() -> Unit)? = null,
    onOpenRoom: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    // 1-second live ticker so Average Time on Seat and active speaker timers update in real time
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(room?.id, room?.status) {
        while (room != null && (room.status == "active" || room.status == "locked")) {
            delay(1_000L)
            nowMs = System.currentTimeMillis()
        }
    }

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
                .widthIn(max = 580.dp)
                .heightIn(max = 740.dp)
                .testTag("room_owner_analytics_dialog")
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
                                .background(VdaaTealContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Analytics,
                                contentDescription = "Room Analytics",
                                tint = VdaaTeal,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Room Analytics",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = VdaaTextPrimary,
                                    fontWeight = FontWeight.SemiBold
                                )
                                val isLive = room?.status == "active" || room?.status == "locked"
                                Surface(
                                    color = if (isLive) VdaaTealContainer else VdaaSurface,
                                    shape = RoundedCornerShape(999.dp),
                                    border = BorderStroke(
                                        1.dp,
                                        if (isLive) VdaaTeal.copy(alpha = 0.6f) else VdaaOutline.copy(alpha = 0.5f)
                                    )
                                ) {
                                    Text(
                                        text = if (isLive) "LIVE" else (room?.status?.uppercase() ?: "SYNC"),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isLive) VdaaTeal else VdaaTextMuted,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Text(
                                text = if (room != null) "${room.title} · #${room.roomCode}" else "Loading room telemetry...",
                                style = MaterialTheme.typography.labelSmall,
                                color = VdaaTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("close_owner_analytics_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close Room Analytics",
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
                    when {
                        isLoading -> {
                            RoomAnalyticsSkeletonBody()
                        }

                        !errorMessage.isNullOrBlank() -> {
                            RoomAnalyticsErrorBody(
                                message = errorMessage,
                                onRetry = onRetry
                            )
                        }

                        room == null -> {
                            RoomAnalyticsErrorBody(
                                message = "Room telemetry could not be found. It may have been closed.",
                                onRetry = onRetry
                            )
                        }

                        else -> {
                            val occupiedSeats = seats.filter { it.occupied }.sortedBy { it.seatNumber }
                            val peakListeners = room.effectivePeakConcurrentListeners
                            val totalJoins = maxOf(room.totalRoomJoins, peakListeners)
                            val avgSeatSec = room.computeAverageSeatDurationSeconds(seats, nowMs)
                            val activeTimedSeats = occupiedSeats.count { it.seatedAtEpochMs > 0L }
                            val totalSeatSessions = room.completedSeatSessions + activeTimedSeats.toLong()
                            val audiencePct = ((room.memberCount * 100L) / room.maxMembers.coerceAtLeast(1L)).coerceIn(0L, 100L)
                            val stagePct = ((occupiedSeats.size.toLong() * 100L) / room.maxSpeakers.coerceAtLeast(1L)).coerceIn(0L, 100L)

                            // Row 1: Primary Requested Metrics (Peak Concurrent Listeners + Avg Time on Seat)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                AnalyticsKpiCard(
                                    label = "Peak Concurrent Listeners",
                                    value = peakListeners.toString(),
                                    subLabel = "Live now: ${room.memberCount}/${room.maxMembers} ($audiencePct%)",
                                    icon = Icons.Rounded.TrendingUp,
                                    accentColor = VdaaGold,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("kpi_peak_listeners")
                                )
                                AnalyticsKpiCard(
                                    label = "Avg Time on Seat",
                                    value = if (totalSeatSessions > 0L) formatDurationCompact(avgSeatSec) else "0s",
                                    subLabel = if (totalSeatSessions > 0L) {
                                        "$totalSeatSessions speaker session${if (totalSeatSessions == 1L) "" else "s"}"
                                    } else {
                                        "No speaker sessions yet"
                                    },
                                    icon = Icons.Rounded.Timer,
                                    accentColor = VdaaTeal,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("kpi_avg_seat_time")
                                )
                            }

                            // Row 2: Live Audience + Stage Utilization
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                AnalyticsKpiCard(
                                    label = "Live Audience",
                                    value = "${room.memberCount}/${room.maxMembers}",
                                    subLabel = "${room.approvedMemberUids.size} approved members",
                                    icon = Icons.Rounded.Groups,
                                    accentColor = VdaaAccent,
                                    progressFraction = (audiencePct / 100f),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("kpi_live_audience")
                                )
                                AnalyticsKpiCard(
                                    label = "Stage Utilization",
                                    value = "${occupiedSeats.size}/${room.maxSpeakers}",
                                    subLabel = "$stagePct% seats filled",
                                    icon = Icons.Rounded.GraphicEq,
                                    accentColor = VdaaTeal,
                                    progressFraction = (stagePct / 100f),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("kpi_stage_utilization")
                                )
                            }

                            // Row 3: Total Room Joins + Chat & Gifts Engagement
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                AnalyticsKpiCard(
                                    label = "Total Room Joins",
                                    value = totalJoins.toString(),
                                    subLabel = "Cumulative listener entries",
                                    icon = Icons.Rounded.Login,
                                    accentColor = Color(0xFF38BDF8),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("kpi_total_joins")
                                )
                                AnalyticsKpiCard(
                                    label = "Chat & Gifts",
                                    value = "${room.totalMessagesSent} chats",
                                    subLabel = "${room.totalGiftsReceived} gifts · ${room.totalGiftCoinsReceived} coins",
                                    icon = Icons.Rounded.CardGiftcard,
                                    accentColor = VdaaGold,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("kpi_engagement")
                                )
                            }

                            // Live Stage Speaker Breakdown
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = VdaaSurface,
                                border = BorderStroke(1.dp, VdaaOutline.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("analytics_live_speakers_card")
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
                                        Text(
                                            text = "LIVE STAGE SPEAKERS (${occupiedSeats.size}/${room.maxSpeakers})",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = VdaaTextMuted,
                                            letterSpacing = 0.8.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = "Real-time seat timers",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = VdaaTeal
                                        )
                                    }

                                    if (occupiedSeats.isEmpty()) {
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = VdaaMidnightDeep,
                                            border = BorderStroke(1.dp, VdaaOutline.copy(alpha = 0.35f)),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("analytics_empty_stage_state")
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(14.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Text(
                                                    text = "No speakers on stage right now",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = VdaaTextPrimary,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                                Text(
                                                    text = "Invite listeners onto speaker seats to start live audio sessions and grow your Average Time on Seat.",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = VdaaTextSecondary
                                                )
                                            }
                                        }
                                    } else {
                                        occupiedSeats.forEach { seat ->
                                            val seatElapsed = seat.elapsedSeatSeconds(nowMs)
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(VdaaMidnightDeep)
                                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    Surface(
                                                        color = VdaaSurfaceElevated,
                                                        shape = RoundedCornerShape(6.dp)
                                                    ) {
                                                        Text(
                                                            text = "#${seat.seatNumber}",
                                                            style = MaterialTheme.typography.labelSmall.copy(
                                                                fontFeatureSettings = "tnum"
                                                            ),
                                                            color = VdaaGold,
                                                            fontWeight = FontWeight.Bold,
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                                        )
                                                    }
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = seat.occupantName.ifBlank { "Speaker" },
                                                            style = MaterialTheme.typography.bodyMedium,
                                                            color = VdaaTextPrimary,
                                                            fontWeight = FontWeight.Medium,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        Text(
                                                            text = "Lv.${seat.occupantLevel} · ${if (seat.canSpeak) "Mic Live" else "Muted"}",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = if (seat.canSpeak) VdaaTeal else VdaaTextMuted
                                                        )
                                                    }
                                                }
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = if (seat.canSpeak) Icons.Rounded.Mic else Icons.Rounded.MicOff,
                                                        contentDescription = if (seat.canSpeak) "Mic live" else "Muted",
                                                        tint = if (seat.canSpeak) VdaaTeal else VdaaTextMuted,
                                                        modifier = Modifier.size(15.dp)
                                                    )
                                                    Surface(
                                                        color = VdaaTealContainer,
                                                        shape = RoundedCornerShape(999.dp)
                                                    ) {
                                                        Text(
                                                            text = if (seat.seatedAtEpochMs > 0L) formatDurationCompact(seatElapsed) else "Live",
                                                            style = MaterialTheme.typography.labelSmall.copy(
                                                                fontFeatureSettings = "tnum"
                                                            ),
                                                            color = VdaaTeal,
                                                            fontWeight = FontWeight.SemiBold,
                                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // Actionable Growth Insights derived from real room metrics
                            val insights = remember(
                                room.memberCount,
                                peakListeners,
                                avgSeatSec,
                                occupiedSeats.size,
                                room.totalMessagesSent
                            ) {
                                buildList {
                                    if (occupiedSeats.size < 2) {
                                        add("Invite at least 2 co-hosts onto speaker seats — multi-speaker rooms keep listeners engaged 3x longer.")
                                    } else {
                                        add("Strong stage presence: ${occupiedSeats.size} live speakers are keeping audio energy active.")
                                    }
                                    if (peakListeners <= 3L) {
                                        add("Use 'Share Room' to send clickable room cards to friends in Inbox and boost your Peak Concurrent Listeners.")
                                    } else {
                                        add("Peak reach hit $peakListeners concurrent listeners with $totalJoins total joins.")
                                    }
                                    if (avgSeatSec >= 120L) {
                                        add("Healthy speaker retention averaging ${formatDurationCompact(avgSeatSec)} per seat session.")
                                    } else if (totalSeatSessions > 0L) {
                                        add("Avg seat duration is ${formatDurationCompact(avgSeatSec)} — prompt a discussion topic in chat to lengthen stage sessions.")
                                    }
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = VdaaSurface,
                                border = BorderStroke(1.dp, VdaaOutline.copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Insights,
                                            contentDescription = "Growth Insights",
                                            tint = VdaaGold,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "OWNER GROWTH INSIGHTS",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = VdaaGold,
                                            letterSpacing = 0.8.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    insights.forEach { tip ->
                                        Text(
                                            text = "• $tip",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = VdaaTextSecondary
                                        )
                                    }
                                }
                            }

                            if (onOpenRoom != null && (room.status == "active" || room.status == "locked")) {
                                Button(
                                    onClick = onOpenRoom,
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = VdaaAccent),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("analytics_enter_room_btn")
                                ) {
                                    Text("Enter Live Room", fontWeight = FontWeight.SemiBold)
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
private fun AnalyticsKpiCard(
    label: String,
    value: String,
    subLabel: String,
    icon: ImageVector,
    accentColor: Color,
    progressFraction: Float? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = VdaaSurface,
        border = BorderStroke(1.dp, VdaaOutline.copy(alpha = 0.5f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = VdaaTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = accentColor,
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontFeatureSettings = "tnum"
                ),
                color = VdaaTextPrimary,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (progressFraction != null) {
                LinearProgressIndicator(
                    progress = { progressFraction.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = accentColor,
                    trackColor = VdaaMidnightDeep,
                    strokeCap = StrokeCap.Round
                )
            }
            Text(
                text = subLabel,
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = VdaaTextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun RoomAnalyticsSkeletonBody() {
    val shimmer = rememberAnalyticsShimmerAlpha()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("room_analytics_loading_skeleton"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        repeat(3) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                repeat(2) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = VdaaSurface,
                        border = BorderStroke(1.dp, VdaaOutline.copy(alpha = 0.35f)),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                Modifier
                                    .fillMaxWidth(0.75f)
                                    .height(12.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(VdaaSurfaceElevated.copy(alpha = shimmer))
                            )
                            Box(
                                Modifier
                                    .width(64.dp)
                                    .height(24.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(VdaaSurfaceElevated.copy(alpha = shimmer))
                            )
                            Box(
                                Modifier
                                    .fillMaxWidth(0.85f)
                                    .height(10.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(VdaaSurfaceElevated.copy(alpha = shimmer))
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RoomAnalyticsErrorBody(
    message: String,
    onRetry: (() -> Unit)?
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = VdaaErrorContainer.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, VdaaError.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("room_analytics_error_state")
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.ErrorOutline,
                contentDescription = "Analytics error",
                tint = VdaaError,
                modifier = Modifier.size(28.dp)
            )
            Text(
                text = "Unable to load Room Analytics",
                style = MaterialTheme.typography.titleMedium,
                color = VdaaTextPrimary,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = VdaaTextSecondary
            )
            Surface(
                color = VdaaMidnightDeep,
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, VdaaError.copy(alpha = 0.4f))
            ) {
                Text(
                    text = "ERR_ROOM_ANALYTICS",
                    style = MaterialTheme.typography.labelSmall,
                    color = VdaaError,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
            if (onRetry != null) {
                Button(
                    onClick = onRetry,
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = VdaaAccent),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("retry_room_analytics_btn")
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Retry", modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Retry", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

/**
 * ProfileAdminScreen section listing all voice rooms owned by the current user
 * with Peak Listeners and Average Time on Seat preview chips, opening RoomOwnerAnalyticsDialog.
 */
@Composable
fun OwnedRoomsAnalyticsSection(
    ownedRoomsState: UiState<List<VoiceRoom>>,
    userLevel: Long,
    minLevelRequired: Long,
    isSafetyAdmin: Boolean,
    isFeatureUnlocked: Boolean = false,
    onInspectRoom: (VoiceRoom) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = VdaaSurface),
        border = BorderStroke(1.dp, VdaaOutline.copy(alpha = 0.5f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("owned_rooms_analytics_section")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.BarChart,
                        contentDescription = "Room Owner Analytics",
                        tint = VdaaTeal,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "My Rooms",
                        style = MaterialTheme.typography.titleMedium,
                        color = VdaaTextPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            when (ownedRoomsState) {
                is UiState.Loading -> {
                    val shimmer = rememberAnalyticsShimmerAlpha()
                    repeat(2) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(68.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(VdaaSurfaceElevated.copy(alpha = shimmer))
                        )
                    }
                }

                is UiState.Error -> {
                    RoomAnalyticsErrorBody(
                        message = ownedRoomsState.message,
                        onRetry = onRetry
                    )
                }

                is UiState.Success -> {
                    val rooms = ownedRoomsState.data
                    if (rooms.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = VdaaMidnightDeep,
                            border = BorderStroke(1.dp, VdaaOutline.copy(alpha = 0.4f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("owned_rooms_empty_state")
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "No hosted rooms yet",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = VdaaTextPrimary,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = if (isSafetyAdmin || isFeatureUnlocked || userLevel >= minLevelRequired) {
                                        "Create a room from Discover to track listeners and seat stats."
                                    } else {
                                        "Reach Level $minLevelRequired to host rooms (Level $userLevel)."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = VdaaTextSecondary
                                )
                            }
                        }
                    } else {
                        rooms.take(8).forEach { room ->
                            val isLive = room.status == "active" || room.status == "locked"
                            val avgSec = if (room.completedSeatSessions > 0L) {
                                room.totalSeatDurationSeconds / room.completedSeatSessions
                            } else 0L
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = VdaaMidnightDeep,
                                border = BorderStroke(
                                    1.dp,
                                    if (isLive) VdaaTeal.copy(alpha = 0.45f) else VdaaOutline.copy(alpha = 0.4f)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onInspectRoom(room) }
                                    .testTag("open_owned_room_analytics_${room.id}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = room.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = VdaaTextPrimary,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            Surface(
                                                color = if (isLive) VdaaTealContainer else VdaaSurface,
                                                shape = RoundedCornerShape(999.dp)
                                            ) {
                                                Text(
                                                    text = if (isLive) "LIVE" else room.status.uppercase(),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (isLive) VdaaTeal else VdaaTextMuted,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = "Peak ${room.effectivePeakConcurrentListeners} · Avg Seat ${formatDurationCompact(avgSec)} · ${maxOf(room.totalRoomJoins, room.effectivePeakConcurrentListeners)} joins",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                            color = VdaaTextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    OutlinedButton(
                                        onClick = { onInspectRoom(room) },
                                        shape = RoundedCornerShape(8.dp),
                                        border = BorderStroke(1.dp, VdaaTeal.copy(alpha = 0.55f)),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                        modifier = Modifier.heightIn(min = 40.dp)
                                    ) {
                                        Text(
                                            text = "Stats",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = VdaaTeal,
                                            fontWeight = FontWeight.SemiBold,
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
        }
    }
}
