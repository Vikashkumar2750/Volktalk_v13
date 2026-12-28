package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.HowToVote
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.PersonOff
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VolumeDown
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.example.data.jitsi.JitsiBridgeState
import com.example.data.jitsi.JitsiDebugLogEntry
import com.example.data.jitsi.JitsiLogLevel
import com.example.data.model.GiftItem
import com.example.data.model.MicPrecedence
import com.example.data.model.RoomSeat
import com.example.data.model.VdaaCatalog
import com.example.data.model.VoiceRoom
import com.example.ui.theme.LocalVdaaDarkTheme
import com.example.ui.theme.VdaaAccent
import com.example.ui.theme.VdaaCorners
import com.example.ui.theme.VdaaError
import com.example.ui.theme.VdaaGold
import com.example.ui.theme.VdaaGoldContainer
import com.example.ui.theme.VdaaLiveOnInk
import com.example.ui.theme.VdaaMidnightDeep
import com.example.ui.theme.VdaaOnAccent
import com.example.ui.theme.VdaaOnError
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
                        color = VdaaAccent
                    )
                    if (seat.occupantLocked) {
                        Surface(
                            color = VdaaGold.copy(alpha = 0.14f),
                            shape = VdaaCorners.medium,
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
                        colors = ButtonDefaults.buttonColors(containerColor = VdaaAccent, contentColor = VdaaOnAccent),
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
                            shape = VdaaCorners.medium,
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
                            containerColor = VdaaAccent,
                            contentColor = VdaaOnAccent,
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
                        shape = VdaaCorners.medium,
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
                                        tint = if (userVolume <= 0.01f) VdaaError else VdaaAccent,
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
                                    thumbColor = VdaaAccent,
                                    activeTrackColor = VdaaAccent,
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
                            shape = VdaaCorners.medium,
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
                                color = if (hasMyAdminVote || isTargetTempAdmin) VdaaAccent.copy(alpha = 0.14f) else VdaaSurfaceElevated,
                                shape = VdaaCorners.medium,
                                border = BorderStroke(
                                    1.dp,
                                    if (hasMyAdminVote || isTargetTempAdmin) VdaaAccent.copy(alpha = 0.7f) else VdaaOutline.copy(alpha = 0.4f)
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
                                            if (hasMyAdminVote || isTargetTempAdmin) VdaaAccent else VdaaGold.copy(alpha = 0.75f)
                                        ),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("seat_vote_admin_btn")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.AdminPanelSettings,
                                            contentDescription = null,
                                            tint = if (hasMyAdminVote || isTargetTempAdmin) VdaaAccent else VdaaGold,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = when {
                                                isTargetTempAdmin -> "Voted Admin Active (30m)"
                                                hasMyAdminVote -> "Admin Vote Cast ($adminVoteCount/${VoiceRoom.VOTE_ADMIN_THRESHOLD}) · Undo"
                                                else -> "Vote for Admin ($adminVoteCount/${VoiceRoom.VOTE_ADMIN_THRESHOLD})"
                                            },
                                            color = if (hasMyAdminVote || isTargetTempAdmin) VdaaAccent else VdaaTextPrimary,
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
                                color = VdaaAccent.copy(alpha = 0.14f),
                                shape = VdaaCorners.extraLarge,
                                border = BorderStroke(1.dp, VdaaAccent.copy(alpha = 0.55f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .testTag("seat_already_friends_badge")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "Friends ✓",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = VdaaAccent,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        } else if (isFriendRequestSent) {
                            Surface(
                                color = VdaaGold.copy(alpha = 0.14f),
                                shape = VdaaCorners.extraLarge,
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
                                    color = VdaaAccent,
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
                            shape = VdaaCorners.medium,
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
                                                selectedLabelColor = VdaaTextPrimary,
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
                        shape = VdaaCorners.medium,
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
                                containerColor = if (seat.occupantLocked) VdaaAccent else VdaaGold,
                                contentColor = VdaaOnAccent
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
                                    tint = if (lockedBySafetyAdmin) VdaaTextMuted else if (isMutedByMod) VdaaAccent else VdaaError,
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
                                tint = if (isTargetApprovedMember) VdaaGold else VdaaAccent,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isTargetApprovedMember) {
                                    "Revoke Room Member"
                                } else {
                                    "Make Room Member"
                                },
                                color = if (isTargetApprovedMember) VdaaGold else VdaaAccent,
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
                                    color = VdaaAccent,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (isSafetyAdmin) {
                            Button(
                                onClick = onRemoveFromRoom,
                                colors = ButtonDefaults.buttonColors(containerColor = VdaaError, contentColor = VdaaOnError),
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
        selectedLabelColor = VdaaOnAccent,
        selectedLeadingIconColor = VdaaOnAccent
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
                    shape = VdaaCorners.pill,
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
                                    color = if (isSelected) VdaaOnAccent else VdaaTextPrimary,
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
                                    color = if (isSelected) VdaaOnAccent else VdaaTextPrimary,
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
                            isFreeBadge -> if (isDark) VdaaLiveOnInk else Color(0xFF0F766E)
                            else -> if (isDark) Color(0xFFFDE68A) else Color(0xFF92400E)
                        }
                        Surface(
                            color = VdaaSurfaceElevated,
                            shape = VdaaCorners.medium,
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
                                    shape = VdaaCorners.small,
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
                text = "Voice Audio Diagnostics",
                color = VdaaTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    color = VdaaMidnightDeep,
                    shape = VdaaCorners.medium,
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
                            color = VdaaAccent,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Active Audio Participants: $activeParticipantsCount",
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
                        text = "No voice quality or audio error events logged yet.",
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
                                shape = VdaaCorners.medium,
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
                    Text(if (copied) "Copied" else "Copy", color = VdaaAccent)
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
