package com.example.ui.screens

import com.example.ui.components.VdaaTabOption
import androidx.compose.foundation.layout.heightIn
import com.example.ui.components.VdaaBottomSheet
import com.example.ui.components.VdaaChoiceChip
import com.example.ui.components.VdaaSegmentedTabs
import com.example.ui.components.vdaaFieldColors
import androidx.compose.material3.FilledTonalButton
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Weekend
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.firebase.UiState
import com.example.data.model.Friendship
import com.example.data.model.UserProfile
import com.example.data.model.VdaaCatalog
import com.example.data.model.VdaaProgression
import com.example.data.model.VoiceRoom
import com.example.data.notifications.RoomReminderScheduler
import com.example.data.notifications.ScheduledRoomReminder
import com.example.data.security.DeviceIntegrityGuard
import com.example.ui.components.AdMobAnchoredBanner
import com.example.ui.components.AdMobInFeedNativeCard
import com.example.ui.components.NotificationsDialog
import com.example.ui.components.PlatformAdFeed
import com.example.ui.components.RoomThemeCatalog
import com.example.ui.components.RoomThemePickerRow
import com.example.ui.components.VdaaEmptyStateCard
import com.example.ui.theme.VdaaAccent
import com.example.ui.theme.VdaaCorners
import com.example.ui.theme.VdaaError
import com.example.ui.theme.VdaaErrorContainer
import com.example.ui.theme.VdaaGold
import com.example.ui.theme.VdaaMidnight
import com.example.ui.theme.VdaaMidnightDeep
import com.example.ui.theme.VdaaOnAccent
import com.example.ui.theme.VdaaSurface
import com.example.ui.theme.VdaaSurfaceElevated
import com.example.ui.theme.VdaaTeal
import com.example.ui.theme.VdaaTextPrimary
import com.example.ui.theme.VdaaTextSecondary
import com.example.ui.viewmodel.HomeDiscoverViewModel
import kotlinx.coroutines.launch

