package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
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
import com.example.ui.theme.VdaaInkDeep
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
    size: Dp = 48.dp,
    onVideo: Boolean = false
) {
    SongIconButton(
        icon = if (localMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
        contentDescription = if (localMuted) "Unmute the song for me" else "Mute the song for me",
        onClick = onClick,
        testTag = testTag,
        tint = when {
            onVideo -> Color.White
            localMuted -> VdaaError
            else -> VdaaTextPrimary
        },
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

/**
 * Player controls drawn on top of the video, so they take no extra space in the room. Tapping the
 * video shows or hides them.
 */
@Composable
internal fun YouTubePlayerOverlay(
    shown: Boolean,
    onlyTopRow: Boolean,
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
    volumeOpen: Boolean,
    menuOpen: Boolean,
    queuedCount: Int,
    onTap: () -> Unit,
    onVolumeOpenChange: (Boolean) -> Unit,
    onMenuOpenChange: (Boolean) -> Unit,
    onOpenPicker: () -> Unit,
    onToggleBoost: () -> Unit,
    onRestartVideo: () -> Unit,
    onStopVideo: () -> Unit,
    onCollapse: () -> Unit,
    onTogglePlayback: () -> Unit,
    onRewind: () -> Unit,
    onForward: () -> Unit,
    onPlayNext: () -> Unit,
    onScrub: (Float) -> Unit,
    onScrubFinished: () -> Unit,
    onToggleLocalMute: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    onControlUsed: () -> Unit,
    modifier: Modifier = Modifier
) {
    fun used(action: () -> Unit): () -> Unit = {
        onControlUsed()
        action()
    }
    Box(modifier = modifier) {
        if (!onlyTopRow) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clickable(
                        interactionSource = null,
                        indication = null,
                        onClickLabel = if (shown) "Hide player controls" else "Show player controls",
                        onClick = onTap
                    )
                    .testTag("youtube_video_tap_area")
            )
        }
        AnimatedVisibility(
            visible = shown,
            enter = fadeIn(tween(120)),
            exit = fadeOut(tween(220)),
            modifier = Modifier.matchParentSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (onlyTopRow) Modifier else Modifier.background(controlsScrim))
            ) {
                OverlayTopRow(
                    title = title,
                    status = status,
                    canControlYouTube = canControlYouTube,
                    boostEnabled = boostEnabled,
                    menuOpen = menuOpen,
                    onMenuOpenChange = onMenuOpenChange,
                    onOpenPicker = used(onOpenPicker),
                    onToggleBoost = onToggleBoost,
                    onRestartVideo = onRestartVideo,
                    onStopVideo = onStopVideo,
                    onCollapse = onCollapse,
                    modifier = Modifier.align(Alignment.TopCenter)
                )
                if (!onlyTopRow) {
                    if (canControlYouTube) {
                        OverlayPlaybackRow(
                            playing = playing,
                            queuedCount = queuedCount,
                            onTogglePlayback = used(onTogglePlayback),
                            onRewind = used(onRewind),
                            onForward = used(onForward),
                            onPlayNext = used(onPlayNext),
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(48.dp)
                            .padding(start = 2.dp, end = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (volumeOpen) {
                            SongMuteButton(localMuted, used(onToggleLocalMute), "youtube_local_mute_btn", onVideo = true)
                            SongSlider(
                                value = if (localMuted) 0f else localVolume.coerceIn(0f, 1f),
                                onValueChange = {
                                    onControlUsed()
                                    onVolumeChange(it)
                                },
                                valueRange = 0f..1f,
                                active = !localMuted,
                                contentDescription = "Song volume, only for you",
                                trackColor = trackOnVideo,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("youtube_volume_slider")
                            )
                            SongIconButton(
                                icon = Icons.Rounded.Close,
                                contentDescription = "Back to the timeline",
                                onClick = used { onVolumeOpenChange(false) },
                                testTag = "youtube_volume_close_btn",
                                tint = Color.White,
                                size = 44.dp,
                                iconSize = 20.dp
                            )
                        } else {
                            SongIconButton(
                                icon = if (localMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                                contentDescription = if (localMuted) "Song is muted for you. Change volume" else "Song volume",
                                onClick = used { onVolumeOpenChange(true) },
                                testTag = "youtube_volume_toggle_btn",
                                tint = Color.White
                            )
                            YouTubeTimeline(
                                shownSeconds = shownSeconds,
                                timelineSeconds = timelineSeconds,
                                durationSeconds = durationSeconds,
                                canSeek = canControlYouTube,
                                onScrub = onScrub,
                                onScrubFinished = used(onScrubFinished)
                            )
                        }
                    }
                }
            }
        }
        if (!shown) {
            LinearProgressIndicator(
                progress = { progressOf(shownSeconds, durationSeconds) },
                color = VdaaAccent,
                trackColor = Color.Transparent,
                gapSize = 0.dp,
                drawStopIndicator = {},
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(3.dp)
            )
        }
    }
}

private val trackOnVideo = Color.White.copy(alpha = 0.32f)

/** Dark at the top and bottom where the text sits, lighter in the middle so the video stays visible. */
private val controlsScrim = Brush.verticalGradient(
    0f to VdaaInkDeep.copy(alpha = 0.78f),
    0.45f to VdaaInkDeep.copy(alpha = 0.42f),
    1f to VdaaInkDeep.copy(alpha = 0.82f)
)

private fun progressOf(position: Long, duration: Long): Float =
    if (duration > 0L) (position.toFloat() / duration).coerceIn(0f, 1f) else 0f

@Composable
private fun OverlayTopRow(
    title: String,
    status: String,
    canControlYouTube: Boolean,
    boostEnabled: Boolean,
    menuOpen: Boolean,
    onMenuOpenChange: (Boolean) -> Unit,
    onOpenPicker: () -> Unit,
    onToggleBoost: () -> Unit,
    onRestartVideo: () -> Unit,
    onStopVideo: () -> Unit,
    onCollapse: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 14.dp, end = 2.dp, top = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title.ifBlank { "YouTube video" },
                style = MaterialTheme.typography.titleSmall,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = status,
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.78f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        SongIconButton(
            icon = Icons.AutoMirrored.Rounded.QueueMusic,
            contentDescription = if (canControlYouTube) "Change the song or open the queue" else "Suggest a song",
            onClick = onOpenPicker,
            testTag = if (canControlYouTube) "youtube_change_video_btn" else "youtube_suggest_song_btn",
            tint = Color.White,
            size = 44.dp
        )
        Box {
            SongIconButton(
                icon = Icons.Rounded.MoreVert,
                contentDescription = "More video options",
                onClick = { onMenuOpenChange(true) },
                testTag = "youtube_more_btn",
                tint = Color.White,
                size = 44.dp
            )
            DropdownMenu(
                expanded = menuOpen,
                onDismissRequest = { onMenuOpenChange(false) },
                containerColor = VdaaSurfaceElevated,
                shape = VdaaCorners.medium
            ) {
                DropdownMenuItem(
                    text = { Text("Louder song", color = VdaaTextPrimary) },
                    leadingIcon = { Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = VdaaTextPrimary) },
                    trailingIcon = {
                        if (boostEnabled) Icon(Icons.Rounded.Check, contentDescription = "On", tint = VdaaAccent)
                    },
                    onClick = onToggleBoost,
                    modifier = Modifier.testTag("youtube_boost_toggle")
                )
                if (canControlYouTube) {
                    DropdownMenuItem(
                        text = { Text("Start again", color = VdaaTextPrimary) },
                        leadingIcon = { Icon(Icons.Rounded.Replay, contentDescription = null, tint = VdaaTextPrimary) },
                        onClick = {
                            onMenuOpenChange(false)
                            onRestartVideo()
                        },
                        modifier = Modifier.testTag("youtube_restart_btn")
                    )
                    DropdownMenuItem(
                        text = { Text("Stop for everyone", color = VdaaError) },
                        leadingIcon = { Icon(Icons.Rounded.Stop, contentDescription = null, tint = VdaaError) },
                        onClick = {
                            onMenuOpenChange(false)
                            onStopVideo()
                        },
                        modifier = Modifier.testTag("youtube_stop_btn")
                    )
                }
            }
        }
        SongIconButton(
            icon = Icons.Rounded.KeyboardArrowUp,
            contentDescription = "Hide the video and keep the sound",
            onClick = onCollapse,
            testTag = "youtube_collapse_mini_btn",
            tint = Color.White,
            size = 44.dp
        )
    }
}

