package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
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
import com.example.ui.theme.VdaaOutline
import com.example.ui.theme.VdaaSurface
import com.example.ui.theme.VdaaSurfaceElevated
import com.example.ui.theme.VdaaTeal
import com.example.ui.theme.VdaaTextMuted
import com.example.ui.theme.VdaaTextPrimary
import com.example.ui.theme.VdaaTextSecondary

/**
 * Sleek glassmorphic Floating Mini-Room Player Capsule docked above the bottom NavigationBar
 * whenever a user minimizes their live Voice Room to chat in Inbox, browse Discover, or share invites.
 * Keeps Jitsi audio live and seat intact.
 */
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
    val theme = RoomThemeCatalog.resolve(room.backgroundThemeId)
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
        color = if (isDark) VdaaSurface.copy(alpha = 0.96f) else VdaaSurface,
        border = BorderStroke(
            0.75.dp,
            theme.accentColor.copy(alpha = if (isDark) 0.52f else 0.44f)
        ),
        shadowElevation = if (isDark) 6.dp else 8.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            theme.accentColor.copy(alpha = if (isDark) 0.16f else 0.08f),
                            VdaaSurface.copy(alpha = if (isDark) 0.94f else 0.98f),
                            theme.secondaryColor.copy(alpha = if (isDark) 0.10f else 0.06f)
                        )
                    )
                )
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
                        .border(0.75.dp, theme.accentColor.copy(alpha = 0.55f), VdaaCorners.medium),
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
                            modifier = Modifier.size(17.dp)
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
                            text = room.title.ifBlank { "Live Voice Room" },
                            style = MaterialTheme.typography.titleSmall,
                            color = VdaaTextPrimary,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = buildString {
                            append(if (mySeat != null) "Seat #${mySeat.seatNumber}" else "Listening")
                            append(" · ${room.memberCount}/50")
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
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(if (isMicLive) VdaaTeal.copy(alpha = 0.2f) else VdaaSurfaceElevated)
                            .testTag("mini_room_mic_button")
                    ) {
                        Icon(
                            if (isMicLive) Icons.Rounded.Mic else Icons.Rounded.MicOff,
                            contentDescription = if (isMicLive) "Mute Mic" else "Unmute Mic",
                            tint = if (isMicLive) VdaaTeal else VdaaTextSecondary,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                    Spacer(Modifier.width(3.dp))
                }

                IconButton(
                    onClick = onShareRoom,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(VdaaAccent.copy(alpha = 0.16f))
                        .testTag("mini_room_share_button")
                ) {
                    Icon(
                        Icons.Rounded.Share,
                        contentDescription = "Share Room to Friends",
                        tint = VdaaAccent,
                        modifier = Modifier.size(16.dp)
                    )
                }

                Spacer(Modifier.width(3.dp))

                IconButton(
                    onClick = onExpand,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(VdaaSurfaceElevated)
                        .testTag("mini_room_expand_button")
                ) {
                    Icon(
                        Icons.Rounded.OpenInFull,
                        contentDescription = "Expand Room",
                        tint = VdaaTextPrimary,
                        modifier = Modifier.size(15.dp)
                    )
                }

                Spacer(Modifier.width(3.dp))

                IconButton(
                    onClick = onLeaveRoom,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(VdaaError.copy(alpha = 0.16f))
                        .testTag("mini_room_leave_button")
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.ExitToApp,
                        contentDescription = "Leave Room",
                        tint = VdaaError,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

/**
 * Rich in-room Share Sheet allowing any user staying inside a Voice Room to send a rich
 * Room Invite Card (thumbnail + room name + "Join Room" button) directly to any friend's Inbox.
 */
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
    val theme = RoomThemeCatalog.resolve(room.backgroundThemeId)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .clip(VdaaCorners.extraLarge)
                .testTag("share_room_friends_dialog"),
            color = VdaaSurface,
            shape = VdaaCorners.extraLarge,
            border = BorderStroke(1.dp, VdaaOutline.copy(alpha = 0.8f))
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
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
                        Icon(Icons.Rounded.Share, contentDescription = null, tint = VdaaAccent)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Share Room to Friends",
                                style = MaterialTheme.typography.titleMedium,
                                color = VdaaTextPrimary,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                "Sends a rich Join Room card with thumbnail",
                                style = MaterialTheme.typography.labelSmall,
                                color = VdaaTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = VdaaTextSecondary)
                    }
                }

                Spacer(Modifier.height(12.dp))

                // Rich Room Invite Card Preview
                Surface(
                    shape = VdaaCorners.large,
                    color = VdaaSurfaceElevated,
                    border = BorderStroke(1.dp, theme.accentColor.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RoomThemeThumbnail(
                            themeId = room.backgroundThemeId,
                            seed = room.id,
                            cornerRadius = 12.dp,
                            modifier = Modifier.size(62.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                MiniTagPill("LIVE", VdaaTeal)
                                MiniTagPill(room.category, theme.accentColor)
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                room.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = VdaaTextPrimary,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                "Code ${room.roomCode} • ${room.memberCount}/50",
                                style = MaterialTheme.typography.labelSmall,
                                color = VdaaTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Surface(
                            color = VdaaAccent,
                            shape = VdaaCorners.medium
                        ) {
                            Text(
                                "Join Room",
                                style = MaterialTheme.typography.labelSmall,
                                color = VdaaOnAccent,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it.take(140) },
                    label = { Text("Add an invite note (optional)") },
                    placeholder = { Text("Come hang out on stage with us!") },
                    singleLine = true,
                    shape = VdaaCorners.medium,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = VdaaTeal,
                        unfocusedBorderColor = VdaaOutline
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(12.dp))
                HorizontalDivider(color = VdaaOutline.copy(alpha = 0.45f))
                Spacer(Modifier.height(10.dp))

                if (friendships.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            Icons.Rounded.People,
                            contentDescription = null,
                            tint = VdaaTextMuted,
                            modifier = Modifier.size(32.dp)
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "No friends added yet",
                            style = MaterialTheme.typography.titleSmall,
                            color = VdaaTextPrimary
                        )
                        Text(
                            "Add friends from rooms or Random Call to share room invites.",
                            style = MaterialTheme.typography.bodySmall,
                            color = VdaaTextSecondary
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 260.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(friendships, key = { it.id }) { friend ->
                            val friendId = if (friend.user1Id == currentUserId) friend.user2Id else friend.user1Id
                            val friendName = if (friend.user1Id == currentUserId) friend.user2Name else friend.user1Name
                            val isSent = sentFriendIds[friendId] == true
                            Surface(
                                shape = VdaaCorners.medium,
                                color = VdaaSurfaceElevated.copy(alpha = 0.7f),
                                border = BorderStroke(1.dp, VdaaOutline.copy(alpha = 0.4f))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AvatarBubble(
                                        name = friendName,
                                        colorSeed = kotlin.math.abs(friendId.hashCode()),
                                        size = 38.dp
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            friendName,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = VdaaTextPrimary,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            if (isSent) "Room invite card sent" else "Tap to send Join Room card",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isSent) VdaaTeal else VdaaTextMuted
                                        )
                                    }
                                    Button(
                                        onClick = {
                                            if (!isSent) {
                                                onShareToFriend(friendId, friendName, noteText) { ok ->
                                                    if (ok) sentFriendIds[friendId] = true
                                                }
                                            }
                                        },
                                        enabled = !isSent,
                                        shape = VdaaCorners.medium,
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (isSent) VdaaTeal.copy(alpha = 0.25f) else VdaaAccent,
                                            disabledContainerColor = VdaaTeal.copy(alpha = 0.22f)
                                        ),
                                        modifier = Modifier.testTag("share_room_send_$friendId")
                                    ) {
                                        Icon(
                                            if (isSent) Icons.Rounded.Check else Icons.AutoMirrored.Rounded.Send,
                                            contentDescription = null,
                                            tint = if (isSent) VdaaTeal else VdaaOnAccent,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            if (isSent) "Sent" else "Send",
                                            color = if (isSent) VdaaTeal else VdaaOnAccent,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = {
                        onDismiss()
                        onOpenInboxWhileStaying()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VdaaTeal.copy(alpha = 0.18f),
                        contentColor = VdaaTeal
                    ),
                    border = BorderStroke(1.dp, VdaaTeal.copy(alpha = 0.5f)),
                    shape = VdaaCorners.medium,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("share_dialog_open_inbox_button")
                ) {
                    Text(
                        text = "Open Full Inbox (Stay Live)",
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniTagPill(label: String, color: Color) {
    Surface(
        color = color.copy(alpha = 0.18f),
        shape = VdaaCorners.pill,
        border = BorderStroke(1.dp, color.copy(alpha = 0.5f))
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
        )
    }
}