@Composable
fun HomeDiscoverScreen(
    viewModel: HomeDiscoverViewModel,
    onEnterRoom: (roomId: String, stealth: Boolean) -> Unit,
    onNavigateToRooms: () -> Unit = {},
    onOpenSearch: () -> Unit = {},
    onStartRoom: () -> Unit = {},
    onNavigateToRandomCall: () -> Unit,
    onRoomTapped: (room: VoiceRoom, stealth: Boolean, jwtOnly: Boolean) -> Unit = { _, _, _ -> },
    onRoomCodeJoinFailed: (code: String) -> Unit = {},
    currentUserId: String = "",
    friendships: List<Friendship> = emptyList(),
    profilesByUid: Map<String, UserProfile> = emptyMap(),
    onNavigateToInbox: () -> Unit = {},
    onOpenFriendChat: (friendId: String, friendName: String) -> Unit = { _, _ -> },
    onOpenLearnAndGrow: () -> Unit = {},
    adsEnabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    val profileState by viewModel.myProfile.collectAsStateWithLifecycle()
    val roomsState by viewModel.liveRooms.collectAsStateWithLifecycle()
    val actionMessage by viewModel.actionMessage.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val platformSettings by viewModel.platformSettings.collectAsStateWithLifecycle()
    val activeAds by viewModel.activeAds.collectAsStateWithLifecycle()
    val notifications by viewModel.notifications.collectAsStateWithLifecycle()
    val unreadNotifications by viewModel.unreadNotificationCount.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val scheduledReminders by remember(context) {
        RoomReminderScheduler.observeReminders(context)
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    val snackbarHostState = remember { SnackbarHostState() }
    var showNotificationsDialog by remember { mutableStateOf(false) }
    var bigBossPendingRoom by remember { mutableStateOf<VoiceRoom?>(null) }

    LaunchedEffect(actionMessage) {
        actionMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessage()
        }
    }

    val currentProfile = (profileState as? UiState.Success)?.data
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

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = VdaaMidnight,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (adsEnabled) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(VdaaMidnight)
                        .padding(vertical = 8.dp)
                ) {
                    AdMobAnchoredBanner(adsEnabled = true)
                }
            }
        }
    ) { innerPadding ->
        HomeContent(
            roomsState = roomsState,
            friends = friendPreviews,
            profilesByUid = profilesByUid,
            unreadNotifications = unreadNotifications,
            isBusy = isBusy,
            onOpenSearch = onOpenSearch,
            onOpenNotifications = { showNotificationsDialog = true },
            onOpenAllRooms = onNavigateToRooms,
            onRoomSelected = { room ->
                if (viewModel.isSafetyAdmin) {
                    onRoomTapped(room, true, false)
                    bigBossPendingRoom = room
                } else {
                    onRoomTapped(room, false, false)
                    viewModel.joinRoom(room.id) { enteredId, stealth ->
                        onEnterRoom(enteredId, stealth)
                    }
                }
            },
            onStartRoom = onStartRoom,
            onRetryRooms = viewModel::retryRooms,
            onOpenFriendChat = { friend -> onOpenFriendChat(friend.userId, friend.displayName) },
            onSeeAllFriends = onNavigateToInbox,
            onMeetPeople = onNavigateToRandomCall,
            onOpenLearnAndGrow = onOpenLearnAndGrow,
            notices = if (currentProfile != null && (currentProfile.accountStatus != "active" || currentProfile.roomBanned)) {
                {
                    HomeAccountNotices(
                        profile = currentProfile,
                        showRoomBan = !viewModel.isSafetyAdmin && !DeviceIntegrityGuard.isEmulator()
                    )
                }
            } else {
                null
            },
            reminders = if (scheduledReminders.isNotEmpty()) {
                {
                    HomeUpcomingRemindersStrip(
                        reminders = scheduledReminders,
                        onJoinRoom = { reminder ->
                            viewModel.findLoadedRoom(reminder.roomId)?.let { onRoomTapped(it, false, false) }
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
            } else {
                null
            },
            ads = if (adsEnabled || activeAds.isNotEmpty()) {
                {
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        if (adsEnabled) {
                            AdMobInFeedNativeCard(adsEnabled = true, adSlotKey = 0)
                        }
                        if (activeAds.isNotEmpty()) {
                            PlatformAdFeed(ads = activeAds, placement = "home")
                        }
                    }
                }
            } else {
                null
            },
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        )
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
}

private const val HOME_MORE_ROOMS_LIMIT = 5

/** Home without its data sources. Optional blocks are null when there is nothing to show. */
@Composable
internal fun HomeContent(
    roomsState: UiState<List<VoiceRoom>>,
    friends: List<HomeFriendPreview>,
    profilesByUid: Map<String, UserProfile>,
    unreadNotifications: Int,
    isBusy: Boolean,
    onOpenSearch: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenAllRooms: () -> Unit,
    onRoomSelected: (VoiceRoom) -> Unit,
    onStartRoom: () -> Unit,
    onRetryRooms: () -> Unit,
    onOpenFriendChat: (HomeFriendPreview) -> Unit,
    onSeeAllFriends: () -> Unit,
    onMeetPeople: () -> Unit,
    onOpenLearnAndGrow: () -> Unit,
    modifier: Modifier = Modifier,
    notices: (@Composable () -> Unit)? = null,
    reminders: (@Composable () -> Unit)? = null,
    ads: (@Composable () -> Unit)? = null
) {
    val rooms = (roomsState as? UiState.Success)?.data.orEmpty()
    val featured = rooms.firstOrNull()
    val moreRooms = rooms.drop(1).take(HOME_MORE_ROOMS_LIMIT)

    val featuredSection: @Composable () -> Unit = {
        when {
            roomsState is UiState.Loading -> HomeRoomsSkeleton()
            roomsState is UiState.Error -> VdaaEmptyStateCard(
                icon = Icons.Rounded.CloudOff,
                title = "Rooms did not load",
                subtitle = roomsState.message,
                accentColor = VdaaError,
                actionLabel = "Try again",
                onAction = onRetryRooms,
                actionTestTag = "home_rooms_retry_btn"
            )
            featured == null -> VdaaEmptyStateCard(
                icon = Icons.Rounded.GraphicEq,
                title = "No one is talking yet",
                subtitle = "Start a room and invite your friends to join.",
                accentColor = VdaaAccent,
                actionLabel = "Start a room",
                onAction = onStartRoom,
                actionTestTag = "home_empty_start_btn"
            )
            else -> HomeFeaturedRoomCard(
                room = featured,
                faces = remember(featured, profilesByUid) { homeRoomFaces(featured, profilesByUid) },
                enabled = !isBusy,
                onJoin = { onRoomSelected(featured) }
            )
        }
    }
    val friendsSection: @Composable () -> Unit = {
        HomeFriendsSection(
            friends = friends,
            onOpenChat = onOpenFriendChat,
            onSeeAll = onSeeAllFriends,
            onMeetPeople = onMeetPeople
        )
    }
    val moreRoomsSection: @Composable () -> Unit = {
        Column {
            HomeSectionHeader(
                title = "More rooms",
                actionLabel = "All rooms",
                actionTestTag = "discover_view_all_rooms_btn",
                onAction = onOpenAllRooms
            )
            if (moreRooms.isEmpty()) {
                Text(
                    text = "Rooms your friends and others start will show up here.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = VdaaTextSecondary
                )
            }
            moreRooms.forEach { room ->
                HomeRoomRow(room = room, enabled = !isBusy, onClick = { onRoomSelected(room) })
            }
        }
    }

    BoxWithConstraints(modifier = modifier, contentAlignment = Alignment.TopCenter) {
        val isWide = maxWidth >= 720.dp
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 1040.dp)
                .testTag("home_hub_scroll"),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            item(key = "home_header") {
                HomeHeader(
                    unreadNotifications = unreadNotifications,
                    onOpenSearch = onOpenSearch,
                    onOpenNotifications = onOpenNotifications
                )
            }
            notices?.let { item(key = "home_notices") { it() } }
            if (isWide) {
                item(key = "home_wide_columns") {
                    Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                        Column(
                            modifier = Modifier.weight(0.56f),
                            verticalArrangement = Arrangement.spacedBy(20.dp)
                        ) {
                            featuredSection()
                            moreRoomsSection()
                        }
                        Column(
                            modifier = Modifier.weight(0.44f),
                            verticalArrangement = Arrangement.spacedBy(20.dp)
                        ) {
                            friendsSection()
                            reminders?.invoke()
                            LearnAndGrowHomeCard(onClick = onOpenLearnAndGrow)
                            ads?.invoke()
                        }
                    }
                }
            } else {
                item(key = "home_featured") { featuredSection() }
                item(key = "home_friends") { friendsSection() }
                reminders?.let { item(key = "home_upcoming_reminders") { it() } }
                item(key = "home_more_rooms") { moreRoomsSection() }
                item(key = "home_learn_and_grow") { LearnAndGrowHomeCard(onClick = onOpenLearnAndGrow) }
                ads?.let { item(key = "home_ads") { it() } }
            }
        }
    }
}

