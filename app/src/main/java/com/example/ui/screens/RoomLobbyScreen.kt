package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.firebase.UiState
import com.example.data.model.VdaaCatalog
import com.example.data.model.VdaaProgression
import com.example.data.model.VoiceRoom
import com.example.ui.components.RoomThemeCatalog
import com.example.ui.components.RoomThemeThumbnail
import com.example.ui.components.ThemeModeToggleButton
import com.example.ui.components.VdaaLiveBadge
import com.example.ui.components.VdaaStudioCard
import com.example.ui.theme.LocalVdaaDarkTheme
import com.example.ui.theme.VdaaAccent
import com.example.ui.theme.VdaaError
import com.example.ui.theme.VdaaErrorContainer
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
import com.example.ui.viewmodel.HomeDiscoverViewModel

enum class RoomLobbyFilter(val label: String, val testTag: String) {
    ALL("All Active", "lobby_filter_all"),
    OPEN_SEATS("Open Seats", "lobby_filter_open_seats"),
    PUBLIC("Public", "lobby_filter_public"),
    MY_ROOMS("My Rooms", "lobby_filter_my_rooms")
}

@Composable
fun RoomLobbyScreen(
    viewModel: HomeDiscoverViewModel,
    currentUserId: String,
    onEnterRoom: (roomId: String, stealth: Boolean) -> Unit,
    onNavigateToProfile: () -> Unit = {},
    onRoomTapped: (room: VoiceRoom, stealth: Boolean, jwtOnly: Boolean) -> Unit = { _, _, _ -> },
    onRoomCodeSubmitted: (code: String, stealth: Boolean) -> Unit = { _, _ -> },
    onRoomCodeJoinFailed: (code: String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val profileState by viewModel.myProfile.collectAsStateWithLifecycle()
    val roomsState by viewModel.filteredRooms.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val actionMessage by viewModel.actionMessage.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val platformSettings by viewModel.platformSettings.collectAsStateWithLifecycle()

    val currentProfile = (profileState as? UiState.Success)?.data
    val minLvl = platformSettings.roomCreationMinLevel
    val canCreateRoom = VdaaProgression.canCreateVoiceRoom(
        userLevel = currentProfile?.level ?: 1L,
        minLevelRequired = minLvl,
        isSafetyAdmin = viewModel.isSafetyAdmin,
        hasAllNormalUserFeatures = viewModel.hasAllNormalUserFeatures
    )

    var lobbyFilter by rememberSaveable { mutableStateOf(RoomLobbyFilter.ALL) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var showJoinCodeDialog by remember { mutableStateOf(false) }
    var bigBossPendingRoom by remember { mutableStateOf<VoiceRoom?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(actionMessage) {
        actionMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessage()
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = VdaaMidnight,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        RoomLobbyContent(
            roomsState = roomsState,
            currentUserId = currentUserId,
            searchQuery = searchQuery,
            selectedCategory = selectedCategory,
            lobbyFilter = lobbyFilter,
            canCreateRoom = canCreateRoom,
            userLevel = currentProfile?.level ?: 1L,
            minLevelRequired = minLvl,
            isBusy = isBusy,
            onSearchQueryChange = viewModel::updateSearchQuery,
            onSelectCategory = viewModel::selectCategory,
            onSelectLobbyFilter = { lobbyFilter = it },
            onResetFilters = {
                viewModel.updateSearchQuery("")
                viewModel.selectCategory("All")
                lobbyFilter = RoomLobbyFilter.ALL
            },
            onRetry = viewModel::retryRooms,
            onOpenCreateDialog = { showCreateDialog = true },
            onOpenJoinByCode = { showJoinCodeDialog = true },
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
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        )
    }

    if (showJoinCodeDialog) {
        JoinByCodeDialog(
            isBusy = isBusy,
            isSafetyAdmin = viewModel.isSafetyAdmin,
            onDismiss = { showJoinCodeDialog = false },
            onJoin = { code, stealth ->
                onRoomCodeSubmitted(code, stealth)
                viewModel.joinByCode(
                    code = code,
                    isStealthMode = stealth,
                    onFailure = { onRoomCodeJoinFailed(code) }
                ) { roomId, actualStealth ->
                    showJoinCodeDialog = false
                    onEnterRoom(roomId, actualStealth)
                }
            }
        )
    }

    bigBossPendingRoom?.let { pending ->
        BigBossRoomEntryDialog(
            room = pending,
            onDismiss = {
                onRoomCodeJoinFailed(pending.roomCode)
                bigBossPendingRoom = null
            },
            onEnterGhost = {
                bigBossPendingRoom = null
                onRoomTapped(pending, true, false)
                viewModel.joinRoom(pending.id, isStealthMode = true, playArrivalSound = false) { id, stealth ->
                    onEnterRoom(id, stealth)
                }
            },
            onEnterGrand = {
                bigBossPendingRoom = null
                onRoomTapped(pending, false, false)
                viewModel.joinRoom(
                    pending.id,
                    isStealthMode = false,
                    playArrivalSound = platformSettings.bigBossEntryVoiceEnabled
                ) { id, stealth ->
                    onEnterRoom(id, stealth)
                }
            },
            onEnterQuiet = {
                bigBossPendingRoom = null
                onRoomTapped(pending, false, false)
                viewModel.joinRoom(pending.id, isStealthMode = false, playArrivalSound = false) { id, stealth ->
                    onEnterRoom(id, stealth)
                }
            }
        )
    }

    if (showCreateDialog) {
        CreateRoomDialog(
            userLevel = currentProfile?.level ?: 1L,
            minLevelRequired = minLvl,
            isSafetyAdmin = viewModel.isSafetyAdmin,
            isNormalFeatureUnlocked = viewModel.hasAllNormalUserFeatures,
            isBusy = isBusy,
            onDismiss = { showCreateDialog = false },
            onGoToProfile = {
                showCreateDialog = false
                onNavigateToProfile()
            },
            onCreate = { title, desc, cat, vis, themeId ->
                viewModel.createRoom(title, desc, cat, vis, themeId) { roomId ->
                    showCreateDialog = false
                    onEnterRoom(roomId, false)
                }
            }
        )
    }
}

@Composable
fun RoomLobbyContent(
    roomsState: UiState<List<VoiceRoom>>,
    currentUserId: String,
    searchQuery: String,
    selectedCategory: String,
    lobbyFilter: RoomLobbyFilter,
    canCreateRoom: Boolean,
    userLevel: Long,
    minLevelRequired: Long,
    isBusy: Boolean,
    onSearchQueryChange: (String) -> Unit,
    onSelectCategory: (String) -> Unit,
    onSelectLobbyFilter: (RoomLobbyFilter) -> Unit,
    onResetFilters: () -> Unit,
    onRetry: () -> Unit,
    onOpenCreateDialog: () -> Unit,
    onOpenJoinByCode: () -> Unit,
    onRoomSelected: (VoiceRoom) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeRooms = remember(roomsState, lobbyFilter, currentUserId) {
        val all = (roomsState as? UiState.Success)?.data ?: emptyList()
        all.filter { room ->
            when (lobbyFilter) {
                RoomLobbyFilter.ALL -> true
                RoomLobbyFilter.OPEN_SEATS -> room.speakerCount < room.maxSpeakers.coerceAtLeast(10L)
                RoomLobbyFilter.PUBLIC -> room.visibility.equals("public", ignoreCase = true)
                RoomLobbyFilter.MY_ROOMS -> room.ownerId == currentUserId || currentUserId in room.adminUids || currentUserId in room.approvedMemberUids
            }
        }
    }

    val totalLiveCount = (roomsState as? UiState.Success)?.data?.size ?: 0
    val hasActiveFilters = searchQuery.isNotBlank() || selectedCategory != "All" || lobbyFilter != RoomLobbyFilter.ALL

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(VdaaMidnight),
        contentAlignment = Alignment.TopCenter
    ) {
        val useTwoColumns = maxWidth >= 720.dp
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 1040.dp)
                .testTag("room_lobby_screen_list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Clean Top Header (Zero text cutoffs on any width)
            item(key = "lobby_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Voice Rooms",
                                style = MaterialTheme.typography.headlineMedium,
                                color = VdaaTextPrimary,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                            Surface(
                                color = VdaaTeal.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(999.dp),
                                border = BorderStroke(1.dp, VdaaTeal.copy(alpha = 0.45f))
                            ) {
                                Text(
                                    text = "$totalLiveCount Live",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = VdaaTeal,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                        Text(
                            text = "10-seat live voice stages",
                            style = MaterialTheme.typography.bodySmall,
                            color = VdaaTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    ThemeModeToggleButton()
                }
            }

            // 2. Quick Actions Strip (Join by ID + Create Room)
            item(key = "lobby_actions") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onOpenJoinByCode,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(0.75.dp, VdaaOutline.copy(alpha = 0.60f)),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("lobby_join_code_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Key,
                            contentDescription = null,
                            tint = VdaaTeal,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Join by ID",
                            style = MaterialTheme.typography.labelLarge,
                            color = VdaaTextPrimary,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Button(
                        onClick = onOpenCreateDialog,
                        shape = RoundedCornerShape(16.dp),
                        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VdaaAccent,
                            contentColor = Color.White
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("lobby_create_room_btn")
                    ) {
                        Icon(
                            imageVector = if (canCreateRoom) Icons.Rounded.Add else Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (canCreateRoom) "Create Room" else "Lv.$minLevelRequired Host",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // 3. Search Bar
            item(key = "lobby_search") {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = {
                        Text(
                            text = "Search rooms, hosts, or Room ID...",
                            color = VdaaTextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = "Search voice rooms",
                            tint = VdaaTextMuted
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { onSearchQueryChange("") },
                                modifier = Modifier.testTag("lobby_clear_search_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Clear search",
                                    tint = VdaaTextSecondary
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = VdaaSurface,
                        unfocusedContainerColor = VdaaSurface,
                        focusedBorderColor = VdaaAccent,
                        unfocusedBorderColor = VdaaOutline.copy(alpha = 0.45f),
                        focusedTextColor = VdaaTextPrimary,
                        unfocusedTextColor = VdaaTextPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("lobby_search_input")
                )
            }

            // 4. Quick Filter Strip (All Active / Open Seats / Public / My Rooms)
            item(key = "lobby_quick_filters") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(RoomLobbyFilter.entries, key = { it.name }) { filter ->
                        val selected = lobbyFilter == filter
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectLobbyFilter(filter) },
                            shape = RoundedCornerShape(999.dp),
                            label = {
                                Text(
                                    text = filter.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = VdaaTeal,
                                selectedLabelColor = Color.White,
                                containerColor = VdaaSurface,
                                labelColor = VdaaTextSecondary
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = VdaaOutline.copy(alpha = 0.45f),
                                selectedBorderColor = Color.Transparent
                            ),
                            modifier = Modifier.testTag(filter.testTag)
                        )
                    }
                }
            }

            // 5. Category Chips
            item(key = "lobby_categories") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(VdaaCatalog.roomCategories, key = { it }) { cat ->
                        val selected = selectedCategory == cat
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectCategory(cat) },
                            shape = RoundedCornerShape(999.dp),
                            label = {
                                Text(
                                    text = cat,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = VdaaAccent,
                                selectedLabelColor = Color.White,
                                containerColor = VdaaSurface,
                                labelColor = VdaaTextSecondary
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = VdaaOutline.copy(alpha = 0.45f),
                                selectedBorderColor = Color.Transparent
                            ),
                            modifier = Modifier.testTag("lobby_cat_$cat")
                        )
                    }
                }
            }

            // 6. Four-State Room Directory (Loading Shimmer / Error / Empty / Populated 10-Seat Rooms)
            when (roomsState) {
                is UiState.Loading -> {
                    item(key = "lobby_loading_skeleton") {
                        RoomLobbySkeletonList()
                    }
                }

                is UiState.Error -> {
                    item(key = "lobby_error_card") {
                        RoomLobbyErrorCard(
                            message = roomsState.message,
                            onRetry = onRetry
                        )
                    }
                }

                is UiState.Success -> {
                    if (activeRooms.isEmpty()) {
                        item(key = "lobby_empty_card") {
                            RoomLobbyEmptyCard(
                                hasActiveFilters = hasActiveFilters,
                                canCreateRoom = canCreateRoom,
                                userLevel = userLevel,
                                minLevelRequired = minLevelRequired,
                                onResetFilters = onResetFilters,
                                onCreateRoom = onOpenCreateDialog
                            )
                        }
                    } else if (useTwoColumns) {
                        val rows = activeRooms.chunked(2)
                        items(rows, key = { row -> row.joinToString("_") { it.id } }) { rowRooms ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                rowRooms.forEach { room ->
                                    TenSeatLobbyRoomCard(
                                        room = room,
                                        isBusy = isBusy,
                                        onJoin = { onRoomSelected(room) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                if (rowRooms.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    } else {
                        items(activeRooms, key = { it.id }) { room ->
                            TenSeatLobbyRoomCard(
                                room = room,
                                isBusy = isBusy,
                                onJoin = { onRoomSelected(room) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TenSeatLobbyRoomCard(
    room: VoiceRoom,
    isBusy: Boolean = false,
    onJoin: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = RoomThemeCatalog.resolve(room.backgroundThemeId)
    val isDark = LocalVdaaDarkTheme.current
    val maxSeats = room.maxSpeakers.coerceAtLeast(10L).toInt().coerceAtMost(10)
    val filledSeats = room.speakerCount.toInt().coerceIn(0, maxSeats)
    val openSeats = (maxSeats - filledSeats).coerceAtLeast(0)
    val isLocked = room.status == "locked"
    val isPrivate = room.visibility.equals("private", ignoreCase = true)

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(enabled = !isBusy, onClick = onJoin)
            .testTag("lobby_room_card_${room.id}"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = VdaaSurface),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isDark) 0.dp else 2.dp),
        border = BorderStroke(
            0.75.dp,
            if (isLocked) VdaaGold.copy(alpha = 0.55f) else VdaaOutline.copy(alpha = if (isDark) 0.50f else 0.72f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Top Row: Theme Thumbnail + Room Details + Single-line Join CTA
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .border(1.dp, theme.accentColor.copy(alpha = 0.6f), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    RoomThemeThumbnail(
                        themeId = room.backgroundThemeId,
                        cornerRadius = 12.dp,
                        scrimAlpha = 0.3f,
                        modifier = Modifier.matchParentSize()
                    )
                    Icon(
                        imageVector = if (isLocked) Icons.Rounded.Lock else Icons.Rounded.GraphicEq,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        VdaaLiveBadge(
                            label = if (isLocked) "LOCKED" else "LIVE",
                            color = if (isLocked) VdaaGold else VdaaAccent
                        )
                        Surface(
                            color = VdaaSurfaceElevated,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = room.category,
                                style = MaterialTheme.typography.labelSmall,
                                color = theme.accentColor,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        if (isPrivate) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = "Private room",
                                tint = VdaaGold,
                                modifier = Modifier.size(13.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Public,
                                contentDescription = "Public room",
                                tint = VdaaTextMuted,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }

                    Text(
                        text = room.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = VdaaTextPrimary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Text(
                        text = "Host: ${room.ownerUsername.ifBlank { "Host" }} · ${room.roomCode}",
                        style = MaterialTheme.typography.labelSmall,
                        color = VdaaTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Button(
                    onClick = onJoin,
                    enabled = !isBusy,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VdaaAccent,
                        contentColor = Color.White
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier
                        .heightIn(min = 42.dp)
                        .testTag("lobby_join_btn_${room.id}")
                ) {
                    Text(
                        text = "Join",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            if (room.description.isNotBlank()) {
                Text(
                    text = room.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = VdaaTextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Visual 10-Seat Stage Occupancy Bar + Live Counts
            Surface(
                color = VdaaSurfaceElevated,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(0.75.dp, VdaaOutline.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Mic,
                                contentDescription = null,
                                tint = VdaaTeal,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "$filledSeats/$maxSeats seats · $openSeats open",
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = if (openSeats > 0) VdaaTeal else VdaaGold,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Groups,
                                contentDescription = null,
                                tint = VdaaTextSecondary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "${room.memberCount}/${room.maxMembers.coerceAtLeast(50L)}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = VdaaTextSecondary,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }

                    // 10-seat visual dots strip
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("lobby_seat_strip_${room.id}"),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        repeat(maxSeats) { seatIdx ->
                            val isFilled = seatIdx < filledSeats
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(
                                        if (isFilled) theme.accentColor else VdaaOutline.copy(alpha = 0.45f)
                                    )
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RoomLobbySkeletonList() {
    val transition = rememberInfiniteTransition(label = "lobby_skeleton")
    val alpha by transition.animateFloat(
        initialValue = 0.28f,
        targetValue = 0.62f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "lobby_shimmer"
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("room_lobby_loading_skeleton"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        repeat(4) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = VdaaSurface),
                border = BorderStroke(1.dp, VdaaOutline.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(VdaaSurfaceElevated.copy(alpha = alpha))
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.55f)
                                    .height(14.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(VdaaSurfaceElevated.copy(alpha = alpha))
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.85f)
                                    .height(16.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(VdaaSurfaceElevated.copy(alpha = alpha))
                            )
                        }
                        Box(
                            modifier = Modifier
                                .width(64.dp)
                                .height(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(VdaaSurfaceElevated.copy(alpha = alpha))
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(VdaaSurfaceElevated.copy(alpha = alpha))
                    )
                }
            }
        }
    }
}

@Composable
private fun RoomLobbyEmptyCard(
    hasActiveFilters: Boolean,
    canCreateRoom: Boolean,
    userLevel: Long,
    minLevelRequired: Long,
    onResetFilters: () -> Unit,
    onCreateRoom: () -> Unit
) {
    VdaaStudioCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("room_lobby_empty_state")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(VdaaTeal.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.GraphicEq,
                    contentDescription = null,
                    tint = VdaaTeal,
                    modifier = Modifier.size(28.dp)
                )
            }
            Text(
                text = if (hasActiveFilters) "No matching voice rooms" else "No active voice rooms yet",
                style = MaterialTheme.typography.titleLarge,
                color = VdaaTextPrimary,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Text(
                text = if (hasActiveFilters) {
                    "Try clearing your search or switching filters to browse all live 10-seat voice rooms."
                } else if (canCreateRoom) {
                    "Launch the first 10-seat voice stage and invite friends to join live audio."
                } else {
                    "Rooms appear here live as hosts go on air. Reach Level $minLevelRequired (currently Lv.$userLevel) to host your own stage."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = VdaaTextSecondary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(4.dp))
            if (hasActiveFilters) {
                OutlinedButton(
                    onClick = onResetFilters,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("lobby_reset_filters_btn")
                ) {
                    Text(
                        text = "Reset Filters",
                        color = VdaaTeal,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            } else {
                Button(
                    onClick = onCreateRoom,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VdaaAccent,
                        contentColor = Color.White
                    ),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("lobby_empty_create_btn")
                ) {
                    Text(
                        text = if (canCreateRoom) "Create Voice Room" else "Check Hosting Info",
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

@Composable
private fun RoomLobbyErrorCard(
    message: String,
    onRetry: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = VdaaErrorContainer.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, VdaaError.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("room_lobby_error_state")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.ErrorOutline,
                contentDescription = "Room lobby sync error",
                tint = VdaaError,
                modifier = Modifier.size(30.dp)
            )
            Text(
                text = "Could not load voice rooms",
                style = MaterialTheme.typography.titleMedium,
                color = VdaaTextPrimary,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = VdaaTextSecondary,
                textAlign = TextAlign.Center
            )
            Surface(
                color = VdaaSurfaceElevated,
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(0.75.dp, VdaaError.copy(alpha = 0.45f))
            ) {
                Text(
                    text = "ERR_ROOM_LOBBY",
                    style = MaterialTheme.typography.labelSmall,
                    color = VdaaError,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
            Button(
                onClick = onRetry,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = VdaaAccent,
                    contentColor = Color.White
                ),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("room_lobby_retry_btn")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Retry",
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}
