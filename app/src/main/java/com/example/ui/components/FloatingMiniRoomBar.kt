package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.Friendship
import com.example.data.model.RoomSeat
import com.example.data.model.VoiceRoom
import com.example.ui.theme.LocalVdaaDarkTheme
import com.example.ui.theme.VdaaAccent
import com.example.ui.theme.VdaaCorners
import com.example.ui.theme.VdaaError
import com.example.ui.theme.VdaaGold
import com.example.ui.theme.VdaaMidnightDeep
import com.example.ui.theme.VdaaOnAccent
import com.example.ui.theme.VdaaSurfaceElevated
import com.example.ui.theme.VdaaTeal
import com.example.ui.theme.VdaaTextPrimary
import com.example.ui.theme.VdaaTextSecondary

/** The room you are still in, shown above the navigation bar while you use other pages. */
@Composable
fun FloatingMiniRoomBar(
    room: VoiceRoom,
    mySeat: RoomSeat?,
    isAudioConnected: Boolean,
    isDeafened: Boolean,
    onExpand: () -> Unit,
    onToggleMic: (() -> Unit)?,
    onShareRoom: () -> Unit,
    onLeaveRoom: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalVdaaDarkTheme.current
    val transition = rememberInfiniteTransition(label = "mini_eq")
    val bar1 by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(420, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "eq1"
    )
    val bar2 by transition.animateFloat(
        initialValue = 0.9f,
        targetValue = 0.3f,
        animationSpec = infiniteRepeatable(tween(520, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "eq2"
    )
    val bar3 by transition.animateFloat(
        initialValue = 0.4f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(tween(370, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "eq3"
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 5.dp)
            .testTag("floating_mini_room_bar"),
        shape = VdaaCorners.large,
        color = VdaaSurfaceElevated,
        shadowElevation = if (isDark) 6.dp else 8.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onExpand)
                    .padding(horizontal = 9.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Room Theme Thumbnail + Live Equalizer Badge
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(VdaaCorners.medium)
                        ,
                    contentAlignment = Alignment.Center
                ) {
                    RoomThemeThumbnail(
                        themeId = room.backgroundThemeId,
                        seed = room.id,
                        cornerRadius = 11.dp,
                        scrimAlpha = 0.35f,
                        modifier = Modifier.matchParentSize()
                    )
                    if (isAudioConnected && !isDeafened) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            verticalAlignment = Alignment.Bottom,
                            modifier = Modifier.height(15.dp)
                        ) {
                            listOf(bar1, bar2, bar3).forEach { frac ->
                                Box(
                                    modifier = Modifier
                                        .width(3.dp)
                                        .height((15.dp * frac).coerceAtLeast(4.dp))
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(VdaaTeal)
                                )
                            }
                        }
                    } else {
                        Icon(
                            Icons.Rounded.GraphicEq,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Spacer(Modifier.width(8.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(if (isDeafened) VdaaError else VdaaTeal)
                        )
                        Text(
                            text = room.title.ifBlank { "Voice room" },
                            style = MaterialTheme.typography.titleSmall,
                            color = VdaaTextPrimary,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = buildString {
                            append(if (mySeat != null) "Seat ${mySeat.seatNumber}" else "Listening")
                            append(" · ${room.memberCount} here")
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = VdaaTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(Modifier.width(4.dp))

                if (mySeat != null && onToggleMic != null) {
                    val isMicLive = mySeat.canSpeak
                    IconButton(
                        onClick = onToggleMic,
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("mini_room_mic_button")
                    ) {
                        Icon(
                            if (isMicLive) Icons.Rounded.Mic else Icons.Rounded.MicOff,
                            contentDescription = if (isMicLive) "Turn mic off" else "Turn mic on",
                            tint = if (isMicLive) VdaaTeal else VdaaTextSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                IconButton(
                    onClick = onShareRoom,
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("mini_room_share_button")
                ) {
                    Icon(
                        Icons.Rounded.Share,
                        contentDescription = "Invite friends",
                        tint = VdaaTextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                IconButton(
                    onClick = onExpand,
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("mini_room_expand_button")
                ) {
                    Icon(
                        Icons.Rounded.OpenInFull,
                        contentDescription = "Open room",
                        tint = VdaaTextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                IconButton(
                    onClick = onLeaveRoom,
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("mini_room_leave_button")
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.ExitToApp,
                        contentDescription = "Leave room",
                        tint = VdaaError,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

/** Send the room you are in to friends as a card they can tap to join. */
@Composable
fun ShareRoomToFriendsDialog(
    room: VoiceRoom,
    currentUserId: String,
    friendships: List<Friendship>,
    onShareToFriend: (friendId: String, friendName: String, note: String, onDone: (Boolean) -> Unit) -> Unit,
    onOpenInboxWhileStaying: () -> Unit,
    onDismiss: () -> Unit
) {
    var noteText by remember { mutableStateOf("") }
    val sentFriendIds = remember { mutableStateMapOf<String, Boolean>() }

    VdaaBottomSheet(onDismiss = onDismiss, testTag = "share_room_friends_dialog", scrollable = false) {
        Text("Invite friends", style = MaterialTheme.typography.titleLarge, color = VdaaTextPrimary)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            RoomThemeThumbnail(
                themeId = room.backgroundThemeId,
                seed = room.id,
                cornerRadius = 12.dp,
                modifier = Modifier.size(56.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = room.title.ifBlank { "Voice room" },
                    style = MaterialTheme.typography.titleSmall,
                    color = VdaaTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${room.category} · Code ${room.roomCode}",
                    style = MaterialTheme.typography.bodySmall,
                    color = VdaaTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        OutlinedTextField(
            value = noteText,
            onValueChange = { noteText = it.take(140) },
            label = { Text("Add a note (optional)") },
            singleLine = true,
            shape = VdaaCorners.medium,
            colors = vdaaFieldColors(),
            modifier = Modifier.fillMaxWidth()
        )
        if (friendships.isEmpty()) {
            VdaaEmptyList(
                icon = Icons.Rounded.People,
                title = "No friends yet",
                text = "Add people you meet in rooms and calls. Then you can invite them here."
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items(friendships, key = { it.id }) { friend ->
                    val friendId = if (friend.user1Id == currentUserId) friend.user2Id else friend.user1Id
                    val friendName = if (friend.user1Id == currentUserId) friend.user2Name else friend.user1Name
                    InviteFriendRow(
                        friendId = friendId,
                        name = friendName,
                        sent = sentFriendIds[friendId] == true,
                        onSend = {
                            onShareToFriend(friendId, friendName, noteText) { ok ->
                                if (ok) sentFriendIds[friendId] = true
                            }
                        }
                    )
                }
            }
        }
        VdaaTonalButton(
            text = "Open inbox",
            onClick = {
                onDismiss()
                onOpenInboxWhileStaying()
            },
            modifier = Modifier.fillMaxWidth(),
            testTag = "share_dialog_open_inbox_button"
        )
    }
}

@Composable
private fun InviteFriendRow(friendId: String, name: String, sent: Boolean, onSend: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        AvatarBubble(name = name, colorSeed = kotlin.math.abs(friendId.hashCode()), size = 40.dp)
        Text(
            text = name,
            style = MaterialTheme.typography.titleSmall,
            color = VdaaTextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Button(
            onClick = onSend,
            enabled = !sent,
            shape = VdaaCorners.pill,
            colors = ButtonDefaults.buttonColors(
                containerColor = VdaaAccent,
                contentColor = VdaaOnAccent,
                disabledContainerColor = VdaaSurfaceElevated,
                disabledContentColor = VdaaTextSecondary
            ),
            modifier = Modifier.heightIn(min = 48.dp).testTag("share_room_send_$friendId")
        ) {
            Text(if (sent) "Sent" else "Invite", style = MaterialTheme.typography.labelLarge)
        }
    }
}
