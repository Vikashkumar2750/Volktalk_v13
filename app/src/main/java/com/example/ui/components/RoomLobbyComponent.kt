package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
import com.example.ui.theme.VdaaOutline
import com.example.ui.theme.VdaaSurface
import com.example.ui.theme.VdaaSurfaceElevated
import com.example.ui.theme.VdaaTeal
import com.example.ui.theme.VdaaTextMuted
import com.example.ui.theme.VdaaTextPrimary
import com.example.ui.theme.VdaaTextSecondary
import kotlinx.coroutines.delay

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
 * Preview shown before a voice room is entered. Room audio connects silently behind this screen, so
 * the user watches it get ready, checks their mic, sees who is inside, and goes in already connected.
 */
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
    canEnter: Boolean = true,
    isJoining: Boolean = false,
    isWaitingToEnter: Boolean = false,
    errorMessage: String? = null,
    jitsiPhase: JitsiSessionPhase = JitsiSessionPhase.IDLE,
    handshakeStarted: Boolean = false,
    micLevel: () -> Float = { 0f },
    onRetryAudio: () -> Unit = {},
    onEnterWithoutAudio: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = inside now, 1 = staff and members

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

    val effectiveActiveCount = maxOf(activeParticipantsCount.coerceAtLeast(0), participants.size)
    val selfName = profileByUid[currentUserId]?.publicPersonaName ?: "You"
    val selfColorSeed = (profileByUid[currentUserId]?.avatarColorIndex ?: 0L).toInt()

    var connectAttempt by remember(room.id) { mutableIntStateOf(0) }
    var isSlow by remember(room.id) { mutableStateOf(false) }
    val isConnected = jitsiPhase == JitsiSessionPhase.CONNECTED
    LaunchedEffect(room.id, canEnter, isConnected, connectAttempt) {
        isSlow = false
        if (canEnter && !isConnected) {
            delay(PREVIEW_AUDIO_SLOW_AFTER_MS)
            isSlow = true
        }
    }
    val stage = resolvePreviewAudioStage(canEnter, jitsiPhase, isSlow)

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("room_lobby_component"),
        containerColor = VdaaMidnight,
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal),
        bottomBar = {
            PreviewActionBar(
                stage = stage,
                joinMuted = joinMuted,
                isJoining = isJoining,
                isWaitingToEnter = isWaitingToEnter,
                errorMessage = errorMessage,
                micLevel = micLevel,
                onToggleJoinMuted = onToggleJoinMuted,
                onJoinCall = onJoinCall,
                onRetryAudio = {
                    connectAttempt++
                    onRetryAudio()
                },
                onEnterWithoutAudio = onEnterWithoutAudio
            )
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
                contentPadding = PaddingValues(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    PreviewCover(room = room, liveCount = effectiveActiveCount)
                }
                item {
                    PreviewAudioStatus(
                        stage = stage,
                        progress = previewAudioProgress(jitsiPhase, handshakeStarted),
                        isWaitingToEnter = isWaitingToEnter,
                        name = selfName,
                        colorSeed = selfColorSeed
                    )
                }
                item {
                    PreviewPeopleTabs(
                        selectedTab = selectedTab,
                        onlineCount = effectiveActiveCount,
                        staffCount = staffRoster.size,
                        onSelect = { selectedTab = it }
                    )
                }
                if (selectedTab == 0) {
                    if (participants.isEmpty()) {
                        item {
                            PreviewEmptyNote(
                                text = "No one is here yet. Go in and start the conversation.",
                                modifier = Modifier.testTag("room_lobby_empty_live")
                            )
                        }
                    } else {
                        items(participants, key = { it.uid }) { participant ->
                            Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                                LobbyParticipantRow(participant = participant)
                            }
                        }
                    }
                } else if (staffRoster.isEmpty()) {
                    item { PreviewEmptyNote(text = "This room has no staff or approved members yet.") }
                } else {
                    items(staffRoster, key = { "staff_${it.uid}" }) { entry ->
                        Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                            LobbyStaffRow(entry = entry)
                        }
                    }
                }
            }
            // Stays put while the list scrolls, so leaving is always one tap away
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .statusBarsPadding()
                    .padding(16.dp)
                    .size(48.dp)
                    .background(Color.Black.copy(alpha = 0.55f), CircleShape)
                    .testTag("room_lobby_back_btn")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Leave preview",
                    tint = Color.White
                )
            }
        }
    }
}

