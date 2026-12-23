package com.example.ui.screens

import com.example.data.security.DeviceIntegrityGuard
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Weekend
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.firebase.UiState
import com.example.data.model.Friendship
import com.example.data.model.UserProfile
import com.example.data.model.VdaaCatalog
import com.example.data.model.VdaaProgression
import com.example.data.model.VoiceRoom
import com.example.data.notifications.RoomReminderScheduler
import com.example.data.notifications.ScheduledRoomReminder
import kotlinx.coroutines.launch
import com.example.ui.components.AdMobAnchoredBanner
import com.example.ui.components.AdMobInFeedNativeCard
import com.example.ui.components.AvatarBubble
import com.example.ui.components.DailyCheckInCard
import com.example.ui.components.DailyMissionsDashboardDialog
import com.example.ui.components.DailyMissionsEntryCard
import com.example.ui.components.DailyRewardCelebrationOverlay
import com.example.ui.components.NotificationsDialog
import com.example.ui.components.PlatformAdFeed
import com.example.ui.components.RoomThemeCatalog
import com.example.ui.components.RoomThemePickerRow
import com.example.ui.components.RoomThemeThumbnail
import com.example.ui.components.ThemeModeToggleButton
import com.example.ui.components.VdaaEmptyStateCard
import com.example.ui.components.VdaaLiveBadge
import com.example.ui.components.VdaaShimmerBox
import com.example.ui.components.VdaaStudioCard
import com.example.ui.components.rememberVdaaShimmerBrush
import com.example.ui.theme.LocalVdaaDarkTheme
import com.example.ui.theme.VdaaAccent
import com.example.ui.theme.VdaaError
import com.example.ui.theme.VdaaErrorContainer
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
import com.example.ui.viewmodel.HomeDiscoverViewModel
import java.util.Calendar

private data class HomeFriendPreview(
    val userId: String,
    val displayName: String,
    val isOnline: Boolean,
    val avatarColorSeed: Int,
    val isPremium: Boolean
)