/** Playback for the whole room, only for the owner or an admin on seat 1. */
@Composable
private fun OverlayPlaybackRow(
    playing: Boolean,
    queuedCount: Int,
    onTogglePlayback: () -> Unit,
    onRewind: () -> Unit,
    onForward: () -> Unit,
    onPlayNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Same width as the "next" button, so play stays in the middle.
        if (queuedCount > 0) Spacer(modifier = Modifier.size(48.dp))
        SongIconButton(
            Icons.Rounded.Replay10, "Back 10 seconds", onRewind, "youtube_rewind_10s_btn",
            tint = Color.White, iconSize = 28.dp
        )
        SongPlayButton(playing = playing, onClick = onTogglePlayback, testTag = "youtube_play_pause_btn", size = 52.dp)
        SongIconButton(
            Icons.Rounded.Forward10, "Forward 10 seconds", onForward, "youtube_forward_10s_btn",
            tint = Color.White, iconSize = 28.dp
        )
        if (queuedCount > 0) {
            SongIconButton(
                icon = Icons.Rounded.SkipNext,
                contentDescription = "Play next song, $queuedCount in queue",
                onClick = onPlayNext,
                testTag = "youtube_skip_next_btn",
                tint = Color.White,
                iconSize = 28.dp
            )
        }
    }
}

