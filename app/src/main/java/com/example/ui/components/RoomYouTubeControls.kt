package com.example.ui.components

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
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.VdaaAccent
import com.example.ui.theme.VdaaCorners
import com.example.ui.theme.VdaaError
import com.example.ui.theme.VdaaOnAccent
import com.example.ui.theme.VdaaSurfaceElevated
import com.example.ui.theme.VdaaTextMuted
import com.example.ui.theme.VdaaTextPrimary
import com.example.ui.theme.VdaaTextSecondary

/** Slim slider with a small round thumb, used for the timeline and the song volume. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SongSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    active: Boolean,
    contentDescription: String,
    trackColor: Color,
    modifier: Modifier = Modifier,
    onValueChangeFinished: (() -> Unit)? = null
) {
    val color = if (active) VdaaAccent else VdaaTextMuted
    Slider(
        value = value,
        onValueChange = onValueChange,
        onValueChangeFinished = onValueChangeFinished,
        valueRange = valueRange,
        thumb = {
            Box(
                modifier = Modifier
                    .size(16.dp)
                    .background(color, CircleShape)
            )
        },
        track = { state ->
            SliderDefaults.Track(
                sliderState = state,
                colors = SliderDefaults.colors(activeTrackColor = color, inactiveTrackColor = trackColor),
                drawStopIndicator = null,
                thumbTrackGapSize = 0.dp,
                modifier = Modifier.height(4.dp)
            )
        },
        modifier = modifier.semantics { this.contentDescription = contentDescription }
    )
}

@Composable
private fun SongIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    testTag: String,
    tint: Color = VdaaTextPrimary,
    size: Dp = 48.dp,
    iconSize: Dp = 24.dp
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .size(size)
            .testTag(testTag)
    ) {
        Icon(imageVector = icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(iconSize))
    }
}

@Composable
private fun SongMuteButton(
    localMuted: Boolean,
    onClick: () -> Unit,
    testTag: String,
    size: Dp = 48.dp
) {
    SongIconButton(
        icon = if (localMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
        contentDescription = if (localMuted) "Unmute the song for me" else "Mute the song for me",
        onClick = onClick,
        testTag = testTag,
        tint = if (localMuted) VdaaError else VdaaTextPrimary,
        size = size
    )
}

@Composable
private fun SongPlayButton(playing: Boolean, onClick: () -> Unit, testTag: String, size: Dp) {
    Surface(
        onClick = onClick,
        color = VdaaAccent,
        contentColor = VdaaOnAccent,
        shape = CircleShape,
        modifier = Modifier
            .size(size)
            .testTag(testTag)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = if (playing) "Pause for the room" else "Play for the room",
                modifier = Modifier.size(size * 0.56f)
            )
        }
    }
}

/** Shown when music is turned on for the room but nothing is playing. */
@Composable
internal fun YouTubeEmptyStage(
    canControlYouTube: Boolean,
    isOwnerOrRoomAdmin: Boolean,
    compact: Boolean,
    onOpenPicker: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = if (compact) 6.dp else 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (!compact) {
            Surface(color = VdaaSurfaceElevated, shape = VdaaCorners.medium, modifier = Modifier.size(48.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.SmartDisplay,
                        contentDescription = null,
                        tint = VdaaAccent,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Nothing is playing",
                style = MaterialTheme.typography.titleSmall,
                color = VdaaTextPrimary,
                maxLines = 1
            )
            Text(
                text = when {
                    canControlYouTube -> "Pick a song or video for everyone"
                    isOwnerOrRoomAdmin -> "Take seat 1 to play something"
                    else -> "Suggest a song to the host"
                },
                style = MaterialTheme.typography.bodySmall,
                color = VdaaTextSecondary,
                maxLines = 2
            )
        }
        Button(
            onClick = onOpenPicker,
            shape = VdaaCorners.pill,
            colors = ButtonDefaults.buttonColors(containerColor = VdaaAccent, contentColor = VdaaOnAccent),
            contentPadding = PaddingValues(horizontal = 18.dp),
            modifier = Modifier
                .height(40.dp)
                .testTag("youtube_open_picker_btn")
        ) {
            Text(
                text = if (canControlYouTube) "Choose" else "Suggest",
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1
            )
        }
    }
}