@Composable
fun HomeDiscoverScreen(
    viewModel: HomeDiscoverViewModel,
    onEnterRoom: (roomId: String, stealth: Boolean) -> Unit,
    onNavigateToRooms: () -> Unit = {},
    onNavigateToRandomCall: () -> Unit,
    onNavigateToProfile: () -> Unit,
    onRoomTapped: (room: VoiceRoom, stealth: Boolean, jwtOnly: Boolean) -> Unit = { _, _, _ -> },
    onRoomCodeSubmitted: (code: String, stealth: Boolean) -> Unit = { _, _ -> },
    onRoomCodeJoinFailed: (code: String) -> Unit = {},
    currentUserId: String = "",
    friendships: List<Friendship> = emptyList(),
    profilesByUid: Map<String, UserProfile> = emptyMap(),
    unreadInboxCount: Int = 0,
    onNavigateToInbox: () -> Unit = {},
    onStartDirectFriendCall: (friendId: String, friendName: String) -> Unit = { _, _ -> },
    onOpenFriendChat: (friendId: String, friendName: String) -> Unit = { _, _ -> },
    onOpenLearnAndGrow: () -> Unit = {},
    adsEnabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    val profileState by viewModel.myProfile.collectAsStateWithLifecycle()
    val roomsState by viewModel.filteredRooms.collectAsStateWithLifecycle()
    val myOwnedRoom by viewModel.myActiveOwnedRoom.collectAsStateWithLifecycle()
    val dailyMissionsState by viewModel.dailyMissionsState.collectAsStateWithLifecycle()
    val claimingMissionId by viewModel.claimingMissionId.collectAsStateWithLifecycle()
    val missionClaimFeedback by viewModel.missionClaimFeedback.collectAsStateWithLifecycle()
    val actionMessage by viewModel.actionMessage.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val platformSettings by viewModel.platformSettings.collectAsStateWithLifecycle()
    val activeAds by viewModel.activeAds.collectAsStateWithLifecycle()
    val notifications by viewModel.notifications.collectAsStateWithLifecycle()
    val unreadNotifications by viewModel.unreadNotificationCount.collectAsStateWithLifecycle()
    val isClaimingDailyExp by viewModel.isClaimingDailyExp.collectAsStateWithLifecycle()
    val dailyCelebrationOutcome by viewModel.dailyCelebrationOutcome.collectAsStateWithLifecycle()

    val isDark = LocalVdaaDarkTheme.current
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val scheduledReminders by remember(context) {
        RoomReminderScheduler.observeReminders(context)
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    val snackbarHostState = remember { SnackbarHostState() }
    var showCreateDialog by remember { mutableStateOf(false) }
    var showJoinCodeDialog by remember { mutableStateOf(false) }
    var showNotificationsDialog by remember { mutableStateOf(false) }
    var showMissionsDialog by remember { mutableStateOf(false) }
    var bigBossPendingRoom by remember { mutableStateOf<VoiceRoom?>(null) }

    LaunchedEffect(actionMessage) {
        actionMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessage()
        }
    }

    val currentProfile = (profileState as? UiState.Success)?.data
    val allLiveRooms = remember(roomsState) {
        (roomsState as? UiState.Success)?.data ?: emptyList()
    }
    val trendingRooms = remember(allLiveRooms) {
        allLiveRooms
            .sortedWith(compareByDescending<VoiceRoom> { it.isGlobalRoom }.thenByDescending { it.memberCount })
            .take(4)
    }
    val totalLiveListeners = remember(allLiveRooms) {
        allLiveRooms.sumOf { it.memberCount.coerceAtLeast(0L) }
    }

    val friendPreviews = remember(friendships, profilesByUid, currentUserId) {
        val nowMs = System.currentTimeMillis()
        friendships.mapNotNull { f ->
            if (!f.isMutualFollow()) return@mapNotNull null
            val peerId = if (f.user1Id == currentUserId) f.user2Id else f.user1Id
            if (peerId.isBlank() || peerId == currentUserId) return@mapNotNull null
            val peerName = if (f.user1Id == currentUserId) f.user2Name else f.user1Name
            val profile = profilesByUid[peerId]
            HomeFriendPreview(
                userId = peerId,
                displayName = peerName.ifBlank { profile?.publicPersonaName ?: "Friend" },
                isOnline = profile?.isCurrentlyOnline(nowMs) == true,
                avatarColorSeed = profile?.avatarColorIndex?.toInt() ?: peerId.hashCode(),
                isPremium = profile?.premiumMember == true
            )
        }.distinctBy { it.userId }
            .sortedWith(compareByDescending<HomeFriendPreview> { it.isOnline }.thenBy { it.displayName.lowercase() })
    }
    val onlineFriendsCount = remember(friendPreviews) {
        friendPreviews.count { it.isOnline }
    }

    val greetingLabel = remember {
        when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
            in 5..11 -> "Good morning"
            in 12..16 -> "Good afternoon"
            in 17..21 -> "Good evening"
            else -> "Late night studio"
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = VdaaMidnight,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (adsEnabled) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(VdaaMidnight)
                    ) {
                        Spacer(modifier = Modifier.height(8.dp))
                        AdMobAnchoredBanner(adsEnabled = true)
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }
            }
        ) { innerPadding ->
            val shortcutsSection: @Composable () -> Unit = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Quick Shortcuts",
                        style = MaterialTheme.typography.titleMedium,
                        color = VdaaTextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        HomeShortcutTile(
                            icon = Icons.Rounded.Key,
                            title = "Join by Room ID",
                            subtitle = "Enter invite code",
                            accentColor = VdaaTeal,
                            isDark = isDark,
                            onClick = { showJoinCodeDialog = true },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_shortcut_join_code")
                        )
                        HomeShortcutTile(
                            icon = if (myOwnedRoom != null) Icons.Rounded.Mic else Icons.Rounded.Add,
                            title = if (myOwnedRoom != null) "My Live Room" else "Host a Room",
                            subtitle = if (myOwnedRoom != null) {
                                "${myOwnedRoom!!.memberCount} live now"
                            } else {
                                "10-seat voice stage"
                            },
                            accentColor = VdaaAccent,
                            isDark = isDark,
                            onClick = {
                                val owned = myOwnedRoom
                                if (owned != null) {
                                    onRoomTapped(owned, false, false)
                                    viewModel.joinRoom(owned.id) { enteredId, stealth ->
                                        onEnterRoom(enteredId, stealth)
                                    }
                                } else {
                                    showCreateDialog = true
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("create_room_fab")
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        HomeShortcutTile(
                            icon = Icons.Rounded.PlayCircle,
                            title = "YouTube Rooms",
                            subtitle = "Watch & listen live",
                            accentColor = Color(0xFFFF5A5F),
                            isDark = isDark,
                            onClick = onNavigateToRooms,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_shortcut_youtube_rooms")
                        )
                        HomeShortcutTile(
                            icon = Icons.Rounded.Tv,
                            title = "Shared TV",
                            subtitle = "Co-browse in Inbox",
                            accentColor = VdaaGold,
                            isDark = isDark,
                            onClick = onNavigateToInbox,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_shortcut_shared_tv")
                        )
                    }
                }
            }

            val trendingSection: @Composable () -> Unit = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = "Trending Now",
                                style = MaterialTheme.typography.titleMedium,
                                color = VdaaTextPrimary,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (isBusy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    color = VdaaAccent,
                                    strokeWidth = 2.dp
                                )
                            }
                        }
                        TextButton(
                            onClick = onNavigateToRooms,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            modifier = Modifier.testTag("discover_view_all_rooms_btn")
                        ) {
                            Text(
                                text = "All Rooms",
                                style = MaterialTheme.typography.labelLarge,
                                color = VdaaTeal,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false
                            )
                            Spacer(modifier = Modifier.width(2.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = "Browse all rooms",
                                tint = VdaaTeal,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }

                    when (roomsState) {
                        is UiState.Loading -> {
                            HomeTrendingSkeletonRow()
                        }

                        is UiState.Error -> {
                            VdaaStudioCard(
                                accentBorder = VdaaError.copy(alpha = 0.4f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = (roomsState as UiState.Error).message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = VdaaError,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(onClick = viewModel::retryRooms) {
                                        Text("Retry", color = VdaaTeal, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }

                        is UiState.Success -> {
                            if (trendingRooms.isEmpty()) {
                                VdaaEmptyStateCard(
                                    icon = Icons.Rounded.GraphicEq,
                                    title = "The stage is wide open",
                                    subtitle = "Be the first to host a live 10-seat audio lounge.",
                                    accentColor = VdaaAccent,
                                    actionLabel = "Host a Room",
                                    onAction = { showCreateDialog = true }
                                )
                            } else {
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.testTag("home_trending_carousel")
                                ) {
                                    items(trendingRooms, key = { it.id }) { room ->
                                        HomeTrendingSpotlightCard(
                                            room = room,
                                            isDark = isDark,
                                            onClick = {
                                                if (viewModel.isSafetyAdmin) {
                                                    onRoomTapped(room, true, false)
                                                    bigBossPendingRoom = room
                                                } else {
                                                    onRoomTapped(room, false, false)
                                                    viewModel.joinRoom(room.id) { enteredId, stealth ->
                                                        onEnterRoom(enteredId, stealth)
                                                    }
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.TopCenter
            ) {
                val isWideBento = maxWidth >= 720.dp
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 1040.dp)
                        .testTag("home_hub_scroll"),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // 1. Personalized Studio Header
                    item(key = "home_header") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = greetingLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = VdaaTeal,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = currentProfile?.publicPersonaName?.ifBlank { "VOKTALK" } ?: "VOKTALK",
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = VdaaTextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                ThemeModeToggleButton(compactIconOnly = true)
                                IconButton(
                                    onClick = { showNotificationsDialog = true },
                                    modifier = Modifier
                                        .size(44.dp)
                                        .testTag("notifications_bell_btn")
                                ) {
                                    BadgedBox(
                                        badge = {
                                            if (unreadNotifications > 0) {
                                                Badge(containerColor = VdaaAccent, contentColor = Color.White) {
                                                    Text(unreadNotifications.coerceAtMost(99).toString())
                                                }
                                            }
                                        }
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = VdaaSurface,
                                            border = BorderStroke(0.75.dp, VdaaOutline.copy(alpha = 0.55f)),
                                            modifier = Modifier.size(38.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Notifications,
                                                    contentDescription = "Notifications",
                                                    tint = if (unreadNotifications > 0) VdaaGold else VdaaTextSecondary,
                                                    modifier = Modifier.size(19.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                                if (currentProfile != null) {
                                    Surface(
                                        color = VdaaSurface,
                                        shape = RoundedCornerShape(999.dp),
                                        border = BorderStroke(0.75.dp, VdaaOutline.copy(alpha = 0.55f)),
                                        modifier = Modifier
                                            .clickable(onClick = onNavigateToProfile)
                                            .testTag("header_profile_pill")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(start = 5.dp, end = 10.dp, top = 4.dp, bottom = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            AvatarBubble(
                                                name = currentProfile.publicPersonaName,
                                                colorSeed = currentProfile.avatarColorIndex.toInt(),
                                                size = 24.dp,
                                                isPremium = currentProfile.premiumMember
                                            )
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text(
                                                    text = "Lv.${currentProfile.level}",
                                                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                                    color = VdaaGold,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1
                                                )
                                                if (viewModel.isSafetyAdmin) {
                                                    Spacer(modifier = Modifier.width(3.dp))
                                                    Icon(
                                                        imageVector = Icons.Rounded.Shield,
                                                        contentDescription = "Safety Admin",
                                                        tint = VdaaTeal,
                                                        modifier = Modifier.size(12.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Account Status & Room Ban Alerts (only when active)
                    if (currentProfile != null && currentProfile.accountStatus != "active") {
                        item(key = "home_account_status_banner") {
                            val isSuspended = currentProfile.accountStatus == "suspended"
                            Surface(
                                color = if (isSuspended) VdaaErrorContainer else VdaaGold.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(0.75.dp, if (isSuspended) VdaaError.copy(alpha = 0.6f) else VdaaGold.copy(alpha = 0.5f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("discover_account_status_banner")
                            ) {
                                Text(
                                    text = if (isSuspended) {
                                        "Account suspended by Safety Admin. Voice rooms & random calling are paused."
                                    } else {
                                        "Account restricted: you can listen in rooms while hosting & speaking are paused."
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isSuspended) VdaaError else VdaaGold,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        }
                    }

                    if (!viewModel.isSafetyAdmin && !DeviceIntegrityGuard.isEmulator() && currentProfile?.roomBanned == true) {
                        item(key = "discover_room_banned_banner") {
                            Surface(
                                color = VdaaErrorContainer,
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(0.75.dp, VdaaError.copy(alpha = 0.6f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("discover_room_banned_banner")
                            ) {
                                Text(
                                    text = currentProfile.roomBanReason.ifBlank {
                                        "Room Access Restricted: This device exceeded the 3-account limit. Only the 3 oldest accounts on this device may create or join rooms."
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = VdaaError,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        }
                    }

                    val alreadyClaimedToday = currentProfile != null &&
                        currentProfile.lastCheckInDate == VdaaProgression.todayUtcDateString()

                    if (isWideBento) {
                        item(key = "home_wide_bento") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(
                                    modifier = Modifier.weight(0.52f),
                                    verticalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    if (currentProfile != null && !alreadyClaimedToday && !viewModel.isSafetyAdmin) {
                                        DailyCheckInCard(
                                            profile = currentProfile,
                                            isClaiming = isClaimingDailyExp,
                                            onClaimDailyExp = viewModel::claimDailyLoginReward
                                        )
                                    }
                                    HomeLivePulseCard(
                                        profile = currentProfile,
                                        onlineFriendsCount = onlineFriendsCount,
                                        totalFriendsCount = friendPreviews.size,
                                        liveRoomsCount = allLiveRooms.size,
                                        totalLiveListeners = totalLiveListeners,
                                        unreadInboxCount = unreadInboxCount,
                                        isDark = isDark,
                                        onOpenFriends = onNavigateToInbox,
                                        onOpenRooms = onNavigateToRooms,
                                        onOpenProfile = onNavigateToProfile
                                    )
                                    LearnAndGrowHomeCard(onClick = onOpenLearnAndGrow)
                                    if (!viewModel.isSafetyAdmin) {
                                        DailyMissionsEntryCard(
                                            missionsState = dailyMissionsState,
                                            onOpenDashboard = {
                                                viewModel.clearMissionClaimFeedback()
                                                showMissionsDialog = true
                                            },
                                            onRetry = viewModel::retryDailyMissions
                                        )
                                    }
                                    shortcutsSection()
                                }
                                Column(
                                    modifier = Modifier.weight(0.48f),
                                    verticalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    if (scheduledReminders.isNotEmpty()) {
                                        HomeUpcomingRemindersStrip(
                                            reminders = scheduledReminders,
                                            onJoinRoom = { reminder ->
                                                val liveMatch = allLiveRooms.firstOrNull { it.id == reminder.roomId }
                                                if (liveMatch != null) {
                                                    onRoomTapped(liveMatch, false, false)
                                                }
                                                onEnterRoom(reminder.roomId, false)
                                            },
                                            onCancelReminder = { reminder ->
                                                coroutineScope.launch {
                                                    RoomReminderScheduler.cancelReminder(context, reminder.roomId)
                                                    snackbarHostState.showSnackbar("Reminder removed for ${reminder.roomTitle}")
                                                }
                                            }
                                        )
                                    }
                                    trendingSection()
                                    if (adsEnabled) {
                                        AdMobInFeedNativeCard(
                                            adsEnabled = true,
                                            adSlotKey = 0
                                        )
                                    }
                                    if (activeAds.isNotEmpty()) {
                                        PlatformAdFeed(
                                            ads = activeAds,
                                            placement = "home"
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        if (currentProfile != null && !alreadyClaimedToday && !viewModel.isSafetyAdmin) {
                            item(key = "daily_checkin_card") {
                                DailyCheckInCard(
                                    profile = currentProfile,
                                    isClaiming = isClaimingDailyExp,
                                    onClaimDailyExp = viewModel::claimDailyLoginReward
                                )
                            }
                        }

                        item(key = "home_live_pulse_card") {
                            HomeLivePulseCard(
                                profile = currentProfile,
                                onlineFriendsCount = onlineFriendsCount,
                                totalFriendsCount = friendPreviews.size,
                                liveRoomsCount = allLiveRooms.size,
                                totalLiveListeners = totalLiveListeners,
                                unreadInboxCount = unreadInboxCount,
                                isDark = isDark,
                                onOpenFriends = onNavigateToInbox,
                                onOpenRooms = onNavigateToRooms,
                                onOpenProfile = onNavigateToProfile
                            )
                        }

                        item(key = "home_learn_and_grow_card") {
                            LearnAndGrowHomeCard(onClick = onOpenLearnAndGrow)
                        }

                        if (scheduledReminders.isNotEmpty()) {
                            item(key = "home_upcoming_reminders") {
                                HomeUpcomingRemindersStrip(
                                    reminders = scheduledReminders,
                                    onJoinRoom = { reminder ->
                                        val liveMatch = allLiveRooms.firstOrNull { it.id == reminder.roomId }
                                        if (liveMatch != null) {
                                            onRoomTapped(liveMatch, false, false)
                                        }
                                        onEnterRoom(reminder.roomId, false)
                                    },
                                    onCancelReminder = { reminder ->
                                        coroutineScope.launch {
                                            RoomReminderScheduler.cancelReminder(context, reminder.roomId)
                                            snackbarHostState.showSnackbar("Reminder removed for ${reminder.roomTitle}")
                                        }
                                    }
                                )
                            }
                        }

                        if (!viewModel.isSafetyAdmin) {
                            item(key = "home_daily_missions_card") {
                                DailyMissionsEntryCard(
                                    missionsState = dailyMissionsState,
                                    onOpenDashboard = {
                                        viewModel.clearMissionClaimFeedback()
                                        showMissionsDialog = true
                                    },
                                    onRetry = viewModel::retryDailyMissions
                                )
                            }
                        }

                        if (adsEnabled) {
                            item(key = "home_in_feed_ad") {
                                AdMobInFeedNativeCard(
                                    adsEnabled = true,
                                    adSlotKey = 0
                                )
                            }
                        }

                        item(key = "home_quick_shortcuts") {
                            shortcutsSection()
                        }

                        item(key = "home_trending_spotlight") {
                            trendingSection()
                        }

                        if (activeAds.isNotEmpty()) {
                            item(key = "home_platform_ads") {
                                PlatformAdFeed(
                                    ads = activeAds,
                                    placement = "home"
                                )
                            }
                        }
                    }

                    item { Spacer(modifier = Modifier.height(16.dp)) }
                }
            }
        }

        bigBossPendingRoom?.let { targetRoom ->
            BigBossRoomEntryDialog(
                room = targetRoom,
                onDismiss = {
                    onRoomCodeJoinFailed(targetRoom.roomCode)
                    bigBossPendingRoom = null
                },
                onEnterGhost = {
                    bigBossPendingRoom = null
                    onRoomTapped(targetRoom, true, false)
                    viewModel.joinRoom(
                        roomId = targetRoom.id,
                        isStealthMode = true,
                        playArrivalSound = false
                    ) { enteredId, stealth -> onEnterRoom(enteredId, stealth) }
                },
                onEnterGrand = {
                    bigBossPendingRoom = null
                    onRoomTapped(targetRoom, false, false)
                    viewModel.joinRoom(
                        roomId = targetRoom.id,
                        isStealthMode = false,
                        playArrivalSound = platformSettings.bigBossEntryVoiceEnabled
                    ) { enteredId, stealth -> onEnterRoom(enteredId, stealth) }
                },
                onEnterQuiet = {
                    bigBossPendingRoom = null
                    onRoomTapped(targetRoom, false, false)
                    viewModel.joinRoom(
                        roomId = targetRoom.id,
                        isStealthMode = false,
                        playArrivalSound = false
                    ) { enteredId, stealth -> onEnterRoom(enteredId, stealth) }
                }
            )
        }

        if (showJoinCodeDialog) {
            JoinByCodeDialog(
                isBusy = isBusy,
                isSafetyAdmin = viewModel.isSafetyAdmin,
                onDismiss = { showJoinCodeDialog = false },
                onJoin = { code, stealth ->
                    val normalized = code.trim().uppercase()
                    showJoinCodeDialog = false
                    onRoomCodeSubmitted(normalized, stealth)
                    viewModel.joinByCode(
                        code = normalized,
                        isStealthMode = stealth,
                        onFailure = { onRoomCodeJoinFailed(normalized) }
                    ) { enteredId, actualStealth ->
                        onEnterRoom(enteredId, actualStealth)
                    }
                }
            )
        }

        if (showCreateDialog) {
            CreateRoomDialog(
                userLevel = currentProfile?.level ?: 1L,
                minLevelRequired = platformSettings.roomCreationMinLevel,
                isSafetyAdmin = viewModel.isSafetyAdmin,
                isNormalFeatureUnlocked = viewModel.hasAllNormalUserFeatures,
                isBusy = isBusy,
                onDismiss = { showCreateDialog = false },
                onGoToProfile = {
                    showCreateDialog = false
                    onNavigateToProfile()
                },
                onCreate = { title, desc, category, visibility, themeId ->
                    showCreateDialog = false
                    viewModel.createRoom(title, desc, category, visibility, themeId) { createdId ->
                        onEnterRoom(createdId, false)
                    }
                }
            )
        }

        if (showMissionsDialog) {
            DailyMissionsDashboardDialog(
                missionsState = dailyMissionsState,
                claimingMissionId = claimingMissionId,
                onClaimMission = { missionId, dateKey -> viewModel.claimDailyMission(missionId, dateKey) },
                onClaimAllClearBonus = { dateKey -> viewModel.claimAllClearBonus(dateKey) },
                onRetry = viewModel::retryDailyMissions,
                onDismiss = {
                    viewModel.clearMissionClaimFeedback()
                    showMissionsDialog = false
                },
                feedbackMessage = missionClaimFeedback?.first,
                isFeedbackError = missionClaimFeedback?.second == true,
                onDismissFeedback = viewModel::clearMissionClaimFeedback
            )
        }

        if (showNotificationsDialog) {
            NotificationsDialog(
                notifications = notifications,
                onMarkRead = viewModel::markNotificationRead,
                onMarkAllRead = viewModel::markAllNotificationsRead,
                onDismiss = { showNotificationsDialog = false },
                onOpenRoom = { roomId ->
                    showNotificationsDialog = false
                    viewModel.findLoadedRoom(roomId)?.let { onRoomTapped(it, false, false) }
                    viewModel.joinRoom(roomId) { id, stealth -> onEnterRoom(id, stealth) }
                }
            )
        }

        DailyRewardCelebrationOverlay(
            outcome = dailyCelebrationOutcome,
            onDismiss = viewModel::dismissDailyCelebration
        )
    }
}

@Composable
private fun HomeTrendingSkeletonRow() {
    val shimmer = rememberVdaaShimmerBrush()
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.testTag("home_trending_skeleton")
    ) {
        items(2) {
            VdaaStudioCard(modifier = Modifier.width(236.dp)) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    VdaaShimmerBox(
                        brush = shimmer,
                        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(84.dp)
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 11.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        VdaaShimmerBox(
                            brush = shimmer,
                            modifier = Modifier
                                .fillMaxWidth(0.72f)
                                .height(14.dp)
                        )
                        VdaaShimmerBox(
                            brush = shimmer,
                            modifier = Modifier
                                .fillMaxWidth(0.45f)
                                .height(11.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeLivePulseCard(
    profile: UserProfile?,
    onlineFriendsCount: Int,
    totalFriendsCount: Int,
    liveRoomsCount: Int,
    totalLiveListeners: Long,
    unreadInboxCount: Int,
    isDark: Boolean,
    onOpenFriends: () -> Unit,
    onOpenRooms: () -> Unit,
    onOpenProfile: () -> Unit
) {
    val level = profile?.level ?: 1L
    val streak = profile?.dailyStreak ?: 0L
    val xpPair = remember(profile?.totalXp) {
        VdaaProgression.xpIntoCurrentLevel(profile?.totalXp ?: 0L)
    }
    val xpProgress = if (xpPair.second > 0L) {
        (xpPair.first.toFloat() / xpPair.second.toFloat()).coerceIn(0f, 1f)
    } else {
        1f
    }

    val containerBg = if (isDark) Color(0xFF3D3D3D) else VdaaSurface
    val gradientStops = if (isDark) {
        listOf(
            Color(0xFF333333).copy(alpha = 0.90f),
            Color(0xFF3D3D3D).copy(alpha = 0.94f)
        )
    } else {
        listOf(
            VdaaSurface.copy(alpha = 0.94f),
            VdaaSurfaceElevated.copy(alpha = 0.90f)
        )
    }
    val wellBg = if (isDark) Color.White.copy(alpha = 0.06f) else VdaaSurfaceElevated.copy(alpha = 0.88f)
    val primaryInk = if (isDark) Color.White else VdaaTextPrimary
    val secondaryInk = if (isDark) Color.White.copy(alpha = 0.72f) else VdaaTextSecondary
    val trackBg = if (isDark) Color.White.copy(alpha = 0.14f) else VdaaOutline.copy(alpha = 0.35f)

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = containerBg),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isDark) 0.dp else 3.dp),
        border = BorderStroke(0.75.dp, if (isDark) VdaaTeal.copy(alpha = 0.35f) else VdaaOutline.copy(alpha = 0.72f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_live_pulse_card")
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Image(
                painter = painterResource(id = R.drawable.img_vdaa_hero_banner),
                contentDescription = stringResource(id = R.string.cd_hero_banner),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .matchParentSize()
                    .clip(RoundedCornerShape(22.dp)),
                alpha = if (isDark) 0.24f else 0.08f
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(colors = gradientStops))
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    VdaaLiveBadge("VOKTALK LIVE PULSE", VdaaTeal)
                    Surface(
                        color = wellBg,
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(0.75.dp, VdaaGold.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable(onClick = onOpenProfile)
                            .testTag("home_pulse_streak_pill")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WorkspacePremium,
                                contentDescription = "Daily streak",
                                tint = VdaaGold,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = if (streak > 0L) "${streak}d Streak" else "Lv.$level",
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                color = VdaaGold,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PulseMetricChip(
                        value = if (totalFriendsCount > 0) "$onlineFriendsCount" else "0",
                        label = "Friends Online",
                        accent = VdaaGreen,
                        icon = Icons.Rounded.People,
                        isDark = isDark,
                        onClick = onOpenFriends,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_metric_friends")
                    )
                    PulseMetricChip(
                        value = "$totalLiveListeners",
                        label = "$liveRoomsCount Live Rooms",
                        accent = VdaaTeal,
                        icon = Icons.Rounded.GraphicEq,
                        isDark = isDark,
                        onClick = onOpenRooms,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_metric_rooms")
                    )
                    PulseMetricChip(
                        value = "$unreadInboxCount",
                        label = "Inbox Alerts",
                        accent = if (unreadInboxCount > 0) VdaaAccent else VdaaGold,
                        icon = Icons.Rounded.ChatBubble,
                        isDark = isDark,
                        onClick = onOpenFriends,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_metric_inbox")
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onOpenProfile)
                        .background(wellBg)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Level $level Progress",
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            color = primaryInk,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "${xpPair.first} / ${xpPair.second} XP to Lv.${level + 1}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = VdaaGold,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    LinearProgressIndicator(
                        progress = { xpProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = VdaaTeal,
                        trackColor = trackBg,
                        strokeCap = StrokeCap.Round
                    )
                }
            }
        }
    }
}

@Composable
private fun PulseMetricChip(
    value: String,
    label: String,
    accent: Color,
    icon: ImageVector,
    isDark: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = if (isDark) Color.White.copy(alpha = 0.06f) else VdaaSurfaceElevated.copy(alpha = 0.90f),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(0.75.dp, accent.copy(alpha = if (isDark) 0.30f else 0.40f)),
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = accent,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                    color = if (isDark) Color.White else VdaaTextPrimary,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (isDark) Color.White.copy(alpha = 0.72f) else VdaaTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun HomeFriendQuickCard(
    friend: HomeFriendPreview,
    isDark: Boolean,
    onCall: () -> Unit,
    onChat: () -> Unit
) {
    Surface(
        color = VdaaSurface,
        shape = RoundedCornerShape(20.dp),
        shadowElevation = if (isDark) 0.dp else 2.dp,
        border = BorderStroke(
            0.75.dp,
            if (friend.isOnline) VdaaGreen.copy(alpha = 0.45f) else VdaaOutline.copy(alpha = if (isDark) 0.50f else 0.72f)
        ),
        modifier = Modifier
            .width(148.dp)
            .testTag("home_friend_card_${friend.userId}")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(contentAlignment = Alignment.BottomEnd) {
                AvatarBubble(
                    name = friend.displayName,
                    colorSeed = friend.avatarColorSeed,
                    size = 46.dp,
                    isPremium = friend.isPremium
                )
                Box(
                    modifier = Modifier
                        .size(13.dp)
                        .clip(CircleShape)
                        .background(if (friend.isOnline) VdaaGreen else VdaaTextMuted)
                        .border(2.dp, VdaaSurface, CircleShape)
                )
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Text(
                    text = friend.displayName,
                    style = MaterialTheme.typography.labelLarge,
                    color = VdaaTextPrimary,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (friend.isOnline) "Online now" else "Offline",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (friend.isOnline) VdaaGreen else VdaaTextMuted,
                    maxLines = 1
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    color = VdaaTeal.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(0.75.dp, VdaaTeal.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .weight(1f)
                        .height(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onCall)
                        .testTag("home_friend_call_${friend.userId}")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.PhoneInTalk,
                            contentDescription = "Call ${friend.displayName}",
                            tint = VdaaTeal,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
                Surface(
                    color = VdaaSurfaceElevated,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(0.75.dp, VdaaOutline.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .weight(1f)
                        .height(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onChat)
                        .testTag("home_friend_chat_${friend.userId}")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.ChatBubble,
                            contentDescription = "Chat with ${friend.displayName}",
                            tint = VdaaTextPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeShortcutTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accentColor: Color,
    isDark: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = VdaaSurface,
        shape = RoundedCornerShape(20.dp),
        shadowElevation = if (isDark) 0.dp else 2.dp,
        border = BorderStroke(0.75.dp, accentColor.copy(alpha = if (isDark) 0.30f else 0.40f)),
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                color = accentColor.copy(alpha = 0.14f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = accentColor,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    color = VdaaTextPrimary,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = VdaaTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun HomeTrendingSpotlightCard(
    room: VoiceRoom,
    isDark: Boolean,
    onClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = VdaaSurface),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isDark) 0.dp else 2.dp),
        border = BorderStroke(0.75.dp, VdaaOutline.copy(alpha = if (isDark) 0.50f else 0.72f)),
        modifier = Modifier
            .width(236.dp)
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .testTag("home_trending_room_${room.id}")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(84.dp)
            ) {
                RoomThemeThumbnail(
                    themeId = room.backgroundThemeId,
                    cornerRadius = 0.dp,
                    scrimAlpha = 0.34f,
                    modifier = Modifier.fillMaxSize()
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = Color(0xFF333333).copy(alpha = 0.78f),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Groups,
                                contentDescription = "Live listeners",
                                tint = VdaaTeal,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "${room.memberCount}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Surface(
                        color = Color(0xFF333333).copy(alpha = 0.78f),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = room.category.ifBlank { "Live" },
                            style = MaterialTheme.typography.labelSmall,
                            color = VdaaGold,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 11.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = room.title.ifBlank { "Live Audio Lounge" },
                    style = MaterialTheme.typography.titleSmall,
                    color = VdaaTextPrimary,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "by ${room.ownerUsername.ifBlank { "Host" }}",
                        style = MaterialTheme.typography.labelSmall,
                        color = VdaaTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Join",
                        style = MaterialTheme.typography.labelMedium,
                        color = VdaaTeal,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
internal fun BigBossRoomEntryDialog(
    room: VoiceRoom,
    onDismiss: () -> Unit,
    onEnterGhost: () -> Unit,
    onEnterGrand: () -> Unit,
    onEnterQuiet: () -> Unit = onEnterGrand
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = VdaaSurface,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Shield, contentDescription = null, tint = VdaaGold)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "BIG BOSS Room Entry",
                    color = VdaaGold,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "${room.title} (${room.roomCode})",
                    style = MaterialTheme.typography.titleMedium,
                    color = VdaaTextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Choose how to enter this room. No EXP, lock, or capacity restrictions apply to BIG BOSS.",
                    style = MaterialTheme.typography.bodySmall,
                    color = VdaaTextSecondary
                )
                Button(
                    onClick = onEnterGhost,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("big_boss_enter_ghost_btn"),
                    colors = ButtonDefaults.buttonColors(containerColor = VdaaTeal, contentColor = VdaaMidnightDeep)
                ) {
                    Icon(Icons.Rounded.VisibilityOff, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Silent Ghost Entry",
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Button(
                    onClick = onEnterGrand,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("big_boss_enter_grand_btn"),
                    colors = ButtonDefaults.buttonColors(containerColor = VdaaGold, contentColor = VdaaMidnightDeep)
                ) {
                    Icon(Icons.Rounded.RecordVoiceOver, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Grand Entry",
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                OutlinedButton(
                    onClick = onEnterQuiet,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("big_boss_enter_normal_btn")
                ) {
                    Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Enter Visibly (Quiet)",
                        color = VdaaTextPrimary,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = VdaaTextSecondary, maxLines = 1, softWrap = false)
            }
        }
    )
}

@Composable
internal fun JoinByCodeDialog(
    isBusy: Boolean = false,
    isSafetyAdmin: Boolean = false,
    onDismiss: () -> Unit,
    onJoin: (code: String, stealth: Boolean) -> Unit
) {
    var code by remember { mutableStateOf("") }
    var stealthEntry by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = VdaaSurface,
        title = {
            Text(
                text = "Join by Room Code",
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
                    "Enter a Room Code (e.g. VD883921) or Private Invite (e.g. VDINV482910).",
                    style = MaterialTheme.typography.bodyMedium,
                    color = VdaaTextSecondary
                )
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it.uppercase().take(16) },
                    label = { Text("Room / Invite Code") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("room_code_input")
                )
                if (isSafetyAdmin) {
                    FilterChip(
                        selected = stealthEntry,
                        onClick = { stealthEntry = !stealthEntry },
                        label = {
                            Text(
                                text = "Silent Ghost Entry",
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onJoin(code, stealthEntry) },
                enabled = !isBusy && code.trim().length >= 4,
                colors = ButtonDefaults.buttonColors(containerColor = VdaaAccent, contentColor = Color.White),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                modifier = Modifier.testTag("confirm_join_code_button")
            ) {
                Text("Join Room", maxLines = 1, softWrap = false)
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
internal fun CreateRoomDialog(
    userLevel: Long,
    minLevelRequired: Long = VdaaProgression.ROOM_CREATION_MIN_LEVEL,
    isSafetyAdmin: Boolean = false,
    isNormalFeatureUnlocked: Boolean = false,
    isBusy: Boolean = false,
    onDismiss: () -> Unit,
    onGoToProfile: (() -> Unit)? = null,
    onCreate: (String, String, String, String, String) -> Unit
) {
    val unlocked = VdaaProgression.canCreateVoiceRoom(
        userLevel = userLevel,
        minLevelRequired = minLevelRequired,
        isSafetyAdmin = isSafetyAdmin,
        hasAllNormalUserFeatures = isNormalFeatureUnlocked
    )

    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("Chill") }
    var visibility by remember { mutableStateOf("public") }
    var selectedThemeId by remember { mutableStateOf(RoomThemeCatalog.DEFAULT_THEME_ID) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = VdaaSurface,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (unlocked) Icons.Rounded.WorkspacePremium else Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = if (unlocked) VdaaGold else VdaaAccent
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = when {
                        isSafetyAdmin -> "Create Voice Room (BIG BOSS)"
                        unlocked -> "Create Voice Room"
                        else -> "Level $minLevelRequired Required"
                    },
                    color = VdaaTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        text = {
            if (!unlocked) {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Per platform rules, creating a 50-member / 10-speaker room unlocks at Level $minLevelRequired.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = VdaaTextSecondary
                    )
                    Text(
                        text = "Current Level: $userLevel / $minLevelRequired",
                        style = MaterialTheme.typography.labelLarge,
                        color = VdaaGold
                    )
                    LinearProgressIndicator(
                        progress = { (userLevel.toFloat() / minLevelRequired.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(50)),
                        color = VdaaGold,
                        trackColor = VdaaSurfaceElevated
                    )
                    Text(
                        text = "Complete voice calls or claim XP milestones in your Profile tab to unlock room hosting.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = VdaaTextMuted
                    )
                }
            } else {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it.take(80) },
                        label = { Text("Room Title") },
                        placeholder = { Text("e.g. Night Talks & Indie Beats") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("create_room_title_input")
                    )
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it.take(300) },
                        label = { Text("Topic / Description") },
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Category", style = MaterialTheme.typography.labelLarge, color = VdaaTextSecondary)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(VdaaCatalog.roomCategories.filter { it != "All" }) { cat ->
                            FilterChip(
                                selected = selectedCategory == cat,
                                onClick = { selectedCategory = cat },
                                label = {
                                    Text(
                                        text = cat,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = visibility == "public",
                            onClick = { visibility = "public" },
                            label = { Text("Public", maxLines = 1, softWrap = false) }
                        )
                        FilterChip(
                            selected = visibility == "private",
                            onClick = { visibility = "private" },
                            label = { Text("Private", maxLines = 1, softWrap = false) }
                        )
                    }
                    RoomThemePickerRow(
                        selectedThemeId = selectedThemeId,
                        onSelectTheme = { selectedThemeId = it.id }
                    )
                }
            }
        },
        confirmButton = {
            if (unlocked) {
                Button(
                    onClick = { onCreate(title, description, selectedCategory, visibility, selectedThemeId) },
                    enabled = !isBusy && title.trim().length >= 3,
                    colors = ButtonDefaults.buttonColors(containerColor = VdaaAccent, contentColor = Color.White),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("confirm_create_room_button")
                ) {
                    Text("Open Room", maxLines = 1, softWrap = false)
                }
            } else if (onGoToProfile != null) {
                Button(
                    onClick = onGoToProfile,
                    colors = ButtonDefaults.buttonColors(containerColor = VdaaGold, contentColor = VdaaMidnightDeep),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("go_to_profile_xp_button")
                ) {
                    Text(
                        text = "Earn XP",
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = VdaaTextSecondary, maxLines = 1, softWrap = false)
            }
        }
    )
}

@Composable
private fun HomeUpcomingRemindersStrip(
    reminders: List<ScheduledRoomReminder>,
    onJoinRoom: (ScheduledRoomReminder) -> Unit,
    onCancelReminder: (ScheduledRoomReminder) -> Unit
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_upcoming_reminders_strip")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Alarm,
                    contentDescription = "Upcoming room reminders",
                    tint = VdaaGold,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Upcoming Room Reminders",
                    style = MaterialTheme.typography.titleMedium,
                    color = VdaaTextPrimary,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Surface(
                    color = VdaaGold.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(0.75.dp, VdaaGold.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = "${reminders.size} set",
                        style = MaterialTheme.typography.labelSmall,
                        color = VdaaGold,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
        }

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(end = 4.dp)
        ) {
            items(items = reminders, key = { it.roomId }) { reminder ->
                val countdownLabel = remember(reminder.triggerAtEpochMs) {
                    RoomReminderScheduler.formatReminderCountdown(reminder.triggerAtEpochMs)
                }
                Surface(
                    color = VdaaSurface,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(0.85.dp, VdaaGold.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .width(236.dp)
                        .testTag("home_reminder_card_${reminder.roomId}")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = VdaaGold.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Text(
                                    text = countdownLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VdaaGold,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                            IconButton(
                                onClick = { onCancelReminder(reminder) },
                                modifier = Modifier
                                    .size(36.dp)
                                    .testTag("home_reminder_cancel_${reminder.roomId}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Cancel reminder for ${reminder.roomTitle}",
                                    tint = VdaaTextSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = reminder.roomTitle.ifBlank { "Scheduled Voice Room" },
                                style = MaterialTheme.typography.titleSmall,
                                color = VdaaTextPrimary,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (reminder.roomCode.isNotBlank()) {
                                Text(
                                    text = "Room Code: ${reminder.roomCode}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VdaaTextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Button(
                            onClick = { onJoinRoom(reminder) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VdaaTeal,
                                contentColor = VdaaMidnightDeep
                            ),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(38.dp)
                                .testTag("home_reminder_join_${reminder.roomId}")
                        ) {
                            Text(
                                text = "Join Room",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LearnAndGrowHomeCard(onClick: () -> Unit) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = VdaaSurface),
        border = BorderStroke(1.dp, VdaaTeal.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("home_learn_and_grow_card")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        listOf(VdaaTeal.copy(alpha = 0.14f), VdaaGold.copy(alpha = 0.08f))
                    )
                )
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = VdaaTeal.copy(alpha = 0.18f),
                modifier = Modifier.size(46.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.School,
                        contentDescription = null,
                        tint = VdaaTeal,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Learn & Grow",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Daily 5 Words · Grammar · Intellectual · Sanatan Wisdom",
                    style = MaterialTheme.typography.bodySmall,
                    color = VdaaTextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = "Open Learn & Grow",
                tint = VdaaTeal
            )
        }
    }
}


