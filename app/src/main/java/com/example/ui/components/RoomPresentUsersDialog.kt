package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.EventSeat
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PersonRemove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.RoomHandRaise
import com.example.data.model.RoomRole
import com.example.data.model.RoomSeat
import com.example.data.model.UserProfile
import com.example.data.model.VoiceRoom
import com.example.ui.theme.VdaaAccent
import com.example.ui.theme.VdaaCorners
import com.example.ui.theme.VdaaError
import com.example.ui.theme.VdaaGold
import com.example.ui.theme.VdaaGreen
import com.example.ui.theme.VdaaMidnight
import com.example.ui.theme.VdaaSurface
import com.example.ui.theme.VdaaSurfaceElevated
import com.example.ui.theme.VdaaSurfaceHighest
import com.example.ui.theme.VdaaTextMuted
import com.example.ui.theme.VdaaTextPrimary
import com.example.ui.theme.VdaaTextSecondary
import kotlin.math.roundToInt

private const val SEARCH_FROM_PEOPLE = 8

/** Someone in the room, seated or listening. */
private data class PersonInRoom(
    val uid: String,
    val name: String,
    val level: Long,
    val premium: Boolean,
    val avatarSeed: Int?,
    val seat: RoomSeat?
)

/**
 * Everyone who is in the room now, opened by the eye button in the header. Tapping a person shows
 * what you can do: tag them, mute them for yourself, add them as a friend, or manage their seat.
 */
