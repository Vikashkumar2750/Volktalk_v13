package com.example.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BackHand
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.EmojiEmotions
import androidx.compose.material.icons.rounded.Headset
import androidx.compose.material.icons.rounded.HeadsetOff
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.audio.VoiceAudioEngine
import com.example.data.model.MicPrecedence
import com.example.data.model.RoomMentions
import com.example.data.model.RoomMessage
import com.example.data.model.RoomSeat
import com.example.data.model.VdaaCatalog
import com.example.data.model.VoiceRoom
import com.example.ui.components.AvatarBubble
import com.example.ui.theme.VdaaAccent
import com.example.ui.theme.VdaaAccentContainer
import com.example.ui.theme.VdaaCorners
import com.example.ui.theme.VdaaError
import com.example.ui.theme.VdaaErrorContainer
import com.example.ui.theme.VdaaGold
import com.example.ui.theme.VdaaGreen
import com.example.ui.theme.VdaaMidnight
import com.example.ui.theme.VdaaOnAccent
import com.example.ui.theme.VdaaOnError
import com.example.ui.theme.VdaaSurfaceElevated
import com.example.ui.theme.VdaaSurfaceHighest
import com.example.ui.theme.VdaaTextMuted
import com.example.ui.theme.VdaaTextPrimary
import com.example.ui.theme.VdaaTextSecondary
import kotlin.math.roundToInt

/** Round button used across the room screen. */
@Composable
private fun RoomRoundButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = VdaaTextPrimary,
    container: Color = VdaaSurfaceElevated,
    iconSize: Int = 22
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = container,
        modifier = modifier.size(44.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(iconSize.dp)
            )
        }
    }
}

/** Room name, and the eye button with how many people are here. */
@Composable
internal fun RoomHeaderBar(
    room: VoiceRoom,
    presentUsersCount: Int = room.memberCount.toInt().coerceAtLeast(1),
    isLockedOnSeat: Boolean = false,
    compactMode: Boolean = false,
    onMinimize: (() -> Unit)? = null,
    onShowPresentUsers: () -> Unit = {},
    onShowInfo: () -> Unit,
    onLeave: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = if (compactMode) 4.dp else 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (onMinimize != null) {
            RoomRoundButton(
                icon = Icons.Rounded.KeyboardArrowDown,
                contentDescription = "Minimize room and keep listening",
                onClick = onMinimize,
                modifier = Modifier.testTag("minimize_room_button")
            )
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .clip(VdaaCorners.small)
                .clickable(onClickLabel = "Room info", onClick = onShowInfo)
                .padding(horizontal = 4.dp, vertical = 2.dp)
        ) {
            Text(
                text = room.title,
                style = MaterialTheme.typography.titleMedium,
                color = VdaaTextPrimary,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!compactMode) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    val lockLabel = when (room.effectiveLockMode) {
                        VoiceRoom.LOCK_MODE_OPEN -> null
                        VoiceRoom.LOCK_MODE_FULL -> "Locked"
                        else -> "Members only"
                    }
                    if (lockLabel != null) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = lockLabel,
                            tint = VdaaGold,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                    Text(
                        text = "ID ${room.roomCode}",
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = VdaaTextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("room_header_room_id_badge")
                    )
                }
            }
        }
        Surface(
            onClick = onShowPresentUsers,
            shape = VdaaCorners.pill,
            color = VdaaSurfaceElevated,
            contentColor = VdaaTextPrimary,
            modifier = Modifier.testTag("room_eye_users_btn")
        ) {
            Row(
                modifier = Modifier
                    .height(44.dp)
                    .padding(horizontal = 12.dp)
                    .semantics(mergeDescendants = true) {
                        contentDescription = "$presentUsersCount people in the room. See everyone"
                    },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Visibility,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "$presentUsersCount",
                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
        if (!compactMode) {
            RoomRoundButton(
                icon = Icons.Rounded.MoreHoriz,
                contentDescription = "Room info and settings",
                onClick = onShowInfo,
                modifier = Modifier.testTag("room_info_button")
            )
        }
        RoomRoundButton(
            icon = if (isLockedOnSeat) Icons.Rounded.Lock else Icons.AutoMirrored.Rounded.ExitToApp,
            contentDescription = if (isLockedOnSeat) "Locked on seat cannot leave" else stringResource(id = R.string.cd_leave_room),
            onClick = onLeave,
            tint = if (isLockedOnSeat) VdaaGold else VdaaAccent,
            modifier = Modifier.testTag("leave_room_button")
        )
    }
}

