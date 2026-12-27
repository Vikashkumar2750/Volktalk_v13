package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Headset
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.data.jitsi.JitsiSessionPhase
import com.example.data.model.RoomSeat
import com.example.data.model.UserProfile
import com.example.data.model.VoiceRoom
import com.example.ui.theme.VdaaAccent
import com.example.ui.theme.VdaaError
import com.example.ui.theme.VdaaGold
import com.example.ui.theme.VdaaMidnight
import com.example.ui.theme.VdaaMidnightDeep
import com.example.ui.theme.VdaaOutline
import com.example.ui.theme.VdaaSurface
import com.example.ui.theme.VdaaSurfaceElevated
import com.example.ui.theme.VdaaTeal
import com.example.ui.theme.VdaaTextMuted
import com.example.ui.theme.VdaaTextPrimary
import com.example.ui.theme.VdaaTextSecondary

private data class LobbyParticipantPreview(
    val uid: String,
    val displayName: String,
    val level: Long,
    val avatarColorSeed: Int,
    val isPremium: Boolean,
    val isHost: Boolean,
    val seatNumber: Long?,
    val isSpeaking: Boolean,
    val isSelf: Boolean
)

private data class LobbyStaffEntry(
    val uid: String,
    val displayName: String,
    val level: Long,
    val avatarColorSeed: Int,
    val isPremium: Boolean,
    val roleLabel: String,
    val isOwner: Boolean,
    val isAdmin: Boolean,
    val isOnline: Boolean,
    val isSelf: Boolean
)