@Composable
private fun PreviewCover(room: VoiceRoom, liveCount: Int) {
    val topic = room.description.trim().ifBlank { "Open ${room.category} room. Come and listen, or take a seat." }
    Box(modifier = Modifier.fillMaxWidth()) {
        RoomThemeThumbnail(
            themeId = room.backgroundThemeId,
            cornerRadius = 0.dp,
            scrimAlpha = 0f,
            modifier = Modifier.matchParentSize()
        )
        // Keeps the title readable over any cover image, in light and dark mode
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.35f), Color.Black.copy(alpha = 0.78f))))
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End
            ) {
                Text(
                    text = "$liveCount live",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                    modifier = Modifier
                        .background(Color.Black.copy(alpha = 0.55f), CircleShape)
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = room.title.ifBlank { "Live voice room" },
                style = MaterialTheme.typography.headlineSmall,
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = topic,
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.88f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("room_lobby_topic_text")
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (room.visibility == "private") {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = "Private room",
                        tint = Color.White.copy(alpha = 0.8f),
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                }
                Text(
                    text = "Hosted by ${room.ownerUsername.ifBlank { "the room host" }} · Code ${room.roomCode}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.8f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun PreviewAudioStatus(
    stage: PreviewAudioStage,
    progress: Float,
    isWaitingToEnter: Boolean,
    name: String,
    colorSeed: Int
) {
    val ringColor = when (stage) {
        PreviewAudioStage.READY -> VdaaTeal
        PreviewAudioStage.FAILED -> VdaaError
        PreviewAudioStage.LOCKED -> VdaaOutline
        else -> VdaaAccent
    }
    val ringProgress by animateFloatAsState(
        targetValue = if (stage == PreviewAudioStage.FAILED) 1f else progress,
        animationSpec = tween(durationMillis = 500),
        label = "preview_audio_ring"
    )
    val title = when (stage) {
        PreviewAudioStage.LOCKED -> "You can't enter this room"
        PreviewAudioStage.CONNECTING -> "Connecting your audio"
        PreviewAudioStage.READY -> "Audio is ready"
        PreviewAudioStage.SLOW -> "This is taking longer than usual"
        PreviewAudioStage.FAILED -> "Audio didn't connect"
    }
    val detail = when {
        stage == PreviewAudioStage.LOCKED -> "It is locked or full. Ask the host to let you in."
        stage == PreviewAudioStage.READY -> "You can hear everyone the moment you enter."
        stage == PreviewAudioStage.SLOW -> "Your internet may be slow. Try again, or enter now and audio will keep trying."
        stage == PreviewAudioStage.FAILED -> "Check your internet and try again."
        isWaitingToEnter -> "You'll go in as soon as it's ready."
        else -> "This takes a few seconds. Check your mic meanwhile."
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(112.dp)) {
            CircularProgressIndicator(
                progress = { ringProgress },
                color = ringColor,
                trackColor = VdaaSurfaceElevated,
                strokeWidth = 5.dp,
                gapSize = 0.dp,
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("room_lobby_audio_ring")
            )
            AvatarBubble(name = name, colorSeed = colorSeed, size = 84.dp)
        }
        Spacer(modifier = Modifier.height(16.dp))
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier
                .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }
                .testTag("room_lobby_audio_status")
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = if (stage == PreviewAudioStage.READY) VdaaTeal else VdaaTextPrimary,
                textAlign = TextAlign.Center
            )
            Text(
                text = detail,
                style = MaterialTheme.typography.bodyMedium,
                color = VdaaTextSecondary,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun PreviewPeopleTabs(
    selectedTab: Int,
    onlineCount: Int,
    staffCount: Int,
    onSelect: (Int) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .testTag("room_lobby_participants_preview"),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        listOf(
            Triple("Inside now ($onlineCount)", "room_lobby_tab_live", 0),
            Triple("Staff and members ($staffCount)", "room_lobby_tab_roster", 1)
        ).forEach { (label, tag, index) ->
            val isSelected = selectedTab == index
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (isSelected) VdaaSurfaceElevated else Color.Transparent)
                    .selectable(selected = isSelected, role = Role.Tab, onClick = { onSelect(index) })
                    .testTag(tag)
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (isSelected) VdaaTextPrimary else VdaaTextSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun PreviewEmptyNote(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = VdaaTextSecondary,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 12.dp)
    )
}

@Composable
private fun PreviewActionBar(
    stage: PreviewAudioStage,
    joinMuted: Boolean,
    isJoining: Boolean,
    isWaitingToEnter: Boolean,
    errorMessage: String?,
    micLevel: () -> Float,
    onToggleJoinMuted: () -> Unit,
    onJoinCall: () -> Unit,
    onRetryAudio: () -> Unit,
    onEnterWithoutAudio: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .background(VdaaMidnight)
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (!errorMessage.isNullOrBlank()) {
                Text(
                    text = errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = VdaaError,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("room_lobby_error_banner")
                )
            }
            PreviewMicRow(joinMuted = joinMuted, micLevel = micLevel, onToggle = onToggleJoinMuted)

            val needsChoice = stage == PreviewAudioStage.SLOW || stage == PreviewAudioStage.FAILED
            VdaaGradientButton(
                text = when {
                    isJoining -> "Entering..."
                    needsChoice -> "Try again"
                    stage == PreviewAudioStage.READY -> "Enter room"
                    stage == PreviewAudioStage.LOCKED -> "Room is locked"
                    isWaitingToEnter -> "Waiting for audio. Tap to cancel"
                    else -> "Enter when ready"
                },
                onClick = if (needsChoice) onRetryAudio else onJoinCall,
                enabled = !isJoining && stage != PreviewAudioStage.LOCKED,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                testTag = "room_lobby_join_button"
            )
            if (needsChoice) {
                TextButton(
                    onClick = onEnterWithoutAudio,
                    enabled = !isJoining,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("room_lobby_enter_without_audio")
                ) {
                    Text("Enter without audio", color = VdaaTextPrimary)
                }
            }
        }
    }
}

