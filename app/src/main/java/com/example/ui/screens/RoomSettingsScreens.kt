package com.example.ui.screens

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.AutoDelete
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.jitsi.JitsiBridgeState
import com.example.data.model.RoomSeat
import com.example.data.model.UserProfile
import com.example.data.model.VoiceRoom
import com.example.ui.components.AvatarBubble
import com.example.ui.components.RoomThemeCatalog
import com.example.ui.components.RoomThemePickerRow
import com.example.ui.components.RoomThemeThumbnail
import com.example.ui.components.SettingsChoiceRow
import com.example.ui.components.SettingsGroup
import com.example.ui.components.SettingsRow
import com.example.ui.components.SettingsSwitchRow
import com.example.ui.components.VdaaStudioCard
import com.example.ui.theme.VdaaAccent
import com.example.ui.theme.VdaaCorners
import com.example.ui.theme.VdaaError
import com.example.ui.theme.VdaaGreen
import com.example.ui.theme.VdaaMidnight
import com.example.ui.theme.VdaaOnAccent
import com.example.ui.theme.VdaaSurface
import com.example.ui.theme.VdaaSurfaceElevated
import com.example.ui.theme.VdaaTextMuted
import com.example.ui.theme.VdaaTextPrimary
import com.example.ui.theme.VdaaTextSecondary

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

    val canManageRoom = isOwnerOrRoomAdmin || isRoomOwner || isSafetyAdmin
    val canEditRoom = isRoomOwner || isSafetyAdmin

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .testTag("room_info_fullscreen"),
            containerColor = VdaaMidnight,
            topBar = {
                RoomPageTopBar(
                    title = if (canManageRoom) "Room settings" else "About this room",
                    onBack = onDismiss,
                    backTestTag = "room_info_back_btn"
                )
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                RoomIdentityCard(
                    room = room,
                    codeCopied = codeCopied,
                    onCopyCode = {
                        clipboard.setText(AnnotatedString(room.roomCode))
                        codeCopied = true
                        onCopyRoomCode(room.roomCode)
                    },
                    onEdit = onOpenSettings.takeIf { canEditRoom }
                )

                if (canManageRoom) {
                    SettingsGroup(title = "Who can join", modifier = Modifier.testTag("room_owner_settings_section")) {
                        val activeLockMode = room.effectiveLockMode
                        if (roomLockFeatureEnabled || isSafetyAdmin) {
                            SettingsChoiceRow(
                                icon = Icons.Rounded.LockOpen,
                                title = "Everyone",
                                subtitle = "Anyone can come in and listen",
                                selected = activeLockMode == VoiceRoom.LOCK_MODE_OPEN,
                                enabled = onSelectLockMode != null,
                                onSelect = { onSelectLockMode?.invoke(VoiceRoom.LOCK_MODE_OPEN) },
                                testTag = "room_lock_mode_${VoiceRoom.LOCK_MODE_OPEN}"
                            )
                            SettingsChoiceRow(
                                icon = Icons.Rounded.Group,
                                title = "Admins and members",
                                subtitle = "Visitors can't come in",
                                selected = activeLockMode == VoiceRoom.LOCK_MODE_ADMINS_MEMBERS,
                                enabled = onSelectLockMode != null,
                                onSelect = { onSelectLockMode?.invoke(VoiceRoom.LOCK_MODE_ADMINS_MEMBERS) },
                                testTag = "room_lock_mode_${VoiceRoom.LOCK_MODE_ADMINS_MEMBERS}"
                            )
                            SettingsChoiceRow(
                                icon = Icons.Rounded.Lock,
                                title = "Only the owner",
                                subtitle = "Locked for admins and members too",
                                selected = activeLockMode == VoiceRoom.LOCK_MODE_FULL,
                                enabled = onSelectLockMode != null && canEditRoom,
                                onSelect = { onSelectLockMode?.invoke(VoiceRoom.LOCK_MODE_FULL) },
                                testTag = "room_lock_mode_${VoiceRoom.LOCK_MODE_FULL}"
                            )
                        } else {
                            val isLocked = activeLockMode != VoiceRoom.LOCK_MODE_OPEN
                            SettingsRow(
                                icon = if (isLocked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                                title = if (isLocked) "This room is locked" else "Everyone",
                                subtitle = "Room lock is turned off in Voktalk right now",
                                iconTint = VdaaTextSecondary,
                                testTag = "room_lock_disabled_notice"
                            )
                            if (isLocked && onSelectLockMode != null) {
                                SettingsRow(
                                    icon = Icons.Rounded.LockOpen,
                                    title = "Open the room for everyone",
                                    onClick = { onSelectLockMode(VoiceRoom.LOCK_MODE_OPEN) },
                                    testTag = "room_lock_mode_${VoiceRoom.LOCK_MODE_OPEN}"
                                )
                            }
                        }
                        val invite = generatedInviteCode
                        if (invite == null) {
                            SettingsRow(
                                icon = Icons.Rounded.Key,
                                title = "Create a private invite",
                                subtitle = "A code that works 25 times",
                                onClick = {
                                    onCreateInvite { inviteCode ->
                                        generatedInviteCode = inviteCode
                                        inviteCopied = false
                                    }
                                },
                                testTag = "create_private_invite_btn"
                            )
                        } else {
                            PrivateInviteRow(
                                code = invite,
                                copied = inviteCopied,
                                onCopy = {
                                    clipboard.setText(AnnotatedString(invite))
                                    inviteCopied = true
                                },
                                onCreateNew = {
                                    onCreateInvite { inviteCode ->
                                        generatedInviteCode = inviteCode
                                        inviteCopied = false
                                    }
                                }
                            )
                        }
                    }
                }

                if (canEditRoom && (onToggleYouTubeEnabled != null || onOpenThemePicker != null || onOpenOwnerAnalytics != null)) {
                    SettingsGroup(title = "Music and look") {
                        if (onToggleYouTubeEnabled != null) {
                            SettingsSwitchRow(
                                icon = Icons.Rounded.SmartDisplay,
                                title = "YouTube in the room",
                                subtitle = "Watch and listen together",
                                checked = room.youtubeEnabled,
                                onCheckedChange = onToggleYouTubeEnabled,
                                testTag = "room_info_youtube_toggle"
                            )
                            if (room.youtubeEnabled && onOpenYouTubePicker != null) {
                                SettingsRow(
                                    icon = Icons.Rounded.Search,
                                    title = "Choose a song or video",
                                    onClick = onOpenYouTubePicker,
                                    testTag = "room_info_open_youtube_picker_btn"
                                )
                            }
                        }
                        if (onOpenThemePicker != null) {
                            SettingsRow(
                                icon = Icons.Rounded.Palette,
                                title = "Background",
                                subtitle = RoomThemeCatalog.resolve(room.backgroundThemeId).name,
                                onClick = onOpenThemePicker,
                                testTag = "room_info_theme_picker_btn"
                            )
                        }
                        if (onOpenOwnerAnalytics != null) {
                            SettingsRow(
                                icon = Icons.Rounded.Analytics,
                                title = "Room statistics",
                                onClick = onOpenOwnerAnalytics,
                                testTag = "room_info_owner_analytics_btn"
                            )
                        }
                    }
                }

                // Members voted out for 10 minutes. The owner can let them back in early.
                if (canEditRoom) {
                    val nowMs = System.currentTimeMillis()
                    val activeTempBans = room.activeTempBanEntries(nowMs)
                    if (activeTempBans.isNotEmpty()) {
                        SettingsGroup(
                            title = "Voted out for 10 minutes",
                            modifier = Modifier.testTag("room_temp_bans_section")
                        ) {
                            activeTempBans.forEach { (bannedUid, storedName, expiresAtMs) ->
                                val bannedName = storedName.takeIf { it.isNotBlank() }
                                    ?: profileByUid[bannedUid]?.publicPersonaName
                                    ?: "User_${bannedUid.take(5)}"
                                val remainingSec = ((expiresAtMs - nowMs).coerceAtLeast(0L) + 999L) / 1000L
                                val mins = remainingSec / 60L
                                val secs = remainingSec % 60L
                                TempBanRow(
                                    uid = bannedUid,
                                    name = bannedName,
                                    timeLeft = if (mins > 0L) "${mins}m ${secs}s left" else "${secs}s left",
                                    onUnban = { onRemoveTempBan(bannedUid, bannedName) }
                                )
                            }
                        }
                    }
                }

                SettingsGroup(title = "Owner, admins and members · ${officialMemberIds.size}") {
                    officialMemberIds.forEach { memberUid ->
                        val prof = profileByUid[memberUid]
                        val seat = seatByUid[memberUid]
                        val isOwner = memberUid == room.ownerId
                        val isAdmin = memberUid in room.adminUids
                        val isSelf = memberUid == currentUserId
                        val name = prof?.publicPersonaName
                            ?: seat?.occupantName?.takeIf { it.isNotBlank() }
                            ?: if (isOwner) room.ownerUsername else "Voktalk_${memberUid.take(5)}"
                        val isPremium = prof?.premiumMember ?: seat?.occupantPremium ?: false
                        val level = prof?.level ?: seat?.occupantLevel ?: 1L
                        val role = when {
                            isOwner -> "Owner"
                            isAdmin -> "Admin"
                            else -> "Member"
                        }
                        val expanded = expandedMemberUid == memberUid && !isSelf
                        RoomMemberRow(
                            uid = memberUid,
                            name = if (isSelf) "$name (you)" else name,
                            avatarName = name,
                            avatarSeed = (prof?.avatarColorIndex ?: 0L).toInt(),
                            isPremium = isPremium,
                            role = role,
                            detail = listOfNotNull(
                                "Level $level",
                                seat?.let { "seat ${it.seatNumber}" } ?: "in the room".takeIf { memberUid in activeOnlineUids }
                            ).joinToString(" · "),
                            isInRoom = memberUid in activeOnlineUids,
                            expanded = expanded,
                            onClick = if (isSelf) null else {
                                { expandedMemberUid = if (expanded) null else memberUid }
                            }
                        )
                        if (expanded) {
                            FlowRow(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                when {
                                    memberUid in friendIds -> MemberStatusLabel(
                                        "Friends",
                                        "participant_friends_badge_$memberUid"
                                    )
                                    memberUid in followingIds -> MemberStatusLabel(
                                        "Following",
                                        "participant_following_badge_$memberUid"
                                    )
                                    else -> PillButton(
                                        text = if (memberUid in incomingFollowBackIds) "Follow back" else "Follow",
                                        testTag = "participant_add_friend_$memberUid",
                                        highlighted = true,
                                        onClick = { onAddFriend(memberUid, name) }
                                    )
                                }
                                if (canManageRoom && !isOwner) {
                                    PillButton(
                                        text = if (memberUid in room.approvedMemberUids) "Remove as member" else "Make member",
                                        testTag = "participant_toggle_member_$memberUid",
                                        onClick = { onToggleApprovedMember(memberUid, name) }
                                    )
                                }
                                if (canEditRoom && !isOwner) {
                                    PillButton(
                                        text = if (isAdmin) "Remove as admin" else "Make admin",
                                        testTag = "participant_toggle_admin_$memberUid",
                                        onClick = { onToggleRoomAdmin(memberUid, name) }
                                    )
                                }
                                PillButton(
                                    text = "Block",
                                    testTag = "participant_block_$memberUid",
                                    onClick = { onBlockUser(memberUid, name) }
                                )
                                PillButton(
                                    text = "Report",
                                    testTag = "participant_report_$memberUid",
                                    contentColor = VdaaError,
                                    onClick = {
                                        if (onOpenUserProfile != null) {
                                            onOpenUserProfile(memberUid, name, "$role · Level $level", true)
                                        } else {
                                            onReportUser(memberUid, "Room participant safety report")
                                        }
                                    }
                                )
                                if (isSafetyAdmin && !isOwner) {
                                    PillButton(
                                        text = "Remove from room",
                                        testTag = "participant_remove_$memberUid",
                                        contentColor = VdaaError,
                                        onClick = { onRemoveMember(memberUid, name, isPremium) }
                                    )
                                }
                            }
                        }
                    }
                }

                SettingsGroup(title = "For you") {
                    if (onScheduleRoomReminder != null) {
                        RoomReminderSetting(
                            activeReminderEpochMs = activeReminderEpochMs,
                            onSchedule = onScheduleRoomReminder,
                            onCancel = onCancelRoomReminder
                        )
                    }
                    SettingsRow(
                        icon = Icons.Rounded.Refresh,
                        title = "Reconnect audio",
                        subtitle = "Use this if you can't hear the room",
                        onClick = onReconnectJitsi,
                        testTag = "room_reconnect_jitsi_btn"
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RoomPageTopBar(title: String, onBack: () -> Unit, backTestTag: String) {
    TopAppBar(
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = VdaaTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        navigationIcon = {
            IconButton(onClick = onBack, modifier = Modifier.testTag(backTestTag)) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = VdaaTextPrimary
                )
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = VdaaMidnight)
    )
}

@Composable
private fun RoomIdentityCard(room: VoiceRoom, codeCopied: Boolean, onCopyCode: () -> Unit, onEdit: (() -> Unit)?) {
    VdaaStudioCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            RoomThemeThumbnail(
                themeId = room.backgroundThemeId,
                cornerRadius = 16.dp,
                modifier = Modifier.size(64.dp)
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = room.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = VdaaTextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (room.visibility == "private") "Private room" else "Public room",
                    style = MaterialTheme.typography.bodyMedium,
                    color = VdaaTextSecondary
                )
            }
        }
        if (room.description.isNotBlank()) {
            Text(
                text = room.description,
                style = MaterialTheme.typography.bodyMedium,
                color = VdaaTextSecondary,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 6.dp)
            )
        }
        SettingsRow(
            icon = Icons.Rounded.Tag,
            title = room.roomCode,
            subtitle = "Room ID to share",
            trailing = {
                PillButton(if (codeCopied) "Copied" else "Copy", "copy_room_code_btn", onCopyCode)
            }
        )
        if (onEdit != null) {
            SettingsRow(
                icon = Icons.Rounded.Edit,
                title = "Edit name and details",
                onClick = onEdit,
                testTag = "room_settings_btn"
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
    }
}

@Composable
private fun PrivateInviteRow(code: String, copied: Boolean, onCopy: () -> Unit, onCreateNew: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text("Private invite", style = MaterialTheme.typography.bodySmall, color = VdaaTextSecondary)
            Text(
                text = code,
                style = MaterialTheme.typography.titleMedium,
                color = VdaaTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("generated_invite_code")
            )
        }
        PillButton(text = "New", testTag = "create_private_invite_btn", onClick = onCreateNew)
        PillButton(
            text = if (copied) "Copied" else "Copy",
            testTag = "copy_private_invite_btn",
            highlighted = !copied,
            onClick = onCopy
        )
    }
}

