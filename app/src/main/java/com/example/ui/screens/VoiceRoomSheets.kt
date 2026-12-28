package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.EventBusy
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.HowToVote
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PersonRemove
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
import com.example.ui.components.BlockPersonDialog
import com.example.ui.components.PersonActionPill
import com.example.ui.components.PersonHeader
import com.example.ui.components.PersonReportReasons
import com.example.ui.components.PersonVolumeRow
import com.example.ui.components.VdaaBottomSheet
import com.example.ui.components.VdaaChoiceChip
import com.example.ui.components.VdaaNotice
import com.example.ui.components.VdaaPrimaryButton
import com.example.ui.components.VdaaReportForm
import com.example.ui.components.VdaaSegmentedTabs
import com.example.ui.components.VdaaTabOption
import com.example.ui.components.VdaaTonalButton
import com.example.ui.components.vdaaFieldColors
import com.example.ui.theme.VdaaAccent
import com.example.ui.theme.VdaaCorners
import com.example.ui.theme.VdaaError
import com.example.ui.theme.VdaaErrorContainer
import com.example.ui.theme.VdaaGold
import com.example.ui.theme.VdaaGoldContainer
import com.example.ui.theme.VdaaMidnightDeep
import com.example.ui.theme.VdaaOnAccent
import com.example.ui.theme.VdaaOutline
import com.example.ui.theme.VdaaSurface
import com.example.ui.theme.VdaaSurfaceElevated
import com.example.ui.theme.VdaaTeal
import com.example.ui.theme.VdaaTextMuted
import com.example.ui.theme.VdaaTextPrimary
import com.example.ui.theme.VdaaTextSecondary

/** Community voting on seats and admins is switched off for now. */
private const val SEAT_VOTING_ENABLED = false