/** Shown under the video when YouTube refuses to play it here. */
@Composable
internal fun YouTubeErrorRow(canControlYouTube: Boolean, onOpenPicker: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 14.dp, end = 8.dp, top = 8.dp)
            .testTag("room_youtube_embed_error_overlay"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "This video can't play here",
                style = MaterialTheme.typography.titleSmall,
                color = VdaaTextPrimary
            )
            Text(
                text = if (canControlYouTube) {
                    "Choose another upload of the same song."
                } else {
                    "The host on seat 1 can choose another one."
                },
                style = MaterialTheme.typography.bodySmall,
                color = VdaaTextSecondary
            )
        }
        if (canControlYouTube) {
            Button(
                onClick = onOpenPicker,
                shape = VdaaCorners.pill,
                colors = ButtonDefaults.buttonColors(containerColor = VdaaAccent, contentColor = VdaaOnAccent),
                contentPadding = PaddingValues(horizontal = 18.dp),
                modifier = Modifier.testTag("youtube_try_another_version_btn")
            ) {
                Text(text = "Choose", style = MaterialTheme.typography.labelLarge, maxLines = 1)
            }
        }
    }
}

/** One line of controls right below the video. YouTube does not allow anything on top of its player. */
@Composable
internal fun YouTubeControlRow(
    title: String,
    status: String,
    playing: Boolean,
    canControlYouTube: Boolean,
    shownSeconds: Long,
    timelineSeconds: Long,
    durationSeconds: Long,
    localMuted: Boolean,
    localVolume: Float,
    boostEnabled: Boolean,
    queuedCount: Int,
    onOpenPicker: () -> Unit,
    onToggleBoost: () -> Unit,
    onRestartVideo: () -> Unit,
    onStopVideo: () -> Unit,
    onHide: () -> Unit,
    onTogglePlayback: () -> Unit,
    onRewind: () -> Unit,
    onForward: () -> Unit,
    onPlayNext: () -> Unit,
    onScrub: (Float) -> Unit,
    onScrubFinished: () -> Unit,
    onToggleLocalMute: () -> Unit,
    onVolumeChange: (Float) -> Unit
) {
    var volumeOpen by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .padding(start = if (canControlYouTube || volumeOpen) 6.dp else 14.dp, end = 2.dp)
            .testTag("youtube_control_row"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (volumeOpen) {
            SongMuteButton(localMuted, onToggleLocalMute, "youtube_local_mute_btn")
            SongSlider(
                value = if (localMuted) 0f else localVolume.coerceIn(0f, 1f),
                onValueChange = onVolumeChange,
                valueRange = 0f..1f,
                active = !localMuted,
                contentDescription = "Song volume, only for you",
                trackColor = VdaaSurfaceElevated,
                modifier = Modifier
                    .weight(1f)
                    .testTag("youtube_volume_slider")
            )
            SongIconButton(
                icon = Icons.Rounded.Close,
                contentDescription = "Back to the timeline",
                onClick = { volumeOpen = false },
                testTag = "youtube_volume_close_btn",
                iconSize = 20.dp
            )
            return@Row
        }
        if (canControlYouTube) {
            SongPlayButton(playing = playing, onClick = onTogglePlayback, testTag = "youtube_play_pause_btn", size = 44.dp)
            if (queuedCount > 0) {
                SongIconButton(
                    icon = Icons.Rounded.SkipNext,
                    contentDescription = "Play next song, $queuedCount in queue",
                    onClick = onPlayNext,
                    testTag = "youtube_skip_next_btn",
                    size = 44.dp
                )
            } else {
                Spacer(modifier = Modifier.size(10.dp))
            }
        }
        YouTubeTimeline(
            title = title,
            shownSeconds = shownSeconds,
            timelineSeconds = timelineSeconds,
            durationSeconds = durationSeconds,
            canSeek = canControlYouTube,
            onScrub = onScrub,
            onScrubFinished = onScrubFinished,
            modifier = Modifier.weight(1f)
        )
        SongIconButton(
            icon = if (localMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
            contentDescription = if (localMuted) "Song is muted for you. Change volume" else "Song volume",
            onClick = { volumeOpen = true },
            testTag = "youtube_volume_toggle_btn",
            tint = if (localMuted) VdaaError else VdaaTextPrimary,
            size = 44.dp
        )
        SongIconButton(
            icon = Icons.AutoMirrored.Rounded.QueueMusic,
            contentDescription = if (canControlYouTube) "Change the song or open the queue" else "Suggest a song",
            onClick = onOpenPicker,
            testTag = if (canControlYouTube) "youtube_change_video_btn" else "youtube_suggest_song_btn",
            size = 44.dp
        )
        Box {
            SongIconButton(
                icon = Icons.Rounded.MoreVert,
                contentDescription = "More video options",
                onClick = { menuOpen = true },
                testTag = "youtube_more_btn",
                size = 44.dp
            )
            DropdownMenu(
                expanded = menuOpen,
                onDismissRequest = { menuOpen = false },
                containerColor = VdaaSurfaceElevated,
                shape = VdaaCorners.medium
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 260.dp)
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = title.ifBlank { "YouTube video" },
                        style = MaterialTheme.typography.titleSmall,
                        color = VdaaTextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = status,
                        style = MaterialTheme.typography.bodySmall,
                        color = VdaaTextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                val close: (() -> Unit) -> () -> Unit = { action ->
                    {
                        menuOpen = false
                        action()
                    }
                }
                SongMenuItem("Hide video and pause it for me", Icons.Rounded.KeyboardArrowUp, "youtube_collapse_mini_btn", close(onHide))
                SongMenuItem("Louder song", Icons.Rounded.GraphicEq, "youtube_boost_toggle", onToggleBoost, checked = boostEnabled)
                if (canControlYouTube) {
                    // These two stay open, so they can be tapped again.
                    SongMenuItem("Back 10 seconds", Icons.Rounded.Replay10, "youtube_rewind_10s_btn", onRewind)
                    SongMenuItem("Forward 10 seconds", Icons.Rounded.Forward10, "youtube_forward_10s_btn", onForward)
                    SongMenuItem("Start again", Icons.Rounded.Replay, "youtube_restart_btn", close(onRestartVideo))
                    SongMenuItem("Stop for everyone", Icons.Rounded.Stop, "youtube_stop_btn", close(onStopVideo), color = VdaaError)
                }
            }
        }
    }
}

