package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.NoiseAware
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.RoomSeat
import com.example.ui.theme.VdaaSurfaceElevated
import com.example.ui.theme.VdaaTextPrimary
import com.example.ui.theme.VdaaTextSecondary
import kotlin.math.abs

/** Sound for this phone only: where it plays, how loud the room and each speaker are, and mic help. */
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

    VdaaBottomSheet(onDismiss = onDismiss, scrollable = false) {
        Text("Sound", style = MaterialTheme.typography.headlineSmall, color = VdaaTextPrimary)
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("audio_mixer_dialog"),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item(key = "output") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    VdaaSegmentedTabs(
                        options = listOf(
                            VdaaTabOption("Phone", testTag = "audio_route_earpiece_btn"),
                            VdaaTabOption("Speaker", testTag = "audio_route_speaker_btn")
                        ),
                        selectedIndex = if (speakerphoneOn) 1 else 0,
                        onSelect = { onSelectSpeakerphone(it == 1) },
                        container = VdaaSurfaceElevated
                    )
                    Text(
                        text = "Playing on: $audioOutputLabel",
                        style = MaterialTheme.typography.bodySmall,
                        color = VdaaTextSecondary
                    )
                }
            }
            item(key = "room_volume") {
                Column {
                    Text("Room volume", style = MaterialTheme.typography.titleMedium, color = VdaaTextPrimary)
                    PersonVolumeRow("the room", masterVolume, onSetMasterVolume, sliderTestTag = "master_volume_slider")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        QuickVolumes.forEach { (label, level) ->
                            VdaaChoiceChip(
                                label = label,
                                selected = abs(masterVolume - level) < 0.005f,
                                onClick = { onSetMasterVolume(level) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
            item(key = "speakers_title") {
                Text("Speakers", style = MaterialTheme.typography.titleMedium, color = VdaaTextPrimary)
            }
            if (otherSpeakers.isEmpty()) {
                item(key = "no_speakers") {
                    Text(
                        text = "No one else is on stage.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = VdaaTextSecondary
                    )
                }
            }
            items(otherSpeakers, key = { "vol_${it.occupantId}" }) { seat ->
                SpeakerVolume(
                    seat = seat,
                    volume = participantVolumes[seat.occupantId] ?: 1f,
                    isMutedForMe = seat.occupantId in ghostMutedUids,
                    onVolume = { onSetUserVolume(seat.occupantId, seat.occupantName, it) },
                    onToggleMute = { onToggleGhostMute(seat.occupantId, seat.occupantName) }
                )
            }
            item(key = "mic_help") {
                SettingsGroup(title = "Your mic") {
                    SettingsSwitchRow(
                        icon = Icons.Rounded.NoiseAware,
                        title = "Cut background noise",
                        subtitle = "Fan, AC and street noise",
                        checked = antiFanClarityEnabled,
                        onCheckedChange = onToggleAntiFanClarity,
                        testTag = "anti_fan_clarity_switch"
                    )
                    SettingsSwitchRow(
                        icon = Icons.Rounded.GraphicEq,
                        title = "Boost quiet voices",
                        subtitle = "Helps when the phone is far from you",
                        checked = farFieldVoiceBoostEnabled,
                        onCheckedChange = onToggleFarFieldVoiceBoost,
                        testTag = "far_field_voice_boost_switch"
                    )
                    SettingsSwitchRow(
                        icon = Icons.Rounded.TouchApp,
                        title = "Hold to speak",
                        subtitle = "Your mic is on only while you press it",
                        checked = pushToTalkEnabled,
                        onCheckedChange = onTogglePushToTalk,
                        testTag = "push_to_talk_switch"
                    )
                }
            }
        }
    }
}

private val QuickVolumes = listOf("Mute" to 0f, "Low" to 0.02f, "25%" to 0.25f, "Full" to 1f)

@Composable
private fun SpeakerVolume(
    seat: RoomSeat,
    volume: Float,
    isMutedForMe: Boolean,
    onVolume: (Float) -> Unit,
    onToggleMute: () -> Unit
) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AvatarBubble(name = seat.occupantName, colorSeed = seat.occupantId.hashCode(), size = 36.dp)
            Text(
                text = seat.occupantName,
                style = MaterialTheme.typography.titleSmall,
                color = VdaaTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            PersonActionPill(
                icon = if (isMutedForMe) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                label = if (isMutedForMe) "Unmute for me" else "Mute for me",
                onClick = onToggleMute,
                testTag = "mixer_ghost_mute_${seat.seatNumber}"
            )
        }
        PersonVolumeRow(
            name = seat.occupantName,
            volume = if (isMutedForMe) 0f else volume,
            onChange = onVolume,
            sliderTestTag = "speaker_volume_slider_${seat.seatNumber}"
        )
    }
}