/** What you can do with a seat on the stage, or with the person sitting in it. */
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
    val uid = seat.occupantId
    val name = seat.occupantName
    val isMe = uid == currentUserId
    val canManage = (isOwnerOrRoomAdmin || isSafetyAdmin) &&
        !isMe &&
        (!seat.occupied || !isTargetRoomOwner || isSafetyAdmin)
    var reporting by remember { mutableStateOf(false) }
    var askBlock by remember { mutableStateOf(false) }

    VdaaBottomSheet(onDismiss = onDismiss, testTag = "seat_action_sheet") {
        if (seat.occupied) {
            PersonHeader(
                name = name,
                subtitle = "Level ${seat.occupantLevel} · ${MicPrecedence.labelForPermission(seat.micPermission)}",
                avatarSeed = uid.hashCode(),
                isPremium = seat.occupantPremium
            )
        } else {
            Column {
                Text("Seat ${seat.seatNumber}", style = MaterialTheme.typography.headlineSmall, color = VdaaTextPrimary)
                Text(
                    text = if (seat.seatLocked) "Locked by the host" else "Free. Sit here to talk.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = VdaaTextSecondary
                )
            }
        }
        if (seat.occupied && isTargetRoomOwner && !isMe && isOwnerOrRoomAdmin && !isSafetyAdmin) {
            GoldNotice("Admins can't mute or remove the room owner.", Icons.Rounded.Shield, "owner_protected_notice")
        }
        if (seat.occupied && seat.occupantLocked) {
            GoldNotice("Locked on this seat by the host. Can't leave until unlocked.", Icons.Rounded.Lock)
        }
        if (seat.occupied && seat.occupantPremium && canManage && !isSafetyAdmin) {
            GoldNotice("Premium members can't be removed from the room by the host.", Icons.Rounded.WorkspacePremium)
        }

        when {
            !seat.occupied -> if (!seat.seatLocked || isSafetyAdmin) {
                VdaaPrimaryButton("Sit here", onTakeSeat, Modifier.fillMaxWidth(), testTag = "seat_sit_btn")
            }
            isMe -> MySeatActions(seat, isSafetyAdmin, onToggleMyMic, onLeaveSeat)
            else -> {
                if (!isGhostMuted) {
                    PersonVolumeRow(name, userVolume, onSetUserVolume, sliderTestTag = "seat_user_volume_slider")
                }
                SheetActions {
                    PersonActionPill(Icons.Rounded.CardGiftcard, "Send gift", onOpenGift, "seat_send_gift_btn", primary = true)
                    when {
                        isAlreadyFriend ->
                            PersonActionPill(Icons.Rounded.Check, "Friends", {}, "seat_already_friends_badge", enabled = false)
                        isFriendRequestSent ->
                            PersonActionPill(Icons.Rounded.Check, "Request sent", {}, "seat_request_sent_badge", enabled = false)
                        else -> PersonActionPill(Icons.Rounded.PersonAdd, "Add friend", onAddFriend, "seat_add_friend_btn")
                    }
                    PersonActionPill(
                        icon = if (isGhostMuted) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                        label = if (isGhostMuted) "Unmute for me" else "Mute for me",
                        onClick = onToggleGhostMute,
                        testTag = "seat_ghost_mute_btn"
                    )
                    PersonActionPill(
                        icon = Icons.Rounded.Flag,
                        label = if (reporting) "Close report" else "Report",
                        onClick = { reporting = !reporting },
                        testTag = "seat_report_user_btn",
                        tint = VdaaError
                    )
                    PersonActionPill(Icons.Rounded.Block, "Block", { askBlock = true }, "seat_block_user_btn", tint = VdaaError)
                }
                if (reporting) {
                    VdaaReportForm(
                        reasons = PersonReportReasons,
                        onSubmit = onReport,
                        detailsTestTag = "seat_report_details_input",
                        submitTestTag = "seat_report_submit_btn"
                    )
                }
                if (SEAT_VOTING_ENABLED && !isTargetRoomOwner) {
                    SheetActions {
                        PersonActionPill(
                            icon = Icons.Rounded.HowToVote,
                            label = (if (hasMyVote) "Undo vote " else "Vote to remove ") +
                                "${seat.voteCount}/${RoomSeat.AUTO_UNSEAT_VOTE_THRESHOLD}",
                            onClick = onToggleVote,
                            testTag = "seat_vote_btn"
                        )
                        if (!isTargetRoomAdmin || isTargetTempAdmin) {
                            PersonActionPill(
                                icon = Icons.Rounded.AdminPanelSettings,
                                label = (if (hasMyAdminVote) "Undo admin vote " else "Vote for admin ") +
                                    "$adminVoteCount/${VoiceRoom.VOTE_ADMIN_THRESHOLD}",
                                onClick = onVoteTempAdmin,
                                testTag = "seat_vote_admin_btn",
                                enabled = !isTargetTempAdmin
                            )
                        }
                    }
                }
            }
        }

        if (canManage) {
            Text(
                text = "For everyone in the room",
                style = MaterialTheme.typography.titleSmall,
                color = VdaaTextSecondary,
                modifier = Modifier.padding(top = 4.dp)
            )
            SheetActions {
                if (seat.occupied) {
                    val mutedByModerator = seat.micPermission in ModeratorMutes
                    val lockedBySafetyTeam = !isSafetyAdmin && seat.micPermission in SafetyTeamMutes
                    PersonActionPill(
                        icon = if (mutedByModerator) Icons.Rounded.Mic else Icons.Rounded.MicOff,
                        label = when {
                            lockedBySafetyTeam -> "Mic off by safety team"
                            mutedByModerator -> "Allow mic"
                            else -> "Turn mic off"
                        },
                        onClick = {
                            val mute = when {
                                isSafetyAdmin -> "platform_muted"
                                isRoomOwner -> "owner_muted"
                                else -> "admin_muted"
                            }
                            onModerateSeat(null, if (mutedByModerator) "allowed" else mute, false)
                        },
                        testTag = "seat_mute_toggle_btn",
                        enabled = !lockedBySafetyTeam
                    )
                    PersonActionPill(
                        icon = Icons.Rounded.PersonRemove,
                        label = "Remove from seat",
                        onClick = { onModerateSeat(null, null, true) },
                        testTag = "seat_remove_from_seat_btn",
                        tint = VdaaError
                    )
                    PersonActionPill(
                        icon = Icons.Rounded.EventBusy,
                        label = "Remove and lock seat",
                        onClick = { onModerateSeat(true, null, true) },
                        testTag = "seat_remove_and_close_btn",
                        tint = VdaaError
                    )
                    PersonActionPill(
                        icon = if (seat.occupantLocked) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                        label = if (seat.occupantLocked) "Unlock from seat" else "Lock on seat",
                        onClick = onToggleOccupantLock,
                        testTag = "seat_occupant_lock_btn"
                    )
                    PersonActionPill(
                        icon = Icons.Rounded.Key,
                        label = if (isTargetApprovedMember) "Remove as member" else "Make member",
                        onClick = onToggleApprovedMember,
                        testTag = "seat_toggle_room_member_btn"
                    )
                    if ((isRoomOwner || isSafetyAdmin) && !isTargetRoomOwner) {
                        PersonActionPill(
                            icon = Icons.Rounded.AdminPanelSettings,
                            label = if (isTargetRoomAdmin) "Remove as admin" else "Make admin",
                            onClick = onToggleRoomAdmin,
                            testTag = "seat_toggle_room_admin_btn"
                        )
                    }
                    if (isSafetyAdmin) {
                        PersonActionPill(
                            Icons.Rounded.Block, "Remove from room", onRemoveFromRoom, "remove_member_from_room_btn", tint = VdaaError
                        )
                    }
                } else {
                    PersonActionPill(
                        icon = if (seat.seatLocked) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                        label = if (seat.seatLocked) "Unlock seat" else "Lock seat",
                        onClick = { onModerateSeat(!seat.seatLocked, null, false) },
                        testTag = "seat_lock_toggle_btn"
                    )
                }
            }
        }
    }

    if (askBlock) {
        BlockPersonDialog(
            name = name,
            onConfirm = {
                askBlock = false
                onBlockUser()
            },
            onDismiss = { askBlock = false }
        )
    }
}