@Composable
private fun TempBanRow(uid: String, name: String, timeLeft: String, onUnban: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .testTag("temp_ban_row_$uid"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        AvatarBubble(name = name, size = 40.dp)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = name,
                style = MaterialTheme.typography.bodyLarge,
                color = VdaaTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = timeLeft,
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                color = VdaaTextSecondary
            )
        }
        PillButton("Let back in", "remove_temp_ban_btn_$uid", onUnban)
    }
}

@Composable
private fun RoomMemberRow(
    uid: String,
    name: String,
    avatarName: String,
    avatarSeed: Int,
    isPremium: Boolean,
    role: String,
    detail: String,
    isInRoom: Boolean,
    expanded: Boolean,
    onClick: (() -> Unit)?
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = onClick != null) { onClick?.invoke() }
            .testTag("room_participant_$uid")
            .heightIn(min = 64.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box {
            AvatarBubble(name = avatarName, colorSeed = avatarSeed, size = 44.dp, isPremium = isPremium)
            if (isInRoom) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(14.dp)
                        .background(VdaaSurface, CircleShape)
                        .padding(2.dp)
                        .background(VdaaGreen, CircleShape)
                )
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = name,
                style = MaterialTheme.typography.bodyLarge,
                color = VdaaTextPrimary,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall,
                color = VdaaTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(text = role, style = MaterialTheme.typography.labelLarge, color = VdaaTextSecondary)
        if (onClick != null) {
            Icon(
                imageVector = if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                contentDescription = if (expanded) "Hide actions" else "Show actions",
                tint = VdaaTextMuted
            )
        }
    }
}