internal fun orderSeatsActiveFirst(seats: List<RoomSeat>): List<RoomSeat> {
    val seatMap = seats.associateBy { it.seatNumber.toInt() }
    val allTen = (1..10).map { num ->
        seatMap[num] ?: RoomSeat(seatNumber = num.toLong())
    }
    return allTen.sortedWith(
        compareByDescending<RoomSeat> { it.occupied }.thenBy { it.seatNumber }
    )
}

private const val REMOTE_SPEAKER_LEVEL = 0.55f

@Composable
internal fun TenSpeakerStage(
    seats: List<RoomSeat>,
    currentUserId: String,
    myMicLevel: Float,
    onSeatClick: (RoomSeat) -> Unit,
    compactMode: Boolean = false,
    keyboardCompactStrip: Boolean = false,
    remoteSpeakingUids: Set<String> = emptySet(),
    isCollapsed: Boolean = false,
    onToggleCollapsed: (() -> Unit)? = null
) {
    val seatMap = seats.associateBy { it.seatNumber.toInt() }
    val allTen = (1..10).map { num -> seatMap[num] ?: RoomSeat(seatNumber = num.toLong()) }
    val occupiedSeats = allTen.filter { it.occupied }

    /** How loud this seat is right now; null when it is silent, muted or empty. */
    fun speakingLevel(seat: RoomSeat): Float? = when {
        !seat.canSpeak -> null
        seat.occupantId == currentUserId -> myMicLevel.takeIf { VoiceAudioEngine.isVoiceActive(it) }
        seat.occupantId in remoteSpeakingUids -> REMOTE_SPEAKER_LEVEL
        else -> null
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .animateContentSize(animationSpec = tween(durationMillis = 200))
            .testTag("ten_speaker_stage"),
        verticalArrangement = Arrangement.spacedBy(if (compactMode) 2.dp else 8.dp)
    ) {
        if (keyboardCompactStrip) {
            val orderedActiveFirst = remember(seats) { orderSeatsActiveFirst(seats) }
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("room_keyboard_seat_strip"),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items(orderedActiveFirst, key = { it.seatNumber }) { seat ->
                    SpeakerSeatNode(
                        seat = seat,
                        isMe = seat.occupantId == currentUserId,
                        speakingLevel = speakingLevel(seat),
                        compactMode = true,
                        onClick = { onSeatClick(seat) },
                        modifier = Modifier.width(66.dp)
                    )
                }
            }
        } else if (!isCollapsed) {
            allTen.chunked(5).forEach { rowSeats ->
                Row(modifier = Modifier.fillMaxWidth()) {
                    rowSeats.forEach { seat ->
                        SpeakerSeatNode(
                            seat = seat,
                            isMe = seat.occupantId == currentUserId,
                            speakingLevel = speakingLevel(seat),
                            compactMode = compactMode,
                            onClick = { onSeatClick(seat) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
        if (onToggleCollapsed != null && !keyboardCompactStrip) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 40.dp)
                    .clip(VdaaCorners.medium)
                    .clickable(onClick = onToggleCollapsed)
                    .padding(horizontal = 8.dp)
                    .testTag("room_stage_collapse_btn"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isCollapsed) {
                    occupiedSeats.take(5).forEach { seat ->
                        val level = speakingLevel(seat)
                        AvatarBubble(
                            name = seat.occupantName,
                            size = 28.dp,
                            isSpeaking = level != null,
                            audioLevel = level ?: 0f,
                            isPremium = seat.occupantPremium,
                            speakingColor = VdaaGreen
                        )
                    }
                }
                Text(
                    text = if (occupiedSeats.isEmpty()) "10 open seats" else "${occupiedSeats.size} of 10 on stage",
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = VdaaTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = if (isCollapsed) 6.dp else 0.dp)
                )
                Icon(
                    imageVector = if (isCollapsed) Icons.Rounded.KeyboardArrowDown else Icons.Rounded.KeyboardArrowUp,
                    contentDescription = if (isCollapsed) "Show all seats" else "Hide seats",
                    tint = VdaaTextSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun SpeakerSeatNode(
    seat: RoomSeat,
    isMe: Boolean,
    speakingLevel: Float?,
    compactMode: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isSpeaking = speakingLevel != null
    val avatarSize = if (compactMode) 34.dp else 50.dp
    val badgeSize = if (compactMode) 16.dp else 20.dp

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(VdaaCorners.medium)
            .clickable(onClick = onClick)
            .padding(vertical = 2.dp)
            .testTag("speaker_seat_${seat.seatNumber}")
    ) {
        Box(modifier = Modifier.size(avatarSize + 10.dp), contentAlignment = Alignment.Center) {
            if (seat.occupied) {
                AvatarBubble(
                    name = seat.occupantName,
                    size = avatarSize,
                    isSpeaking = isSpeaking,
                    audioLevel = speakingLevel ?: 0f,
                    isPremium = seat.occupantPremium,
                    speakingColor = VdaaGreen
                )
                if (isSpeaking) {
                    Box(
                        modifier = Modifier
                            .size(1.dp)
                            .semantics { contentDescription = "Speaking" }
                            .testTag("speaker_seat_speaking_${seat.seatNumber}")
                    )
                }
                if (!seat.canSpeak) {
                    SeatBadge(
                        icon = Icons.Rounded.MicOff,
                        contentDescription = MicPrecedence.labelForPermission(seat.micPermission),
                        tint = VdaaError,
                        size = badgeSize.value.toInt(),
                        modifier = Modifier.align(Alignment.BottomEnd)
                    )
                }
                if (seat.occupantLocked) {
                    SeatBadge(
                        icon = Icons.Rounded.Lock,
                        contentDescription = "User locked on seat",
                        tint = VdaaGold,
                        size = badgeSize.value.toInt(),
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .testTag("seat_locked_badge_${seat.seatNumber}")
                    )
                }
                // Votes to remove this speaker; everyone sees the count, including the speaker.
                if (seat.voteCount > 0) {
                    Surface(
                        color = VdaaError,
                        contentColor = VdaaOnError,
                        shape = VdaaCorners.pill,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .testTag("seat_vote_badge_${seat.seatNumber}")
                    ) {
                        Text(
                            text = "${seat.voteCount}/${RoomSeat.AUTO_UNSEAT_VOTE_THRESHOLD}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 5.dp)
                        )
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .size(avatarSize)
                        .clip(CircleShape)
                        .background(VdaaSurfaceElevated),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (seat.seatLocked) Icons.Rounded.Lock else Icons.Rounded.Add,
                        contentDescription = if (seat.seatLocked) {
                            "Seat ${seat.seatNumber}, locked"
                        } else {
                            "Take seat ${seat.seatNumber}"
                        },
                        tint = if (seat.seatLocked) VdaaGold else VdaaTextSecondary,
                        modifier = Modifier.size(if (compactMode) 16.dp else 20.dp)
                    )
                }
            }
        }
        Text(
            text = when {
                seat.occupied && isMe -> "You"
                seat.occupied -> seat.occupantName
                seat.seatLocked -> "Locked"
                else -> "Open"
            },
            style = MaterialTheme.typography.labelSmall,
            color = if (seat.occupied) VdaaTextPrimary else VdaaTextSecondary,
            fontWeight = if (isSpeaking || isMe) FontWeight.Bold else FontWeight.Medium,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 2.dp)
        )
    }
}

@Composable
private fun SeatBadge(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    size: Int,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(size.dp)
            .clip(CircleShape)
            .background(VdaaMidnight),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size((size * 0.65f).dp)
        )
    }
}

/** Top of the chat sheet: things to do together on the left, sound and more on the right. */
@Composable
internal fun RoomToolsRow(
    hasActiveGame: Boolean,
    musicEnabled: Boolean,
    musicQueueCount: Int,
    waitlistCount: Int,
    deafened: Boolean,
    speakerphoneOn: Boolean,
    masterVolume: Float,
    unreadInboxCount: Int,
    onOpenGames: () -> Unit,
    onOpenMusic: () -> Unit,
    onOpenWaitlist: () -> Unit,
    onToggleDeafen: () -> Unit,
    onOpenAudioMixer: () -> Unit,
    onToggleSpeaker: () -> Unit,
    onOpenShare: () -> Unit,
    onOpenInbox: (() -> Unit)?,
    onOpenClearChat: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }
    val silent = masterVolume <= 0.005f

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 14.dp, end = 10.dp, top = 8.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        LazyRow(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (waitlistCount > 0) {
                item(key = "waitlist") {
                    RoomToolPill(
                        icon = Icons.Rounded.BackHand,
                        label = "$waitlistCount waiting",
                        highlighted = true,
                        onClick = onOpenWaitlist,
                        modifier = Modifier.testTag("room_waitlist_badge_btn")
                    )
                }
            }
            if (musicEnabled) {
                item(key = "music") {
                    RoomToolPill(
                        icon = Icons.Rounded.MusicNote,
                        label = if (musicQueueCount > 0) "Music · $musicQueueCount" else "Music",
                        onClick = onOpenMusic,
                        modifier = Modifier.testTag("room_youtube_queue_pill_btn")
                    )
                }
            }
            item(key = "games") {
                RoomToolPill(
                    icon = Icons.Rounded.Casino,
                    label = "Games",
                    highlighted = hasActiveGame,
                    onClick = onOpenGames,
                    modifier = Modifier.testTag("room_games_pill_btn")
                )
            }
        }
        IconButton(onClick = onToggleDeafen, modifier = Modifier.testTag("room_deafen_toggle")) {
            Icon(
                imageVector = if (deafened) Icons.Rounded.HeadsetOff else Icons.Rounded.Headset,
                contentDescription = if (deafened) "Hear the room again" else "Stop hearing the room",
                tint = if (deafened) VdaaError else VdaaTextSecondary
            )
        }
        IconButton(onClick = onOpenAudioMixer, modifier = Modifier.testTag("room_audio_mixer_btn")) {
            Icon(
                imageVector = when {
                    silent -> Icons.AutoMirrored.Rounded.VolumeOff
                    masterVolume < 0.45f -> Icons.AutoMirrored.Rounded.VolumeDown
                    else -> Icons.AutoMirrored.Rounded.VolumeUp
                },
                contentDescription = "Volume and sound, ${(masterVolume * 100).roundToInt()}%",
                tint = if (silent) VdaaError else VdaaTextSecondary
            )
        }
        Box {
            IconButton(onClick = { menuOpen = true }, modifier = Modifier.testTag("room_more_btn")) {
                BadgedBox(
                    badge = {
                        if (unreadInboxCount > 0) {
                            Badge(containerColor = VdaaAccent)
                        }
                    }
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreHoriz,
                        contentDescription = if (unreadInboxCount > 0) {
                            "More room actions, $unreadInboxCount new in inbox"
                        } else {
                            "More room actions"
                        },
                        tint = VdaaTextSecondary
                    )
                }
            }
            DropdownMenu(
                expanded = menuOpen,
                onDismissRequest = { menuOpen = false },
                containerColor = VdaaSurfaceHighest,
                shape = VdaaCorners.large
            ) {
                RoomMenuItem(Icons.Rounded.Share, "Share room", "room_share_btn") {
                    menuOpen = false
                    onOpenShare()
                }
                if (onOpenInbox != null) {
                    RoomMenuItem(
                        icon = Icons.Rounded.ChatBubble,
                        label = if (unreadInboxCount > 0) "Inbox ($unreadInboxCount new)" else "Inbox",
                        testTag = "room_inbox_btn"
                    ) {
                        menuOpen = false
                        onOpenInbox()
                    }
                }
                RoomMenuItem(
                    icon = if (speakerphoneOn) Icons.Rounded.Hearing else Icons.AutoMirrored.Rounded.VolumeUp,
                    label = if (speakerphoneOn) "Use earpiece" else "Use loudspeaker",
                    testTag = "room_speaker_toggle"
                ) {
                    menuOpen = false
                    onToggleSpeaker()
                }
                RoomMenuItem(Icons.Rounded.DeleteSweep, "Clear chat on this phone", "room_clear_chat_btn") {
                    menuOpen = false
                    onOpenClearChat()
                }
            }
        }
    }
}

