package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NightlightRound
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.TheaterComedy
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.Weekend
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.games.MidnightMysteryStatus
import com.example.data.games.VelvetLoungeEngine
import com.example.data.model.SpicyCardState
import com.example.data.model.VoiceRoom
import com.example.ui.theme.VdaaAccent
import com.example.ui.theme.VdaaAfterHoursRed
import com.example.ui.theme.VdaaChampagneGold
import com.example.ui.theme.VdaaEmeraldSilk
import com.example.ui.theme.VdaaError
import com.example.ui.theme.VdaaGold
import com.example.ui.theme.VdaaMidnight
import com.example.ui.theme.VdaaMidnightDeep
import com.example.ui.theme.VdaaMidnightNavy
import com.example.ui.theme.VdaaOnAccent
import com.example.ui.theme.VdaaOutline
import com.example.ui.theme.VdaaRoyalPlum
import com.example.ui.theme.VdaaSunsetAmber
import com.example.ui.theme.VdaaSurface
import com.example.ui.theme.VdaaSurfaceElevated
import com.example.ui.theme.VdaaTeal
import com.example.ui.theme.VdaaTextMuted
import com.example.ui.theme.VdaaTextPrimary
import com.example.ui.theme.VdaaTextSecondary
import com.example.ui.theme.VdaaVelvetCrimson
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin

fun resolveSofaAccentColor(sofaColorId: String): Color = when (sofaColorId) {
    "velvet_crimson" -> VdaaVelvetCrimson
    "royal_plum" -> VdaaRoyalPlum
    "midnight_navy" -> VdaaMidnightNavy
    "champagne_gold" -> VdaaChampagneGold
    "emerald_silk" -> VdaaEmeraldSilk
    else -> VdaaVelvetCrimson
}

fun resolveMoodLightingTint(moodLightingId: String, isMidnightLive: Boolean): Color {
    if (isMidnightLive && moodLightingId == VelvetLoungeEngine.MOOD_MIDNIGHT_VELVET) {
        return VdaaAfterHoursRed
    }
    return when (moodLightingId) {
        VelvetLoungeEngine.MOOD_ROSE_GLOW -> VdaaAccent
        VelvetLoungeEngine.MOOD_MIDNIGHT_VELVET -> VdaaRoyalPlum
        VelvetLoungeEngine.MOOD_SUNSET -> VdaaSunsetAmber
        VelvetLoungeEngine.MOOD_AFTER_HOURS -> VdaaAfterHoursRed
        else -> VdaaAccent
    }
}

