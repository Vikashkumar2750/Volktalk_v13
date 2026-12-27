package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.HowToVote
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AutoDelete
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PersonOff
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material.icons.rounded.VolumeDown
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.jitsi.JitsiBridgeState
import com.example.data.jitsi.JitsiDebugLogEntry
import com.example.data.jitsi.JitsiLogLevel
import com.example.data.model.GiftItem
import com.example.data.model.MicPrecedence
import com.example.data.model.RoomSeat
import com.example.data.model.UserProfile
import com.example.data.model.VdaaCatalog
import com.example.data.model.VoiceRoom
import com.example.ui.components.AvatarBubble
import com.example.ui.theme.LocalVdaaDarkTheme
import com.example.ui.theme.VdaaAccent
import com.example.ui.theme.VdaaError
import com.example.ui.theme.VdaaGold
import com.example.ui.theme.VdaaGoldContainer
import com.example.ui.theme.VdaaGreen
import com.example.ui.theme.VdaaMidnight
import com.example.ui.theme.VdaaMidnightDeep
import com.example.ui.theme.VdaaOutline
import com.example.ui.theme.VdaaSurface
import com.example.ui.theme.VdaaSurfaceElevated
import com.example.ui.theme.VdaaTeal
import com.example.ui.theme.VdaaTealContainer
import com.example.ui.theme.VdaaTextMuted
import com.example.ui.theme.VdaaTextPrimary
import com.example.ui.theme.VdaaTextSecondary
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SeatActionDialog(
    seat: RoomSeat,
    currentUserId: String,
    isRoomOwner: Boolean,
    isOwnerOrRoomAdmin: Boolean,
    isTargetRoomAdmin: Boolean,
    isTargetTempAdmin: Boolean = false,
    isTargetRoomOwner: Boolean = false,
    isTargetApprovedMember: Boolean = false,
    isAlreadyFriend: Boolean = false,
    isFriendRequestSent: Boolean = false,
    isSafetyAdmin: Boolean,
    hasMyVote: Boolean = false,
    adminVoteCount: Int = 0,
    hasMyAdminVote: Boolean = false,
    userVolume: Float = 1f,
    isGhostMuted: Boolean = false,
    onSetUserVolume: (Float) -> Unit = {},
    onToggleGhostMute: () -> Unit = {},
    onToggleVote: () -> Unit = {},
    onVoteTempAdmin: () -> Unit = {},
    onToggleOccupantLock: () -> Unit = {},
    onToggleApprovedMember: () -> Unit = {},
    onDismiss: () -> Unit,
    onTakeSeat: () -> Unit,
    onLeaveSeat: () -> Unit,
    onToggleMyMic: () -> Unit,
    onModerateSeat: (lockSeat: Boolean?, micPermission: String?, kickFromSeat: Boolean) -> Unit,
    onToggleRoomAdmin: () -> Unit,
    onRemoveFromRoom: () -> Unit,
    onAddFriend: () -> Unit,
    onOpenGift: () -> Unit,
    onBlockUser: () -> Unit,
    onReport: (String) -> Unit
) {
    val isMe = seat.occupantId == currentUserId
    val canModerateTarget = (isOwnerOrRoomAdmin || isSafetyAdmin) &&
        !isMe &&
        (!seat.occupied || !(isTargetRoomOwner && !isSafetyAdmin))
    val reportPresets = remember {
        listOf(
            "Abusive Language / Slurs",
            "Harassment or Threats",
            "Inappropriate Voice Audio",
            "Spam or Scam Links"
        )
    }
    var showReportField by remember { mutableStateOf(false) }
    var selectedPreset by remember { mutableStateOf(reportPresets.first()) }
    var reportReason by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = VdaaSurface,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (seat.occupied) seat.occupantName else "Seat #${seat.seatNumber}",
                    color = VdaaTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (seat.occupantPremium) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(Icons.Rounded.WorkspacePremium, contentDescription = "Premium", tint = VdaaGold)
                }
                if (seat.occupied && seat.occupantLocked) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(Icons.Rounded.Lock, contentDescription = "User locked on seat", tint = VdaaGold)
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 440.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (seat.occupied) {
                    Text(
                        text = "Level ${seat.occupantLevel} · ${MicPrecedence.labelForPermission(seat.micPermission)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = VdaaTeal
                    )
                    if (seat.occupantLocked) {
                        Surface(
                            color = VdaaGold.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, VdaaGold.copy(alpha = 0.55f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Locked on Seat #${seat.seatNumber} by Room Owner/Admin — cannot leave seat or room until unlocked.",
                                style = MaterialTheme.typography.labelSmall,
                                color = VdaaGold,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                    }
                    if (seat.occupantPremium) {
                        Text(
                            text = "Premium Protected: cannot be removed by ordinary Room Owners.",
                            style = MaterialTheme.typography.labelSmall,
                            color = VdaaGold
                        )
                    }
                } else {
                    Text(
                        text = if (seat.seatLocked) "This seat is locked by room moderation." else "Open speaker seat (max 10 speakers).",
                        style = MaterialTheme.typography.bodyMedium,
                        color = VdaaTextSecondary
                    )
                }

                if (!seat.occupied && (!seat.seatLocked || isSafetyAdmin)) {
                    Button(
                        onClick = onTakeSeat,
                        colors = ButtonDefaults.buttonColors(containerColor = VdaaAccent, contentColor = Color.White),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("seat_sit_btn")
                    ) {
                        Text(
                            text = if (seat.seatLocked && isSafetyAdmin) {
                                "Sit on Locked Seat #${seat.seatNumber}"
                            } else {
                                "Sit on Seat #${seat.seatNumber}"
                            },
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (isMe) {
                    if (seat.voteCount > 0) {
                        Surface(
                            color = VdaaError.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, VdaaError.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("seat_self_votes_notice")
                        ) {
                            Text(
                                text = "Votes on your seat: ${seat.voteCount}/${RoomSeat.AUTO_UNSEAT_VOTE_THRESHOLD} · ${RoomSeat.AUTO_UNSEAT_VOTE_THRESHOLD} votes = 10-min room ban",
                                style = MaterialTheme.typography.labelSmall,
                                color = VdaaError,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                    }
                    val lockedMutedByMod = !isSafetyAdmin &&
                        seat.micPermission in listOf("owner_muted", "admin_muted", "platform_muted", "announcement_locked")
                    Button(
                        onClick = onToggleMyMic,
                        enabled = !lockedMutedByMod,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VdaaTeal,
                            contentColor = VdaaMidnightDeep,
                            disabledContainerColor = VdaaSurfaceElevated,
                            disabledContentColor = VdaaError
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("seat_self_mic_btn")
                    ) {
                        Text(
                            text = when {
                                lockedMutedByMod -> "Muted by Owner/Admin (Wait for Unmute)"
                                seat.canSpeak -> "Mute My Mic"
                                else -> "Unmute My Mic"
                            },
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    val blockedByLock = seat.occupantLocked && !isSafetyAdmin
                    OutlinedButton(
                        onClick = onLeaveSeat,
                        enabled = !blockedByLock,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("step_down_seat_btn")
                    ) {
                        Text(
                            text = if (blockedByLock) "Frozen on Seat by Host/Admin" else "Step Down to Listeners",
                            color = if (blockedByLock) VdaaGold else VdaaTextPrimary,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                } else if (seat.occupied) {
                    // Per-User Volume Slider (0%..100%)
                    Surface(
                        color = VdaaSurfaceElevated,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = when {
                                            userVolume <= 0.01f -> Icons.Rounded.VolumeOff
                                            userVolume < 0.45f -> Icons.Rounded.VolumeDown
                                            else -> Icons.Rounded.VolumeUp
                                        },
                                        contentDescription = "Speaker volume",
                                        tint = if (userVolume <= 0.01f) VdaaError else VdaaTeal,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "User Volume",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = VdaaTextPrimary,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                                Text(
                                    text = if (userVolume <= 0.01f) "Muted (0%)" else "${(userVolume * 100).roundToInt()}%",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (userVolume <= 0.01f) VdaaError else VdaaGold,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                            Slider(
                                value = userVolume,
                                onValueChange = onSetUserVolume,
                                valueRange = 0f..1f,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("seat_user_volume_slider"),
                                colors = SliderDefaults.colors(
                                    thumbColor = VdaaTeal,
                                    activeTrackColor = VdaaTeal,
                                    inactiveTrackColor = VdaaMidnightDeep
                                )
                            )
                        }
                    }

                    // 1-Tap Personal Ghost-Mute (local-only mute of voice + chat without alerting them)
                    OutlinedButton(
                        onClick = onToggleGhostMute,
                        border = BorderStroke(
                            1.dp,
                            if (isGhostMuted) VdaaError else VdaaOutline.copy(alpha = 0.65f)
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("seat_ghost_mute_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VolumeOff,
                            contentDescription = null,
                            tint = if (isGhostMuted) VdaaError else VdaaTextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isGhostMuted) {
                                "Unmute & Unblock (Restore Voice & Chat)"
                            } else {
                                "Mute & Block for Me (Hide Voice & Chat)"
                            },
                            color = if (isGhostMuted) VdaaError else VdaaTextPrimary,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Community Seat Voting & Vote-to-Admin disabled for now
                    if (false && !isTargetRoomOwner) {
                        Surface(
                            color = if (hasMyVote) VdaaGold.copy(alpha = 0.14f) else VdaaSurfaceElevated,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(
                                1.dp,
                                if (hasMyVote) VdaaGold.copy(alpha = 0.7f) else VdaaOutline.copy(alpha = 0.4f)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                OutlinedButton(
                                    onClick = onToggleVote,
                                    border = BorderStroke(
                                        1.dp,
                                        if (hasMyVote) VdaaGold else VdaaAccent.copy(alpha = 0.75f)
                                    ),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("seat_vote_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.HowToVote,
                                        contentDescription = null,
                                        tint = if (hasMyVote) VdaaGold else VdaaAccent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (hasMyVote) {
                                            "Voted (${seat.voteCount}/${RoomSeat.AUTO_UNSEAT_VOTE_THRESHOLD}) · Tap to Undo"
                                        } else {
                                            "Vote to Remove (${seat.voteCount}/${RoomSeat.AUTO_UNSEAT_VOTE_THRESHOLD})"
                                        },
                                        color = if (hasMyVote) VdaaGold else VdaaTextPrimary,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = "${RoomSeat.AUTO_UNSEAT_VOTE_THRESHOLD} votes removes user from seat & room for 10 min.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VdaaTextSecondary
                                )
                            }
                        }

                        // Community Vote-to-Admin: 7 votes grants 30-min Temp Admin (1-hour cooldown afterwards)
                        if (!isTargetRoomAdmin || isTargetTempAdmin) {
                            Surface(
                                color = if (hasMyAdminVote || isTargetTempAdmin) VdaaTeal.copy(alpha = 0.14f) else VdaaSurfaceElevated,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (hasMyAdminVote || isTargetTempAdmin) VdaaTeal.copy(alpha = 0.7f) else VdaaOutline.copy(alpha = 0.4f)
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = onVoteTempAdmin,
                                        border = BorderStroke(
                                            1.dp,
                                            if (hasMyAdminVote || isTargetTempAdmin) VdaaTeal else VdaaGold.copy(alpha = 0.75f)
                                        ),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("seat_vote_admin_btn")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.AdminPanelSettings,
                                            contentDescription = null,
                                            tint = if (hasMyAdminVote || isTargetTempAdmin) VdaaTeal else VdaaGold,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = when {
                                                isTargetTempAdmin -> "Voted Admin Active (30m)"
                                                hasMyAdminVote -> "Admin Vote Cast ($adminVoteCount/${VoiceRoom.VOTE_ADMIN_THRESHOLD}) · Undo"
                                                else -> "Vote for Admin ($adminVoteCount/${VoiceRoom.VOTE_ADMIN_THRESHOLD})"
                                            },
                                            color = if (hasMyAdminVote || isTargetTempAdmin) VdaaTeal else VdaaTextPrimary,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = "${VoiceRoom.VOTE_ADMIN_THRESHOLD} votes makes user Room Admin for 30 min (1h cooldown after).",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = VdaaTextSecondary
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (isAlreadyFriend) {
                            Surface(
                                color = VdaaTeal.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(24.dp),
                                border = BorderStroke(1.dp, VdaaTeal.copy(alpha = 0.55f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .testTag("seat_already_friends_badge")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "Friends ✓",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = VdaaTeal,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        } else if (isFriendRequestSent) {
                            Surface(
                                color = VdaaGold.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(24.dp),
                                border = BorderStroke(1.dp, VdaaGold.copy(alpha = 0.6f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .testTag("seat_request_sent_badge")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "Request Sent ✓",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = VdaaGold,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        } else {
                            OutlinedButton(
                                onClick = onAddFriend,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("seat_add_friend_btn")
                            ) {
                                Text(
                                    text = "Add Friend",
                                    color = VdaaTeal,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = onOpenGift,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = "Send Gift",
                                color = VdaaGold,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedButton(
                            onClick = { showReportField = !showReportField },
                            border = BorderStroke(1.dp, VdaaError.copy(alpha = 0.7f)),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1.15f)
                                .testTag("seat_report_user_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Flag,
                                contentDescription = null,
                                tint = VdaaError,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Report",
                                color = VdaaError,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        OutlinedButton(
                            onClick = onBlockUser,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                            modifier = Modifier.weight(0.95f)
                        ) {
                            Text(
                                text = "Mute & Block",
                                color = VdaaTextSecondary,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (showReportField) {
                        Surface(
                            color = VdaaError.copy(alpha = 0.1f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, VdaaError.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Send signal to BIG BOSS Safety Admins",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = VdaaError,
                                    fontWeight = FontWeight.Bold
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    reportPresets.forEach { preset ->
                                        FilterChip(
                                            selected = selectedPreset == preset,
                                            onClick = { selectedPreset = preset },
                                            label = { Text(preset, style = MaterialTheme.typography.labelSmall) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = VdaaError.copy(alpha = 0.25f),
                                                selectedLabelColor = Color.White,
                                                containerColor = VdaaMidnightDeep,
                                                labelColor = VdaaTextSecondary
                                            )
                                        )
                                    }
                                }
                                OutlinedTextField(
                                    value = reportReason,
                                    onValueChange = { reportReason = it.take(220) },
                                    label = { Text("Additional Details (optional)") },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("seat_report_details_input")
                                )
                                Button(
                                    onClick = {
                                        val finalReason = if (reportReason.trim().isNotEmpty()) {
                                            "$selectedPreset: ${reportReason.trim()}".take(300)
                                        } else {
                                            selectedPreset
                                        }
                                        onReport(finalReason)
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = VdaaError),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("seat_report_submit_btn")
                                ) {
                                    Text("Submit Safety Report", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                if (seat.occupied && isTargetRoomOwner && !isMe && isOwnerOrRoomAdmin && !isSafetyAdmin) {
                    Surface(
                        color = VdaaGold.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, VdaaGold.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("owner_protected_notice")
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = VdaaGold,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Room Owner cannot be muted, frozen, or removed by Room Admins.",
                                style = MaterialTheme.typography.labelSmall,
                                color = VdaaGold,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                if (canModerateTarget) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("Moderation Controls", style = MaterialTheme.typography.labelLarge, color = VdaaTextMuted)
                    if (seat.occupied) {
                        // Freeze / Unfreeze Seated User (prevents self-unseat and room exit until unfrozen)
                        Button(
                            onClick = onToggleOccupantLock,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (seat.occupantLocked) VdaaTeal else VdaaGold,
                                contentColor = VdaaMidnightDeep
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("seat_occupant_lock_btn")
                        ) {
                            Icon(
                                imageVector = if (seat.occupantLocked) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (seat.occupantLocked) "Unfreeze User on Seat" else "Freeze User on Seat",
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        val mutePerm = when {
                            isSafetyAdmin -> "platform_muted"
                            isRoomOwner -> "owner_muted"
                            else -> "admin_muted"
                        }
                        val lockedBySafetyAdmin = !isSafetyAdmin &&
                            seat.micPermission in listOf("platform_muted", "announcement_locked")
                        val isMutedByMod = seat.micPermission in listOf("owner_muted", "admin_muted", "platform_muted", "announcement_locked")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = {
                                    onModerateSeat(
                                        null,
                                        if (isMutedByMod) "allowed" else mutePerm,
                                        false
                                    )
                                },
                                enabled = !lockedBySafetyAdmin,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("seat_mute_toggle_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MicOff,
                                    contentDescription = null,
                                    tint = if (lockedBySafetyAdmin) VdaaTextMuted else if (isMutedByMod) VdaaTeal else VdaaError,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = when {
                                        lockedBySafetyAdmin -> "Admin Locked"
                                        isMutedByMod -> "Unmute"
                                        else -> "Mute"
                                    },
                                    color = if (lockedBySafetyAdmin) VdaaTextMuted else VdaaTextPrimary,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            OutlinedButton(
                                onClick = { onModerateSeat(null, null, true) },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("seat_remove_from_seat_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PersonOff,
                                    contentDescription = null,
                                    tint = VdaaGold,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Remove",
                                    color = VdaaGold,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        // Remove occupant from seat AND close/lock the seat in one tap
                        OutlinedButton(
                            onClick = { onModerateSeat(true, null, true) },
                            border = BorderStroke(1.dp, VdaaGold.copy(alpha = 0.7f)),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("seat_remove_and_close_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = VdaaGold,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Remove & Close Seat",
                                color = VdaaGold,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        OutlinedButton(
                            onClick = onToggleApprovedMember,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("seat_toggle_room_member_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Key,
                                contentDescription = null,
                                tint = if (isTargetApprovedMember) VdaaGold else VdaaTeal,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isTargetApprovedMember) {
                                    "Revoke Room Member"
                                } else {
                                    "Make Room Member"
                                },
                                color = if (isTargetApprovedMember) VdaaGold else VdaaTeal,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if ((isRoomOwner || isSafetyAdmin) && !isTargetRoomOwner) {
                            OutlinedButton(
                                onClick = onToggleRoomAdmin,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = if (isTargetRoomAdmin) "Revoke Room Admin" else "Appoint Room Admin",
                                    color = VdaaTeal,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (isSafetyAdmin) {
                            Button(
                                onClick = onRemoveFromRoom,
                                colors = ButtonDefaults.buttonColors(containerColor = VdaaError, contentColor = Color.White),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("remove_member_from_room_btn")
                            ) {
                                Text(
                                    text = "Remove (Safety Override)",
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    } else {
                        OutlinedButton(
                            onClick = { onModerateSeat(!seat.seatLocked, null, false) },
                            border = BorderStroke(1.dp, VdaaGold.copy(alpha = 0.7f)),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("seat_lock_toggle_btn")
                        ) {
                            Icon(
                                imageVector = if (seat.seatLocked) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = VdaaGold,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (seat.seatLocked) "Unlock Seat" else "Lock Seat",
                                color = VdaaGold,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = VdaaTextSecondary, maxLines = 1, softWrap = false)
            }
        }
    )
}

@Composable
fun GiftStoreDialog(
    coinBalance: Long,
    speakers: List<RoomSeat>,
    hostId: String,
    hostName: String,
    isSafetyAdmin: Boolean = false,
    onDismiss: () -> Unit,
    onSendGift: (targetId: String, targetName: String, gift: GiftItem) -> Unit
) {
    val recipients = remember(speakers, hostId, hostName) {
        val list = speakers.map { it.occupantId to it.occupantName }.toMutableList()
        if (list.none { it.first == hostId }) {
            list.add(0, hostId to hostName)
        }
        list.distinctBy { it.first }
    }
    var selectedRecipient by remember { mutableStateOf(recipients.firstOrNull() ?: (hostId to hostName)) }
    var selectedTierFilter by remember { mutableStateOf("all") }
    val filteredGifts = remember(selectedTierFilter) {
        when (selectedTierFilter) {
            "free" -> VdaaCatalog.gifts.filter { it.isFree }
            "premium" -> VdaaCatalog.gifts.filter { !it.isFree }
            else -> VdaaCatalog.gifts
        }
    }

    val isDark = LocalVdaaDarkTheme.current
    val chipColors = FilterChipDefaults.filterChipColors(
        containerColor = VdaaSurfaceElevated,
        labelColor = VdaaTextPrimary,
        selectedContainerColor = VdaaAccent,
        selectedLabelColor = Color.White,
        selectedLeadingIconColor = Color.White
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = VdaaSurface,
        titleContentColor = VdaaTextPrimary,
        textContentColor = VdaaTextPrimary,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Gift Store", color = VdaaTextPrimary, maxLines = 1, softWrap = false)
                Surface(
                    color = VdaaGoldContainer,
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, VdaaGold.copy(alpha = 0.6f))
                ) {
                    Text(
                        text = if (isSafetyAdmin) "UNLIMITED · BOSS" else "$coinBalance coins",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isDark) Color(0xFFFDE68A) else Color(0xFF92400E),
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Recipient", style = MaterialTheme.typography.labelLarge, color = VdaaTextSecondary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(recipients) { pair ->
                        val isSelected = selectedRecipient.first == pair.first
                        FilterChip(
                            selected = isSelected,
                            onClick = { selectedRecipient = pair },
                            colors = chipColors,
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = isSelected,
                                borderColor = VdaaOutline,
                                selectedBorderColor = VdaaAccent
                            ),
                            label = {
                                Text(
                                    pair.second,
                                    color = if (isSelected) Color.White else VdaaTextPrimary,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val tiers = listOf(
                        Triple("all", "All", "gift_filter_all"),
                        Triple("free", "Free", "gift_filter_free"),
                        Triple("premium", "Premium", "gift_filter_premium")
                    )
                    tiers.forEach { (key, label, tag) ->
                        val isSelected = selectedTierFilter == key
                        FilterChip(
                            selected = isSelected,
                            onClick = { selectedTierFilter = key },
                            colors = chipColors,
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = isSelected,
                                borderColor = VdaaOutline,
                                selectedBorderColor = VdaaAccent
                            ),
                            label = {
                                Text(
                                    label,
                                    color = if (isSelected) Color.White else VdaaTextPrimary,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            modifier = Modifier.testTag(tag)
                        )
                    }
                }
                LazyColumn(
                    modifier = Modifier.height(250.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filteredGifts, key = { it.id }) { gift ->
                        val affordable = isSafetyAdmin || gift.isFree || coinBalance >= gift.coins
                        val isFreeBadge = gift.isFree || isSafetyAdmin
                        val badgeBorder = if (isFreeBadge) VdaaTeal else VdaaGold
                        val badgeContainer = when {
                            !affordable -> VdaaSurface
                            isFreeBadge -> VdaaTealContainer
                            else -> VdaaGoldContainer
                        }
                        val badgeTextColor = when {
                            !affordable -> VdaaTextMuted
                            isFreeBadge -> if (isDark) Color(0xFF5EEAD4) else Color(0xFF0F766E)
                            else -> if (isDark) Color(0xFFFDE68A) else Color(0xFF92400E)
                        }
                        Surface(
                            color = VdaaSurfaceElevated,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(
                                1.dp,
                                if (gift.isFree) VdaaTeal.copy(alpha = 0.6f) else VdaaGold.copy(alpha = 0.5f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("gift_item_${gift.id}")
                                .clickable(enabled = affordable) {
                                    onSendGift(selectedRecipient.first, selectedRecipient.second, gift)
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Text(gift.emoji, style = MaterialTheme.typography.headlineMedium)
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = gift.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = VdaaTextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = buildString {
                                                append("+${gift.xpBonus} XP")
                                                if (gift.effectTagline.isNotBlank()) {
                                                    append(" · ${gift.effectTagline}")
                                                }
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = VdaaTeal,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Surface(
                                    color = badgeContainer,
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, if (affordable) badgeBorder.copy(alpha = 0.65f) else VdaaOutline)
                                ) {
                                    Text(
                                        text = when {
                                            isSafetyAdmin -> "FREE · BOSS"
                                            gift.isFree -> "FREE"
                                            else -> "${gift.coins} coins"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = badgeTextColor,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close", color = VdaaTextPrimary) }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun RoomInfoDialog(
    room: VoiceRoom,
    jitsiState: JitsiBridgeState,
    seats: List<RoomSeat> = emptyList(),
    memberProfiles: List<UserProfile> = emptyList(),
    currentUserId: String = "",
    isRoomOwner: Boolean = false,
    isOwnerOrRoomAdmin: Boolean = false,
    isSafetyAdmin: Boolean = false,
    roomLockFeatureEnabled: Boolean = false,
    friendIds: Set<String> = emptySet(),
    followingIds: Set<String> = emptySet(),
    incomingFollowBackIds: Set<String> = emptySet(),
    onlineUserIds: Set<String>? = null,
    onCopyRoomCode: (String) -> Unit = {},
    onCreateInvite: ((String) -> Unit) -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onSelectLockMode: ((String) -> Unit)? = null,
    onOpenThemePicker: (() -> Unit)? = null,
    onOpenOwnerAnalytics: (() -> Unit)? = null,
    onToggleRoomAdmin: (targetUid: String, targetName: String) -> Unit = { _, _ -> },
    onToggleApprovedMember: (targetUid: String, targetName: String) -> Unit = { _, _ -> },
    onRemoveTempBan: (targetUid: String, targetName: String) -> Unit = { _, _ -> },
    onRemoveMember: (targetUid: String, targetName: String, targetIsPremium: Boolean) -> Unit = { _, _, _ -> },
    onAddFriend: (targetUid: String, targetName: String) -> Unit = { _, _ -> },
    onBlockUser: (targetUid: String, targetName: String) -> Unit = { _, _ -> },
    onReportUser: (targetUid: String, reason: String) -> Unit = { _, _ -> },
    onOpenUserProfile: ((targetUid: String, targetName: String, roleSubtitle: String, startWithReport: Boolean) -> Unit)? = null,
    onReconnectJitsi: () -> Unit = {},
    onToggleYouTubeEnabled: ((Boolean) -> Unit)? = null,
    onOpenYouTubePicker: (() -> Unit)? = null,
    activeReminderEpochMs: Long? = null,
    onScheduleRoomReminder: ((delayMinutes: Long) -> Unit)? = null,
    onCancelRoomReminder: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    var codeCopied by remember { mutableStateOf(false) }
    var generatedInviteCode by remember { mutableStateOf<String?>(null) }
    var inviteCopied by remember { mutableStateOf(false) }
    var expandedMemberUid by remember { mutableStateOf<String?>(null) }

    val profileByUid = remember(memberProfiles) { memberProfiles.associateBy { it.userId.ifBlank { it.id } } }
    val seatByUid = remember(seats) { seats.filter { it.occupied }.associateBy { it.occupantId } }
    val activeOnlineUids = remember(room.memberUids, seats, onlineUserIds) {
        if (onlineUserIds != null) {
            onlineUserIds
        } else {
            (room.memberUids + seats.filter { it.occupied }.map { it.occupantId })
                .filter { it.isNotBlank() }
                .toSet()
        }
    }
    // Strictly show ONLY Room Owner, Room Admins, and Approved Room Members (no transient visitors/listeners).
    val officialMemberIds = remember(room.ownerId, room.adminUids, room.approvedMemberUids) {
        (listOf(room.ownerId) + room.adminUids + room.approvedMemberUids)
            .filter { it.isNotBlank() }
            .distinct()
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .testTag("room_info_fullscreen"),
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
                                    text = "Room Settings & Members",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = VdaaTextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Controls, Temp Bans & Members",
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
                                    .testTag("room_info_back_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Back to room",
                                    tint = VdaaTextPrimary
                                )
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
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    color = VdaaSurface,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, VdaaOutline.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = room.title,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = VdaaTextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (room.description.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = room.description,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = VdaaTextSecondary
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                color = VdaaSurfaceElevated,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, VdaaOutline.copy(alpha = 0.35f))
                            ) {
                                Text(
                                    text = room.visibility.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (room.visibility == "private") VdaaGold else VdaaTeal,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        // Shareable Room Code with Copy button
                        Surface(
                            color = VdaaMidnightDeep,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, VdaaTeal.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Share Room ID", style = MaterialTheme.typography.labelSmall, color = VdaaTextMuted)
                                    Text(
                                        text = room.roomCode,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = VdaaTeal,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                OutlinedButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(room.roomCode))
                                        codeCopied = true
                                        onCopyRoomCode(room.roomCode)
                                    },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier.testTag("copy_room_code_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ContentCopy,
                                        contentDescription = "Copy room code",
                                        tint = VdaaTeal,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = if (codeCopied) "Copied!" else "Copy",
                                        color = VdaaTextPrimary,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }

                        if (isRoomOwner || isOwnerOrRoomAdmin || isSafetyAdmin) {
                            OutlinedButton(
                                onClick = {
                                    onCreateInvite { inviteCode ->
                                        generatedInviteCode = inviteCode
                                        inviteCopied = false
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("create_private_invite_btn")
                            ) {
                                Icon(Icons.Rounded.Key, contentDescription = null, tint = VdaaTeal, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Create Private Invite (25 uses)",
                                    color = VdaaTeal,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            generatedInviteCode?.let { invite ->
                                Surface(
                                    color = VdaaMidnightDeep,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, VdaaGold.copy(alpha = 0.55f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text("Private Invite Code", style = MaterialTheme.typography.labelSmall, color = VdaaTextMuted)
                                            Text(
                                                text = invite,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = VdaaGold,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.testTag("generated_invite_code")
                                            )
                                        }
                                        TextButton(
                                            onClick = {
                                                clipboard.setText(AnnotatedString(invite))
                                                inviteCopied = true
                                            },
                                            modifier = Modifier.testTag("copy_private_invite_btn")
                                        ) {
                                            Text(if (inviteCopied) "Copied!" else "Copy", color = VdaaTeal)
                                        }
                                    }
                                }
                            }
                        }

                        if (isRoomOwner || isSafetyAdmin) {
                            OutlinedButton(
                                onClick = onOpenSettings,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("room_settings_btn")
                            ) {
                                Icon(Icons.Rounded.Edit, contentDescription = null, tint = VdaaGold, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Edit Room Title & Details", color = VdaaGold, maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }

                // Professional Room Owner & Admin Settings Hub (Room Lock Modes, Background Theme, Analytics)
                if (isRoomOwner || isOwnerOrRoomAdmin || isSafetyAdmin) {
                    val activeLockMode = room.effectiveLockMode
                    val currentTheme = com.example.ui.components.RoomThemeCatalog.resolve(room.backgroundThemeId)
                    Surface(
                        color = VdaaSurface,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, VdaaOutline.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("room_owner_settings_section")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Room Access & Settings",
                                style = MaterialTheme.typography.titleSmall,
                                color = VdaaTextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            val canManageRoomLock = roomLockFeatureEnabled || isSafetyAdmin
                            Text(
                                text = "Room Lock & Entry Policy",
                                style = MaterialTheme.typography.labelMedium,
                                color = VdaaTextSecondary
                            )

                            if (canManageRoomLock) {
                                val lockOptions = listOf(
                                    Triple(
                                        VoiceRoom.LOCK_MODE_OPEN,
                                        "Open for All Users",
                                        "Anyone can join and listen in this room"
                                    ),
                                    Triple(
                                        VoiceRoom.LOCK_MODE_ADMINS_MEMBERS,
                                        "Allow Admins & Members Only",
                                        "Locked for public visitors — only Owner, Admins & Approved Members may enter"
                                    ),
                                    Triple(
                                        VoiceRoom.LOCK_MODE_FULL,
                                        "Lock Room for Everyone",
                                        "Locked for all users including Admins & Members (Owner access only)"
                                    )
                                )
                                lockOptions.forEach { (mode, label, subtitle) ->
                                    val selected = activeLockMode == mode
                                    val canSelectMode = when (mode) {
                                        VoiceRoom.LOCK_MODE_FULL -> isRoomOwner || isSafetyAdmin
                                        else -> isRoomOwner || isOwnerOrRoomAdmin || isSafetyAdmin
                                    }
                                    Surface(
                                        color = if (selected) VdaaGold.copy(alpha = 0.14f) else VdaaMidnightDeep,
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(
                                            1.dp,
                                            if (selected) VdaaGold else VdaaOutline.copy(alpha = 0.35f)
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable(enabled = canSelectMode && onSelectLockMode != null) {
                                                onSelectLockMode?.invoke(mode)
                                            }
                                            .testTag("room_lock_mode_$mode")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (mode == VoiceRoom.LOCK_MODE_OPEN) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                                                contentDescription = null,
                                                tint = if (selected) VdaaGold else VdaaTextMuted,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = label,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = if (selected) VdaaGold else VdaaTextPrimary,
                                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                                )
                                                Text(
                                                    text = subtitle,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = VdaaTextSecondary
                                                )
                                            }
                                            if (selected) {
                                                Surface(
                                                    color = VdaaGold.copy(alpha = 0.2f),
                                                    shape = RoundedCornerShape(999.dp)
                                                ) {
                                                    Text(
                                                        text = "ACTIVE",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = VdaaGold,
                                                        fontWeight = FontWeight.Bold,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            } else {
                                Surface(
                                    color = VdaaMidnightDeep,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, VdaaOutline.copy(alpha = 0.35f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("room_lock_disabled_notice")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.LockOpen,
                                                contentDescription = null,
                                                tint = VdaaTextMuted,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = "Room Lock is disabled by Platform Super Admin.",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = VdaaTextSecondary
                                            )
                                        }
                                        if (activeLockMode != VoiceRoom.LOCK_MODE_OPEN && onSelectLockMode != null && (isRoomOwner || isOwnerOrRoomAdmin)) {
                                            OutlinedButton(
                                                onClick = { onSelectLockMode(VoiceRoom.LOCK_MODE_OPEN) },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("room_lock_mode_${VoiceRoom.LOCK_MODE_OPEN}")
                                            ) {
                                                Text("Reopen Room for All Users", color = VdaaTeal)
                                            }
                                        }
                                    }
                                }
                            }

                            if (isRoomOwner || isSafetyAdmin) {
                                HorizontalDivider(thickness = 0.75.dp, color = VdaaOutline.copy(alpha = 0.28f))

                                // Owner-Only YouTube Watch-Together Setting Toggle
                                if (onToggleYouTubeEnabled != null) {
                                    Surface(
                                        color = VdaaMidnightDeep,
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(
                                            1.dp,
                                            if (room.youtubeEnabled) VdaaAccent.copy(alpha = 0.6f) else VdaaOutline.copy(alpha = 0.35f)
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("room_info_youtube_setting_card")
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Row(
                                                    modifier = Modifier.weight(1f),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                                ) {
                                                    Surface(
                                                        color = Color(0xFFDC2626).copy(alpha = 0.14f),
                                                        shape = RoundedCornerShape(8.dp),
                                                        modifier = Modifier.size(30.dp)
                                                    ) {
                                                        Box(contentAlignment = Alignment.Center) {
                                                            Icon(
                                                                imageVector = Icons.Rounded.SmartDisplay,
                                                                contentDescription = "YouTube stage",
                                                                tint = Color(0xFFDC2626),
                                                                modifier = Modifier.size(18.dp)
                                                            )
                                                        }
                                                    }
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = "YouTube Video Stage (16:9)",
                                                            style = MaterialTheme.typography.labelLarge,
                                                            color = VdaaTextPrimary,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                        Text(
                                                            text = "Owner-only: search keywords or paste YouTube links above the 10 seats",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = VdaaTextSecondary
                                                        )
                                                    }
                                                }
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Switch(
                                                    checked = room.youtubeEnabled,
                                                    onCheckedChange = { enabled -> onToggleYouTubeEnabled(enabled) },
                                                    colors = SwitchDefaults.colors(
                                                        checkedThumbColor = Color.White,
                                                        checkedTrackColor = VdaaAccent
                                                    ),
                                                    modifier = Modifier.testTag("room_info_youtube_toggle")
                                                )
                                            }
                                            if (room.youtubeEnabled && onOpenYouTubePicker != null) {
                                                Button(
                                                    onClick = onOpenYouTubePicker,
                                                    shape = RoundedCornerShape(10.dp),
                                                    colors = ButtonDefaults.buttonColors(
                                                        containerColor = VdaaAccent,
                                                        contentColor = Color.White
                                                    ),
                                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .testTag("room_info_open_youtube_picker_btn")
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Search,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text(
                                                        text = "Search YouTube or Paste Link",
                                                        fontWeight = FontWeight.Bold,
                                                        maxLines = 1
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                if (onOpenThemePicker != null) {
                                    OutlinedButton(
                                        onClick = onOpenThemePicker,
                                        border = BorderStroke(1.dp, currentTheme.accentColor.copy(alpha = 0.65f)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("room_info_theme_picker_btn")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Palette,
                                            contentDescription = null,
                                            tint = currentTheme.accentColor,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Room Background · ${currentTheme.name}",
                                            color = VdaaTextPrimary,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                if (onOpenOwnerAnalytics != null) {
                                    OutlinedButton(
                                        onClick = onOpenOwnerAnalytics,
                                        border = BorderStroke(1.dp, VdaaTeal.copy(alpha = 0.55f)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("room_info_owner_analytics_btn")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Analytics,
                                            contentDescription = null,
                                            tint = VdaaTeal,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Room Owner Analytics",
                                            color = VdaaTeal,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Owner Temporary Bans List (10-min vote removals; Owner can remove any ban early)
                if (isRoomOwner || isSafetyAdmin) {
                    val nowMs = System.currentTimeMillis()
                    val activeTempBans = room.activeTempBanEntries(nowMs)
                    Surface(
                        color = VdaaSurface,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(
                            1.dp,
                            if (activeTempBans.isNotEmpty()) VdaaError.copy(alpha = 0.55f) else VdaaOutline.copy(alpha = 0.35f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("room_temp_bans_section")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Temporary Bans (${activeTempBans.size})",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (activeTempBans.isNotEmpty()) VdaaError else VdaaTextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "10 min vote ban",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VdaaTextMuted
                                )
                            }
                            if (activeTempBans.isEmpty()) {
                                Text(
                                    text = "No temporarily banned users.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = VdaaTextMuted
                                )
                            } else {
                                activeTempBans.forEach { (bannedUid, storedName, expiresAtMs) ->
                                    val bannedName = storedName.takeIf { it.isNotBlank() }
                                        ?: profileByUid[bannedUid]?.publicPersonaName
                                        ?: "User_${bannedUid.take(5)}"
                                    val remainingSec = ((expiresAtMs - nowMs).coerceAtLeast(0L) + 999L) / 1000L
                                    val mins = remainingSec / 60L
                                    val secs = remainingSec % 60L
                                    val timeLeftLabel = if (mins > 0L) "${mins}m ${secs}s left" else "${secs}s left"
                                    Surface(
                                        color = VdaaMidnightDeep,
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, VdaaError.copy(alpha = 0.35f)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("temp_ban_row_$bannedUid")
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 9.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                AvatarBubble(name = bannedName, size = 34.dp)
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = bannedName,
                                                        style = MaterialTheme.typography.titleSmall,
                                                        color = VdaaTextPrimary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = "Vote ban · $timeLeftLabel",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = VdaaError
                                                    )
                                                }
                                            }
                                            Spacer(modifier = Modifier.width(8.dp))
                                            OutlinedButton(
                                                onClick = { onRemoveTempBan(bannedUid, bannedName) },
                                                border = BorderStroke(1.dp, VdaaTeal.copy(alpha = 0.7f)),
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                modifier = Modifier
                                                    .height(34.dp)
                                                    .testTag("remove_temp_ban_btn_$bannedUid")
                                            ) {
                                                Text(
                                                    text = "Unban",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = VdaaTeal,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Official Room Roster: strictly Owner, Admins & Approved Room Members
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Room Owner, Admins & Members (${officialMemberIds.size})",
                        style = MaterialTheme.typography.titleSmall,
                        color = VdaaTextPrimary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    officialMemberIds.forEach { memberUid ->
                        val prof = profileByUid[memberUid]
                        val seat = seatByUid[memberUid]
                        val name = prof?.publicPersonaName
                            ?: seat?.occupantName?.takeIf { it.isNotBlank() }
                            ?: if (memberUid == room.ownerId) room.ownerUsername else "Voktalk_${memberUid.take(5)}"
                        val isPremium = prof?.premiumMember ?: seat?.occupantPremium ?: false
                        val level = prof?.level ?: seat?.occupantLevel ?: 1L
                        val isOwner = memberUid == room.ownerId
                        val isAdmin = memberUid in room.adminUids
                        val isApprovedMember = memberUid in room.approvedMemberUids
                        val isOnlineInRoom = memberUid in activeOnlineUids
                        val isSelf = memberUid == currentUserId
                        val roleBadge = when {
                            isOwner -> "OWNER" to VdaaAccent
                            isAdmin -> "ADMIN" to VdaaTeal
                            else -> "MEMBER" to VdaaGold
                        }

                        Surface(
                            color = VdaaSurface,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, VdaaOutline.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !isSelf) {
                                    expandedMemberUid = if (expandedMemberUid == memberUid) null else memberUid
                                }
                                .testTag("room_participant_$memberUid")
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                        AvatarBubble(
                                            name = name,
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
                                                if (isOnlineInRoom) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(8.dp)
                                                            .clip(CircleShape)
                                                            .background(VdaaGreen)
                                                    )
                                                }
                                                Text(
                                                    text = if (isSelf) "$name (You)" else name,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = VdaaTextPrimary,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Text(
                                                text = buildString {
                                                    append("LVL $level")
                                                    if (isOnlineInRoom) append(" · In Room")
                                                    if (seat != null) append(" · Seat #${seat.seatNumber}")
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (isOnlineInRoom) VdaaGreen else VdaaTextSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Surface(
                                        color = roleBadge.second.copy(alpha = 0.16f),
                                        shape = RoundedCornerShape(8.dp),
                                        border = BorderStroke(1.dp, roleBadge.second.copy(alpha = 0.4f))
                                    ) {
                                        Text(
                                            text = roleBadge.first,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = roleBadge.second,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            softWrap = false,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }

                                if (expandedMemberUid == memberUid && !isSelf) {
                                    val isFriend = memberUid in friendIds
                                    val isFollowing = memberUid in followingIds
                                    val isFollowBack = memberUid in incomingFollowBackIds
                                    FlowRow(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        when {
                                            isFriend -> {
                                                Surface(
                                                    color = VdaaTeal.copy(alpha = 0.14f),
                                                    shape = RoundedCornerShape(999.dp),
                                                    border = BorderStroke(1.dp, VdaaTeal.copy(alpha = 0.5f)),
                                                    modifier = Modifier.testTag("participant_friends_badge_$memberUid")
                                                ) {
                                                    Text(
                                                        text = "Friends ✓",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = VdaaTeal,
                                                        fontWeight = FontWeight.Bold,
                                                        maxLines = 1,
                                                        softWrap = false,
                                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                                    )
                                                }
                                            }
                                            isFollowing -> {
                                                Surface(
                                                    color = VdaaTeal.copy(alpha = 0.10f),
                                                    shape = RoundedCornerShape(999.dp),
                                                    border = BorderStroke(1.dp, VdaaTeal.copy(alpha = 0.45f)),
                                                    modifier = Modifier.testTag("participant_following_badge_$memberUid")
                                                ) {
                                                    Text(
                                                        text = "Following",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = VdaaTeal,
                                                        fontWeight = FontWeight.SemiBold,
                                                        maxLines = 1,
                                                        softWrap = false,
                                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                                    )
                                                }
                                            }
                                            isFollowBack -> {
                                                TextButton(
                                                    onClick = { onAddFriend(memberUid, name) },
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                                    modifier = Modifier.testTag("participant_add_friend_$memberUid")
                                                ) {
                                                    Text("Follow Back", color = VdaaGold, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                                                }
                                            }
                                            else -> {
                                                TextButton(
                                                    onClick = { onAddFriend(memberUid, name) },
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                                    modifier = Modifier.testTag("participant_add_friend_$memberUid")
                                                ) {
                                                    Text("Follow", color = VdaaTeal, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                                                }
                                            }
                                        }
                                        TextButton(
                                            onClick = { onBlockUser(memberUid, name) },
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                        ) {
                                            Text("Block", color = VdaaTextSecondary, maxLines = 1, softWrap = false)
                                        }
                                        TextButton(
                                            onClick = {
                                                if (onOpenUserProfile != null) {
                                                    onOpenUserProfile(memberUid, name, "${roleBadge.first} · LVL $level", true)
                                                } else {
                                                    onReportUser(memberUid, "Room participant safety report")
                                                }
                                            },
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                            modifier = Modifier.testTag("participant_report_$memberUid")
                                        ) {
                                            Text("Report User", color = VdaaError, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                                        }
                                    }
                                    if ((isOwnerOrRoomAdmin || isSafetyAdmin) && !isOwner) {
                                        OutlinedButton(
                                            onClick = { onToggleApprovedMember(memberUid, name) },
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("participant_toggle_member_$memberUid")
                                        ) {
                                            Text(
                                                text = if (isApprovedMember) {
                                                    "Revoke Room Member"
                                                } else {
                                                    "Make Room Member"
                                                },
                                                color = if (isApprovedMember) VdaaGold else VdaaTeal,
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    if ((isRoomOwner || isSafetyAdmin) && !isOwner) {
                                        OutlinedButton(
                                            onClick = { onToggleRoomAdmin(memberUid, name) },
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("participant_toggle_admin_$memberUid")
                                        ) {
                                            Text(
                                                text = if (isAdmin) "Revoke Room Admin" else "Appoint Room Admin",
                                                color = VdaaTeal,
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    if (isSafetyAdmin && !isOwner) {
                                        Button(
                                            onClick = { onRemoveMember(memberUid, name, isPremium) },
                                            colors = ButtonDefaults.buttonColors(containerColor = VdaaError, contentColor = Color.White),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("participant_remove_$memberUid")
                                        ) {
                                            Text(
                                                text = "Remove (Safety Override)",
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

                if (onScheduleRoomReminder != null) {
                    Surface(
                        color = VdaaSurface,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(
                            1.dp,
                            if (activeReminderEpochMs != null) VdaaTeal.copy(alpha = 0.55f) else VdaaOutline.copy(alpha = 0.35f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("room_reminder_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Alarm,
                                    contentDescription = null,
                                    tint = if (activeReminderEpochMs != null) VdaaTeal else VdaaGold,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Local Room Reminder",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = VdaaTextPrimary,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = if (activeReminderEpochMs != null) {
                                            val minsLeft = (((activeReminderEpochMs - System.currentTimeMillis()) / 60_000L).coerceAtLeast(1L))
                                            "Reminder scheduled in ~${minsLeft}m (stored locally)"
                                        } else {
                                            "Get a local notification to jump back into this room"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (activeReminderEpochMs != null) VdaaTeal else VdaaTextSecondary
                                    )
                                }
                                if (activeReminderEpochMs != null && onCancelRoomReminder != null) {
                                    TextButton(
                                        onClick = onCancelRoomReminder,
                                        modifier = Modifier.testTag("room_reminder_cancel_btn")
                                    ) {
                                        Text("Cancel", color = VdaaError, style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(15L to "15m", 30L to "30m", 60L to "1h").forEach { (mins, label) ->
                                    OutlinedButton(
                                        onClick = { onScheduleRoomReminder(mins) },
                                        border = BorderStroke(1.dp, VdaaGold.copy(alpha = 0.55f)),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(36.dp)
                                            .testTag("room_reminder_${mins}m_btn")
                                    ) {
                                        Text(
                                            text = "In $label",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = VdaaGold,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))
                OutlinedButton(
                    onClick = onReconnectJitsi,
                    border = BorderStroke(1.dp, VdaaGold.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("room_reconnect_jitsi_btn")
                ) {
                    Text("Reconnect Room Audio", color = VdaaGold, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
fun RoomSettingsDialog(
    room: VoiceRoom,
    onDismiss: () -> Unit,
    onSave: (title: String, description: String, visibility: String) -> Unit = { _, _, _ -> },
    onSaveWithTheme: ((title: String, description: String, visibility: String, backgroundThemeId: String) -> Unit)? = null,
    onSaveFull: ((title: String, description: String, visibility: String, backgroundThemeId: String, youtubeEnabled: Boolean) -> Unit)? = null,
    onSaveFullWithPrivacy: ((title: String, description: String, visibility: String, backgroundThemeId: String, youtubeEnabled: Boolean, autoWipeChatMinutes: Long) -> Unit)? = null
) {
    var title by remember { mutableStateOf(room.title) }
    var description by remember { mutableStateOf(room.description) }
    var visibility by remember { mutableStateOf(room.visibility.ifBlank { "public" }) }
    var backgroundThemeId by remember { mutableStateOf(room.backgroundThemeId.ifBlank { com.example.ui.components.RoomThemeCatalog.DEFAULT_THEME_ID }) }
    var youtubeEnabled by remember { mutableStateOf(room.youtubeEnabled) }
    var autoWipeChatMinutes by remember { mutableStateOf(room.autoWipeChatMinutes.takeIf { it in setOf(0L, 5L, 15L, 60L) } ?: 0L) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = VdaaSurface,
        title = { Text("Room Settings", color = VdaaTextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(80) },
                    label = { Text("Room Title") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_room_title_input")
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it.take(300) },
                    label = { Text("Topic / Description") },
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_room_desc_input")
                )
                Text("Visibility", style = MaterialTheme.typography.labelLarge, color = VdaaTextSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = visibility == "public",
                        onClick = { visibility = "public" },
                        label = { Text("Public", maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("edit_room_visibility_public")
                    )
                    FilterChip(
                        selected = visibility == "private",
                        onClick = { visibility = "private" },
                        label = { Text("Private", maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("edit_room_visibility_private")
                    )
                }
                Surface(
                    color = VdaaMidnightDeep,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(
                        1.dp,
                        if (autoWipeChatMinutes > 0L) VdaaTeal.copy(alpha = 0.6f) else VdaaOutline.copy(alpha = 0.35f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoDelete,
                                contentDescription = null,
                                tint = if (autoWipeChatMinutes > 0L) VdaaTeal else VdaaTextMuted,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Auto-Wipe Chat Messages",
                                style = MaterialTheme.typography.labelLarge,
                                color = VdaaTextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = "Hide room chat messages older than the selected window for privacy",
                            style = MaterialTheme.typography.labelSmall,
                            color = VdaaTextSecondary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(0L to "Off", 5L to "5m", 15L to "15m", 60L to "60m").forEach { (mins, label) ->
                                FilterChip(
                                    selected = autoWipeChatMinutes == mins,
                                    onClick = { autoWipeChatMinutes = mins },
                                    label = { Text(label, maxLines = 1, softWrap = false) },
                                    modifier = Modifier.testTag("edit_room_autowipe_${mins}")
                                )
                            }
                        }
                    }
                }
                Surface(
                    color = VdaaMidnightDeep,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(
                        1.dp,
                        if (youtubeEnabled) VdaaAccent.copy(alpha = 0.6f) else VdaaOutline.copy(alpha = 0.35f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Enable YouTube Player (16:9)",
                                style = MaterialTheme.typography.labelLarge,
                                color = VdaaTextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Allow room owner to play YouTube videos & listeners to suggest songs",
                                style = MaterialTheme.typography.labelSmall,
                                color = VdaaTextSecondary
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = youtubeEnabled,
                            onCheckedChange = { youtubeEnabled = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = VdaaAccent
                            ),
                            modifier = Modifier.testTag("edit_room_youtube_toggle")
                        )
                    }
                }
                com.example.ui.components.RoomThemePickerRow(
                    selectedThemeId = backgroundThemeId,
                    onSelectTheme = { backgroundThemeId = it.id }
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    when {
                        onSaveFullWithPrivacy != null -> onSaveFullWithPrivacy(
                            title,
                            description,
                            visibility,
                            backgroundThemeId,
                            youtubeEnabled,
                            autoWipeChatMinutes
                        )
                        onSaveFull != null -> onSaveFull(title, description, visibility, backgroundThemeId, youtubeEnabled)
                        onSaveWithTheme != null -> onSaveWithTheme(title, description, visibility, backgroundThemeId)
                        else -> onSave(title, description, visibility)
                    }
                },
                enabled = title.trim().length >= 3,
                colors = ButtonDefaults.buttonColors(containerColor = VdaaAccent, contentColor = Color.White),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                modifier = Modifier.testTag("save_room_settings_btn")
            ) {
                Text("Save", maxLines = 1, softWrap = false)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = VdaaTextSecondary, maxLines = 1, softWrap = false)
            }
        }
    )
}

@Composable
fun AnnouncementInputDialog(
    onDismiss: () -> Unit,
    onBroadcast: (text: String, audioUrl: String) -> Unit
) {
    var text by remember { mutableStateOf("") }
    var audioUrl by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = VdaaSurface,
        title = {
            Text(
                text = "BIG BOSS Broadcast",
                color = VdaaGold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    "Mutes all speakers in 1 tap, turns BIG BOSS mic LIVE, displays the official banner, and plays your voice announcement or audio clip across the room.",
                    style = MaterialTheme.typography.bodySmall,
                    color = VdaaTextSecondary
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.take(200) },
                    label = { Text("Announcement Message") },
                    placeholder = { Text("Attention everyone! Big Boss speaking...") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("big_boss_announce_text_input")
                )
                OutlinedTextField(
                    value = audioUrl,
                    onValueChange = { audioUrl = it.take(500) },
                    label = { Text("Optional Audio Clip URL (MP3/M4A)") },
                    placeholder = { Text("Leave blank for live mic + built-in voice") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("big_boss_announce_audio_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onBroadcast(text.trim(), audioUrl.trim()) },
                enabled = text.trim().length >= 3,
                colors = ButtonDefaults.buttonColors(containerColor = VdaaGold, contentColor = VdaaMidnightDeep),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier.testTag("big_boss_announce_confirm_btn")
            ) {
                Text("Broadcast", fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = VdaaTextSecondary, maxLines = 1, softWrap = false)
            }
        }
    )
}

@Composable
fun JitsiDebugLogsDialog(
    jitsiState: JitsiBridgeState,
    activeParticipantsCount: Int,
    logs: List<JitsiDebugLogEntry>,
    onClearLogs: () -> Unit,
    onDismiss: () -> Unit
) {
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = VdaaSurface,
        modifier = Modifier.testTag("jitsi_debug_logs_dialog"),
        title = {
            Text(
                text = "Jitsi Diagnostics & Logs",
                color = VdaaTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    color = VdaaMidnightDeep,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, VdaaOutline.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Phase: ${jitsiState.phase.name} · Quality: ${jitsiState.connectionQuality}",
                            style = MaterialTheme.typography.labelMedium,
                            color = VdaaTeal,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Active Jitsi Participants: $activeParticipantsCount",
                            style = MaterialTheme.typography.labelSmall,
                            color = VdaaTextPrimary
                        )
                        jitsiState.lastError?.takeIf { it.isNotBlank() }?.let { err ->
                            Text(
                                text = "Last Error: $err",
                                style = MaterialTheme.typography.labelSmall,
                                color = VdaaError
                            )
                        }
                    }
                }

                if (logs.isEmpty()) {
                    Text(
                        text = "No Jitsi quality or conference error events logged yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = VdaaTextMuted,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 260.dp)
                            .testTag("jitsi_debug_log_list"),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(logs, key = { it.id }) { entry ->
                            val badgeColor = when (entry.level) {
                                JitsiLogLevel.ERROR -> VdaaError
                                JitsiLogLevel.QUALITY -> VdaaGold
                                JitsiLogLevel.INFO -> VdaaTeal
                            }
                            Surface(
                                color = VdaaSurfaceElevated,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${entry.level.name} · ${entry.eventName}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = badgeColor,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = entry.timestampLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = VdaaTextMuted,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = entry.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = VdaaTextPrimary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(
                    onClick = {
                        val dump = logs.joinToString("\n") {
                            "[${it.timestampLabel}] ${it.level.name} ${it.eventName}: ${it.message}"
                        }
                        clipboard.setText(AnnotatedString(dump))
                        copied = true
                    },
                    enabled = logs.isNotEmpty(),
                    modifier = Modifier.testTag("copy_jitsi_logs_btn")
                ) {
                    Text(if (copied) "Copied" else "Copy", color = VdaaTeal)
                }
                TextButton(
                    onClick = onClearLogs,
                    enabled = logs.isNotEmpty(),
                    modifier = Modifier.testTag("clear_jitsi_logs_btn")
                ) {
                    Text("Clear", color = VdaaTextSecondary)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = VdaaAccent)
            }
        }
    )
}