@Composable
fun PresentUsersDialog(
    room: VoiceRoom,
    seats: List<RoomSeat>,
    allProfiles: List<UserProfile>,
    myUserId: String,
    myRole: RoomRole,
    friendIds: Set<String> = emptySet(),
    sentFriendRequestIds: Set<String> = emptySet(),
    speakingUids: Set<String> = emptySet(),
    onlineUserIds: Set<String>? = null,
    participantVolumes: Map<String, Float>,
    ghostMutedUids: Set<String> = emptySet(),
    onMention: (displayName: String) -> Unit = {},
    onToggleGhostMute: (userId: String, displayName: String) -> Unit = { _, _ -> },
    onSetUserVolume: (userId: String, displayName: String, volume: Float) -> Unit,
    onToggleOccupantLock: (RoomSeat) -> Unit,
    onMuteOrUnmuteSeat: (RoomSeat) -> Unit,
    onKickFromSeat: (RoomSeat) -> Unit,
    onRemoveFromRoom: (userId: String, isPremium: Boolean) -> Unit,
    onToggleApprovedMember: (userId: String, displayName: String) -> Unit = { _, _ -> },
    onOfferSeat: (userId: String, displayName: String) -> Unit = { _, _ -> },
    handRaises: List<RoomHandRaise> = emptyList(),
    onDismissHandRaise: (userId: String) -> Unit = {},
    onSendFriendRequest: (userId: String, displayName: String) -> Unit,
    onOpenUserProfile: (userId: String, displayName: String, roleSubtitle: String, openReportImmediately: Boolean) -> Unit = { _, _, _, _ -> },
    onVoteTempAdmin: (userId: String, displayName: String) -> Unit = { _, _ -> },
    onDismiss: () -> Unit
) {
    val canModerate = myRole in listOf(RoomRole.OWNER, RoomRole.ROOM_ADMIN, RoomRole.SAFETY_ADMIN)
    val presentUids = (onlineUserIds ?: room.memberUids.toSet()).filter { it.isNotBlank() }.toSet()
    val profiles = allProfiles.associateBy { it.userId.ifBlank { it.id } }
    val speakers = seats
        .filter { it.occupied && (onlineUserIds == null || it.occupantId in onlineUserIds) }
        .sortedBy { it.seatNumber }
        .map { seat ->
            PersonInRoom(
                uid = seat.occupantId,
                name = seat.occupantName,
                level = seat.occupantLevel,
                premium = seat.occupantPremium,
                avatarSeed = null,
                seat = seat
            )
        }
    val speakerUids = speakers.map { it.uid }.toSet()
    val listeners = (presentUids - speakerUids).map { uid ->
        val profile = profiles[uid]
        PersonInRoom(
            uid = uid,
            name = profile?.publicPersonaName ?: "Listener_${uid.take(5)}",
            level = profile?.level ?: 1L,
            premium = profile?.premiumMember == true,
            avatarSeed = profile?.avatarColorIndex?.toInt(),
            seat = null
        )
    }
    val total = speakers.size + listeners.size
    var search by remember { mutableStateOf("") }
    var openUid by remember { mutableStateOf<String?>(null) }
    fun List<PersonInRoom>.matching() = filter { it.name.contains(search.trim(), ignoreCase = true) }

    val personRow: @Composable (PersonInRoom) -> Unit = { person ->
        PersonCard(
            person = person,
            room = room,
            isMe = person.uid == myUserId,
            isOpen = openUid == person.uid,
            isSpeaking = person.seat?.canSpeak == true && person.uid in speakingUids,
            isMutedForMe = person.uid in ghostMutedUids,
            onToggleOpen = { openUid = if (openUid == person.uid) null else person.uid }
        ) { roleLabel ->
            PersonActions(
                person = person,
                room = room,
                roleLabel = roleLabel,
                myUserId = myUserId,
                myRole = myRole,
                canModerate = canModerate,
                isFriend = person.uid in friendIds,
                isRequestSent = person.uid in sentFriendRequestIds,
                isMutedForMe = person.uid in ghostMutedUids,
                volume = participantVolumes[person.uid] ?: 1f,
                onMention = onMention,
                onToggleGhostMute = onToggleGhostMute,
                onSetUserVolume = onSetUserVolume,
                onToggleOccupantLock = onToggleOccupantLock,
                onMuteOrUnmuteSeat = onMuteOrUnmuteSeat,
                onKickFromSeat = onKickFromSeat,
                onRemoveFromRoom = onRemoveFromRoom,
                onToggleApprovedMember = onToggleApprovedMember,
                onOfferSeat = onOfferSeat,
                onSendFriendRequest = onSendFriendRequest,
                onOpenUserProfile = onOpenUserProfile,
                onVoteTempAdmin = onVoteTempAdmin
            )
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        BackHandler { onDismiss() }
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .testTag("present_users_fullscreen"),
            containerColor = VdaaMidnight,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                PeopleTopBar(
                    summary = "${speakers.size} on stage · ${listeners.size} listening",
                    onDismiss = onDismiss
                )
            }
        ) { innerPadding ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .navigationBarsPadding()
                    .imePadding()
                    .testTag("present_users_list"),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (total > SEARCH_FROM_PEOPLE) {
                    item(key = "search") { PeopleSearchField(search, onChange = { search = it }) }
                }
                val raisedHands = handRaises.filter { it.userId.isNotBlank() && it.userId !in speakerUids }
                if (raisedHands.isNotEmpty() && search.isBlank()) {
                    item(key = "hand_raise_header") { PeopleHeader("Want to speak", raisedHands.size) }
                    items(raisedHands, key = { "hand_raise_${it.userId}" }) { raise ->
                        val profile = profiles[raise.userId]
                        RaisedHandCard(
                            raise = raise,
                            name = raise.displayName.ifBlank { profile?.publicPersonaName ?: "Listener" },
                            profile = profile,
                            canModerate = canModerate,
                            onOfferSeat = onOfferSeat,
                            onDismissHandRaise = onDismissHandRaise
                        )
                    }
                }
                peopleSection("On stage", "stage", speakers.matching(), "No one is on stage", search, personRow)
                peopleSection("Listening", "listener", listeners.matching(), "No one is listening yet", search, personRow)
            }
        }
    }
}

private fun LazyListScope.peopleSection(
    title: String,
    keyPrefix: String,
    people: List<PersonInRoom>,
    emptyText: String,
    search: String,
    row: @Composable (PersonInRoom) -> Unit
) {
    item(key = "${keyPrefix}_header") { PeopleHeader(title, people.size) }
    if (people.isEmpty()) {
        item(key = "${keyPrefix}_empty") {
            Text(
                text = if (search.isBlank()) emptyText else "No match",
                style = MaterialTheme.typography.bodyMedium,
                color = VdaaTextMuted
            )
        }
    } else {
        items(people, key = { "${keyPrefix}_${it.seat?.seatNumber ?: 0}_${it.uid}" }) { row(it) }
    }
}