private val SafetyTeamMutes = setOf("platform_muted", "announcement_locked")
private val ModeratorMutes = SafetyTeamMutes + setOf("owner_muted", "admin_muted")

@Composable
private fun MySeatActions(seat: RoomSeat, isSafetyAdmin: Boolean, onToggleMyMic: () -> Unit, onLeaveSeat: () -> Unit) {
    val mutedByModerator = !isSafetyAdmin && seat.micPermission in ModeratorMutes
    val lockedOnSeat = seat.occupantLocked && !isSafetyAdmin
    if (seat.voteCount > 0) {
        VdaaNotice(
            text = "${seat.voteCount} of ${RoomSeat.AUTO_UNSEAT_VOTE_THRESHOLD} votes to remove you. " +
                "At ${RoomSeat.AUTO_UNSEAT_VOTE_THRESHOLD} you leave the room for 10 minutes.",
            icon = Icons.Rounded.HowToVote,
            tint = VdaaError,
            container = VdaaErrorContainer,
            modifier = Modifier.testTag("seat_self_votes_notice")
        )
    }
    VdaaPrimaryButton(
        text = when {
            mutedByModerator -> "Mic turned off by the host"
            seat.canSpeak -> "Mute my mic"
            else -> "Turn my mic on"
        },
        onClick = onToggleMyMic,
        enabled = !mutedByModerator,
        modifier = Modifier.fillMaxWidth(),
        testTag = "seat_self_mic_btn"
    )
    VdaaTonalButton(
        text = "Leave seat, keep listening",
        onClick = onLeaveSeat,
        enabled = !lockedOnSeat,
        modifier = Modifier.fillMaxWidth(),
        testTag = "step_down_seat_btn"
    )
}

@Composable
private fun GoldNotice(text: String, icon: ImageVector, testTag: String = "") {
    VdaaNotice(text, icon, VdaaGold, VdaaGoldContainer, Modifier.testTag(testTag))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SheetActions(content: @Composable () -> Unit) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) { content() }
}

