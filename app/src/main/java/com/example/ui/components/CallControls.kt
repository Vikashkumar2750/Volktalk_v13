package com.example.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.VdaaAccent
import com.example.ui.theme.VdaaCorners
import com.example.ui.theme.VdaaError
import com.example.ui.theme.VdaaSurface
import com.example.ui.theme.VdaaSurfaceElevated
import com.example.ui.theme.VdaaSurfaceHighest
import com.example.ui.theme.VdaaTextPrimary
import com.example.ui.theme.VdaaTextSecondary
import kotlin.math.roundToInt

/** Round call button with its name underneath. */
@Composable
internal fun CallRoundActionControl(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    testTag: String,
    containerColor: Color = VdaaSurfaceElevated,
    contentColor: Color = VdaaTextPrimary,
    labelColor: Color = VdaaTextSecondary,
    buttonSize: Dp = 56.dp,
    contentDescription: String = label
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Surface(
            color = containerColor,
            shape = CircleShape,
            modifier = Modifier
                .size(buttonSize)
                .clip(CircleShape)
                .clickable(onClick = onClick)
                .testTag(testTag)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = contentColor,
                    modifier = Modifier.size(if (buttonSize >= 64.dp) 30.dp else 24.dp)
                )
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = labelColor,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            softWrap = false
        )
    }
}

/** Volume slider and voice boost, shared by random and friend calls. */
@Composable
internal fun CallAudioPanel(
    volume: Float,
    onVolumeChange: (Float) -> Unit,
    voiceBoostEnabled: Boolean,
    onToggleVoiceBoost: (Boolean) -> Unit,
    volumeTestTag: String,
    voiceBoostTestTag: String,
    modifier: Modifier = Modifier,
    minVolume: Float = 0f,
    containerColor: Color = VdaaSurface
) {
    val muted = volume <= 0.005f
    Surface(color = containerColor, shape = VdaaCorners.large, modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(vertical = 4.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = when {
                        muted -> Icons.AutoMirrored.Rounded.VolumeOff
                        volume < 0.4f -> Icons.AutoMirrored.Rounded.VolumeDown
                        else -> Icons.AutoMirrored.Rounded.VolumeUp
                    },
                    contentDescription = "Call volume",
                    tint = if (muted) VdaaError else VdaaTextPrimary,
                    modifier = Modifier.size(22.dp)
                )
                Slider(
                    value = volume,
                    onValueChange = onVolumeChange,
                    valueRange = minVolume..1f,
                    colors = SliderDefaults.colors(
                        thumbColor = VdaaAccent,
                        activeTrackColor = VdaaAccent,
                        inactiveTrackColor = VdaaSurfaceHighest
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag(volumeTestTag)
                )
                Text(
                    text = if (muted) "Muted" else "${(volume * 100).roundToInt()}%",
                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                    color = if (muted) VdaaError else VdaaTextPrimary
                )
            }
            SettingsSwitchRow(
                icon = Icons.Rounded.RecordVoiceOver,
                title = "Voice boost",
                checked = voiceBoostEnabled,
                onCheckedChange = onToggleVoiceBoost,
                testTag = voiceBoostTestTag
            )
        }
    }
}