@Composable
private fun HomeAccountNotices(profile: UserProfile?, showRoomBan: Boolean) {
    if (profile == null) return
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (profile.accountStatus != "active") {
            val isSuspended = profile.accountStatus == "suspended"
            HomeNotice(
                text = if (isSuspended) {
                    "Account suspended by Safety Admin. Voice rooms & random calling are paused."
                } else {
                    "Account restricted: you can listen in rooms while hosting & speaking are paused."
                },
                container = if (isSuspended) VdaaErrorContainer else VdaaGold.copy(alpha = 0.14f),
                content = if (isSuspended) VdaaError else VdaaGold,
                testTag = "discover_account_status_banner"
            )
        }
        if (showRoomBan && profile.roomBanned) {
            HomeNotice(
                text = profile.roomBanReason.ifBlank {
                    "Room Access Restricted: This device exceeded the 3-account limit. Only the 3 oldest accounts on this device may create or join rooms."
                },
                container = VdaaErrorContainer,
                content = VdaaError,
                testTag = "discover_room_banned_banner"
            )
        }
    }
}

@Composable
private fun HomeNotice(text: String, container: Color, content: Color, testTag: String) {
    Surface(
        color = container,
        shape = VdaaCorners.large,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = content,
            modifier = Modifier.padding(14.dp)
        )
    }
}