/** Pick who gets the gift, then tap a gift to send it. */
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

    VdaaBottomSheet(onDismiss = onDismiss, testTag = "gift_store_sheet", scrollable = false) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Send a gift",
                style = MaterialTheme.typography.headlineSmall,
                color = VdaaTextPrimary,
                modifier = Modifier.weight(1f)
            )
            Icon(Icons.Rounded.MonetizationOn, contentDescription = null, tint = VdaaGold, modifier = Modifier.size(20.dp))
            Text(
                text = if (isSafetyAdmin) "Unlimited" else "%,d".format(coinBalance),
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                color = VdaaTextPrimary,
                modifier = Modifier
                    .padding(start = 6.dp)
                    .semantics { contentDescription = "Your coins: ${if (isSafetyAdmin) "unlimited" else coinBalance}" }
            )
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.selectableGroup()) {
            items(recipients) { person ->
                VdaaChoiceChip(
                    label = person.second,
                    selected = selectedRecipient.first == person.first,
                    onClick = { selectedRecipient = person }
                )
            }
        }
        VdaaSegmentedTabs(
            options = GiftFilters.map { (key, label) -> VdaaTabOption(label, testTag = "gift_filter_$key") },
            selectedIndex = GiftFilters.indexOfFirst { it.first == selectedTierFilter },
            onSelect = { selectedTierFilter = GiftFilters[it].first },
            container = VdaaSurfaceElevated
        )
        LazyColumn(
            modifier = Modifier.heightIn(max = 380.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(filteredGifts, key = { it.id }) { gift ->
                GiftRow(
                    gift = gift,
                    isFree = gift.isFree || isSafetyAdmin,
                    affordable = isSafetyAdmin || gift.isFree || coinBalance >= gift.coins,
                    onSend = { onSendGift(selectedRecipient.first, selectedRecipient.second, gift) }
                )
            }
        }
    }
}

private val GiftFilters = listOf("all" to "All", "free" to "Free", "premium" to "Paid")

@Composable
private fun GiftRow(gift: GiftItem, isFree: Boolean, affordable: Boolean, onSend: () -> Unit) {
    Surface(
        onClick = onSend,
        enabled = affordable,
        color = VdaaSurfaceElevated,
        shape = VdaaCorners.large,
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (affordable) 1f else 0.6f)
            .testTag("gift_item_${gift.id}")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(gift.emoji, style = MaterialTheme.typography.displaySmall)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = gift.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = VdaaTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (affordable) "+${gift.xpBonus} XP for you" else "Not enough coins",
                    style = MaterialTheme.typography.bodySmall,
                    color = VdaaTextSecondary,
                    maxLines = 1
                )
            }
            Text(
                text = if (isFree) "Free" else "${gift.coins} coins",
                style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                color = if (isFree) VdaaTextPrimary else VdaaGold,
                maxLines = 1
            )
        }
    }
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
                text = "Announce to the room",
                color = VdaaTextPrimary,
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
                    "Everyone is muted while you speak. Your message shows as a banner in the room.",
                    style = MaterialTheme.typography.bodySmall,
                    color = VdaaTextSecondary
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.take(200) },
                    label = { Text("Message") },
                    placeholder = { Text("What should everyone know?") },
                    shape = VdaaCorners.medium,
                    colors = vdaaFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("big_boss_announce_text_input")
                )
                OutlinedTextField(
                    value = audioUrl,
                    onValueChange = { audioUrl = it.take(500) },
                    label = { Text("Audio link (optional)") },
                    placeholder = { Text("Leave empty to use your mic") },
                    singleLine = true,
                    shape = VdaaCorners.medium,
                    colors = vdaaFieldColors(),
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
                colors = ButtonDefaults.buttonColors(containerColor = VdaaAccent, contentColor = VdaaOnAccent),
                shape = VdaaCorners.pill,
                modifier = Modifier.testTag("big_boss_announce_confirm_btn")
            ) {
                Text("Announce", fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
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
