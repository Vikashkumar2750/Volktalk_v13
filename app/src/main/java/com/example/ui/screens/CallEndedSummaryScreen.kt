package com.example.ui.screens

import com.example.ui.components.CallReportSheet
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.TextButton
import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.Schedule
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ads.AdManager
import com.example.ui.components.AdMobCompactBanner
import com.example.ui.theme.VdaaSurfaceElevated
import com.example.ui.theme.VdaaAccent
import com.example.ui.theme.VdaaCorners
import com.example.ui.theme.VdaaMidnight
import com.example.ui.theme.VdaaOnAccent
import com.example.ui.theme.VdaaSurface
import com.example.ui.theme.VdaaTextPrimary
import com.example.ui.theme.VdaaTextSecondary

data class CallEndedSummaryData(
    val title: String,
    val subtitle: String,
    val durationSeconds: Long,
    val isVoiceRoom: Boolean,
    /** The other person in a one-to-one call. Empty for a room. */
    val partnerId: String = ""
)

/**
 * Dedicated Post-Call / Post-Room Summary Screen.
 * Triggers a preloaded frequency-capped AdMob Interstitial ONLY on entry when
 * the session lasted >= 20 seconds and >= 180 seconds have elapsed since the previous interstitial.
 */
@Composable
fun CallEndedSummaryScreen(
    summary: CallEndedSummaryData,
    adsEnabled: Boolean,
    onBackToLobby: () -> Unit,
    onReport: (partnerId: String, reason: String) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activity = context as? Activity

    BackHandler(onBack = onBackToLobby)

    var reporting by remember { mutableStateOf(false) }
    var reported by rememberSaveable(summary.partnerId) { mutableStateOf(false) }
    if (reporting) {
        CallReportSheet(
            onSubmit = { reason ->
                onReport(summary.partnerId, reason)
                reported = true
            },
            onDismiss = { reporting = false }
        )
    }

    LaunchedEffect(summary) {
        AdManager.maybeShowPostCallInterstitial(
            activity = activity,
            sessionDurationSeconds = summary.durationSeconds,
            adsEnabled = adsEnabled
        )
    }

    val formattedDuration = remember(summary.durationSeconds) {
        val total = summary.durationSeconds.coerceAtLeast(0L)
        val hours = total / 3600L
        val mins = (total % 3600L) / 60L
        val secs = total % 60L
        if (hours > 0L) "%d:%02d:%02d".format(hours, mins, secs) else "%02d:%02d".format(mins, secs)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(VdaaMidnight)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(24.dp)
            .testTag("call_ended_summary_screen"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
        Card(
            shape = VdaaCorners.extraLarge,
            colors = CardDefaults.cardColors(containerColor = VdaaSurface),
            modifier = Modifier
                .fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(VdaaAccent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (summary.isVoiceRoom) Icons.Rounded.Groups else Icons.Rounded.PhoneInTalk,
                        contentDescription = null,
                        tint = VdaaAccent,
                        modifier = Modifier.size(32.dp)
                    )
                }

                Text(
                    text = if (summary.isVoiceRoom) "You left the room" else "Call ended",
                    style = MaterialTheme.typography.headlineSmall,
                    color = VdaaTextPrimary,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = summary.title.ifBlank { if (summary.isVoiceRoom) "Voice room" else "Voice call" },
                    style = MaterialTheme.typography.titleMedium,
                    color = VdaaTextPrimary,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )

                if (summary.subtitle.isNotBlank()) {
                    Text(
                        text = summary.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = VdaaTextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }

                Surface(
                    color = VdaaSurfaceElevated,
                    shape = VdaaCorners.large,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = VdaaAccent,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Time spent",
                                style = MaterialTheme.typography.bodyMedium,
                                color = VdaaTextSecondary
                            )
                        }
                        Text(
                            text = formattedDuration,
                            style = MaterialTheme.typography.titleMedium,
                            color = VdaaTextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = VdaaAccent,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "Your mic is off. Audio is never recorded.",
                        style = MaterialTheme.typography.labelSmall,
                        color = VdaaTextSecondary,
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Button(
                    onClick = onBackToLobby,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VdaaAccent,
                        contentColor = VdaaOnAccent
                    ),
                    shape = VdaaCorners.pill,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("summary_back_to_lobby_btn")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Home,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Done",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
                if (summary.partnerId.isNotBlank()) {
                    TextButton(
                        onClick = { reporting = true },
                        enabled = !reported,
                        modifier = Modifier.heightIn(min = 48.dp).testTag("summary_report_btn")
                    ) {
                        Text(
                            text = if (reported) "Report sent" else "Report ${summary.title}",
                            style = MaterialTheme.typography.labelLarge,
                            color = VdaaTextSecondary
                        )
                    }
                }
            }
        }

        AdMobCompactBanner(
            adsEnabled = adsEnabled,
            adUnitId = AdManager.bannerAdUnitId,
            placementTag = "admob_call_ended_banner"
        )
        }
    }
}