/** Create-room dialog wired to the view model, shared by the Start button and the rooms page. */
@Composable
internal fun StartRoomDialog(
    viewModel: HomeDiscoverViewModel,
    onDismiss: () -> Unit,
    onGoToProfile: () -> Unit,
    onSubmitted: () -> Unit = {},
    onRoomCreated: (roomId: String) -> Unit
) {
    val profileState by viewModel.myProfile.collectAsStateWithLifecycle()
    val platformSettings by viewModel.platformSettings.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    CreateRoomDialog(
        userLevel = (profileState as? UiState.Success)?.data?.level ?: 1L,
        minLevelRequired = platformSettings.roomCreationMinLevel,
        isSafetyAdmin = viewModel.isSafetyAdmin,
        isNormalFeatureUnlocked = viewModel.hasAllNormalUserFeatures,
        isBusy = isBusy,
        onDismiss = onDismiss,
        onGoToProfile = {
            onDismiss()
            onGoToProfile()
        },
        onCreate = { title, description, category, visibility, themeId ->
            onDismiss()
            onSubmitted()
            viewModel.createRoom(title, description, category, visibility, themeId, onRoomCreated)
        }
    )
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
                        text = "Grand entry",
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                FilledTonalButton(
                    onClick = onEnterQuiet,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("big_boss_enter_normal_btn")
                ) {
                    Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Enter quietly",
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

    VdaaBottomSheet(onDismiss = onDismiss, testTag = "join_by_code_sheet") {
        Text("Join with a code", style = MaterialTheme.typography.titleLarge, color = VdaaTextPrimary)
        Text(
            "Type the room code or invite code you got from a friend.",
            style = MaterialTheme.typography.bodyMedium,
            color = VdaaTextSecondary
        )
        OutlinedTextField(
            value = code,
            onValueChange = { code = it.uppercase().take(16) },
            label = { Text("Code") },
            placeholder = { Text("VD883921") },
            singleLine = true,
            shape = VdaaCorners.medium,
            colors = vdaaFieldColors(),
            modifier = Modifier.fillMaxWidth().testTag("room_code_input")
        )
        if (isSafetyAdmin) {
            VdaaChoiceChip(
                label = "Join without being seen",
                selected = stealthEntry,
                onClick = { stealthEntry = !stealthEntry }
            )
        }
        SheetMainButton(
            text = "Join room",
            enabled = !isBusy && code.trim().length >= 4,
            onClick = { onJoin(code, stealthEntry) },
            testTag = "confirm_join_code_button"
        )
    }
}

@Composable
private fun SheetMainButton(text: String, enabled: Boolean = true, onClick: () -> Unit, testTag: String) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = VdaaCorners.pill,
        colors = ButtonDefaults.buttonColors(containerColor = VdaaAccent, contentColor = VdaaOnAccent),
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag(testTag)
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge)
    }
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

    VdaaBottomSheet(onDismiss = onDismiss, testTag = "create_room_sheet") {
        if (!unlocked) {
            Text("Rooms open at level $minLevelRequired", style = MaterialTheme.typography.titleLarge, color = VdaaTextPrimary)
            Text(
                text = "You are at level $userLevel. Join rooms, make calls and claim your daily rewards to level up.",
                style = MaterialTheme.typography.bodyMedium,
                color = VdaaTextSecondary
            )
            LinearProgressIndicator(
                progress = { (userLevel.toFloat() / minLevelRequired.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(8.dp).clip(VdaaCorners.pill),
                color = VdaaAccent,
                trackColor = VdaaSurfaceElevated
            )
            if (onGoToProfile != null) {
                SheetMainButton(text = "See my level", onClick = onGoToProfile, testTag = "go_to_profile_xp_button")
            }
        } else {
            Text("Start a room", style = MaterialTheme.typography.titleLarge, color = VdaaTextPrimary)
            OutlinedTextField(
                value = title,
                onValueChange = { title = it.take(80) },
                label = { Text("Room name") },
                placeholder = { Text("Night talks and indie songs") },
                singleLine = true,
                shape = VdaaCorners.medium,
                colors = vdaaFieldColors(),
                modifier = Modifier.fillMaxWidth().testTag("create_room_title_input")
            )
            OutlinedTextField(
                value = description,
                onValueChange = { description = it.take(300) },
                label = { Text("What will you talk about? (optional)") },
                maxLines = 2,
                shape = VdaaCorners.medium,
                colors = vdaaFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
            Text("Topic", style = MaterialTheme.typography.titleSmall, color = VdaaTextPrimary)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(VdaaCatalog.roomCategories.filter { it != "All" }) { cat ->
                    VdaaChoiceChip(label = cat, selected = selectedCategory == cat, onClick = { selectedCategory = cat })
                }
            }
            Text("Who can join", style = MaterialTheme.typography.titleSmall, color = VdaaTextPrimary)
            VdaaSegmentedTabs(
                options = listOf(VdaaTabOption("Everyone"), VdaaTabOption("Only with a code")),
                selectedIndex = if (visibility == "public") 0 else 1,
                onSelect = { visibility = if (it == 0) "public" else "private" },
                container = VdaaSurfaceElevated
            )
            RoomThemePickerRow(
                selectedThemeId = selectedThemeId,
                onSelectTheme = { selectedThemeId = it.id }
            )
            SheetMainButton(
                text = "Start room",
                enabled = !isBusy && title.trim().length >= 3,
                onClick = { onCreate(title, description, selectedCategory, visibility, selectedThemeId) },
                testTag = "confirm_create_room_button"
            )
        }
    }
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
                    text = "Your reminders",
                    style = MaterialTheme.typography.titleMedium,
                    color = VdaaTextPrimary,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Surface(
                    color = VdaaGold.copy(alpha = 0.16f),
                    shape = VdaaCorners.pill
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
                    shape = VdaaCorners.large,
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
                                shape = VdaaCorners.pill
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
                                text = reminder.roomTitle.ifBlank { "Voice room" },
                                style = MaterialTheme.typography.titleSmall,
                                color = VdaaTextPrimary,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (reminder.roomCode.isNotBlank()) {
                                Text(
                                    text = "Code ${reminder.roomCode}",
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
                                containerColor = VdaaAccent,
                                contentColor = VdaaOnAccent
                            ),
                            shape = VdaaCorners.medium,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                                .testTag("home_reminder_join_${reminder.roomId}")
                        ) {
                            Text(
                                text = "Join room",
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
    Surface(
        onClick = onClick,
        shape = VdaaCorners.large,
        color = VdaaSurface,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_learn_and_grow_card")
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.School,
                contentDescription = null,
                tint = VdaaGold,
                modifier = Modifier.size(26.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Learn and grow",
                    style = MaterialTheme.typography.titleMedium,
                    color = VdaaTextPrimary
                )
                Text(
                    text = "Five words a day, grammar and Sanatan wisdom",
                    style = MaterialTheme.typography.bodyMedium,
                    color = VdaaTextSecondary
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = null,
                tint = VdaaTextSecondary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