/**
 * Pre-call Room Lobby preview showing strictly real-time online participants,
 * plus an optional tab to inspect the room's Owner, Admins, and Approved Members.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RoomLobbyComponent(
    room: VoiceRoom,
    seats: List<RoomSeat>,
    memberProfiles: List<UserProfile>,
    currentUserId: String,
    activeParticipantsCount: Int,
    joinMuted: Boolean,
    onToggleJoinMuted: () -> Unit,
    onJoinCall: () -> Unit,
    onBack: () -> Unit,
    onlineMemberUids: Set<String> = emptySet(),
    isJoining: Boolean = false,
    isPreconnectingAudio: Boolean = false,
    errorMessage: String? = null,
    jitsiPhase: JitsiSessionPhase = JitsiSessionPhase.IDLE,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Online Now, 1 = Members & Staff

    val profileByUid = remember(memberProfiles) {
        memberProfiles.associateBy { it.userId.ifBlank { it.id } }
    }
    val seatByUid = remember(seats) {
        seats.filter { it.occupied }.associateBy { it.occupantId }
    }

    // Strictly real-time online IDs: only users with active room presence (never stale offline seats)
    val liveIdSet = remember(onlineMemberUids) {
        onlineMemberUids
            .filter { it.isNotBlank() }
            .toSet()
    }

    val participants = remember(liveIdSet, room.ownerId, room.ownerUsername, seats, profileByUid, currentUserId) {
        liveIdSet.map { uid ->
            val prof = profileByUid[uid]
            val seat = seatByUid[uid]
            val isHost = uid == room.ownerId
            val name = prof?.publicPersonaName
                ?: seat?.occupantName?.takeIf { it.isNotBlank() }
                ?: if (isHost && room.ownerUsername.isNotBlank()) room.ownerUsername else "Voktalk_${uid.take(5)}"
            LobbyParticipantPreview(
                uid = uid,
                displayName = name,
                level = prof?.level ?: seat?.occupantLevel ?: 1L,
                avatarColorSeed = (prof?.avatarColorIndex ?: 0L).toInt(),
                isPremium = prof?.premiumMember ?: seat?.occupantPremium ?: false,
                isHost = isHost,
                seatNumber = seat?.seatNumber,
                isSpeaking = seat?.canSpeak == true,
                isSelf = uid == currentUserId
            )
        }.sortedWith(
            compareByDescending<LobbyParticipantPreview> { it.isHost }
                .thenByDescending { it.seatNumber != null }
                .thenBy { it.seatNumber ?: Long.MAX_VALUE }
        )
    }

    // Separate Room Owner, Admins & Approved Room Members directory (viewable even when offline)
    val staffRoster = remember(
        room.ownerId,
        room.ownerUsername,
        room.adminUids,
        room.approvedMemberUids,
        liveIdSet,
        profileByUid,
        currentUserId
    ) {
        val orderedIds = (listOf(room.ownerId) + room.adminUids + room.approvedMemberUids)
            .filter { it.isNotBlank() }
            .distinct()
        orderedIds.map { uid ->
            val prof = profileByUid[uid]
            val isOwner = uid == room.ownerId
            val isAdmin = uid in room.adminUids
            val roleLabel = when {
                isOwner -> "OWNER"
                isAdmin -> "ADMIN"
                else -> "MEMBER"
            }
            val name = prof?.publicPersonaName
                ?: if (isOwner && room.ownerUsername.isNotBlank()) room.ownerUsername else "Voktalk_${uid.take(5)}"
            LobbyStaffEntry(
                uid = uid,
                displayName = name,
                level = prof?.level ?: 1L,
                avatarColorSeed = (prof?.avatarColorIndex ?: 0L).toInt(),
                isPremium = prof?.premiumMember ?: false,
                roleLabel = roleLabel,
                isOwner = isOwner,
                isAdmin = isAdmin,
                isOnline = uid in liveIdSet,
                isSelf = uid == currentUserId
            )
        }
    }

    val occupiedSpeakerCount = remember(seats) {
        seats.count { it.occupied }
    }
    val effectiveActiveCount = maxOf(activeParticipantsCount.coerceAtLeast(0), participants.size)
    val roomTopic = remember(room.description, room.category) {
        room.description.trim().ifBlank { "Open ${room.category} audio hangout · Join the stage or listen live" }
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("room_lobby_component"),
        containerColor = VdaaMidnight,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            Surface(
                color = VdaaMidnightDeep,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(
                            WindowInsets.safeDrawing.only(
                                WindowInsetsSides.Top + WindowInsetsSides.Horizontal
                            )
                        )
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("room_lobby_back_btn")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back to room list",
                                tint = VdaaTextPrimary
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Column {
                            Text(
                                text = "Room Preview Lobby",
                                style = MaterialTheme.typography.titleMedium,
                                color = VdaaTextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                if (isPreconnectingAudio || jitsiPhase == JitsiSessionPhase.CONNECTING) {
                                    CircularProgressIndicator(
                                        color = VdaaGold,
                                        strokeWidth = 1.6.dp,
                                        modifier = Modifier
                                            .size(11.dp)
                                            .testTag("room_lobby_preconnect_loader")
                                    )
                                }
                                Text(
                                    text = when {
                                        jitsiPhase == JitsiSessionPhase.CONNECTED -> "Code ${room.roomCode} · Audio Ready"
                                        isPreconnectingAudio || jitsiPhase == JitsiSessionPhase.CONNECTING -> "Code ${room.roomCode} · Connecting audio..."
                                        else -> "Code ${room.roomCode}"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = when {
                                        jitsiPhase == JitsiSessionPhase.CONNECTED -> VdaaTeal
                                        isPreconnectingAudio || jitsiPhase == JitsiSessionPhase.CONNECTING -> VdaaGold
                                        else -> VdaaTeal
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    VdaaLiveBadge(
                        label = when {
                            room.status == "locked" -> "LOCKED"
                            effectiveActiveCount > 0 -> "LIVE · $effectiveActiveCount"
                            else -> "QUIET · 0"
                        },
                        color = when {
                            room.status == "locked" -> VdaaGold
                            effectiveActiveCount > 0 -> VdaaTeal
                            else -> VdaaTextMuted
                        }
                    )
                }
            }
        },
        bottomBar = {
            Surface(
                color = VdaaMidnightDeep,
                border = BorderStroke(1.dp, VdaaOutline.copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        color = VdaaSurface,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, VdaaOutline.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onToggleJoinMuted)
                            .testTag("room_lobby_mic_toggle")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (joinMuted) VdaaSurfaceElevated else VdaaTeal.copy(alpha = 0.18f)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (joinMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                                        contentDescription = null,
                                        tint = if (joinMuted) VdaaTextSecondary else VdaaTeal,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = if (joinMuted) "Join Muted" else "Mic Ready on Entry",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = VdaaTextPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Switch(
                                checked = !joinMuted,
                                onCheckedChange = { onToggleJoinMuted() },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = VdaaMidnightDeep,
                                    checkedTrackColor = VdaaTeal
                                )
                            )
                        }
                    }

                    if (!errorMessage.isNullOrBlank()) {
                        Surface(
                            color = VdaaError.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, VdaaError.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("room_lobby_error_banner")
                        ) {
                            Text(
                                text = errorMessage,
                                style = MaterialTheme.typography.labelMedium,
                                color = VdaaError,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = onBack,
                            border = BorderStroke(1.dp, VdaaOutline),
                            modifier = Modifier
                                .height(52.dp)
                                .minimumInteractiveComponentSize()
                                .testTag("room_lobby_leave_btn")
                        ) {
                            Text("Leave", color = VdaaTextSecondary)
                        }
                        VdaaGradientButton(
                            text = if (isJoining) "Joining Room..." else "Join Voice Call",
                            onClick = onJoinCall,
                            enabled = !isJoining,
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp),
                            testTag = "room_lobby_join_button"
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 600.dp)
                    .testTag("room_lobby_lazy_list"),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // 1. Current Room Topic & Atmosphere Hero Card
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = VdaaSurface),
                        border = BorderStroke(1.dp, VdaaTeal.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("room_lobby_topic_card")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            VdaaSurfaceElevated.copy(alpha = 0.72f),
                                            VdaaSurface
                                        )
                                    )
                                )
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(
                                    color = VdaaAccent.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(50),
                                    border = BorderStroke(1.dp, VdaaAccent.copy(alpha = 0.5f))
                                ) {
                                    Text(
                                        text = room.category.uppercase(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = VdaaAccent,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                                Surface(
                                    color = VdaaMidnightDeep.copy(alpha = 0.85f),
                                    shape = RoundedCornerShape(50),
                                    border = BorderStroke(1.dp, VdaaOutline.copy(alpha = 0.5f))
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (room.visibility == "private") Icons.Rounded.Lock else Icons.Rounded.Public,
                                            contentDescription = null,
                                            tint = if (room.visibility == "private") VdaaGold else VdaaTeal,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = if (room.visibility == "private") "PRIVATE" else "PUBLIC",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (room.visibility == "private") VdaaGold else VdaaTeal,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }

                            Text(
                                text = room.title.ifBlank { "Live Voice Room" },
                                style = MaterialTheme.typography.titleLarge,
                                color = VdaaTextPrimary,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )

                            Surface(
                                color = VdaaMidnightDeep.copy(alpha = 0.65f),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, VdaaOutline.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Rounded.GraphicEq,
                                            contentDescription = null,
                                            tint = VdaaTeal,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "ROOM TOPIC",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = VdaaTeal,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Text(
                                        text = roomTopic,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = VdaaTextPrimary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.testTag("room_lobby_topic_text")
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    AvatarBubble(
                                        name = room.ownerUsername.ifBlank { "Host" },
                                        size = 28.dp,
                                        isPremium = true
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column {
                                        Text(
                                            text = "Hosted by ${room.ownerUsername.ifBlank { "Room Host" }}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = VdaaTextPrimary
                                        )
                                        Text(
                                            text = "$effectiveActiveCount/${room.maxMembers} live · $occupiedSpeakerCount/${room.maxSpeakers} on stage",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = VdaaTextSecondary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 2. Unified Live Presence & Staff/Members Preview Card
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = VdaaSurface),
                        border = BorderStroke(1.dp, VdaaOutline.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("room_lobby_participants_preview")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(
                                    onClick = { selectedTab = 0 },
                                    color = if (selectedTab == 0) VdaaTeal.copy(alpha = 0.2f) else VdaaMidnightDeep,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(
                                        1.dp,
                                        if (selectedTab == 0) VdaaTeal else VdaaOutline.copy(alpha = 0.35f)
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(36.dp)
                                        .testTag("room_lobby_tab_live")
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxSize(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Group,
                                            contentDescription = null,
                                            tint = if (selectedTab == 0) VdaaTeal else VdaaTextSecondary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "Online ($effectiveActiveCount)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (selectedTab == 0) VdaaTeal else VdaaTextSecondary,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Surface(
                                    onClick = { selectedTab = 1 },
                                    color = if (selectedTab == 1) VdaaGold.copy(alpha = 0.18f) else VdaaMidnightDeep,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(
                                        1.dp,
                                        if (selectedTab == 1) VdaaGold else VdaaOutline.copy(alpha = 0.35f)
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(36.dp)
                                        .testTag("room_lobby_tab_roster")
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxSize(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Shield,
                                            contentDescription = null,
                                            tint = if (selectedTab == 1) VdaaGold else VdaaTextSecondary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "Staff & Members (${staffRoster.size})",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (selectedTab == 1) VdaaGold else VdaaTextSecondary,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }

                            if (selectedTab == 0) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Rounded.Group,
                                            contentDescription = null,
                                            tint = if (effectiveActiveCount > 0) VdaaTeal else VdaaTextMuted,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Live in Room Right Now",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = VdaaTextPrimary,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                    Surface(
                                        color = if (effectiveActiveCount > 0) VdaaTeal.copy(alpha = 0.16f) else VdaaSurfaceElevated,
                                        shape = RoundedCornerShape(50)
                                    ) {
                                        Text(
                                            text = "$effectiveActiveCount Live",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (effectiveActiveCount > 0) VdaaTeal else VdaaTextMuted,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }

                                if (participants.isNotEmpty()) {
                                    val avatarPreviewList = participants.take(6)
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier.height(42.dp)
                                        ) {
                                            avatarPreviewList.forEachIndexed { idx, participant ->
                                                Box(
                                                    modifier = Modifier
                                                        .offset(x = (idx * 26).dp)
                                                        .border(2.dp, VdaaSurface, CircleShape)
                                                ) {
                                                    AvatarBubble(
                                                        name = participant.displayName,
                                                        colorSeed = participant.avatarColorSeed,
                                                        size = 38.dp,
                                                        isSpeaking = participant.isSpeaking,
                                                        isPremium = participant.isPremium
                                                    )
                                                }
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(((avatarPreviewList.size - 1) * 26 + 48).dp.coerceAtLeast(16.dp)))
                                    }
                                }
                            } else {
                                Text(
                                    text = "ROOM OWNER, ADMINS & APPROVED MEMBERS",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VdaaGold,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                if (selectedTab == 0) {
                    // 3b. Individual Real-Time Online Participants List
                    if (participants.isEmpty()) {
                        item {
                            Surface(
                                color = VdaaSurface.copy(alpha = 0.7f),
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, VdaaOutline.copy(alpha = 0.3f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("room_lobby_empty_live")
                            ) {
                                Row(
                                    modifier = Modifier.padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Headset,
                                        contentDescription = null,
                                        tint = VdaaTextMuted,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text(
                                        text = "No one is currently online in this room. Tap Join Voice Call to enter first, or check Staff & Members.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = VdaaTextSecondary
                                    )
                                }
                            }
                        }
                    } else {
                        items(participants, key = { it.uid }) { participant ->
                            LobbyParticipantRow(participant = participant)
                        }
                    }
                } else {
                    // 4. Separate Owner, Admins & Approved Room Members Directory
                    if (staffRoster.isEmpty()) {
                        item {
                            Surface(
                                color = VdaaSurface.copy(alpha = 0.7f),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "No staff or approved members listed for this room.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = VdaaTextSecondary,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        }
                    } else {
                        items(staffRoster, key = { "staff_${it.uid}" }) { entry ->
                            LobbyStaffRow(entry = entry)
                        }
                    }
                }
            }

            val showCenterAudioLoader = isJoining ||
                isPreconnectingAudio ||
                jitsiPhase == JitsiSessionPhase.CONNECTING
            if (showCenterAudioLoader) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(VdaaMidnightDeep.copy(alpha = 0.52f))
                        .testTag("room_lobby_center_loader_overlay"),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        color = VdaaSurface,
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.dp, VdaaTeal.copy(alpha = 0.55f)),
                        shadowElevation = 8.dp
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 28.dp, vertical = 22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(
                                color = VdaaTeal,
                                trackColor = VdaaTeal.copy(alpha = 0.2f),
                                strokeWidth = 3.5.dp,
                                modifier = Modifier
                                    .size(40.dp)
                                    .testTag("room_lobby_center_loader")
                            )
                            Text(
                                text = if (isJoining) "Joining room..." else "Connecting room audio...",
                                style = MaterialTheme.typography.titleSmall,
                                color = VdaaTextPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Setting up voice connection",
                                style = MaterialTheme.typography.labelSmall,
                                color = VdaaTextSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LobbyStaffRow(entry: LobbyStaffEntry) {
    val roleColor = when {
        entry.isOwner -> VdaaAccent
        entry.isAdmin -> VdaaGold
        else -> VdaaTeal
    }
    Surface(
        color = VdaaSurface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (entry.isOnline) VdaaTeal.copy(alpha = 0.45f) else VdaaOutline.copy(alpha = 0.3f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("lobby_staff_${entry.uid}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                AvatarBubble(
                    name = entry.displayName,
                    colorSeed = entry.avatarColorSeed,
                    size = 40.dp,
                    isSpeaking = false,
                    isPremium = entry.isPremium
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = if (entry.isSelf) "${entry.displayName} (You)" else entry.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        color = VdaaTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(if (entry.isOnline) VdaaTeal else VdaaTextMuted)
                        )
                        Text(
                            text = if (entry.isOnline) "Online in room" else "Offline",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (entry.isOnline) VdaaTeal else VdaaTextMuted
                        )
                    }
                }
            }
            Surface(
                color = roleColor.copy(alpha = 0.16f),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, roleColor.copy(alpha = 0.45f))
            ) {
                Text(
                    text = entry.roleLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = roleColor,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun LobbyParticipantRow(participant: LobbyParticipantPreview) {
    val roleLabel = when {
        participant.isHost -> "HOST"
        participant.seatNumber != null -> "STAGE #${participant.seatNumber}"
        else -> "LISTENER"
    }
    val roleColor = when {
        participant.isHost -> VdaaAccent
        participant.seatNumber != null -> VdaaGold
        else -> VdaaTeal
    }

    Surface(
        color = VdaaSurface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (participant.isSpeaking) VdaaTeal.copy(alpha = 0.55f) else VdaaOutline.copy(alpha = 0.35f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("lobby_participant_${participant.uid}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                AvatarBubble(
                    name = participant.displayName,
                    colorSeed = participant.avatarColorSeed,
                    size = 42.dp,
                    isSpeaking = participant.isSpeaking,
                    isPremium = participant.isPremium
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = if (participant.isSelf) "${participant.displayName} (You)" else participant.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        color = VdaaTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "LVL ${participant.level}",
                            style = MaterialTheme.typography.labelSmall,
                            color = VdaaTextSecondary
                        )
                        if (participant.isSpeaking) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(
                                imageVector = Icons.Rounded.RecordVoiceOver,
                                contentDescription = "Currently speaking",
                                tint = VdaaTeal,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = "Speaking",
                                style = MaterialTheme.typography.labelSmall,
                                color = VdaaTeal
                            )
                        }
                    }
                }
            }

            Surface(
                color = roleColor.copy(alpha = 0.16f),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, roleColor.copy(alpha = 0.45f))
            ) {
                Text(
                    text = roleLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = roleColor,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
    }
}