@Composable
private fun MemberStatusLabel(text: String, testTag: String) {
    Row(
        modifier = Modifier
            .height(40.dp)
            .padding(horizontal = 4.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(Icons.Rounded.Check, contentDescription = null, tint = VdaaGreen, modifier = Modifier.size(18.dp))
        Text(text, style = MaterialTheme.typography.labelLarge, color = VdaaTextPrimary)
    }
}

@Composable
private fun PillButton(
    text: String,
    testTag: String,
    onClick: () -> Unit,
    highlighted: Boolean = false,
    contentColor: Color = VdaaTextPrimary
) {
    Button(
        onClick = onClick,
        shape = VdaaCorners.pill,
        colors = ButtonDefaults.buttonColors(
            containerColor = if (highlighted) VdaaAccent else VdaaSurfaceElevated,
            contentColor = if (highlighted) VdaaOnAccent else contentColor
        ),
        contentPadding = PaddingValues(horizontal = 16.dp),
        modifier = Modifier
            .height(40.dp)
            .testTag(testTag)
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge, maxLines = 1, softWrap = false)
    }
}

@Composable
private fun RoomReminderSetting(
    activeReminderEpochMs: Long?,
    onSchedule: (delayMinutes: Long) -> Unit,
    onCancel: (() -> Unit)?
) {
    Column(modifier = Modifier.testTag("room_reminder_card")) {
        SettingsRow(
            icon = Icons.Rounded.Alarm,
            title = "Remind me to come back",
            subtitle = if (activeReminderEpochMs != null) {
                val minsLeft = ((activeReminderEpochMs - System.currentTimeMillis()) / 60_000L).coerceAtLeast(1L)
                "In about $minsLeft min"
            } else {
                "You get a notification on this phone"
            },
            iconTint = if (activeReminderEpochMs != null) VdaaAccent else VdaaTextPrimary,
            trailing = if (activeReminderEpochMs != null && onCancel != null) {
                { PillButton("Cancel", "room_reminder_cancel_btn", onCancel) }
            } else {
                null
            }
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 64.dp, end = 16.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(15L to "15 min", 30L to "30 min", 60L to "1 hour").forEach { (mins, label) ->
                OptionPill(
                    label = label,
                    selected = false,
                    onClick = { onSchedule(mins) },
                    testTag = "room_reminder_${mins}m_btn",
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun OptionPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        color = if (selected) VdaaAccent else VdaaSurfaceElevated,
        contentColor = if (selected) VdaaOnAccent else VdaaTextPrimary,
        shape = VdaaCorners.pill,
        modifier = modifier
            .height(40.dp)
            .semantics { this.selected = selected }
            .testTag(testTag)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1, softWrap = false)
        }
    }
}

/** Name, topic and options of a room. Nothing changes until the owner taps Save. */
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

    val save = {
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
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .testTag("room_settings_fullscreen"),
            containerColor = VdaaMidnight,
            topBar = { RoomPageTopBar(title = "Edit room", onBack = onDismiss, backTestTag = "edit_room_back_btn") },
            bottomBar = {
                Button(
                    onClick = save,
                    enabled = title.trim().length >= 3,
                    shape = VdaaCorners.pill,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VdaaAccent,
                        contentColor = VdaaOnAccent,
                        disabledContainerColor = VdaaSurfaceElevated,
                        disabledContentColor = VdaaTextMuted
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .imePadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .height(52.dp)
                        .testTag("save_room_settings_btn")
                ) {
                    Text("Save", style = MaterialTheme.typography.titleSmall)
                }
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    RoomTextField(
                        value = title,
                        onValueChange = { title = it.take(80) },
                        label = "Room name",
                        singleLine = true,
                        testTag = "edit_room_title_input"
                    )
                    RoomTextField(
                        value = description,
                        onValueChange = { description = it.take(300) },
                        label = "What is it about?",
                        singleLine = false,
                        testTag = "edit_room_desc_input"
                    )
                }

                SettingsGroup(title = "Who can find it") {
                    SettingsChoiceRow(
                        icon = Icons.Rounded.Public,
                        title = "Public",
                        subtitle = "Shows up in All rooms",
                        selected = visibility == "public",
                        onSelect = { visibility = "public" },
                        testTag = "edit_room_visibility_public"
                    )
                    SettingsChoiceRow(
                        icon = Icons.Rounded.Lock,
                        title = "Private",
                        subtitle = "Only people with an invite",
                        selected = visibility == "private",
                        onSelect = { visibility = "private" },
                        testTag = "edit_room_visibility_private"
                    )
                }

                SettingsGroup(title = "In the room") {
                    SettingsSwitchRow(
                        icon = Icons.Rounded.SmartDisplay,
                        title = "YouTube in the room",
                        subtitle = "Watch and listen together",
                        checked = youtubeEnabled,
                        onCheckedChange = { youtubeEnabled = it },
                        testTag = "edit_room_youtube_toggle"
                    )
                    SettingsRow(
                        icon = Icons.Rounded.AutoDelete,
                        title = "Hide old chat messages",
                        subtitle = if (autoWipeChatMinutes > 0L) {
                            "Messages disappear after $autoWipeChatMinutes minutes"
                        } else {
                            "Messages stay in the chat"
                        }
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(0L to "Off", 5L to "5 min", 15L to "15 min", 60L to "1 hour").forEach { (mins, label) ->
                            OptionPill(
                                label = label,
                                selected = autoWipeChatMinutes == mins,
                                onClick = { autoWipeChatMinutes = mins },
                                testTag = "edit_room_autowipe_$mins",
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                RoomThemePickerRow(
                    selectedThemeId = backgroundThemeId,
                    onSelectTheme = { backgroundThemeId = it.id }
                )
            }
        }
    }
}

@Composable
private fun RoomTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    singleLine: Boolean,
    testTag: String
) {
    TextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = singleLine,
        maxLines = if (singleLine) 1 else 4,
        shape = VdaaCorners.large,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = VdaaSurface,
            unfocusedContainerColor = VdaaSurface,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            focusedTextColor = VdaaTextPrimary,
            unfocusedTextColor = VdaaTextPrimary,
            focusedLabelColor = VdaaAccent,
            unfocusedLabelColor = VdaaTextSecondary,
            cursorColor = VdaaAccent
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    )
}