@Composable
private fun PreviewMicRow(joinMuted: Boolean, micLevel: () -> Float, onToggle: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(VdaaSurface)
            .toggleable(value = !joinMuted, role = Role.Switch, onValueChange = { onToggle() })
            .testTag("room_lobby_mic_toggle")
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Icon(
            imageVector = if (joinMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
            contentDescription = null,
            tint = if (joinMuted) VdaaTextSecondary else VdaaTeal,
            modifier = Modifier
                .background(VdaaSurfaceElevated, CircleShape)
                .padding(10.dp)
                .size(20.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (joinMuted) "Mic off" else "Mic on",
                style = MaterialTheme.typography.titleSmall,
                color = VdaaTextPrimary
            )
            Text(
                text = if (joinMuted) "Tap to turn it on" else "Say something to test it",
                style = MaterialTheme.typography.bodySmall,
                color = VdaaTextSecondary
            )
        }
        PreviewMicMeter(isOn = !joinMuted, micLevel = micLevel)
    }
}

/** Reads [micLevel] only while drawing, so voice level changes never recompose the screen. */
@Composable
private fun PreviewMicMeter(isOn: Boolean, micLevel: () -> Float) {
    val activeColor = VdaaTeal
    val idleColor = VdaaOutline
    Canvas(modifier = Modifier.size(width = 76.dp, height = 28.dp)) {
        val level = if (isOn) micLevel().coerceIn(0f, 1f) else 0f
        val stroke = 3.dp.toPx()
        val step = (size.width - stroke) / (MIC_METER_BARS.size - 1)
        MIC_METER_BARS.forEachIndexed { index, weight ->
            val barHeight = (size.height * weight * level).coerceAtLeast(stroke)
            val x = stroke / 2 + step * index
            drawLine(
                color = if (level > MIC_METER_QUIET_LEVEL) activeColor else idleColor,
                start = Offset(x, (size.height - barHeight) / 2),
                end = Offset(x, (size.height + barHeight) / 2),
                strokeWidth = stroke,
                cap = StrokeCap.Round
            )
        }
    }
}

private val MIC_METER_BARS = listOf(0.35f, 0.55f, 0.85f, 0.6f, 1f, 0.7f, 0.95f, 0.5f, 0.75f, 0.4f)
private const val MIC_METER_QUIET_LEVEL = 0.04f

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