@Composable
private fun PeopleTopBar(summary: String, onDismiss: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
            .padding(start = 4.dp, end = 16.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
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
        Column {
            Text("People in the room", style = MaterialTheme.typography.titleLarge, color = VdaaTextPrimary, maxLines = 1)
            Text(summary, style = MaterialTheme.typography.bodySmall, color = VdaaTextSecondary, maxLines = 1)
        }
    }
}

@Composable
private fun PeopleSearchField(value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        placeholder = { Text("Search a name", color = VdaaTextMuted) },
        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = VdaaTextSecondary) },
        singleLine = true,
        shape = VdaaCorners.pill,
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = VdaaSurfaceElevated,
            unfocusedContainerColor = VdaaSurfaceElevated,
            focusedBorderColor = VdaaAccent,
            unfocusedBorderColor = Color.Transparent,
            focusedTextColor = VdaaTextPrimary,
            unfocusedTextColor = VdaaTextPrimary
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("present_users_search")
    )
}

@Composable
private fun PeopleHeader(title: String, count: Int) {
    Row(
        modifier = Modifier.padding(top = 10.dp, bottom = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = VdaaTextPrimary)
        Text("$count", style = MaterialTheme.typography.titleMedium, color = VdaaTextMuted)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RaisedHandCard(
    raise: RoomHandRaise,
    name: String,
    profile: UserProfile?,
    canModerate: Boolean,
    onOfferSeat: (String, String) -> Unit,
    onDismissHandRaise: (String) -> Unit
) {
    Surface(
        color = VdaaSurface,
        shape = VdaaCorners.large,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("hand_raise_row_${raise.userId}")
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AvatarBubble(
                    name = name,
                    colorSeed = (profile?.avatarColorIndex ?: 0L).toInt(),
                    size = 40.dp,
                    isPremium = profile?.premiumMember == true
                )
                Column {
                    Text(
                        text = name,
                        style = MaterialTheme.typography.titleSmall,
                        color = VdaaTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Raised a hand · Level ${raise.level}",
                        style = MaterialTheme.typography.bodySmall,
                        color = VdaaGold,
                        maxLines = 1
                    )
                }
            }
            if (canModerate) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PersonActionPill(
                        icon = Icons.Rounded.EventSeat,
                        label = "Offer a seat",
                        onClick = {
                            onDismissHandRaise(raise.userId)
                            onOfferSeat(raise.userId, name)
                        },
                        testTag = "hand_raise_invite_${raise.userId}",
                        primary = true
                    )
                    PersonActionPill(
                        icon = Icons.Rounded.Check,
                        label = "Not now",
                        onClick = { onDismissHandRaise(raise.userId) },
                        testTag = "hand_raise_dismiss_${raise.userId}"
                    )
                }
            }
        }
    }
}