@Composable
private fun RoomMenuItem(icon: ImageVector, label: String, testTag: String, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(text = label, style = MaterialTheme.typography.bodyLarge, color = VdaaTextPrimary) },
        leadingIcon = { Icon(imageVector = icon, contentDescription = null, tint = VdaaTextSecondary) },
        onClick = onClick,
        modifier = Modifier.testTag(testTag)
    )
}

@Composable
private fun RoomToolPill(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false
) {
    val content = if (highlighted) VdaaGold else VdaaTextPrimary
    Surface(
        onClick = onClick,
        shape = VdaaCorners.pill,
        color = if (highlighted) VdaaGold.copy(alpha = 0.16f) else VdaaSurfaceElevated,
        contentColor = content,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = 40.dp)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(17.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

/** One tap sends the emoji to the room. */
@Composable
internal fun RoomQuickReactions(onReact: (String) -> Unit) {
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        items(VdaaCatalog.quickEmojis, key = { it }) { emoji ->
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .clickable(onClickLabel = "Send $emoji") { onReact(emoji) }
            ) {
                Text(text = emoji, fontSize = 20.sp)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RoomChatBubble(
    message: RoomMessage,
    mentionsMe: Boolean = false,
    onSenderClick: (() -> Unit)? = null
) {
    when (message.messageType) {
        "system" -> Text(
            text = message.content,
            style = MaterialTheme.typography.bodySmall,
            color = VdaaTextMuted,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 2.dp)
        )

        "gift" -> Surface(
            color = VdaaGold.copy(alpha = 0.14f),
            shape = VdaaCorners.large,
            modifier = Modifier
                .fillMaxWidth()
                .then(if (onSenderClick != null) Modifier.clickable(onClick = onSenderClick) else Modifier)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.CardGiftcard,
                    contentDescription = null,
                    tint = VdaaGold,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "${message.senderName}: ${message.content}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = VdaaTextPrimary,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        else -> Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(VdaaCorners.medium)
                .then(if (mentionsMe) Modifier.background(VdaaAccentContainer).testTag("room_message_mentions_me") else Modifier)
                .then(if (onSenderClick != null) Modifier.clickable(onClick = onSenderClick) else Modifier)
                .padding(horizontal = if (mentionsMe) 6.dp else 0.dp, vertical = if (mentionsMe) 6.dp else 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AvatarBubble(name = message.senderName, size = 30.dp)
            Column(modifier = Modifier.weight(1f)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = message.senderName,
                        style = MaterialTheme.typography.labelMedium,
                        color = VdaaTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    roomRoleLabel(message.senderRole)?.let { (label, color) ->
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            color = color,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "L${message.senderLevel}",
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = VdaaTextMuted
                    )
                }
                val mentionColor = VdaaAccent
                val text = remember(message.content, mentionColor) {
                    buildAnnotatedString {
                        append(message.content)
                        RoomMentions.regex.findAll(message.content).forEach { match ->
                            addStyle(
                                SpanStyle(color = mentionColor, fontWeight = FontWeight.Bold),
                                match.range.first,
                                match.range.last + 1
                            )
                        }
                    }
                }
                Text(text = text, style = MaterialTheme.typography.bodyMedium, color = VdaaTextPrimary)
            }
        }
    }
}

/** Plain members carry no label, so the people running the room stand out. */
@Composable
private fun roomRoleLabel(role: String): Pair<String, Color>? = when (role) {
    "safety_admin" -> "BIG BOSS" to VdaaGold
    "owner" -> "Host" to VdaaAccent
    "admin" -> "Admin" to VdaaAccent
    else -> null
}

/** Message box, hand or gift, and the mic: the one large button on the screen. */
@Composable
internal fun RoomControlDock(
    mySeat: RoomSeat?,
    chatDraft: String,
    onChatDraftChange: (String) -> Unit,
    onSendChat: () -> Unit,
    onToggleMic: () -> Unit,
    onOpenGifts: () -> Unit,
    pushToTalkEnabled: Boolean = false,
    onPushToTalkPressChange: (Boolean) -> Unit = {},
    showEmojiPicker: Boolean = false,
    onToggleEmojiPicker: () -> Unit = {},
    isMyHandRaised: Boolean = false,
    onToggleRaiseHand: () -> Unit = {},
    onTakeOpenSeat: (() -> Unit)? = null,
    isMyMicSpeaking: Boolean = false,
    chatFocusRequester: FocusRequester = remember { FocusRequester() }
) {
    // When the text changes from outside, such as after picking an @name, writing continues at the end.
    var field by remember { mutableStateOf(TextFieldValue(chatDraft, TextRange(chatDraft.length))) }
    if (field.text != chatDraft) field = TextFieldValue(chatDraft, TextRange(chatDraft.length))
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedTextField(
            value = field,
            onValueChange = { next ->
                if (next.text.length <= 300) {
                    field = next
                    if (next.text != chatDraft) onChatDraftChange(next.text)
                } else if (next.text.length > chatDraft.length) {
                    onChatDraftChange(next.text.take(300))
                }
            },
            placeholder = {
                Text(
                    text = "Message or @name",
                    style = MaterialTheme.typography.bodyLarge,
                    color = VdaaTextMuted,
                    maxLines = 1
                )
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { if (chatDraft.isNotBlank()) onSendChat() }),
            shape = VdaaCorners.pill,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = VdaaSurfaceElevated,
                unfocusedContainerColor = VdaaSurfaceElevated,
                focusedBorderColor = VdaaAccent,
                unfocusedBorderColor = Color.Transparent,
                focusedTextColor = VdaaTextPrimary,
                unfocusedTextColor = VdaaTextPrimary
            ),
            leadingIcon = {
                IconButton(onClick = onToggleEmojiPicker, modifier = Modifier.testTag("room_emoji_toggle_btn")) {
                    Icon(
                        imageVector = Icons.Rounded.EmojiEmotions,
                        contentDescription = "Open full emoji picker",
                        tint = if (showEmojiPicker) VdaaAccent else VdaaTextSecondary
                    )
                }
            },
            trailingIcon = if (chatDraft.isNotBlank()) {
                {
                    IconButton(onClick = onSendChat, modifier = Modifier.testTag("room_send_chat")) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = stringResource(id = R.string.cd_send_message),
                            tint = VdaaAccent
                        )
                    }
                }
            } else {
                null
            },
            modifier = Modifier
                .weight(1f)
                .focusRequester(chatFocusRequester)
                .testTag("room_chat_input")
        )
        // While writing, the message gets this space
        if (chatDraft.isBlank()) {
            if (mySeat == null) {
                RoomRoundButton(
                    icon = Icons.Rounded.BackHand,
                    contentDescription = if (isMyHandRaised) "Lower your hand" else "Raise your hand to speak",
                    onClick = onToggleRaiseHand,
                    tint = if (isMyHandRaised) VdaaGold else VdaaTextPrimary,
                    container = if (isMyHandRaised) VdaaGold.copy(alpha = 0.2f) else VdaaSurfaceElevated,
                    iconSize = 20,
                    modifier = Modifier.testTag("room_raise_hand_btn")
                )
            }
            RoomRoundButton(
                icon = Icons.Rounded.CardGiftcard,
                contentDescription = stringResource(id = R.string.cd_gift_store),
                onClick = onOpenGifts,
                modifier = Modifier.testTag("room_gift_button")
            )
        }
        if (mySeat != null) {
            RoomMicButton(
                seat = mySeat,
                isSpeaking = isMyMicSpeaking,
                pushToTalkEnabled = pushToTalkEnabled,
                onToggleMic = onToggleMic,
                onPushToTalkPressChange = onPushToTalkPressChange
            )
        } else if (onTakeOpenSeat != null) {
            RoomRoundButton(
                icon = Icons.Rounded.Mic,
                contentDescription = "Take a seat and speak",
                onClick = onTakeOpenSeat,
                tint = VdaaOnAccent,
                container = VdaaAccent,
                iconSize = 26,
                modifier = Modifier
                    .size(56.dp)
                    .testTag("room_take_seat_btn")
            )
        }
    }
}