@Composable
private fun SongMenuItem(
    label: String,
    icon: ImageVector,
    testTag: String,
    onClick: () -> Unit,
    checked: Boolean = false,
    color: Color = VdaaTextPrimary
) {
    DropdownMenuItem(
        text = { Text(label, color = color) },
        leadingIcon = { Icon(icon, contentDescription = null, tint = color) },
        trailingIcon = { if (checked) Icon(Icons.Rounded.Check, contentDescription = "On", tint = VdaaAccent) },
        onClick = onClick,
        modifier = Modifier.testTag(testTag)
    )
}

private fun progressOf(position: Long, duration: Long): Float =
    if (duration > 0L) (position.toFloat() / duration).coerceIn(0f, 1f) else 0f

@Composable
private fun YouTubeTimeline(
    title: String,
    shownSeconds: Long,
    timelineSeconds: Long,
    durationSeconds: Long,
    canSeek: Boolean,
    onScrub: (Float) -> Unit,
    onScrubFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .height(56.dp)
            .testTag("youtube_timeline_seek_bar")
    ) {
        Text(
            text = formatYouTubeTimestamp(shownSeconds) + " · " + title.ifBlank { "YouTube video" },
            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
            color = VdaaTextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(top = 9.dp)
        )
        if (canSeek) {
            SongSlider(
                value = shownSeconds.toFloat(),
                onValueChange = onScrub,
                onValueChangeFinished = onScrubFinished,
                valueRange = 0f..timelineSeconds.toFloat().coerceAtLeast(1f),
                active = true,
                contentDescription = "Video position",
                trackColor = VdaaSurfaceElevated,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(34.dp)
                    .testTag("youtube_seek_slider")
            )
        } else {
            LinearProgressIndicator(
                progress = { progressOf(shownSeconds, durationSeconds) },
                color = VdaaAccent,
                trackColor = VdaaSurfaceElevated,
                gapSize = 0.dp,
                drawStopIndicator = {},
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 15.dp)
                    .fillMaxWidth()
                    .height(4.dp)
                    .testTag("youtube_readonly_progress_bar")
            )
        }
    }
}