@Composable
fun MidnightMysteryBanner(
    status: MidnightMysteryStatus,
    modifier: Modifier = Modifier
) {
    val accent = if (status.isLiveNow) VdaaError else VdaaRoyalPlum
    Surface(
        color = if (status.isLiveNow) VdaaAfterHoursRed.copy(alpha = 0.28f) else VdaaSurfaceElevated,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("midnight_mystery_banner")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                color = accent.copy(alpha = 0.2f),
                shape = CircleShape,
                modifier = Modifier.size(34.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (status.isLiveNow) Icons.Rounded.NightlightRound else Icons.Rounded.Lock,
                        contentDescription = "Midnight Mystery Window",
                        tint = accent,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (status.isLiveNow) {
                        "🔥 After-Hours Velvet Mode LIVE (11 PM – 12 AM)"
                    } else {
                        "🕯️ Midnight Mystery Window (11 PM – 12 AM)"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = VdaaTextPrimary,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (status.isLiveNow) {
                        "Deep Confession & Bold Dare cards unlocked · ${status.countdownText}"
                    } else {
                        "Exclusive Deep Confessions locked · ${status.countdownText}"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (status.isLiveNow) VdaaGold else VdaaTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun ChemistryHeartbeatCard(
    chemistryScore: Int,
    vipSecondsRemaining: Long,
    sofaColorId: String,
    isVipParticipant: Boolean,
    onBoostChemistry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val clamped = chemistryScore.coerceIn(0, 100)
    val vipActive = vipSecondsRemaining > 0L
    val sofaColor = resolveSofaAccentColor(sofaColorId)
    val pulseTransition = rememberInfiniteTransition(label = "heartbeat_pulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (clamped >= 80 || vipActive) 520 else 900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "heart_scale"
    )

    Surface(
        color = VdaaSurfaceElevated,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            1.dp,
            if (vipActive) VdaaGold.copy(alpha = 0.8f) else sofaColor.copy(alpha = 0.55f)
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("chemistry_heartbeat_card")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Favorite,
                        contentDescription = "Chemistry meter",
                        tint = if (vipActive) VdaaGold else VdaaAccent,
                        modifier = Modifier
                            .size(22.dp)
                            .scale(pulseScale)
                    )
                    Column {
                        Text(
                            text = if (vipActive) {
                                val m = vipSecondsRemaining / 60L
                                val s = vipSecondsRemaining % 60L
                                "👑 Private VIP Sofa Live · %d:%02d".format(m, s)
                            } else {
                                "💓 Chemistry Meter: $clamped%"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            color = if (vipActive) VdaaGold else VdaaTextPrimary,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = when {
                                vipActive && isVipParticipant -> "Private 2-person audio isolation active (non-pair muted)."
                                vipActive -> "VIP pair is inside the 5-minute private VIP sofa."
                                else -> "Match vibes or agree on Spicy Cards to unlock 5-min VIP Sofa at 100%."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = VdaaTextSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (!vipActive) {
                    Surface(
                        color = VdaaAccent.copy(alpha = 0.18f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, VdaaAccent.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .height(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onBoostChemistry)
                            .testTag("chemistry_match_vibe_btn")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 12.dp)
                        ) {
                            Text(
                                text = "Match +20%",
                                style = MaterialTheme.typography.labelMedium,
                                color = VdaaAccent,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }

            LinearProgressIndicator(
                progress = { clamped / 100f },
                color = if (vipActive) VdaaGold else VdaaAccent,
                trackColor = VdaaMidnightDeep,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VelvetLoungeControlsBar(
    room: VoiceRoom,
    isBondedBlocked: Boolean,
    onOpenSpicyCard: () -> Unit,
    onOpenMoodAndSofa: () -> Unit,
    onGenerateRoleplay: () -> Unit,
    onToggleWhisper: () -> Unit,
    onToggleBlindfold: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sofaColor = resolveSofaAccentColor(room.sofaColorId)
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Surface(
                color = VdaaAccent.copy(alpha = 0.16f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, VdaaAccent.copy(alpha = 0.55f)),
                modifier = Modifier
                    .height(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onOpenSpicyCard)
                    .testTag("velvet_spicy_card_btn")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Casino,
                        contentDescription = "Spicy Card",
                        tint = VdaaAccent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (room.spicyCardState?.active == true) "Spicy Card (${room.spicyCardState.agreedUids.size}/2)" else "Spicy Card",
                        style = MaterialTheme.typography.labelMedium,
                        color = VdaaTextPrimary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            Surface(
                color = sofaColor.copy(alpha = 0.22f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, sofaColor.copy(alpha = 0.65f)),
                modifier = Modifier
                    .height(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onOpenMoodAndSofa)
                    .testTag("velvet_mood_sofa_btn")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Palette,
                        contentDescription = "Mood lighting and sofa color",
                        tint = VdaaGold,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Mood & Sofa",
                        style = MaterialTheme.typography.labelMedium,
                        color = VdaaTextPrimary,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            Surface(
                color = VdaaSurfaceElevated,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, VdaaTeal.copy(alpha = 0.5f)),
                modifier = Modifier
                    .height(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onGenerateRoleplay)
                    .testTag("velvet_roleplay_btn")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.TheaterComedy,
                        contentDescription = "Roleplay prompt generator",
                        tint = VdaaTeal,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Roleplay",
                        style = MaterialTheme.typography.labelMedium,
                        color = VdaaTeal,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            if (room.isVelvetLounge || room.isCoupleSanctuary) {
                Surface(
                    color = if (room.whisperModeEnabled) VdaaGold.copy(alpha = 0.22f) else VdaaSurfaceElevated,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(
                        1.dp,
                        if (isBondedBlocked && !room.whisperModeEnabled) VdaaOutline else if (room.whisperModeEnabled) VdaaGold else VdaaOutline.copy(alpha = 0.6f)
                    ),
                    modifier = Modifier
                        .height(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onToggleWhisper)
                        .testTag("velvet_whisper_mode_btn")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp)
                    ) {
                        Icon(
                            imageVector = if (isBondedBlocked && !room.whisperModeEnabled) Icons.Rounded.Lock else Icons.Rounded.Weekend,
                            contentDescription = "Whisper mode",
                            tint = if (room.whisperModeEnabled) VdaaGold else VdaaTextSecondary,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = if (room.whisperModeEnabled) "Whisper ON" else "Whisper",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (room.whisperModeEnabled) VdaaGold else VdaaTextSecondary,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                Surface(
                    color = if (room.blindfoldFlirtEnabled) VdaaRoyalPlum.copy(alpha = 0.25f) else VdaaSurfaceElevated,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(
                        1.dp,
                        if (room.blindfoldFlirtEnabled) VdaaRoyalPlum else VdaaOutline.copy(alpha = 0.6f)
                    ),
                    modifier = Modifier
                        .height(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onToggleBlindfold)
                        .testTag("velvet_blindfold_btn")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp)
                    ) {
                        Icon(
                            imageVector = if (isBondedBlocked && !room.blindfoldFlirtEnabled) Icons.Rounded.Lock else Icons.Rounded.VisibilityOff,
                            contentDescription = "Blindfold Flirt",
                            tint = if (room.blindfoldFlirtEnabled) VdaaAccent else VdaaTextSecondary,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = if (room.blindfoldFlirtEnabled) "Blindfold ON" else "Blindfold",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (room.blindfoldFlirtEnabled) VdaaTextPrimary else VdaaTextSecondary,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }

        if (room.roleplayPromptText.isNotBlank()) {
            Surface(
                color = VdaaTeal.copy(alpha = 0.12f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, VdaaTeal.copy(alpha = 0.4f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("velvet_roleplay_banner")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.TheaterComedy,
                        contentDescription = null,
                        tint = VdaaTeal,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = room.roleplayPromptText,
                        style = MaterialTheme.typography.bodySmall,
                        color = VdaaTextPrimary
                    )
                }
            }
        }
    }
}

@Composable
fun SpicyCardCenterDialog(
    card: SpicyCardState,
    currentUserId: String,
    onAgreeOrReveal: () -> Unit,
    onDrawNext: () -> Unit,
    onDismiss: () -> Unit
) {
    val myAgreed = currentUserId in card.agreedUids
    val revealed = card.isRevealed
    val typeLabel = when (card.cardType) {
        "confession" -> "DEEP CONFESSION"
        "dare" -> "VOICE DARE"
        else -> "SPICY TRUTH"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = VdaaSurface,
        modifier = Modifier.testTag("spicy_card_dialog"),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = if (card.isMidnightExclusive) VdaaError else VdaaAccent
                )
                Text(
                    text = if (card.isMidnightExclusive) "🕯️ Midnight $typeLabel" else "🃏 $typeLabel",
                    color = VdaaTextPrimary,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    color = if (revealed) VdaaAccent.copy(alpha = 0.14f) else VdaaSurfaceElevated,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(
                        1.dp,
                        if (revealed) VdaaAccent.copy(alpha = 0.65f) else VdaaOutline.copy(alpha = 0.5f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (revealed) {
                            Text(
                                text = card.promptText,
                                style = MaterialTheme.typography.bodyLarge,
                                color = VdaaTextPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                        } else {
                            Text(
                                text = "Mutual Opt-In (${card.agreedUids.size}/2 Agreed)",
                                style = MaterialTheme.typography.titleSmall,
                                color = VdaaGold,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (myAgreed) {
                                    "You opted in. Waiting for another seated partner in the lounge to agree before the card reveals!"
                                } else {
                                    "A lounge partner proposed a Spicy Card! Tap Agree & Reveal to open the card in the center."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = VdaaTextSecondary
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (!revealed && !myAgreed) {
                Button(
                    onClick = onAgreeOrReveal,
                    colors = ButtonDefaults.buttonColors(containerColor = VdaaAccent, contentColor = VdaaOnAccent),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("spicy_card_agree_btn")
                ) {
                    Text("Agree & Reveal", maxLines = 1, softWrap = false)
                }
            } else if (revealed) {
                Button(
                    onClick = onDrawNext,
                    colors = ButtonDefaults.buttonColors(containerColor = VdaaAccent, contentColor = VdaaOnAccent),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("spicy_card_next_btn")
                ) {
                    Text("Spin Next Card", maxLines = 1, softWrap = false)
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.height(48.dp)
            ) {
                Text("Close", color = VdaaTextSecondary, maxLines = 1, softWrap = false)
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VelvetMoodAndSofaDialog(
    currentMoodId: String,
    currentSofaId: String,
    isMidnightLive: Boolean,
    onSelectMood: (String, String) -> Unit,
    onSelectSofa: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = VdaaSurface,
        modifier = Modifier.testTag("velvet_mood_sofa_dialog"),
        title = {
            Text(
                text = "Room Mood Lighting & Sofa",
                color = VdaaTextPrimary,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Mood Lighting",
                    style = MaterialTheme.typography.labelLarge,
                    color = VdaaGold,
                    fontWeight = FontWeight.SemiBold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    VelvetLoungeEngine.moodLightingOptions(isMidnightLive).forEach { opt ->
                        FilterChip(
                            selected = currentMoodId == opt.id,
                            onClick = { onSelectMood(opt.id, opt.label) },
                            label = { Text(opt.label, maxLines = 1, softWrap = false) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = VdaaAccent.copy(alpha = 0.25f),
                                selectedLabelColor = VdaaTextPrimary
                            ),
                            modifier = Modifier.height(48.dp)
                        )
                    }
                }
                Text(
                    text = "Sofa Color & Finish",
                    style = MaterialTheme.typography.labelLarge,
                    color = VdaaTeal,
                    fontWeight = FontWeight.SemiBold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    VelvetLoungeEngine.SOFA_COLOR_PRESETS.forEach { sofa ->
                        val swatch = resolveSofaAccentColor(sofa.id)
                        FilterChip(
                            selected = currentSofaId == sofa.id,
                            onClick = { onSelectSofa(sofa.id, sofa.label) },
                            leadingIcon = {
                                Surface(
                                    color = swatch,
                                    shape = CircleShape,
                                    modifier = Modifier.size(12.dp)
                                ) {}
                            },
                            label = { Text(sofa.label, maxLines = 1, softWrap = false) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = swatch.copy(alpha = 0.28f),
                                selectedLabelColor = VdaaTextPrimary
                            ),
                            modifier = Modifier.height(48.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) {
                Text("Done", color = VdaaTeal, maxLines = 1, softWrap = false)
            }
        }
    )
}

@Composable
fun LoungeEntryCommittedGuardDialog(
    partnerName: String,
    onContinueAndNotifyPartner: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = VdaaSurface,
        modifier = Modifier.testTag("lounge_committed_guard_dialog"),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = VdaaGold)
                Text("Loyal Bond Entry Check", color = VdaaTextPrimary, fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Text(
                text = "You have an active Loyal Bond with ${partnerName.ifBlank { "your partner" }}. Entering ValTalk — Velvet Sofa Lounge will notify your partner automatically for transparency.",
                style = MaterialTheme.typography.bodyMedium,
                color = VdaaTextSecondary
            )
        },
        confirmButton = {
            Button(
                onClick = onContinueAndNotifyPartner,
                colors = ButtonDefaults.buttonColors(containerColor = VdaaAccent, contentColor = VdaaOnAccent),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("lounge_guard_proceed_btn")
            ) {
                Text("Enter & Notify Partner", maxLines = 1, softWrap = false)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) {
                Text("Stay Back", color = VdaaTextSecondary, maxLines = 1, softWrap = false)
            }
        }
    )
}

@Composable
fun BondShieldOverrideDialog(
    modeAction: String,
    partnerName: String,
    onForceEnableShieldOff: () -> Unit,
    onDismiss: () -> Unit
) {
    val label = when (modeAction) {
        "whisper" -> "Whisper Mode"
        "blindfold" -> "Blindfold Flirt"
        "spicy_card" -> "Spicy Truth/Dare"
        else -> "Flirty Game"
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = VdaaSurface,
        modifier = Modifier.testTag("bond_shield_override_dialog"),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Shield, contentDescription = null, tint = VdaaError)
                Text("No-Dual-Chemistry Lock", color = VdaaTextPrimary, fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Text(
                text = "$label is auto-disabled while you are bonded with ${partnerName.ifBlank { "your partner" }}. Force-enabling it will display a \"Shield Off\" badge and alert your partner.",
                style = MaterialTheme.typography.bodyMedium,
                color = VdaaTextSecondary
            )
        },
        confirmButton = {
            Button(
                onClick = onForceEnableShieldOff,
                colors = ButtonDefaults.buttonColors(containerColor = VdaaError, contentColor = VdaaOnAccent),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("bond_shield_override_confirm_btn")
            ) {
                Text("Force Enable (Shield Off)", maxLines = 1, softWrap = false)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) {
                Text("Keep Protected", color = VdaaTeal, maxLines = 1, softWrap = false)
            }
        }
    )
}

@Composable
fun ChemistryFireworksOverlay(
    visible: Boolean,
    onFinished: () -> Unit
) {
    if (!visible) return
    val transition = rememberInfiniteTransition(label = "confetti")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1400), RepeatMode.Restart),
        label = "burst_phase"
    )
    LaunchedEffect(visible) {
        delay(3600L)
        onFinished()
    }
    val burstColors = remember {
        listOf(VdaaAccent, VdaaGold, VdaaTeal, VdaaRoyalPlum, VdaaSunsetAmber)
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(onClick = onFinished)
            .testTag("chemistry_fireworks_overlay"),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width * 0.5f
            val cy = size.height * 0.36f
            val maxRadius = minOf(size.width, size.height) * 0.42f
            for (i in 0 until 28) {
                val angle = (i * 12.85) * (Math.PI / 180.0)
                val dist = maxRadius * (0.25f + 0.75f * phase)
                val x = cx + (cos(angle) * dist).toFloat()
                val y = cy + (sin(angle) * dist).toFloat()
                drawCircle(
                    color = burstColors[i % burstColors.size].copy(alpha = (1f - phase).coerceIn(0.15f, 1f)),
                    radius = (12f - 5f * phase).coerceAtLeast(4f),
                    center = Offset(x, y)
                )
            }
        }
        Surface(
            color = VdaaMidnight.copy(alpha = 0.92f),
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.5.dp, VdaaGold)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = VdaaGold, modifier = Modifier.size(32.dp))
                Text(
                    text = "100% CHEMISTRY UNLOCKED!",
                    style = MaterialTheme.typography.titleMedium,
                    color = VdaaGold,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = "5-Minute Private VIP Sofa is now active",
                    style = MaterialTheme.typography.bodySmall,
                    color = VdaaTextPrimary
                )
            }
        }
    }
}