@Composable
private fun RoomMicButton(
    seat: RoomSeat,
    isSpeaking: Boolean,
    pushToTalkEnabled: Boolean,
    onToggleMic: () -> Unit,
    onPushToTalkPressChange: (Boolean) -> Unit
) {
    val lockedByModerator = !MicPrecedence.canUserSelfUnmute(seat.micPermission)
    val container = when {
        seat.canSpeak -> VdaaAccent
        lockedByModerator -> VdaaErrorContainer
        else -> VdaaSurfaceHighest
    }
    val content = when {
        seat.canSpeak -> VdaaOnAccent
        lockedByModerator -> VdaaError
        else -> VdaaTextPrimary
    }
    val label = when {
        lockedByModerator -> MicPrecedence.labelForPermission(seat.micPermission)
        pushToTalkEnabled -> "Hold to speak"
        seat.canSpeak -> "Turn mic off"
        else -> "Turn mic on"
    }
    // Pressing changes the seat's mic permission, so the gesture must outlive that recomposition
    val currentOnPress by rememberUpdatedState(onPushToTalkPressChange)
    val press = if (pushToTalkEnabled) {
        Modifier.pointerInput(seat.seatNumber) {
            detectTapGestures(
                onPress = {
                    currentOnPress(true)
                    try {
                        tryAwaitRelease()
                    } finally {
                        currentOnPress(false)
                    }
                }
            )
        }
    } else {
        Modifier.clickable(onClick = onToggleMic)
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(60.dp)
            .border(2.5.dp, if (isSpeaking) VdaaGreen else Color.Transparent, CircleShape)
            .padding(if (isSpeaking) 5.dp else 2.dp)
            .clip(CircleShape)
            .background(container)
            .then(press)
            .testTag("room_mic_toggle")
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = if (seat.canSpeak) Icons.Rounded.Mic else Icons.Rounded.MicOff,
                contentDescription = label,
                tint = content,
                modifier = Modifier.size(if (pushToTalkEnabled) 20.dp else 26.dp)
            )
            if (pushToTalkEnabled) {
                Text(
                    text = "Hold",
                    style = MaterialTheme.typography.labelSmall,
                    color = content,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