/** Stands in for a hidden video. The song does not play on this phone until the video is shown again. */
@Composable
internal fun YouTubeMiniBar(
    title: String,
    playing: Boolean,
    canControlYouTube: Boolean,
    queuedCount: Int,
    onTogglePlayback: () -> Unit,
    onPlayNextQueued: (() -> Unit)?,
    onExpand: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClickLabel = "Show the video", onClick = onExpand)
            .testTag("youtube_mini_music_bar")
            .height(56.dp)
            .padding(start = 12.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(color = VdaaSurfaceElevated, shape = VdaaCorners.small, modifier = Modifier.size(36.dp)) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.MusicNote,
                    contentDescription = null,
                    tint = VdaaAccent,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 12.dp, end = 4.dp)
        ) {
            Text(
                text = title.ifBlank { "YouTube video" },
                style = MaterialTheme.typography.titleSmall,
                color = VdaaTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = when {
                    !playing -> "Paused for everyone"
                    canControlYouTube -> "Paused for you, others still hear it"
                    else -> "Paused for you. Tap to watch"
                },
                style = MaterialTheme.typography.bodySmall,
                color = VdaaTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (canControlYouTube) {
            SongIconButton(
                icon = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = if (playing) "Pause for the room" else "Play for the room",
                onClick = onTogglePlayback,
                testTag = "youtube_mini_play_pause_btn",
                tint = VdaaAccent,
                size = 44.dp,
                iconSize = 28.dp
            )
            if (queuedCount > 0 && onPlayNextQueued != null) {
                SongIconButton(
                    icon = Icons.Rounded.SkipNext,
                    contentDescription = "Play next song, $queuedCount in queue",
                    onClick = onPlayNextQueued,
                    testTag = "youtube_mini_skip_next_btn",
                    size = 44.dp
                )
            }
        }
        SongIconButton(
            icon = Icons.Rounded.KeyboardArrowDown,
            contentDescription = "Show the video",
            onClick = onExpand,
            testTag = "youtube_mini_expand_btn",
            tint = VdaaTextSecondary,
            size = 44.dp
        )
    }
}

/** Sits beside the smaller video while someone is typing. */
@Composable
internal fun YouTubeTypingControls(
    title: String,
    playing: Boolean,
    canControlYouTube: Boolean,
    localMuted: Boolean,
    onTogglePlayback: () -> Unit,
    onToggleLocalMute: () -> Unit,
    onHide: () -> Unit,
    buttonSize: Dp,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .padding(top = 14.dp, bottom = 8.dp)
            .testTag("youtube_live_keyboard_mini_bar")
    ) {
        Text(
            text = title.ifBlank { "YouTube video" },
            style = MaterialTheme.typography.titleSmall,
            color = VdaaTextPrimary,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 12.dp)
        )
        Text(
            text = if (playing) "Playing" else "Paused",
            style = MaterialTheme.typography.bodySmall,
            color = VdaaTextSecondary,
            modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 4.dp)
        )
        Spacer(modifier = Modifier.weight(1f))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            if (canControlYouTube) {
                SongIconButton(
                    icon = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (playing) "Pause for the room" else "Play for the room",
                    onClick = onTogglePlayback,
                    testTag = "youtube_live_mini_play_pause_btn",
                    tint = VdaaAccent,
                    size = buttonSize
                )
            }
            SongMuteButton(localMuted, onToggleLocalMute, "youtube_live_mini_mute_btn", size = buttonSize)
            SongIconButton(
                icon = Icons.Rounded.KeyboardArrowUp,
                contentDescription = "Hide video and pause it for me",
                onClick = onHide,
                testTag = "youtube_live_mini_toggle_btn",
                tint = VdaaTextSecondary,
                size = buttonSize
            )
        }
    }
}

internal fun formatYouTubeTimestamp(totalSeconds: Long): String {
    val safe = totalSeconds.coerceAtLeast(0L)
    val hours = safe / 3600L
    val minutes = (safe % 3600L) / 60L
    val seconds = safe % 60L
    return if (hours > 0L) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%d:%02d".format(minutes, seconds)
    }
}
