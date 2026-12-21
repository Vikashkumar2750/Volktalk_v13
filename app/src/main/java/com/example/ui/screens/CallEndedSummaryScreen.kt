package com.example.ui.screens

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ads.AdManager
import com.example.ui.components.AdMobCompactBanner
import com.example.ui.theme.VdaaAccent
import com.example.ui.theme.VdaaGold
import com.example.ui.theme.VdaaMidnight
import com.example.ui.theme.VdaaMidnightDeep
import com.example.ui.theme.VdaaOutline
import com.example.ui.theme.VdaaSurface
import com.example.ui.theme.VdaaTeal
import com.example.ui.theme.VdaaTextPrimary
import com.example.ui.theme.VdaaTextSecondary

data class CallEndedSummaryData(
    val title: String,
    val subtitle: String,
    val durationSeconds: Long,
    val isVoiceRoom: Boolean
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
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activity = context as? Activity

    BackHandler(onBack = onBackToLobby)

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
            .background(
                Brush.verticalGradient(
                    colors = listOf(VdaaMidnightDeep, VdaaMidnight, VdaaMidnightDeep)
                )
            )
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
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = VdaaSurface),
            border = BorderStroke(1.dp, VdaaOutline.copy(alpha = 0.5f)),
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
                        .background(VdaaTeal.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (summary.isVoiceRoom) Icons.Rounded.Groups else Icons.Rounded.PhoneInTalk,
                        contentDescription = null,
                        tint = VdaaTeal,
                        modifier = Modifier.size(32.dp)
                    )
                }

                Text(
                    text = if (summary.isVoiceRoom) "Left Voice Room" else "Voice Call Ended",
                    style = MaterialTheme.typography.headlineSmall,
                    color = VdaaTextPrimary,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = summary.title.ifBlank { if (summary.isVoiceRoom) "Live Audio Room" else "1-to-1 Voice Call" },
                    style = MaterialTheme.typography.titleMedium,
                    color = VdaaGold,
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
                    color = VdaaMidnightDeep,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, VdaaOutline.copy(alpha = 0.35f)),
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
                                tint = VdaaTeal,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Session Duration",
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
                        tint = VdaaTeal,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "Microphone disconnected · Live audio is never recorded",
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
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(14.dp),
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
                        text = "Back to Lobby",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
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
