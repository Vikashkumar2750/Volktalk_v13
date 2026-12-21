package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.EventSeat
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PersonRemove
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VolumeDown
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.RoomRole
import com.example.data.model.RoomSeat
import com.example.data.model.UserProfile
import com.example.data.model.VoiceRoom
import com.example.ui.theme.VdaaAccent
import com.example.ui.theme.VdaaError
import com.example.ui.theme.VdaaGold
import com.example.ui.theme.VdaaGreen
import com.example.ui.theme.VdaaMidnight
import com.example.ui.theme.VdaaMidnightDeep
import com.example.ui.theme.VdaaOutline
import com.example.ui.theme.VdaaSurface
import com.example.ui.theme.VdaaSurfaceElevated
import com.example.ui.theme.VdaaTeal
import com.example.ui.theme.VdaaTextMuted
import com.example.ui.theme.VdaaTextPrimary
import com.example.ui.theme.VdaaTextSecondary
import kotlin.math.roundToInt

/**
 * Opened by the Eye icon button in the Voice Room header.
 * Lists every user currently present in the room (On Stage Speakers + Audience Listeners),
 * with per-user volume controls, Add Friend, and Owner/Admin/BIG BOSS moderation controls
 * including Lock/Unlock User on Seat.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PresentUsersDialog(
    room: VoiceRoom,
    seats: List<RoomSeat>,
    allProfiles: List<UserProfile>,
    myUserId: String,
    myRole: RoomRole,
    friendIds: Set<String> = emptySet(),
    speakingUids: Set<String> = emptySet(),
    onlineUserIds: Set<String>? = null,
    participantVolumes: Map<String, Float>,
    ghostMutedUids: Set<String> = emptySet(),
    onToggleGhostMute: (userId: String, displayName: String) -> Unit = { _, _ -> },
    onSetUserVolume: (userId: String, displayName: String, volume: Float) -> Unit,
    onToggleOccupantLock: (RoomSeat) -> Unit,
    onMuteOrUnmuteSeat: (RoomSeat) -> Unit,
    onKickFromSeat: (RoomSeat) -> Unit,
    onRemoveFromRoom: (userId: String, isPremium: Boolean) -> Unit,
    onToggleApprovedMember: (userId: String, displayName: String) -> Unit = { _, _ -> },
    onOfferSeat: (userId: String, displayName: String) -> Unit = { _, _ -> },
    handRaises: List<com.example.data.model.RoomHandRaise> = emptyList(),
    onDismissHandRaise: (userId: String) -> Unit = {},
    onSendFriendRequest: (userId: String, displayName: String) -> Unit,
    onOpenUserProfile: (userId: String, displayName: String, roleSubtitle: String, openReportImmediately: Boolean) -> Unit = { _, _, _, _ -> },
    onVoteTempAdmin: (userId: String, displayName: String) -> Unit = { _, _ -> },
    onDismiss: () -> Unit
) {
    val canModerate = myRole in listOf(RoomRole.OWNER, RoomRole.ROOM_ADMIN, RoomRole.SAFETY_ADMIN)
    val rawActiveMemberUids = room.memberUids.filter { it.isNotBlank() }.toSet()
    val rawOccupiedSeats = seats.filter { it.occupied }.sortedBy { it.seatNumber }
    val occupiedSeats = if (onlineUserIds != null) {
        rawOccupiedSeats.filter { it.occupantId in onlineUserIds }
    } else {
        rawOccupiedSeats
    }
    val seatedUids = occupiedSeats.map { it.occupantId }.toSet()
    val activeMemberUidSet = if (onlineUserIds != null) {
        onlineUserIds.filter { it.isNotBlank() }.toSet()
    } else {
        rawActiveMemberUids
    }
    val profileMap = allProfiles.associateBy { it.userId.ifBlank { it.id } }
    val listenerUids = activeMemberUidSet.filter { it !in seatedUids }
    val totalPresent = (activeMemberUidSet + seatedUids).size
    var expandedListenerUid by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        BackHandler { onDismiss() }
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .testTag("present_users_fullscreen"),
            containerColor = VdaaMidnight,
            topBar = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(VdaaMidnightDeep)
                        .windowInsetsPadding(
                            WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
                        )
                ) {
                    TopAppBar(
                        title = {
                            Column {
                                Text(
                                    text = "Active in Room ($totalPresent)",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = VdaaTextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${occupiedSeats.size} on stage · ${listenerUids.size} listening",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VdaaTextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        },
                        navigationIcon = {
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("present_users_back_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Back to room",
                                    tint = VdaaTextPrimary
                                )
                            }
                        },
                        actions = {
                            Surface(
                                color = VdaaTeal.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(999.dp),
                                border = BorderStroke(1.dp, VdaaTeal.copy(alpha = 0.45f)),
                                modifier = Modifier.padding(end = 12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Visibility,
                                        contentDescription = null,
                                        tint = VdaaTeal,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "$totalPresent Live",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = VdaaTeal,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = VdaaMidnightDeep,
                            titleContentColor = VdaaTextPrimary
                        )
                    )
                    HorizontalDivider(thickness = 0.75.dp, color = VdaaOutline.copy(alpha = 0.35f))
                }
            }
        ) { innerPadding ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .navigationBarsPadding()
                    .testTag("present_users_list"),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val activeHandRaises = handRaises.filter { it.userId.isNotBlank() && it.userId !in seatedUids }
                if (activeHandRaises.isNotEmpty()) {
                    item(key = "hand_raise_waitlist_header") {
                        Text(
                            text = "✋ RAISED HANDS WAITLIST (${activeHandRaises.size})",
                            style = MaterialTheme.typography.labelSmall,
                            color = VdaaGold,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    items(activeHandRaises, key = { "hand_raise_${it.userId}" }) { raise ->
                        val prof = profileMap[raise.userId]
                        val displayName = raise.displayName.ifBlank { prof?.publicPersonaName ?: "Listener" }
                        Surface(
                            color = VdaaGold.copy(alpha = 0.08f),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, VdaaGold.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("hand_raise_row_${raise.userId}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    AvatarBubble(
                                        name = displayName,
                                        colorSeed = (prof?.avatarColorIndex ?: 0L).toInt(),
                                        size = 36.dp,
                                        isPremium = prof?.premiumMember ?: false
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = displayName,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = VdaaTextPrimary,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "LVL ${raise.level} · Requesting speaker seat",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = VdaaGold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                if (canModerate) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Button(
                                            onClick = {
                                                onDismissHandRaise(raise.userId)
                                                onOfferSeat(raise.userId, displayName)
                                            },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = VdaaTeal,
                                                contentColor = VdaaMidnightDeep
                                            ),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier
                                                .height(34.dp)
                                                .testTag("hand_raise_invite_${raise.userId}")
                                        ) {
                                            Text("Offer Seat", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                        }
                                        TextButton(
                                            onClick = { onDismissHandRaise(raise.userId) },
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                            modifier = Modifier
                                                .height(34.dp)
                                                .testTag("hand_raise_dismiss_${raise.userId}")
                                        ) {
                                            Text("Dismiss", style = MaterialTheme.typography.labelSmall, color = VdaaTextMuted)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    Text(
                        text = "ON STAGE SPEAKERS (${occupiedSeats.size})",
                        style = MaterialTheme.typography.labelSmall,
                        color = VdaaAccent,
                        fontWeight = FontWeight.Bold
                    )
                }
                if (occupiedSeats.isEmpty()) {
                    item {
                        Text(
                            text = "No one is seated on stage right now.",
                            style = MaterialTheme.typography.bodySmall,
                            color = VdaaTextMuted
                        )
                    }
                } else {
                    items(occupiedSeats, key = { "seat_${it.seatNumber}_${it.occupantId}" }) { seat ->
                        val isMe = seat.occupantId == myUserId
                        val isOwner = seat.occupantId == room.ownerId
                        val isPermanentAdmin = seat.occupantId in room.adminUids
                        val nowMs = System.currentTimeMillis()
                        val isTempAdmin = room.isActiveTempAdmin(seat.occupantId, nowMs)
                        val tempAdminMinsLeft = if (isTempAdmin) {
                            (((room.activeTempAdminExpiresAt(seat.occupantId) ?: 0L) - nowMs).coerceAtLeast(60_000L) / 60_000L).coerceAtLeast(1L)
                        } else 0L
                        val adminVoteCount = room.adminVoteCountFor(seat.occupantId)
                        val hasMyAdminVote = room.hasVotedForAdmin(seat.occupantId, myUserId)
                        val isApprovedMember = seat.occupantId in room.approvedMemberUids
                        val vol = participantVolumes[seat.occupantId] ?: 1f

                        Surface(
                            color = VdaaSurfaceElevated,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(
                                1.dp,
                                if (seat.occupantLocked) VdaaGold.copy(alpha = 0.65f) else VdaaOutline.copy(alpha = 0.35f)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                val roleLabel = buildString {
                                    append("Seat #${seat.seatNumber} • Lv.${seat.occupantLevel}")
                                    if (isOwner) append(" • Host")
                                    else if (isPermanentAdmin) append(" • Admin")
                                    else if (isTempAdmin) append(" • Temp Admin (${tempAdminMinsLeft}m)")
                                    else if (isApprovedMember) append(" • Member")
                                    if (seat.occupantLocked) append(" • LOCKED")
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(enabled = !isMe) {
                                            onOpenUserProfile(seat.occupantId, seat.occupantName, roleLabel, false)
                                        },
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AvatarBubble(
                                        name = seat.occupantName,
                                        size = 36.dp,
                                        isSpeaking = seat.canSpeak && seat.occupantId in speakingUids,
                                        isPremium = seat.occupantPremium
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(8.dp)
                                                    .clip(CircleShape)
                                                    .background(VdaaGreen)
                                                    .testTag("active_green_dot_${seat.occupantId}")
                                            )
                                            Text(
                                                text = seat.occupantName + if (isMe) " (You)" else "",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = VdaaTextPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Text(
                                            text = roleLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (seat.occupantLocked) VdaaGold else VdaaTeal,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (!isMe) {
                                        if (seat.occupantId in friendIds) {
                                            Surface(
                                                color = VdaaTeal.copy(alpha = 0.14f),
                                                shape = RoundedCornerShape(999.dp),
                                                border = BorderStroke(1.dp, VdaaTeal.copy(alpha = 0.5f)),
                                                modifier = Modifier.testTag("present_friends_badge_${seat.occupantId}")
                                            ) {
                                                Text(
                                                    text = "Friends ✓",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = VdaaTeal,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                )
                                            }
                                        } else {
                                            IconButton(
                                                onClick = { onSendFriendRequest(seat.occupantId, seat.occupantName) },
                                                modifier = Modifier
                                                    .size(38.dp)
                                                    .testTag("present_add_friend_${seat.occupantId}")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.PersonAdd,
                                                    contentDescription = "Add friend",
                                                    tint = VdaaTeal,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                        IconButton(
                                            onClick = {
                                                onOpenUserProfile(seat.occupantId, seat.occupantName, roleLabel, true)
                                            },
                                            modifier = Modifier
                                                .size(38.dp)
                                                .testTag("present_report_user_${seat.occupantId}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Flag,
                                                contentDescription = "Report ${seat.occupantName}",
                                                tint = VdaaError,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }

                                // Per-user volume control slider (0%..100%) + 1-tap Personal Ghost-Mute
                                if (!isMe) {
                                    val isGhostMuted = seat.occupantId in ghostMutedUids
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = when {
                                                vol <= 0.01f || isGhostMuted -> Icons.Rounded.VolumeOff
                                                vol < 0.45f -> Icons.Rounded.VolumeDown
                                                else -> Icons.Rounded.VolumeUp
                                            },
                                            contentDescription = "User volume",
                                            tint = if (vol <= 0.01f || isGhostMuted) VdaaError else VdaaTeal,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Slider(
                                            value = if (isGhostMuted) 0f else vol,
                                            onValueChange = { onSetUserVolume(seat.occupantId, seat.occupantName, it) },
                                            valueRange = 0f..1f,
                                            modifier = Modifier
                                                .weight(1f)
                                                .padding(horizontal = 6.dp),
                                            colors = SliderDefaults.colors(
                                                thumbColor = VdaaTeal,
                                                activeTrackColor = VdaaTeal,
                                                inactiveTrackColor = VdaaMidnightDeep
                                            )
                                        )
                                        Text(
                                            text = if (isGhostMuted) "Muted" else "${(vol * 100).roundToInt()}%",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isGhostMuted) VdaaError else VdaaTextPrimary,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        OutlinedButton(
                                            onClick = { onToggleGhostMute(seat.occupantId, seat.occupantName) },
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                            shape = RoundedCornerShape(8.dp),
                                            border = BorderStroke(1.dp, if (isGhostMuted) VdaaError else VdaaOutline.copy(alpha = 0.6f)),
                                            modifier = Modifier
                                                .height(28.dp)
                                                .testTag("present_ghost_mute_${seat.occupantId}")
                                        ) {
                                            Text(
                                                text = if (isGhostMuted) "Unblock" else "Mute & Block",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (isGhostMuted) VdaaError else VdaaTextSecondary,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                }

                                // Host / Room Admin / BIG BOSS Moderation Controls (Room Admin can NEVER moderate Room Owner)
                                val canModerateThisSpeaker = canModerate && !isMe && !(isOwner && myRole == RoomRole.ROOM_ADMIN)
                                if (canModerateThisSpeaker) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = { onToggleOccupantLock(seat) },
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(36.dp)
                                                .testTag("present_lock_seat_${seat.seatNumber}"),
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 6.dp),
                                            border = BorderStroke(
                                                1.dp,
                                                if (seat.occupantLocked) VdaaGold else VdaaOutline
                                            )
                                        ) {
                                            Icon(
                                                imageVector = if (seat.occupantLocked) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                                                contentDescription = null,
                                                tint = if (seat.occupantLocked) VdaaGold else VdaaTextPrimary,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = if (seat.occupantLocked) "Unfreeze" else "Freeze",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (seat.occupantLocked) VdaaGold else VdaaTextPrimary,
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        OutlinedButton(
                                            onClick = { onMuteOrUnmuteSeat(seat) },
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(36.dp),
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 6.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (seat.canSpeak) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                                                contentDescription = null,
                                                tint = if (seat.canSpeak) VdaaError else VdaaTeal,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = if (seat.canSpeak) "Mute" else "Unmute",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = VdaaTextPrimary,
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        IconButton(
                                            onClick = { onKickFromSeat(seat) },
                                            modifier = Modifier.size(36.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.PersonRemove,
                                                contentDescription = "Remove from seat",
                                                tint = VdaaGold,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                    if (!isOwner) {
                                        OutlinedButton(
                                            onClick = { onToggleApprovedMember(seat.occupantId, seat.occupantName) },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(34.dp)
                                                .testTag("present_member_toggle_${seat.occupantId}"),
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 8.dp),
                                            border = BorderStroke(
                                                1.dp,
                                                if (isApprovedMember) VdaaGold.copy(alpha = 0.7f) else VdaaTeal.copy(alpha = 0.55f)
                                            )
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Key,
                                                contentDescription = null,
                                                tint = if (isApprovedMember) VdaaGold else VdaaTeal,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Spacer(modifier = Modifier.width(5.dp))
                                            Text(
                                                text = if (isApprovedMember) {
                                                    "Room Member ✓ (Revoke)"
                                                } else {
                                                    "Make Room Member"
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (isApprovedMember) VdaaGold else VdaaTeal,
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }

                                // Vote-to-Admin (7 votes -> 30 min Temp Room Admin)
                                if (!isMe && !isOwner && !isPermanentAdmin) {
                                    OutlinedButton(
                                        onClick = { onVoteTempAdmin(seat.occupantId, seat.occupantName) },
                                        enabled = !isTempAdmin,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(34.dp)
                                            .testTag("present_vote_admin_${seat.occupantId}"),
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 8.dp),
                                        border = BorderStroke(
                                            1.dp,
                                            if (isTempAdmin || hasMyAdminVote) VdaaTeal.copy(alpha = 0.7f) else VdaaGold.copy(alpha = 0.55f)
                                        )
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.AdminPanelSettings,
                                            contentDescription = null,
                                            tint = if (isTempAdmin || hasMyAdminVote) VdaaTeal else VdaaGold,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text(
                                            text = when {
                                                isTempAdmin -> "Voted Admin (${tempAdminMinsLeft}m left)"
                                                hasMyAdminVote -> "Voted Admin ✓ ($adminVoteCount/${VoiceRoom.VOTE_ADMIN_THRESHOLD})"
                                                else -> "Vote for Admin ($adminVoteCount/${VoiceRoom.VOTE_ADMIN_THRESHOLD})"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isTempAdmin || hasMyAdminVote) VdaaTeal else VdaaGold,
                                            fontWeight = FontWeight.SemiBold,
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

                item {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "LISTENERS IN AUDIENCE (${listenerUids.size})",
                        style = MaterialTheme.typography.labelSmall,
                        color = VdaaTeal,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (listenerUids.isEmpty()) {
                    item {
                        Text(
                            text = "No audience listeners right now.",
                            style = MaterialTheme.typography.bodySmall,
                            color = VdaaTextMuted
                        )
                    }
                } else {
                    items(listenerUids, key = { "listener_$it" }) { uid ->
                        val prof = profileMap[uid]
                        val displayName = prof?.publicPersonaName ?: "Listener_${uid.take(5)}"
                        val isMe = uid == myUserId
                        val isOwner = uid == room.ownerId
                        val isPermanentAdmin = uid in room.adminUids
                        val nowMs = System.currentTimeMillis()
                        val isTempAdmin = room.isActiveTempAdmin(uid, nowMs)
                        val tempAdminMinsLeft = if (isTempAdmin) {
                            (((room.activeTempAdminExpiresAt(uid) ?: 0L) - nowMs).coerceAtLeast(60_000L) / 60_000L).coerceAtLeast(1L)
                        } else 0L
                        val adminVoteCount = room.adminVoteCountFor(uid)
                        val hasMyAdminVote = room.hasVotedForAdmin(uid, myUserId)
                        val isApprovedMember = uid in room.approvedMemberUids
                        val isPremium = prof?.premiumMember == true

                        val sub = buildString {
                            append("Listener • Lv.${prof?.level ?: 1L}")
                            if (isOwner) append(" • Host")
                            else if (isPermanentAdmin) append(" • Admin")
                            else if (isTempAdmin) append(" • Temp Admin (${tempAdminMinsLeft}m)")
                            else if (isApprovedMember) append(" • Room Member")
                            if (isPremium) append(" • Premium")
                        }

                        val isExpanded = expandedListenerUid == uid
                        Surface(
                            color = VdaaSurface,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(
                                1.dp,
                                if (isExpanded) VdaaTeal.copy(alpha = 0.65f)
                                else if (isApprovedMember) VdaaGold.copy(alpha = 0.45f)
                                else VdaaOutline.copy(alpha = 0.35f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !isMe) {
                                    if (canModerate) {
                                        expandedListenerUid = if (isExpanded) null else uid
                                    } else {
                                        onOpenUserProfile(uid, displayName, sub, false)
                                    }
                                }
                                .testTag("present_listener_row_$uid")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AvatarBubble(
                                        name = displayName,
                                        colorSeed = (prof?.avatarColorIndex ?: 0L).toInt(),
                                        size = 38.dp,
                                        isPremium = isPremium
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(8.dp)
                                                    .clip(CircleShape)
                                                    .background(VdaaGreen)
                                                    .testTag("active_green_dot_$uid")
                                            )
                                            Text(
                                                text = displayName + if (isMe) " (You)" else "",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = VdaaTextPrimary,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Text(
                                            text = if (canModerate && !isMe) "$sub · Tap for seat & controls" else sub,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isApprovedMember) VdaaGold else VdaaTextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (!isMe) {
                                        if (canModerate) {
                                            OutlinedButton(
                                                onClick = { onOfferSeat(uid, displayName) },
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                border = BorderStroke(1.dp, VdaaTeal.copy(alpha = 0.65f)),
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier
                                                    .height(34.dp)
                                                    .testTag("present_offer_seat_$uid")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.EventSeat,
                                                    contentDescription = "Offer seat to $displayName",
                                                    tint = VdaaTeal,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(
                                                    text = "Offer Seat",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = VdaaTeal,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(4.dp))
                                        }
                                        if (uid in friendIds) {
                                            Surface(
                                                color = VdaaTeal.copy(alpha = 0.14f),
                                                shape = RoundedCornerShape(999.dp),
                                                border = BorderStroke(1.dp, VdaaTeal.copy(alpha = 0.5f)),
                                                modifier = Modifier.testTag("present_friends_badge_$uid")
                                            ) {
                                                Text(
                                                    text = "Friends ✓",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = VdaaTeal,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                )
                                            }
                                        } else {
                                            IconButton(
                                                onClick = { onSendFriendRequest(uid, displayName) },
                                                modifier = Modifier
                                                    .size(36.dp)
                                                    .testTag("present_add_friend_$uid")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.PersonAdd,
                                                    contentDescription = "Add friend",
                                                    tint = VdaaTeal,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                if (isExpanded && !isMe) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (canModerate && !isOwner) {
                                            OutlinedButton(
                                                onClick = { onToggleApprovedMember(uid, displayName) },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(36.dp)
                                                    .testTag("present_listener_member_toggle_$uid"),
                                                contentPadding = PaddingValues(horizontal = 8.dp),
                                                shape = RoundedCornerShape(10.dp),
                                                border = BorderStroke(
                                                    1.dp,
                                                    if (isApprovedMember) VdaaGold.copy(alpha = 0.7f) else VdaaTeal.copy(alpha = 0.55f)
                                                )
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Key,
                                                    contentDescription = null,
                                                    tint = if (isApprovedMember) VdaaGold else VdaaTeal,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(
                                                    text = if (isApprovedMember) "Revoke Member" else "Give Member Tag",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (isApprovedMember) VdaaGold else VdaaTeal,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        val isListenerGhostMuted = uid in ghostMutedUids
                                        OutlinedButton(
                                            onClick = { onToggleGhostMute(uid, displayName) },
                                            modifier = Modifier
                                                .height(36.dp)
                                                .testTag("present_listener_ghost_mute_$uid"),
                                            contentPadding = PaddingValues(horizontal = 8.dp),
                                            shape = RoundedCornerShape(10.dp),
                                            border = BorderStroke(
                                                1.dp,
                                                if (isListenerGhostMuted) VdaaError else VdaaOutline.copy(alpha = 0.6f)
                                            )
                                        ) {
                                            Text(
                                                text = if (isListenerGhostMuted) "Unblock" else "Mute & Block",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (isListenerGhostMuted) VdaaError else VdaaTextSecondary
                                            )
                                        }
                                        OutlinedButton(
                                            onClick = { onOpenUserProfile(uid, displayName, sub, false) },
                                            modifier = Modifier
                                                .height(36.dp)
                                                .testTag("present_profile_user_$uid"),
                                            contentPadding = PaddingValues(horizontal = 10.dp),
                                            shape = RoundedCornerShape(10.dp)
                                        ) {
                                            Text("Profile", style = MaterialTheme.typography.labelSmall, color = VdaaTextPrimary)
                                        }
                                        IconButton(
                                            onClick = { onOpenUserProfile(uid, displayName, sub, true) },
                                            modifier = Modifier
                                                .size(36.dp)
                                                .testTag("present_report_user_$uid")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Flag,
                                                contentDescription = "Report $displayName",
                                                tint = VdaaError,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        if (myRole == RoomRole.SAFETY_ADMIN && !isOwner) {
                                            IconButton(
                                                onClick = { onRemoveFromRoom(uid, isPremium) },
                                                modifier = Modifier.size(36.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Block,
                                                    contentDescription = "Remove from room",
                                                    tint = VdaaError,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                                if (!isMe && !isOwner && !isPermanentAdmin) {
                                    OutlinedButton(
                                        onClick = { onVoteTempAdmin(uid, displayName) },
                                        enabled = !isTempAdmin,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(34.dp)
                                            .testTag("present_listener_vote_admin_$uid"),
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 8.dp),
                                        border = BorderStroke(
                                            1.dp,
                                            if (isTempAdmin || hasMyAdminVote) VdaaTeal.copy(alpha = 0.7f) else VdaaGold.copy(alpha = 0.55f)
                                        )
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.AdminPanelSettings,
                                            contentDescription = null,
                                            tint = if (isTempAdmin || hasMyAdminVote) VdaaTeal else VdaaGold,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text(
                                            text = when {
                                                isTempAdmin -> "Voted Admin (${tempAdminMinsLeft}m left)"
                                                hasMyAdminVote -> "Voted Admin ✓ ($adminVoteCount/${VoiceRoom.VOTE_ADMIN_THRESHOLD})"
                                                else -> "Vote for Admin ($adminVoteCount/${VoiceRoom.VOTE_ADMIN_THRESHOLD})"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isTempAdmin || hasMyAdminVote) VdaaTeal else VdaaGold,
                                            fontWeight = FontWeight.SemiBold,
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
            }
        }
    }
}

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
                    color = VdaaTeal,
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
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (!speakerphoneOn) VdaaTeal else VdaaSurfaceElevated,
                                    contentColor = if (!speakerphoneOn) VdaaMidnightDeep else VdaaTextPrimary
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
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (speakerphoneOn) VdaaAccent else VdaaSurfaceElevated,
                                    contentColor = if (speakerphoneOn) Color.White else VdaaTextPrimary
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
                        shape = RoundedCornerShape(14.dp),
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
                                        shape = RoundedCornerShape(10.dp),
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
                        shape = RoundedCornerShape(14.dp),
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
                                        checkedThumbColor = VdaaMidnightDeep,
                                        checkedTrackColor = VdaaTeal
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
                                        checkedThumbColor = VdaaMidnightDeep,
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
                                        checkedThumbColor = VdaaMidnightDeep,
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
                        color = VdaaTeal,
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
                            shape = RoundedCornerShape(12.dp),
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
                                        color = if (isGhost || vol <= 0.01f) VdaaError else VdaaTeal,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    OutlinedButton(
                                        onClick = { onToggleGhostMute(seat.occupantId, seat.occupantName) },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                        shape = RoundedCornerShape(8.dp),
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
                                        thumbColor = VdaaTeal,
                                        activeTrackColor = VdaaTeal,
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
                Text("Done", color = VdaaTeal, fontWeight = FontWeight.Bold)
            }
        }
    )
}
