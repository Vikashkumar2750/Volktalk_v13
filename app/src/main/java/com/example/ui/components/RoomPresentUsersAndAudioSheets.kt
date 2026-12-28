package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.RoomSeat
import com.example.ui.theme.VdaaAccent
import com.example.ui.theme.VdaaCorners
import com.example.ui.theme.VdaaError
import com.example.ui.theme.VdaaGold
import com.example.ui.theme.VdaaMidnightDeep
import com.example.ui.theme.VdaaOnAccent
import com.example.ui.theme.VdaaOutline
import com.example.ui.theme.VdaaSurface
import com.example.ui.theme.VdaaSurfaceElevated
import com.example.ui.theme.VdaaTextMuted
import com.example.ui.theme.VdaaTextPrimary
import com.example.ui.theme.VdaaTextSecondary
import kotlin.math.roundToInt

/**
 * Audio Output (Earpiece <-> Loudspeaker) & Fine-Grained Volume Mixer dialog
 * allowing users to set Master Call Volume down to 0% (silent) or whisper-low (5%-20%)
 * and control each individual speaker's volume from 0% to 100%.
 */
@Composable
fun RoomAudioMixerDialog(
    speakerphoneOn: Boolean,
    audioOutputLabel: String,
    masterVolume: Float,
    seats: List<RoomSeat>,
    myUserId: String,
    participantVolumes: Map<String, Float>,
    antiFanClarityEnabled: Boolean = true,
    farFieldVoiceBoostEnabled: Boolean = true,
    pushToTalkEnabled: Boolean = false,
    ghostMutedUids: Set<String> = emptySet(),
    onToggleAntiFanClarity: (Boolean) -> Unit = {},
    onToggleFarFieldVoiceBoost: (Boolean) -> Unit = {},
    onTogglePushToTalk: (Boolean) -> Unit = {},
    onToggleGhostMute: (userId: String, displayName: String) -> Unit = { _, _ -> },
    onSelectSpeakerphone: (Boolean) -> Unit,
    onSetMasterVolume: (Float) -> Unit,
    onSetUserVolume: (userId: String, displayName: String, volume: Float) -> Unit,
    onDismiss: () -> Unit
) {
    val otherSpeakers = seats.filter { it.occupied && it.occupantId != myUserId }.sortedBy { it.seatNumber }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = VdaaSurface,
        title = {
            Column {
                Text(
                    text = "Audio Output & Volume Mixer",
                    style = MaterialTheme.typography.titleMedium,
                    color = VdaaTextPrimary,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Active Output: $audioOutputLabel",
                    style = MaterialTheme.typography.labelSmall,
                    color = VdaaAccent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .testTag("audio_mixer_dialog"),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Earpiece vs Loudspeaker Switcher
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "AUDIO OUTPUT",
                            style = MaterialTheme.typography.labelSmall,
                            color = VdaaTextSecondary,
                            fontWeight = FontWeight.Bold
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { onSelectSpeakerphone(false) },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("audio_route_earpiece_btn"),
                                shape = VdaaCorners.medium,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (!speakerphoneOn) VdaaAccent else VdaaSurfaceElevated,
                                    contentColor = if (!speakerphoneOn) VdaaOnAccent else VdaaTextPrimary
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Hearing,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Earpiece",
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Button(
                                onClick = { onSelectSpeakerphone(true) },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("audio_route_speaker_btn"),
                                shape = VdaaCorners.medium,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (speakerphoneOn) VdaaAccent else VdaaSurfaceElevated,
                                    contentColor = if (speakerphoneOn) VdaaOnAccent else VdaaTextPrimary
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.VolumeUp,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Speaker",
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // Master Room Volume Slider (0%..100%) with quick low-volume presets
                item {
                    Surface(
                        color = VdaaSurfaceElevated,
                        shape = VdaaCorners.medium,
                        modifier = Modifier.fillMaxWidth()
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
                                    text = "Master Room Volume",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = VdaaTextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (masterVolume <= 0.005f) "Muted (0%)" else "${(masterVolume * 100).roundToInt()}%",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (masterVolume <= 0.005f) VdaaError else VdaaGold,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                            Slider(
                                value = masterVolume,
                                onValueChange = onSetMasterVolume,
                                valueRange = 0f..1f,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("master_volume_slider"),
                                colors = SliderDefaults.colors(
                                    thumbColor = VdaaAccent,
                                    activeTrackColor = VdaaAccent,
                                    inactiveTrackColor = VdaaMidnightDeep
                                )
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(
                                    "Mute" to 0f,
                                    "2%" to 0.02f,
                                    "25%" to 0.25f,
                                    "100%" to 1.0f
                                ).forEach { (label, level) ->
                                    OutlinedButton(
                                        onClick = { onSetMasterVolume(level) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(34.dp),
                                        shape = VdaaCorners.medium,
                                        contentPadding = PaddingValues(horizontal = 4.dp),
                                        border = BorderStroke(1.dp, VdaaOutline.copy(alpha = 0.5f))
                                    ) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = VdaaTextPrimary,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Noise Cancellation, Far-Field Voice Boost & Hold-to-Speak Toggles
                item {
                    Surface(
                        color = VdaaSurfaceElevated,
                        shape = VdaaCorners.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Noise Cancellation (Anti-Fan)",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = VdaaTextPrimary,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Cuts fan, AC & street noise on earphones & speaker",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = VdaaTextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Switch(
                                    checked = antiFanClarityEnabled,
                                    onCheckedChange = onToggleAntiFanClarity,
                                    modifier = Modifier.testTag("anti_fan_clarity_switch"),
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = VdaaOnAccent,
                                        checkedTrackColor = VdaaAccent
                                    )
                                )
                            }
                            HorizontalDivider(color = VdaaOutline.copy(alpha = 0.25f))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Far-Field Voice Boost (+Gain)",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = VdaaTextPrimary,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Amplifies distant & quiet voices cleanly",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = VdaaTextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Switch(
                                    checked = farFieldVoiceBoostEnabled,
                                    onCheckedChange = onToggleFarFieldVoiceBoost,
                                    modifier = Modifier.testTag("far_field_voice_boost_switch"),
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = VdaaOnAccent,
                                        checkedTrackColor = VdaaGold
                                    )
                                )
                            }
                            HorizontalDivider(color = VdaaOutline.copy(alpha = 0.25f))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Hold-to-Speak (Push-to-Talk)",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = VdaaTextPrimary,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Press & hold Mic button to talk, release to mute",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = VdaaTextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Switch(
                                    checked = pushToTalkEnabled,
                                    onCheckedChange = onTogglePushToTalk,
                                    modifier = Modifier.testTag("push_to_talk_switch"),
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = VdaaOnAccent,
                                        checkedTrackColor = VdaaAccent
                                    )
                                )
                            }
                        }
                    }
                }

                // Individual Per-Speaker Volume Sliders
                item {
                    Text(
                        text = "PER-SPEAKER VOLUME (${otherSpeakers.size})",
                        style = MaterialTheme.typography.labelSmall,
                        color = VdaaAccent,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (otherSpeakers.isEmpty()) {
                    item {
                        Text(
                            text = "No other speakers on stage right now. Use Master Volume above.",
                            style = MaterialTheme.typography.bodySmall,
                            color = VdaaTextMuted
                        )
                    }
                } else {
                    items(otherSpeakers, key = { "vol_${it.occupantId}" }) { seat ->
                        val vol = participantVolumes[seat.occupantId] ?: 1f
                        val isGhost = seat.occupantId in ghostMutedUids
                        Surface(
                            color = VdaaSurfaceElevated,
                            shape = VdaaCorners.medium,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Seat #${seat.seatNumber} • ${seat.occupantName}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = VdaaTextPrimary,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = when {
                                            isGhost -> "Ghost Muted"
                                            vol <= 0.01f -> "Muted"
                                            else -> "${(vol * 100).roundToInt()}%"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (isGhost || vol <= 0.01f) VdaaError else VdaaAccent,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    OutlinedButton(
                                        onClick = { onToggleGhostMute(seat.occupantId, seat.occupantName) },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                        shape = VdaaCorners.small,
                                        border = BorderStroke(1.dp, if (isGhost) VdaaError else VdaaOutline.copy(alpha = 0.55f)),
                                        modifier = Modifier
                                            .height(26.dp)
                                            .testTag("mixer_ghost_mute_${seat.seatNumber}")
                                    ) {
                                        Text(
                                            text = if (isGhost) "Unblock" else "Mute & Block",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isGhost) VdaaError else VdaaTextSecondary,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                                Slider(
                                    value = if (isGhost) 0f else vol,
                                    onValueChange = { onSetUserVolume(seat.occupantId, seat.occupantName, it) },
                                    valueRange = 0f..1f,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("speaker_volume_slider_${seat.seatNumber}"),
                                    colors = SliderDefaults.colors(
                                        thumbColor = VdaaAccent,
                                        activeTrackColor = VdaaAccent,
                                        inactiveTrackColor = VdaaMidnightDeep
                                    )
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done", color = VdaaAccent, fontWeight = FontWeight.Bold)
            }
        }
    )
}