@Composable
private fun PersonCard(
    person: PersonInRoom,
    room: VoiceRoom,
    isMe: Boolean,
    isOpen: Boolean,
    isSpeaking: Boolean,
    isMutedForMe: Boolean,
    onToggleOpen: () -> Unit,
    actions: @Composable ColumnScope.(roleLabel: String) -> Unit
) {
    val roleLabel = remember(person, room) { roleLabelFor(person, room) }
    Surface(
        color = VdaaSurface,
        shape = VdaaCorners.large,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(
                        enabled = !isMe,
                        onClickLabel = if (isOpen) "Hide actions" else "Show actions",
                        onClick = onToggleOpen
                    )
                    .heightIn(min = 64.dp)
                    .padding(start = 12.dp, end = 14.dp, top = 8.dp, bottom = 8.dp)
                    .testTag("present_person_row_${person.uid}"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (person.avatarSeed != null) {
                    AvatarBubble(person.name, person.avatarSeed, 40.dp, isSpeaking = isSpeaking, isPremium = person.premium)
                } else {
                    AvatarBubble(person.name, size = 40.dp, isSpeaking = isSpeaking, isPremium = person.premium)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .background(VdaaGreen, CircleShape)
                                .semantics { contentDescription = "In the room now" }
                                .testTag("active_green_dot_${person.uid}")
                        )
                        Text(
                            text = person.name + if (isMe) " (you)" else "",
                            style = MaterialTheme.typography.titleSmall,
                            color = VdaaTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = if (isMutedForMe) "Muted and blocked for you" else roleLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isMutedForMe) VdaaError else VdaaTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (person.seat != null) {
                    Icon(
                        imageVector = if (person.seat.canSpeak) Icons.Rounded.Mic else Icons.Rounded.MicOff,
                        contentDescription = if (person.seat.canSpeak) "Mic on" else "Mic off",
                        tint = if (person.seat.canSpeak) VdaaTextPrimary else VdaaTextMuted,
                        modifier = Modifier.size(20.dp)
                    )
                }
                if (!isMe) {
                    Icon(
                        imageVector = if (isOpen) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                        contentDescription = null,
                        tint = VdaaTextMuted,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
            AnimatedVisibility(visible = isOpen && !isMe) {
                Column(
                    modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    actions(roleLabel)
                }
            }
        }
    }
}

private fun minutesLeftAsTempAdmin(room: VoiceRoom, uid: String, nowMs: Long): Long =
    (((room.activeTempAdminExpiresAt(uid) ?: 0L) - nowMs) / 60_000L).coerceAtLeast(1L)

private fun roleLabelFor(person: PersonInRoom, room: VoiceRoom): String {
    val nowMs = System.currentTimeMillis()
    val role = when {
        person.uid == room.ownerId -> "Host"
        person.uid in room.adminUids -> "Admin"
        room.isActiveTempAdmin(person.uid, nowMs) -> "Admin for ${minutesLeftAsTempAdmin(room, person.uid, nowMs)} min"
        person.uid in room.approvedMemberUids -> "Member"
        else -> null
    }
    return listOfNotNull(
        role,
        person.seat?.let { "Seat ${it.seatNumber}" } ?: "Listening",
        "Level ${person.level}",
        "Seat locked".takeIf { person.seat?.occupantLocked == true },
        "Premium".takeIf { person.premium }
    ).joinToString(" · ")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PersonActions(
    person: PersonInRoom,
    room: VoiceRoom,
    roleLabel: String,
    myUserId: String,
    myRole: RoomRole,
    canModerate: Boolean,
    isFriend: Boolean,
    isRequestSent: Boolean,
    isMutedForMe: Boolean,
    volume: Float,
    onMention: (String) -> Unit,
    onToggleGhostMute: (String, String) -> Unit,
    onSetUserVolume: (String, String, Float) -> Unit,
    onToggleOccupantLock: (RoomSeat) -> Unit,
    onMuteOrUnmuteSeat: (RoomSeat) -> Unit,
    onKickFromSeat: (RoomSeat) -> Unit,
    onRemoveFromRoom: (String, Boolean) -> Unit,
    onToggleApprovedMember: (String, String) -> Unit,
    onOfferSeat: (String, String) -> Unit,
    onSendFriendRequest: (String, String) -> Unit,
    onOpenUserProfile: (String, String, String, Boolean) -> Unit,
    onVoteTempAdmin: (String, String) -> Unit
) {
    val uid = person.uid
    val name = person.name
    val seat = person.seat
    val isOwner = uid == room.ownerId
    val nowMs = System.currentTimeMillis()
    val isTempAdmin = room.isActiveTempAdmin(uid, nowMs)

    if (seat != null && !isMutedForMe) {
        PersonVolumeRow(name = name, volume = volume, onChange = { onSetUserVolume(uid, name, it) })
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        PersonActionPill(Icons.Rounded.AlternateEmail, "Mention", { onMention(name) }, "present_mention_$uid", primary = true)
        PersonActionPill(
            icon = if (isMutedForMe) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
            label = if (isMutedForMe) "Unmute & unblock" else "Mute & block for me",
            onClick = { onToggleGhostMute(uid, name) },
            testTag = "present_ghost_mute_$uid",
            tint = if (isMutedForMe) VdaaTextPrimary else VdaaError
        )
        when {
            isFriend -> PersonActionPill(Icons.Rounded.Check, "Friends", {}, "present_friends_badge_$uid", enabled = false)
            isRequestSent -> PersonActionPill(Icons.Rounded.Check, "Request sent", {}, "present_request_sent_$uid", enabled = false)
            else -> PersonActionPill(
                Icons.Rounded.PersonAdd, "Add friend", { onSendFriendRequest(uid, name) }, "present_add_friend_$uid"
            )
        }
        PersonActionPill(
            Icons.Rounded.Person, "Profile", { onOpenUserProfile(uid, name, roleLabel, false) }, "present_profile_user_$uid"
        )
        PersonActionPill(
            Icons.Rounded.Flag, "Report", { onOpenUserProfile(uid, name, roleLabel, true) }, "present_report_user_$uid"
        )
        if (!isOwner && uid !in room.adminUids) {
            val votes = "${room.adminVoteCountFor(uid)}/${VoiceRoom.VOTE_ADMIN_THRESHOLD}"
            PersonActionPill(
                icon = Icons.Rounded.AdminPanelSettings,
                label = when {
                    isTempAdmin -> "Admin for ${minutesLeftAsTempAdmin(room, uid, nowMs)} min"
                    room.hasVotedForAdmin(uid, myUserId) -> "Voted for admin $votes"
                    else -> "Vote for admin $votes"
                },
                onClick = { onVoteTempAdmin(uid, name) },
                testTag = "present_vote_admin_$uid",
                enabled = !isTempAdmin
            )
        }
    }

    // A room admin can never manage the room owner.
    val canManageThisPerson = canModerate && !(isOwner && myRole == RoomRole.ROOM_ADMIN)
    if (!canManageThisPerson) return
    Text("For everyone in the room", style = MaterialTheme.typography.labelLarge, color = VdaaTextSecondary)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (seat != null) {
            PersonActionPill(
                icon = if (seat.canSpeak) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                label = if (seat.canSpeak) "Turn mic off" else "Allow mic",
                onClick = { onMuteOrUnmuteSeat(seat) },
                testTag = "present_seat_mic_$uid"
            )
            PersonActionPill(
                icon = if (seat.occupantLocked) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                label = if (seat.occupantLocked) "Unlock from seat" else "Lock on seat",
                onClick = { onToggleOccupantLock(seat) },
                testTag = "present_lock_seat_${seat.seatNumber}"
            )
            PersonActionPill(
                Icons.Rounded.PersonRemove, "Remove from seat", { onKickFromSeat(seat) }, "present_kick_seat_$uid",
                tint = VdaaError
            )
        } else {
            PersonActionPill(Icons.Rounded.EventSeat, "Offer a seat", { onOfferSeat(uid, name) }, "present_offer_seat_$uid")
        }
        if (!isOwner) {
            val isMember = uid in room.approvedMemberUids
            PersonActionPill(
                icon = Icons.Rounded.Key,
                label = if (isMember) "Remove as member" else "Make member",
                onClick = { onToggleApprovedMember(uid, name) },
                testTag = "present_member_toggle_$uid"
            )
        }
        if (myRole == RoomRole.SAFETY_ADMIN && !isOwner && seat == null) {
            PersonActionPill(
                Icons.Rounded.Block, "Remove from room", { onRemoveFromRoom(uid, person.premium) }, "present_remove_room_$uid",
                tint = VdaaError
            )
        }
    }
}

/** How loud this person is on this phone only. */
@Composable
private fun PersonVolumeRow(name: String, volume: Float, onChange: (Float) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = if (volume <= 0.01f) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
            contentDescription = null,
            tint = VdaaTextSecondary,
            modifier = Modifier.size(20.dp)
        )
        Slider(
            value = volume,
            onValueChange = onChange,
            valueRange = 0f..1f,
            colors = SliderDefaults.colors(
                thumbColor = VdaaAccent,
                activeTrackColor = VdaaAccent,
                inactiveTrackColor = VdaaSurfaceHighest
            ),
            modifier = Modifier
                .weight(1f)
                .semantics { contentDescription = "Volume of $name for you" }
        )
        Text(
            text = "${(volume * 100).roundToInt()}%",
            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
            color = VdaaTextSecondary,
            modifier = Modifier.width(44.dp)
        )
    }
}