@Composable
private fun YouTubeTimeline(
    shownSeconds: Long,
    timelineSeconds: Long,
    durationSeconds: Long,
    canSeek: Boolean,
    onScrub: (Float) -> Unit,
    onScrubFinished: () -> Unit
) {
    val timeStyle = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("youtube_timeline_seek_bar"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(formatYouTubeTimestamp(shownSeconds), style = timeStyle, color = Color.White, maxLines = 1)
        if (canSeek) {
            SongSlider(
                value = shownSeconds.toFloat(),
                onValueChange = onScrub,
                onValueChangeFinished = onScrubFinished,
                valueRange = 0f..timelineSeconds.toFloat().coerceAtLeast(1f),
                active = true,
                contentDescription = "Video position",
                trackColor = trackOnVideo,
                modifier = Modifier
                    .weight(1f)
                    .testTag("youtube_seek_slider")
            )
        } else {
            LinearProgressIndicator(
                progress = { progressOf(shownSeconds, durationSeconds) },
                color = VdaaAccent,
                trackColor = trackOnVideo,
                gapSize = 0.dp,
                drawStopIndicator = {},
                modifier = Modifier
                    .weight(1f)
                    .height(4.dp)
                    .testTag("youtube_readonly_progress_bar")
            )
        }
        Text(
            text = if (durationSeconds > 0L) formatYouTubeTimestamp(durationSeconds) else "--:--",
            style = timeStyle,
            color = Color.White,
            maxLines = 1
        )
    }
}

/** One line that stays when the video is hidden. The sound keeps playing. */
@Composable
internal fun YouTubeMiniBar(
    title: String,
    playing: Boolean,
    positionSeconds: Long,
    durationSeconds: Long,
    canControlYouTube: Boolean,
    localMuted: Boolean,
    queuedCount: Int,
    onTogglePlayback: () -> Unit,
    onPlayNextQueued: (() -> Unit)?,
    onToggleLocalMute: () -> Unit,
    onExpand: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClickLabel = "Show the video", onClick = onExpand)
            .testTag("youtube_mini_music_bar")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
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
                    text = if (playing) "Playing · ${formatYouTubeTimestamp(positionSeconds)}" else "Paused",
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = VdaaTextSecondary,
                    maxLines = 1
                )
            }
            SongMuteButton(localMuted, onToggleLocalMute, "youtube_mini_mute_btn", size = 44.dp)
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
        LinearProgressIndicator(
            progress = { progressOf(positionSeconds, durationSeconds) },
            color = VdaaAccent,
            trackColor = Color.Transparent,
            gapSize = 0.dp,
            drawStopIndicator = {},
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp)
        )
    }
}

/** Sits beside the small video while someone is typing. */
@Composable
internal fun YouTubeKeyboardMiniControls(
    title: String,
    playing: Boolean,
    canControlYouTube: Boolean,
    localMuted: Boolean,
    onTogglePlayback: () -> Unit,
    onToggleLocalMute: () -> Unit,
    onToggleCollapsed: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.testTag("youtube_live_keyboard_mini_bar"), verticalArrangement = Arrangement.Center) {
        Text(
            text = title.ifBlank { "YouTube video" },
            style = MaterialTheme.typography.titleSmall,
            color = VdaaTextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = if (playing) "Playing" else "Paused",
                style = MaterialTheme.typography.bodySmall,
                color = VdaaTextSecondary,
                modifier = Modifier.weight(1f)
            )
            if (canControlYouTube) {
                SongIconButton(
                    icon = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (playing) "Pause for the room" else "Play for the room",
                    onClick = onTogglePlayback,
                    testTag = "youtube_live_mini_play_pause_btn",
                    tint = VdaaAccent,
                    size = 44.dp
                )
            }
            SongMuteButton(localMuted, onToggleLocalMute, "youtube_live_mini_mute_btn", size = 44.dp)
            SongIconButton(
                icon = Icons.Rounded.KeyboardArrowUp,
                contentDescription = "Hide the video and keep the sound",
                onClick = onToggleCollapsed,
                testTag = "youtube_live_mini_toggle_btn",
                tint = VdaaTextSecondary,
                size = 44.dp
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
