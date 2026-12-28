package com.example.ui.screens

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Leaderboard
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Policy
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.ads.AdManager
import com.example.data.auth.AuthManager
import com.example.data.firebase.UiState
import com.example.data.model.Friendship
import com.example.data.model.UserProfile
import com.example.data.model.VdaaProgression
import com.example.data.payments.PlayBillingLaunchResult
import com.example.data.payments.PlayBillingManager
import com.example.data.payments.PlayBillingSnapshot
import com.example.data.payments.StoreCategory
import com.example.data.payments.StoreItem
import com.example.data.payments.StoreOwnershipState
import com.example.data.payments.StoreOwnershipStore
import com.example.data.payments.VoktalkStoreCatalog
import com.example.ui.components.AvatarBubble
import com.example.ui.components.BigBossAdsStudioPanel
import com.example.ui.components.BigBossEntryVoicePanel
import com.example.ui.components.DailyMissionsDashboardDialog
import com.example.ui.components.DailyMissionsEntryCard
import com.example.ui.components.DailyRewardCelebrationOverlay
import com.example.ui.components.FollowersFollowingDialog
import com.example.ui.components.OwnedRoomsAnalyticsSection
import com.example.ui.components.ProfileStreakProgressCard
import com.example.ui.components.RoomOwnerAnalyticsDialog
import com.example.ui.components.SettingsGroup
import com.example.ui.components.SettingsRow
import com.example.ui.components.SettingsSwitchRow
import com.example.ui.components.ThemeModeToggleButton
import com.example.ui.components.UserProfileReportDialog
import com.example.ui.components.VdaaFeedSkeletonList
import com.example.ui.components.VdaaPrimaryButton
import com.example.ui.components.VdaaShimmerBox
import com.example.ui.components.VdaaStudioCard
import com.example.ui.components.VdaaTopBar
import com.example.ui.components.WalletAndVipStoreScreen
import com.example.ui.components.rememberVdaaShimmerBrush
import com.example.ui.components.vdaaFieldColors
import com.example.ui.components.windowInsetsTopAndSides
import com.example.ui.theme.AvatarPalette
import com.example.ui.theme.LocalVdaaDarkTheme
import com.example.ui.theme.VdaaAccent
import com.example.ui.theme.VdaaAccentContainer
import com.example.ui.theme.VdaaCorners
import com.example.ui.theme.VdaaError
import com.example.ui.theme.VdaaErrorContainer
import com.example.ui.theme.VdaaGold
import com.example.ui.theme.VdaaGoldContainer
import com.example.ui.theme.VdaaInk
import com.example.ui.theme.VdaaMidnight
import com.example.ui.theme.VdaaMidnightDeep
import com.example.ui.theme.VdaaOnAccent
import com.example.ui.theme.VdaaOutline
import com.example.ui.theme.VdaaSurface
import com.example.ui.theme.VdaaSurfaceElevated
import com.example.ui.theme.VdaaTeal
import com.example.ui.theme.VdaaTextMuted
import com.example.ui.theme.VdaaTextPrimary
import com.example.ui.theme.VdaaTextSecondary
import com.example.ui.viewmodel.ProfileAdminViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import java.io.File
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileAdminScreen(
    viewModel: ProfileAdminViewModel,
    onEnterRoomFromAdmin: (roomId: String, stealth: Boolean) -> Unit,
    onRoomTapped: (room: com.example.data.model.VoiceRoom, stealth: Boolean) -> Unit = { _, _ -> },
    onOpenLearnAndGrow: () -> Unit = {},
    adsEnabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val wallet by viewModel.walletState.collectAsStateWithLifecycle()
    val transactions by viewModel.transactionsState.collectAsStateWithLifecycle()
    val leaderboard by viewModel.leaderboardState.collectAsStateWithLifecycle()
    val managedUsers by viewModel.managedUsersForAdmin.collectAsStateWithLifecycle()
    val liveRooms by viewModel.liveRoomsForAdmin.collectAsStateWithLifecycle()
    val allAds by viewModel.allAdsForAdmin.collectAsStateWithLifecycle()
    val localCustomAudioName by viewModel.localCustomAudioName.collectAsStateWithLifecycle()
    val auditLogs by viewModel.auditLogs.collectAsStateWithLifecycle()
    val adminReports by viewModel.adminReports.collectAsStateWithLifecycle()
    val platformSettings by viewModel.platformSettings.collectAsStateWithLifecycle()
    val friendshipsCount by viewModel.friendshipsCount.collectAsStateWithLifecycle()
    val allFriendships by viewModel.allFriendships.collectAsStateWithLifecycle()
    val followersCount by viewModel.followersCount.collectAsStateWithLifecycle()
    val followingCount by viewModel.followingCount.collectAsStateWithLifecycle()
    val completedCallsCount by viewModel.completedCallsCount.collectAsStateWithLifecycle()
    val isClaimingDailyExp by viewModel.isClaimingDailyExp.collectAsStateWithLifecycle()
    val dailyCelebrationOutcome by viewModel.dailyCelebrationOutcome.collectAsStateWithLifecycle()
    val dailyMissionsState by viewModel.dailyMissionsState.collectAsStateWithLifecycle()
    val claimingMissionId by viewModel.claimingMissionId.collectAsStateWithLifecycle()
    val missionClaimFeedback by viewModel.missionClaimFeedback.collectAsStateWithLifecycle()
    val ownedRoomsState by viewModel.ownedRoomsState.collectAsStateWithLifecycle()
    val callAudioPrefs by viewModel.callAudioPrefs.collectAsStateWithLifecycle()
    val feedback by viewModel.feedback.collectAsStateWithLifecycle()
    val isDeletingAccount by viewModel.isDeletingAccount.collectAsStateWithLifecycle()
    val deleteAccountError by viewModel.deleteAccountError.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showEditDialog by remember { mutableStateOf(false) }
    var showDailyMissionsDialog by remember { mutableStateOf(false) }
    var inspectedOwnedRoomId by remember { mutableStateOf<String?>(null) }
    var announceRoomId by remember { mutableStateOf<String?>(null) }
    var showGlobalAnnounceDialog by remember { mutableStateOf(false) }
    var inspectedLeaderboardUser by remember { mutableStateOf<UserProfile?>(null) }
    var openedConnection by remember { mutableStateOf<Pair<String, String>?>(null) }
    var showAllLeaderboard by remember { mutableStateOf(false) }
    var showWalletHistory by remember { mutableStateOf(false) }
    var showPrivacyPolicyDialog by remember { mutableStateOf(false) }
    var showTermsDialog by remember { mutableStateOf(false) }
    var showLicensesDialog by remember { mutableStateOf(false) }
    var showDeleteAccountDialog by remember { mutableStateOf(false) }
    var followersDialogInitialTab by remember { mutableStateOf<Int?>(null) }
    var showWalletStore by remember { mutableStateOf(false) }
    var walletStoreInitialCategory by remember { mutableStateOf(StoreCategory.COINS) }
    var storeStatusBanner by remember { mutableStateOf<String?>(null) }
    val storeOwnershipStore = remember(context, viewModel.currentUserId) {
        StoreOwnershipStore(context, viewModel.currentUserId)
    }
    val storeOwnership by storeOwnershipStore.ownershipFlow.collectAsStateWithLifecycle(
        initialValue = StoreOwnershipState()
    )
    val profilePhotoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch(kotlinx.coroutines.Dispatchers.IO) {
                try {
                    val dir = File(context.filesDir, "avatars").apply { mkdirs() }
                    val target = File(dir, "dp_${viewModel.currentUserId.ifBlank { "me" }}.jpg")
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        target.outputStream().use { output -> input.copyTo(output) }
                    }
                    storeOwnershipStore.saveProfilePhotoPath(target.absolutePath)
                } catch (_: Exception) {
                }
            }
        }
    }
    val playBillingManager = remember(context, viewModel.currentUserId) {
        PlayBillingManager(
            context = context,
            onPurchaseCompleted = { item, orderRef, purchaseToken ->
                scope.launch {
                    val isNew = storeOwnershipStore.recordPurchaseIfNew(item, purchaseToken)
                    if (isNew) {
                        if (item.coinsGranted > 0L) {
                            viewModel.topUpCoins(item.coinsGranted, "${item.title} ($orderRef)")
                        }
                        if (item.vipTierGranted != null) {
                            viewModel.togglePremium(true)
                        }
                        storeStatusBanner = "Purchase complete! ${item.title} unlocked."
                    } else if (
                        item.vipTierGranted != null &&
                        (viewModel.profileState.value as? UiState.Success)?.data?.premiumMember != true
                    ) {
                        viewModel.togglePremium(true)
                    }
                }
            },
            onBillingMessage = { msg ->
                storeStatusBanner = msg
            }
        )
    }
    val playBillingState by playBillingManager.state.collectAsStateWithLifecycle(
        initialValue = PlayBillingSnapshot()
    )
    DisposableEffect(playBillingManager) {
        onDispose { playBillingManager.endConnection() }
    }
    LaunchedEffect(showWalletStore) {
        if (showWalletStore) {
            playBillingManager.connectAndSync()
        }
    }

    LaunchedEffect(feedback, followersDialogInitialTab) {
        if (followersDialogInitialTab == null) {
            feedback?.let {
                snackbarHostState.showSnackbar(it)
                viewModel.clearFeedback()
            }
        }
    }

    val profile = (profileState as? UiState.Success)?.data

    Box(modifier = modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = VdaaMidnight,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        if (profileState is UiState.Loading) {
            ProfileSkeletonState(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            )
            return@Scaffold
        }

        val isDark = LocalVdaaDarkTheme.current

        val topHeader: @Composable () -> Unit = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Profile",
                    style = MaterialTheme.typography.headlineMedium,
                    color = VdaaTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                ThemeModeToggleButton()
            }
        }

        fun LazyListScope.addIdentityAndProgressItems() {
            if (profile == null) {
                item(key = "profile_unavailable") {
                    val errorMsg = (profileState as? UiState.Error)?.message
                        ?: "Your profile is still syncing."
                    VdaaStudioCard(
                        accentBorder = VdaaError.copy(alpha = 0.55f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_unavailable_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Profile unavailable",
                                style = MaterialTheme.typography.titleLarge,
                                color = VdaaTextPrimary
                            )
                            Text(
                                text = errorMsg,
                                style = MaterialTheme.typography.bodyMedium,
                                color = VdaaTextSecondary
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = { viewModel.retryBootstrapProfile() },
                                    colors = ButtonDefaults.buttonColors(containerColor = VdaaAccent, contentColor = VdaaOnAccent),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .testTag("retry_profile_bootstrap_btn")
                                ) {
                                    Text("Retry Setup", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                                }
                                OutlinedButton(
                                    onClick = { AuthManager.signOut(credentialManager, scope) },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("fallback_sign_out_btn")
                                ) {
                                    Text("Sign Out", color = VdaaTextSecondary, maxLines = 1, softWrap = false)
                                }
                            }
                        }
                    }
                }
            } else {
                item(key = "profile_identity_card") {
                    VdaaStudioCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            val frameColor = if (profile.premiumMember) VdaaGold else VdaaAccent
                            Box(
                                modifier = Modifier
                                    .size(104.dp)
                                    .clickable {
                                        profilePhotoPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    }
                                    .testTag("profile_dp_picker_btn"),
                                contentAlignment = Alignment.Center
                            ) {
                                val dpFile = remember(storeOwnership.profilePhotoPath) {
                                    storeOwnership.profilePhotoPath.takeIf { it.isNotBlank() }
                                        ?.let { File(it) }
                                        ?.takeIf { it.exists() }
                                }
                                if (dpFile != null) {
                                    AsyncImage(
                                        model = dpFile,
                                        contentDescription = "Profile photo",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(96.dp)
                                            .clip(CircleShape)
                                            .border(2.dp, frameColor, CircleShape)
                                    )
                                } else {
                                    AvatarBubble(
                                        name = profile.publicPersonaName,
                                        colorSeed = profile.avatarColorIndex.toInt(),
                                        size = 96.dp,
                                        isPremium = profile.premiumMember
                                    )
                                }
                                Surface(
                                    color = VdaaAccent,
                                    shape = CircleShape,
                                    modifier = Modifier
                                        .size(34.dp)
                                        .align(Alignment.BottomEnd)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.AddAPhoto,
                                            contentDescription = "Change profile photo",
                                            tint = VdaaOnAccent,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = profile.publicPersonaName,
                                style = MaterialTheme.typography.headlineSmall,
                                color = VdaaTextPrimary,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (profile.anonymousMode) "@${profile.username}, anonymous" else "@${profile.username}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = VdaaTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val equippedLabel = VoktalkStoreCatalog.badgeLabel(storeOwnership.equippedBadgeId)
                            if (equippedLabel.isNotBlank()) {
                                val isGold = VoktalkStoreCatalog.isGoldenBadge(storeOwnership.equippedBadgeId)
                                Surface(
                                    color = if (isGold) VdaaGoldContainer else VdaaAccentContainer,
                                    shape = VdaaCorners.pill,
                                    modifier = Modifier.padding(top = 8.dp)
                                ) {
                                    Text(
                                        text = equippedLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (isGold) VdaaGold else VdaaAccent,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            if (profile.bio.isNotBlank()) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = profile.bio,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = VdaaTextPrimary,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.height(14.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("profile_stats_row"),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                StatSummaryPill(
                                    label = "Followers",
                                    value = followersCount.toString(),
                                    accentColor = VdaaTextPrimary,
                                    onClick = { followersDialogInitialTab = 0 },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("profile_followers_pill")
                                )
                                StatSummaryPill(
                                    label = "Following",
                                    value = followingCount.toString(),
                                    accentColor = VdaaTextPrimary,
                                    onClick = { followersDialogInitialTab = 1 },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("profile_following_pill")
                                )
                                StatSummaryPill(
                                    label = "Calls",
                                    value = completedCallsCount.toString(),
                                    accentColor = VdaaTextPrimary,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("profile_calls_pill")
                                )
                            }
                            Spacer(modifier = Modifier.height(14.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                VdaaPrimaryButton(
                                    text = "Edit profile",
                                    onClick = { showEditDialog = true },
                                    modifier = Modifier.weight(1f),
                                    testTag = "profile_edit_action_btn"
                                )
                                VdaaPrimaryButton(
                                    text = "Wallet",
                                    onClick = {
                                        walletStoreInitialCategory = StoreCategory.COINS
                                        storeStatusBanner = null
                                        showWalletStore = true
                                    },
                                    tonal = true,
                                    modifier = Modifier.weight(1f),
                                    testTag = "profile_wallet_vip_btn"
                                )
                            }
                            if (profile.accountStatus != "active") {
                                Spacer(modifier = Modifier.height(10.dp))
                                val isSuspended = profile.accountStatus == "suspended"
                                Surface(
                                    color = if (isSuspended) VdaaErrorContainer else VdaaGold.copy(alpha = 0.16f),
                                    shape = VdaaCorners.medium,
                                    border = BorderStroke(0.75.dp, if (isSuspended) VdaaError else VdaaGold),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("account_status_banner")
                                ) {
                                    Text(
                                        text = if (isSuspended) {
                                            "Account Suspended by Safety Admin: rooms & random calls are disabled."
                                        } else {
                                            "Account Restricted by Safety Admin: listening is enabled; hosting & speaking are paused."
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (isSuspended) VdaaError else VdaaGold,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // 2. Unified Streak, Daily Login Claim & Level Progress Card
                item(key = "profile_streak_progress") {
                    ProfileStreakProgressCard(
                        profile = profile,
                        isSafetyAdmin = viewModel.isSafetyAdmin,
                        isNormalFeatureUnlocked = viewModel.hasAllNormalUserFeatures,
                        isClaimingDailyExp = isClaimingDailyExp,
                        onClaimDailyExp = if (viewModel.isSafetyAdmin) null else viewModel::claimDailyLoginReward
                    )
                }

                // 3. Daily Missions Dashboard
                item(key = "profile_daily_missions") {
                    DailyMissionsEntryCard(
                        missionsState = dailyMissionsState,
                        onOpenDashboard = { showDailyMissionsDialog = true },
                        onRetry = viewModel::retryDailyMissions
                    )
                }
            }
        }

        fun LazyListScope.addOwnedRoomsAndWalletItems() {
            if (profile != null) {
                // 3b. Room Owner Real-Time Statistics Dashboard
                item(key = "profile_owned_rooms_analytics") {
                    OwnedRoomsAnalyticsSection(
                        ownedRoomsState = ownedRoomsState,
                        userLevel = profile.level,
                        minLevelRequired = platformSettings.roomCreationMinLevel,
                        isSafetyAdmin = viewModel.isSafetyAdmin,
                        isFeatureUnlocked = viewModel.hasAllNormalUserFeatures,
                        onInspectRoom = { inspectedOwnedRoomId = it.id },
                        onRetry = viewModel::retryOwnedRooms
                    )
                }

                item(key = "profile_wallet_and_learning") {
                    SettingsGroup(title = "Wallet and learning") {
                        SettingsRow(
                            icon = Icons.Rounded.AccountBalanceWallet,
                            title = "Wallet and store",
                            subtitle = "Coins, VIP and badges",
                            iconTint = VdaaGold,
                            testTag = "topup_coins_btn",
                            onClick = {
                                walletStoreInitialCategory = StoreCategory.COINS
                                storeStatusBanner = null
                                showWalletStore = true
                            }
                        )
                        if (AdManager.canServeAds(adsEnabled)) {
                            SettingsRow(
                                icon = Icons.Rounded.PlayCircle,
                                title = "Watch an ad",
                                subtitle = "Get ${AdManager.REWARDED_AD_BONUS_COINS} bonus coins",
                                iconTint = VdaaGold,
                                testTag = "watch_rewarded_ad_btn",
                                onClick = {
                                    AdManager.showRewardedAd(
                                        activity = activity,
                                        adsEnabled = adsEnabled,
                                        onRewardEarned = { earnedCoins ->
                                            viewModel.awardRewardedAdCoins(earnedCoins)
                                        },
                                        onUnavailable = { message ->
                                            scope.launch { snackbarHostState.showSnackbar(message) }
                                        }
                                    )
                                }
                            )
                        }
                        SettingsRow(
                            icon = Icons.Rounded.School,
                            title = "Learn & Grow",
                            subtitle = "Daily words, grammar and tests",
                            testTag = "profile_open_learn_btn",
                            onClick = onOpenLearnAndGrow
                        )
                    }
                }

                item(key = "profile_call_privacy_settings") {
                    SettingsGroup(
                        title = "Privacy and calls",
                        modifier = Modifier.testTag("call_privacy_settings_card")
                    ) {
                        SettingsSwitchRow(
                            icon = Icons.Rounded.PersonAdd,
                            title = "Allow friend requests",
                            checked = profile.allowFriendRequests,
                            onCheckedChange = viewModel::toggleAllowFriendRequests,
                            testTag = "allow_friend_requests_switch"
                        )
                        SettingsSwitchRow(
                            icon = Icons.Rounded.DoNotDisturbOn,
                            title = "Do not disturb",
                            subtitle = "Friends' calls won't ring",
                            checked = profile.directCallDnd,
                            onCheckedChange = viewModel::toggleDirectCallDnd,
                            testTag = "profile_direct_call_dnd_switch"
                        )
                        SettingsSwitchRow(
                            icon = Icons.Rounded.VisibilityOff,
                            title = "Listen without being seen",
                            subtitle = "Until you take a seat or chat",
                            checked = callAudioPrefs.incognitoListenerEnabled,
                            onCheckedChange = viewModel::setIncognitoListenerEnabled,
                            testTag = "profile_incognito_listener_switch"
                        )
                        SettingsSwitchRow(
                            icon = Icons.Rounded.WorkspacePremium,
                            title = "Premium protection",
                            iconTint = VdaaGold,
                            checked = profile.premiumMember,
                            onCheckedChange = viewModel::togglePremium,
                            testTag = "premium_toggle_switch"
                        )
                    }
                }

                item(key = "profile_sound_settings") {
                    SettingsGroup(title = "Sound and notifications") {
                        SettingsSwitchRow(
                            icon = if (callAudioPrefs.notificationsEnabled) {
                                Icons.Rounded.NotificationsActive
                            } else {
                                Icons.Rounded.NotificationsOff
                            },
                            title = "Notifications",
                            checked = callAudioPrefs.notificationsEnabled,
                            onCheckedChange = viewModel::setNotificationsEnabled,
                            testTag = "profile_notifications_switch"
                        )
                        SettingsSwitchRow(
                            icon = if (callAudioPrefs.soundsEnabled) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff,
                            title = "App sounds",
                            checked = callAudioPrefs.soundsEnabled,
                            onCheckedChange = viewModel::setSoundsEnabled,
                            testTag = "profile_app_sound_switch"
                        )
                        SettingsSwitchRow(
                            icon = Icons.Rounded.PhoneInTalk,
                            title = "Calling sound",
                            checked = callAudioPrefs.callingSoundEnabled,
                            onCheckedChange = viewModel::setCallingSoundEnabled,
                            testTag = "profile_calling_sound_switch"
                        )
                        SettingsSwitchRow(
                            icon = Icons.Rounded.NotificationsActive,
                            title = "Incoming ringtone",
                            checked = callAudioPrefs.receivingToneEnabled,
                            onCheckedChange = viewModel::setReceivingToneEnabled,
                            testTag = "profile_receiving_tone_switch"
                        )
                        SettingsSwitchRow(
                            icon = Icons.Rounded.RecordVoiceOver,
                            title = "Voice boost",
                            subtitle = "Makes distant and quiet voices clearer",
                            checked = callAudioPrefs.farFieldVoiceBoostEnabled,
                            onCheckedChange = viewModel::setFarFieldVoiceBoostEnabled,
                            testTag = "profile_voice_boost_switch"
                        )
                        SettingsRow(
                            icon = Icons.Rounded.GraphicEq,
                            title = "Noise cancellation",
                            subtitle = "Reduces fan, AC and background noise",
                            trailing = {
                                Text(
                                    text = "Always on",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = VdaaTextSecondary,
                                    modifier = Modifier.testTag("profile_noise_cancellation_auto_badge")
                                )
                            }
                        )
                    }
                }
            }
        }

        fun LazyListScope.addAdminConsoleItem() {
            // 4. Visible Safety Admin ("Big Boss") Console
            if (viewModel.isSafetyAdmin) {
                item(key = "profile_admin_console") {
                    VdaaStudioCard(
                        accentBorder = VdaaAccent.copy(alpha = 0.72f),
                        containerColor = if (isDark) VdaaMidnightDeep else VdaaSurface,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Shield, contentDescription = null, tint = VdaaAccent)
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text("BIG BOSS Super Admin Console", style = MaterialTheme.typography.titleLarge, color = VdaaAccent)
                                    Text(
                                        text = "Exclusive Verified Super Admin Access",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = VdaaGold
                                    )
                                }
                            }
                            Text(
                                text = "Live rooms (${liveRooms.size}) · Open reports (${adminReports.count { it.status == "open" }}) · Audit entries (${auditLogs.size})",
                                style = MaterialTheme.typography.bodyMedium,
                                color = VdaaTextSecondary
                            )

                            Surface(
                                color = VdaaSurface,
                                shape = VdaaCorners.medium,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "Platform Settings · Room Hosting Min Level: L${platformSettings.roomCreationMinLevel}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = VdaaGold
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        listOf(1L, 15L, 30L).forEach { lvlPreset ->
                                            val isCurrent = platformSettings.roomCreationMinLevel == lvlPreset
                                            OutlinedButton(
                                                onClick = { viewModel.adminUpdateRoomMinLevel(lvlPreset) },
                                                border = BorderStroke(1.dp, if (isCurrent) VdaaAccent else VdaaOutline.copy(alpha = 0.4f)),
                                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("admin_min_level_$lvlPreset")
                                            ) {
                                                Text(
                                                    text = "Lvl $lvlPreset",
                                                    color = if (isCurrent) VdaaAccent else VdaaTextPrimary,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                    Surface(
                                        color = VdaaSurfaceElevated,
                                        shape = VdaaCorners.medium,
                                        border = BorderStroke(
                                            1.dp,
                                            if (platformSettings.roomLockEnabledForOwners) VdaaGold.copy(alpha = 0.6f) else VdaaOutline.copy(alpha = 0.35f)
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Lock,
                                                contentDescription = null,
                                                tint = if (platformSettings.roomLockEnabledForOwners) VdaaGold else VdaaTextMuted,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "Room Lock for All Owners",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = VdaaTextPrimary,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                                Text(
                                                    text = if (platformSettings.roomLockEnabledForOwners) {
                                                        "Enabled — all Room Owners can lock rooms"
                                                    } else {
                                                        "Disabled by default — turn ON to grant Room Lock to all Owners"
                                                    },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (platformSettings.roomLockEnabledForOwners) VdaaGold else VdaaTextSecondary
                                                )
                                            }
                                            Switch(
                                                checked = platformSettings.roomLockEnabledForOwners,
                                                onCheckedChange = viewModel::adminSetRoomLockEnabledForOwners,
                                                colors = SwitchDefaults.colors(
                                                    checkedThumbColor = VdaaMidnightDeep,
                                                    checkedTrackColor = VdaaGold
                                                ),
                                                modifier = Modifier.testTag("admin_room_lock_owners_switch")
                                            )
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            onClick = { showGlobalAnnounceDialog = true },
                                            colors = ButtonDefaults.buttonColors(containerColor = VdaaGold, contentColor = VdaaMidnightDeep),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                            modifier = Modifier
                                                .weight(1.2f)
                                                .testTag("admin_global_announce_btn")
                                        ) {
                                            Icon(Icons.Rounded.Campaign, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(5.dp))
                                            Text(
                                                text = "Broadcast All",
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        OutlinedButton(
                                            onClick = viewModel::adminEndAllAnnouncements,
                                            border = BorderStroke(1.dp, VdaaAccent),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                            modifier = Modifier
                                                .weight(0.8f)
                                                .testTag("admin_end_all_announce_btn")
                                        ) {
                                            Text(
                                                text = "End All",
                                                color = VdaaAccent,
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }

                            // BIG BOSS Entry Voice, Custom Audio Upload & Stealth Defaults
                            BigBossEntryVoicePanel(
                                settings = platformSettings,
                                localCustomAudioName = localCustomAudioName,
                                onUploadLocalAudio = viewModel::uploadLocalBigBossAudio,
                                onClearLocalAudio = viewModel::clearLocalBigBossAudio,
                                onTestSound = viewModel::testBigBossEntrySound,
                                onSaveSettings = viewModel::saveBigBossVoiceSettings
                            )

                            // BIG BOSS Platform Ads Studio (Banner / Video / In-Style)
                            BigBossAdsStudioPanel(
                                ads = allAds,
                                onCreateAd = viewModel::adminCreateAd,
                                onToggleActive = viewModel::adminToggleAdActive,
                                onDeleteAd = viewModel::adminDeleteAd
                            )

                            Text(
                                text = "Live Rooms Oversight (Public, Private & Locked)",
                                style = MaterialTheme.typography.labelLarge,
                                color = VdaaAccent
                            )
                            liveRooms.take(8).forEach { room ->
                                Surface(
                                    color = VdaaSurface,
                                    shape = VdaaCorners.medium,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "${room.title} (${room.roomCode})",
                                                    color = VdaaTextPrimary,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "${room.visibility.uppercase()} · ${room.status.uppercase()} · ${room.memberCount}/50 · ${room.approvedMemberUids.size} members",
                                                    color = VdaaTextSecondary,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            TextButton(
                                                onClick = {
                                                    onRoomTapped(room, true)
                                                    onEnterRoomFromAdmin(room.id, true)
                                                },
                                                modifier = Modifier.testTag("admin_ghost_enter_${room.id}")
                                            ) {
                                                Text("Ghost Enter", color = VdaaAccent, fontWeight = FontWeight.Bold)
                                            }
                                            TextButton(
                                                onClick = {
                                                    onRoomTapped(room, false)
                                                    viewModel.adminTriggerRoomArrival(room.id) {
                                                        onEnterRoomFromAdmin(room.id, false)
                                                    }
                                                },
                                                modifier = Modifier.testTag("admin_grand_enter_${room.id}")
                                            ) {
                                                Text("Grand Enter", color = VdaaGold, fontWeight = FontWeight.Bold)
                                            }
                                            TextButton(onClick = { viewModel.adminMuteAll(room.id) }) {
                                                Text("Mute All", color = VdaaGold)
                                            }
                                            if (room.announcementLocked) {
                                                TextButton(onClick = { viewModel.adminEndAnnouncement(room.id) }) {
                                                    Text("End Announce", color = VdaaGold)
                                                }
                                            } else {
                                                TextButton(onClick = { announceRoomId = room.id }) {
                                                    Text("Announce", color = VdaaGold)
                                                }
                                            }
                                            TextButton(
                                                onClick = { inspectedOwnedRoomId = room.id },
                                                modifier = Modifier.testTag("admin_room_stats_${room.id}")
                                            ) {
                                                Text("Stats", color = VdaaAccent)
                                            }
                                            TextButton(onClick = { viewModel.adminCloseRoom(room.id) }) {
                                                Text("Close", color = VdaaError)
                                            }
                                        }
                                    }
                                }
                            }

                            if (adminReports.any { it.status == "open" }) {
                                Text("Open Reports", style = MaterialTheme.typography.labelLarge, color = VdaaGold)
                                val usersById = remember(managedUsers) {
                                    managedUsers.associateBy { it.userId.ifBlank { it.id } }
                                }
                                adminReports.filter { it.status == "open" }.take(5).forEach { rep ->
                                    val targetProfile = usersById[rep.targetId]
                                    val targetName = targetProfile?.publicPersonaName ?: rep.targetId.take(8)
                                    Surface(color = VdaaSurface, shape = VdaaCorners.medium, modifier = Modifier.fillMaxWidth()) {
                                        Column(
                                            modifier = Modifier.padding(10.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "Target: $targetName (${targetProfile?.accountStatus ?: "unknown"})",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = VdaaGold
                                                )
                                                TextButton(onClick = { viewModel.adminResolveReport(rep.id) }) {
                                                    Text("Resolve", color = VdaaAccent)
                                                }
                                            }
                                            Text(rep.reason, color = VdaaTextPrimary, style = MaterialTheme.typography.bodyMedium)
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                TextButton(
                                                    onClick = {
                                                        viewModel.adminSetUserStatus(rep.targetId, targetName, "restricted", "Report: ${rep.reason}")
                                                    }
                                                ) {
                                                    Text("Restrict", color = VdaaGold)
                                                }
                                                TextButton(
                                                    onClick = {
                                                        viewModel.adminSetUserStatus(rep.targetId, targetName, "suspended", "Report: ${rep.reason}")
                                                    }
                                                ) {
                                                    Text("Suspend", color = VdaaError)
                                                }
                                                if (targetProfile != null && targetProfile.accountStatus != "active") {
                                                    TextButton(
                                                        onClick = {
                                                            viewModel.adminSetUserStatus(rep.targetId, targetName, "active", "Restored after review")
                                                        }
                                                    ) {
                                                        Text("Restore", color = VdaaAccent)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            val moderatableUsers = remember(managedUsers, profile) {
                                managedUsers.filter { it.userId != profile?.userId }.take(6)
                            }
                            if (moderatableUsers.isNotEmpty()) {
                                Text("User Account Moderation", style = MaterialTheme.typography.labelLarge, color = VdaaGold)
                                moderatableUsers.forEach { target ->
                                    Surface(color = VdaaSurface, shape = VdaaCorners.medium, modifier = Modifier.fillMaxWidth()) {
                                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "${target.publicPersonaName} (L${target.level})",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = VdaaTextPrimary
                                                )
                                                Text(
                                                    text = target.accountStatus.uppercase(),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = when (target.accountStatus) {
                                                        "suspended" -> VdaaError
                                                        "restricted" -> VdaaGold
                                                        else -> VdaaAccent
                                                    },
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                if (target.accountStatus != "restricted") {
                                                    TextButton(
                                                        onClick = {
                                                            viewModel.adminSetUserStatus(target.userId, target.publicPersonaName, "restricted")
                                                        }
                                                    ) {
                                                        Text("Restrict", color = VdaaGold)
                                                    }
                                                }
                                                if (target.accountStatus != "suspended") {
                                                    TextButton(
                                                        onClick = {
                                                            viewModel.adminSetUserStatus(target.userId, target.publicPersonaName, "suspended")
                                                        }
                                                    ) {
                                                        Text("Suspend", color = VdaaError)
                                                    }
                                                }
                                                if (target.accountStatus != "active") {
                                                    TextButton(
                                                        onClick = {
                                                            viewModel.adminSetUserStatus(target.userId, target.publicPersonaName, "active", "Restored by Safety Admin")
                                                        }
                                                    ) {
                                                        Text("Restore", color = VdaaAccent)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            if (auditLogs.isNotEmpty()) {
                                Text("Recent Audit Logs (Append-Only)", style = MaterialTheme.typography.labelLarge, color = VdaaTextMuted)
                                auditLogs.take(4).forEach { log ->
                                    Text(
                                        text = "• ${log.action} · ${log.reason}",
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

        fun LazyListScope.addLeaderboardItem() {
            // 5. Clean Grouped Top Voices Leaderboard
            if (leaderboard.isNotEmpty()) {
                item(key = "profile_top_voices_card") {
                    val visibleLeaders = if (showAllLeaderboard) leaderboard.take(8) else leaderboard.take(5)
                    VdaaStudioCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.Leaderboard, contentDescription = null, tint = VdaaGold, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Top Voices", style = MaterialTheme.typography.titleMedium, color = VdaaTextPrimary, fontWeight = FontWeight.SemiBold)
                                }
                                if (leaderboard.size > 5) {
                                    TextButton(
                                        onClick = { showAllLeaderboard = !showAllLeaderboard },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = if (showAllLeaderboard) "Less" else "All",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = VdaaAccent
                                        )
                                    }
                                }
                            }
                            visibleLeaders.forEachIndexed { index, speaker ->
                                val speakerUid = speaker.userId.ifBlank { speaker.id }
                                val isSelf = profile != null && speakerUid == profile.userId.ifBlank { profile.id }
                                if (index > 0) {
                                    HorizontalDivider(color = VdaaOutline.copy(alpha = 0.22f))
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(enabled = !isSelf) { inspectedLeaderboardUser = speaker }
                                        .padding(vertical = 4.dp)
                                        .testTag("leaderboard_user_$speakerUid"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                        AvatarBubble(
                                            name = speaker.publicPersonaName,
                                            colorSeed = speaker.avatarColorIndex.toInt(),
                                            size = 32.dp,
                                            isPremium = speaker.premiumMember
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text(
                                            text = speaker.publicPersonaName + if (isSelf) " (You)" else "",
                                            color = VdaaTextPrimary,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Lv.${speaker.level} · ${speaker.totalXp} XP",
                                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                        color = VdaaGold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        fun LazyListScope.addWalletHistoryAndLegalItems() {
            // 6. Collapsible Wallet History (keeps Profile tidy by default)
            if (transactions.isNotEmpty()) {
                item(key = "profile_wallet_history_card") {
                    VdaaStudioCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { showWalletHistory = !showWalletHistory }
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Wallet history (${transactions.size})",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = VdaaTextPrimary,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Icon(
                                    imageVector = if (showWalletHistory) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = if (showWalletHistory) "Collapse wallet history" else "Expand wallet history",
                                    tint = VdaaTextSecondary
                                )
                            }
                            AnimatedVisibility(visible = showWalletHistory) {
                                Column(
                                    modifier = Modifier.padding(top = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    transactions.take(6).forEachIndexed { idx, tx ->
                                        if (idx > 0) {
                                            HorizontalDivider(color = VdaaOutline.copy(alpha = 0.22f))
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = tx.description,
                                                color = VdaaTextSecondary,
                                                style = MaterialTheme.typography.bodySmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = if (tx.amount >= 0) "+${tx.amount}" else "${tx.amount}",
                                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                                color = if (tx.amount >= 0) VdaaTeal else VdaaTextPrimary,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Required by the Play Store.
            item(key = "profile_legal_compliance_card") {
                SettingsGroup(
                    title = "Legal and account",
                    modifier = Modifier.testTag("legal_privacy_account_card")
                ) {
                    SettingsRow(
                        icon = Icons.Rounded.Policy,
                        title = "Privacy policy",
                        testTag = "open_privacy_policy_btn",
                        onClick = { showPrivacyPolicyDialog = true }
                    )
                    SettingsRow(
                        icon = Icons.Rounded.Gavel,
                        title = "Terms and community guidelines",
                        testTag = "open_terms_guidelines_btn",
                        onClick = { showTermsDialog = true }
                    )
                    SettingsRow(
                        icon = Icons.Rounded.Description,
                        title = "Open source licenses",
                        testTag = "open_licenses_btn",
                        onClick = { showLicensesDialog = true }
                    )
                    SettingsRow(
                        icon = Icons.AutoMirrored.Rounded.Logout,
                        title = "Sign out",
                        testTag = "sign_out_btn",
                        onClick = { AuthManager.signOut(credentialManager, scope) }
                    )
                    SettingsRow(
                        icon = Icons.Rounded.DeleteForever,
                        title = "Delete account and data",
                        iconTint = VdaaError,
                        titleColor = VdaaError,
                        testTag = "open_delete_account_btn",
                        onClick = {
                            viewModel.clearDeleteAccountError()
                            showDeleteAccountDialog = true
                        }
                    )
                }
                Text(
                    text = "contact@voktalk.com\nsupport@techaasvik.com\nPowered by Techaasvik",
                    style = MaterialTheme.typography.bodySmall,
                    color = VdaaTextMuted,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 20.dp)
                )
            }
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            val useTwoPane = maxWidth >= 720.dp
            if (useTwoPane && profile != null) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 1040.dp)
                        .align(Alignment.TopCenter)
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    topHeader()
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        LazyColumn(
                            modifier = Modifier
                                .weight(0.95f)
                                .fillMaxHeight(),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            addIdentityAndProgressItems()
                        }
                        LazyColumn(
                            modifier = Modifier
                                .weight(1.05f)
                                .fillMaxHeight(),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            addOwnedRoomsAndWalletItems()
                            addAdminConsoleItem()
                            addWalletHistoryAndLegalItems()
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 680.dp)
                        .align(Alignment.TopCenter),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    item(key = "profile_top_header") { topHeader() }
                    addIdentityAndProgressItems()
                    addOwnedRoomsAndWalletItems()
                    addAdminConsoleItem()
                    addWalletHistoryAndLegalItems()
                }
            }
        }
    }

    if (showEditDialog && profile != null) {
        EditProfileDialog(
            profile = profile,
            onDismiss = { showEditDialog = false },
            onSave = { username, display, bio, anon, colorIdx ->
                showEditDialog = false
                viewModel.updateProfile(username, display, bio, anon, colorIdx)
            }
        )
    }

    announceRoomId?.let { targetRoomId ->
        AnnouncementInputDialog(
            onDismiss = { announceRoomId = null },
            onBroadcast = { msg, _ ->
                announceRoomId = null
                viewModel.adminStartAnnouncement(targetRoomId, msg)
            }
        )
    }

    if (showGlobalAnnounceDialog) {
        AnnouncementInputDialog(
            onDismiss = { showGlobalAnnounceDialog = false },
            onBroadcast = { msg, _ ->
                showGlobalAnnounceDialog = false
                viewModel.adminGlobalAnnouncement(msg)
            }
        )
    }

    inspectedLeaderboardUser?.let { target ->
        val targetUid = target.userId.ifBlank { target.id }
        UserProfileReportDialog(
            targetUserId = targetUid,
            displayName = target.publicPersonaName,
            profile = target,
            roleSubtitle = "Top Voices Leaderboard · Level ${target.level}",
            onSubmitReport = { reason ->
                inspectedLeaderboardUser = null
                viewModel.submitReport(targetUid, reason)
            },
            onDismiss = { inspectedLeaderboardUser = null }
        )
    }

    if (showDailyMissionsDialog) {
        DailyMissionsDashboardDialog(
            missionsState = dailyMissionsState,
            claimingMissionId = claimingMissionId,
            onClaimMission = { missionId, dateKey -> viewModel.claimDailyMission(missionId, dateKey) },
            onClaimAllClearBonus = { dateKey -> viewModel.claimAllClearBonus(dateKey) },
            onRetry = viewModel::retryDailyMissions,
            onDismiss = {
                viewModel.clearMissionClaimFeedback()
                showDailyMissionsDialog = false
            },
            feedbackMessage = missionClaimFeedback?.first,
            isFeedbackError = missionClaimFeedback?.second == true,
            onDismissFeedback = viewModel::clearMissionClaimFeedback
        )
    }

    inspectedOwnedRoomId?.let { roomId ->
        val liveRoomsList = (ownedRoomsState as? UiState.Success)?.data.orEmpty()
        val liveRoom = liveRoomsList.firstOrNull { it.id == roomId }
            ?: liveRooms.firstOrNull { it.id == roomId }
        val liveSeats by remember(roomId) {
            viewModel.observeSeatsForRoom(roomId)
        }.collectAsStateWithLifecycle(initialValue = emptyList())
        RoomOwnerAnalyticsDialog(
            room = liveRoom,
            seats = liveSeats,
            isLoading = liveRoom == null && ownedRoomsState is UiState.Loading,
            errorMessage = if (liveRoom == null) (ownedRoomsState as? UiState.Error)?.message else null,
            onRetry = viewModel::retryOwnedRooms,
            onOpenRoom = if (liveRoom != null && (liveRoom.status == "active" || liveRoom.status == "locked")) {
                {
                    onRoomTapped(liveRoom, false)
                    inspectedOwnedRoomId = null
                    onEnterRoomFromAdmin(roomId, false)
                }
            } else null,
            onDismiss = { inspectedOwnedRoomId = null }
        )
    }

        DailyRewardCelebrationOverlay(
            outcome = dailyCelebrationOutcome,
            onDismiss = viewModel::dismissDailyCelebration
        )

        if (showPrivacyPolicyDialog) {
            PrivacyPolicyDialog(onDismiss = { showPrivacyPolicyDialog = false })
        }

        if (showTermsDialog) {
            TermsAndGuidelinesDialog(onDismiss = { showTermsDialog = false })
        }

        if (showLicensesDialog) {
            OpenSourceLicensesDialog(onDismiss = { showLicensesDialog = false })
        }

        if (showDeleteAccountDialog) {
            DeleteAccountDialog(
                userEmail = Firebase.auth.currentUser?.email,
                isDeleting = isDeletingAccount,
                errorMessage = deleteAccountError,
                onConfirmDelete = {
                    viewModel.deleteAccountAndData(
                        activityContext = context,
                        credentialManager = credentialManager,
                        onDeleted = { showDeleteAccountDialog = false }
                    )
                },
                onDismiss = {
                    viewModel.clearDeleteAccountError()
                    showDeleteAccountDialog = false
                }
            )
        }

        followersDialogInitialTab?.let { initialTab ->
            FollowersFollowingDialog(
                initialTab = initialTab,
                currentUserId = viewModel.currentUserId,
                allFriendships = allFriendships,
                onUnfollow = { friendshipId, peerName ->
                    viewModel.unfollowFriend(friendshipId, peerName)
                },
                onFollowBack = { friendshipId, peerName ->
                    viewModel.reFollowFriend(friendshipId, peerName)
                },
                feedbackMessage = feedback,
                onDismissFeedback = { viewModel.clearFeedback() },
                onDismiss = {
                    viewModel.clearFeedback()
                    followersDialogInitialTab = null
                },
                profilesByUid = remember(leaderboard) { leaderboard.associateBy { it.userId.ifBlank { it.id } } },
                onOpenProfile = { uid, name -> openedConnection = uid to name }
            )
        }

        openedConnection?.let { (uid, name) ->
            UserProfileReportDialog(
                targetUserId = uid,
                displayName = name,
                profile = leaderboard.firstOrNull { it.userId.ifBlank { it.id } == uid },
                isAlreadyFriend = allFriendships.any { uid in listOf(it.user1Id, it.user2Id) && it.isMutualFollow() },
                onSubmitReport = { reason ->
                    openedConnection = null
                    viewModel.submitReport(uid, reason)
                },
                onDismiss = { openedConnection = null }
            )
        }

        if (showWalletStore && profile != null) {
            WalletAndVipStoreScreen(
                initialCategory = walletStoreInitialCategory,
                coinBalance = wallet.coinBalance,
                isPremiumMember = profile.premiumMember,
                ownership = storeOwnership,
                billingState = playBillingState,
                adsEnabled = adsEnabled,
                statusBannerMessage = storeStatusBanner,
                onBuyItem = { item ->
                    when (val result = playBillingManager.launchPurchase(activity, item)) {
                        is PlayBillingLaunchResult.Launched -> Unit
                        is PlayBillingLaunchResult.Unavailable -> storeStatusBanner = result.message
                    }
                },
                onRestorePurchases = {
                    playBillingManager.restorePurchases()
                },
                onToggleEquipBadge = { badgeId ->
                    scope.launch { storeOwnershipStore.toggleEquipBadge(badgeId) }
                },
                onWatchRewardedAd = {
                    AdManager.showRewardedAd(
                        activity = activity,
                        adsEnabled = adsEnabled,
                        onRewardEarned = { earnedCoins ->
                            viewModel.awardRewardedAdCoins(earnedCoins)
                            storeStatusBanner = "+$earnedCoins Bonus Coins added!"
                        },
                        onUnavailable = { message ->
                            storeStatusBanner = message
                        }
                    )
                },
                onDismiss = {
                    storeStatusBanner = null
                    showWalletStore = false
                }
            )
        }
    }
}

@Composable
private fun ProfileSkeletonState(modifier: Modifier = Modifier) {
    val shimmer = rememberVdaaShimmerBrush()
    Box(modifier = modifier, contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 720.dp)
                .padding(16.dp)
                .testTag("profile_loading_skeleton"),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            VdaaShimmerBox(
                brush = shimmer,
                modifier = Modifier
                    .width(120.dp)
                    .height(28.dp)
            )
            VdaaStudioCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        VdaaShimmerBox(
                            brush = shimmer,
                            shape = CircleShape,
                            modifier = Modifier.size(56.dp)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            VdaaShimmerBox(
                                brush = shimmer,
                                modifier = Modifier
                                    .width(160.dp)
                                    .height(18.dp)
                            )
                            VdaaShimmerBox(
                                brush = shimmer,
                                modifier = Modifier
                                    .width(110.dp)
                                    .height(12.dp)
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        repeat(4) {
                            VdaaShimmerBox(
                                brush = shimmer,
                                shape = VdaaCorners.medium,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(54.dp)
                            )
                        }
                    }
                }
            }
            VdaaFeedSkeletonList(count = 3, testTag = "profile_cards_skeleton")
        }
    }
}

@Composable
internal fun StatSummaryPill(
    label: String,
    value: String,
    accentColor: Color,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    Surface(
        color = Color.Transparent,
        shape = VdaaCorners.medium,
        modifier = modifier
            .clip(VdaaCorners.medium)
            .then(
                if (onClick != null) {
                    Modifier
                        .minimumInteractiveComponentSize()
                        .clickable(onClick = onClick)
                } else {
                    Modifier
                }
            )
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 9.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                color = accentColor,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = VdaaTextSecondary,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun EditProfileDialog(
    profile: UserProfile,
    onDismiss: () -> Unit,
    onSave: (username: String, displayName: String, bio: String, anonymousMode: Boolean, avatarColorIndex: Long) -> Unit
) {
    var username by remember { mutableStateOf(profile.username) }
    var displayName by remember { mutableStateOf(profile.displayName) }
    var bio by remember { mutableStateOf(profile.bio) }
    var anonymousMode by remember { mutableStateOf(profile.anonymousMode) }
    var selectedColorIndex by remember { mutableLongStateOf(profile.avatarColorIndex.coerceIn(0L, 10L)) }

    val previewName = if (anonymousMode) username.ifBlank { profile.username } else displayName.ifBlank { profile.displayName }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Scaffold(
            containerColor = VdaaMidnight,
            modifier = Modifier.testTag("edit_profile_page"),
            topBar = {
                VdaaTopBar(title = "Edit profile", onBack = onDismiss, modifier = Modifier.windowInsetsTopAndSides())
            },
            bottomBar = {
                VdaaPrimaryButton(
                    text = "Save",
                    onClick = { onSave(username, displayName, bio, anonymousMode, selectedColorIndex) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .imePadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    testTag = "save_profile_btn"
                )
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(innerPadding)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                AvatarBubble(
                    name = previewName,
                    colorSeed = selectedColorIndex.toInt(),
                    size = 88.dp,
                    isPremium = profile.premiumMember
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(previewName, style = MaterialTheme.typography.headlineSmall, color = VdaaTextPrimary, maxLines = 1)
                    Text("This is how others see you", style = MaterialTheme.typography.bodyMedium, color = VdaaTextSecondary)
                }
                AvatarColourPicker(selectedColorIndex) { selectedColorIndex = it }
                SettingsSwitchRow(
                    icon = Icons.Rounded.VisibilityOff,
                    title = "Hide my real name",
                    subtitle = "People see your username instead.",
                    checked = anonymousMode,
                    onCheckedChange = { anonymousMode = it },
                    testTag = "edit_profile_anonymous_switch",
                    modifier = Modifier
                        .clip(VdaaCorners.large)
                        .background(VdaaSurface)
                )
                ProfileField(username, { username = it.take(30) }, "Username", "edit_profile_username_input")
                ProfileField(displayName, { displayName = it.take(50) }, "Name", "edit_profile_display_input")
                ProfileField(
                    value = bio,
                    onChange = { bio = it.take(BIO_LIMIT) },
                    label = "About you",
                    testTag = "edit_profile_bio_input",
                    singleLine = false,
                    help = "${bio.length} of $BIO_LIMIT"
                )
            }
        }
    }
}

private const val BIO_LIMIT = 250

@Composable
private fun AvatarColourPicker(selected: Long, onSelect: (Long) -> Unit) {
    Row(
        modifier = Modifier
            .selectableGroup()
            .fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally)
    ) {
        AvatarPalette.forEachIndexed { index, colour ->
            val isSelected = selected == index.toLong()
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .selectable(selected = isSelected, role = Role.RadioButton) { onSelect(index.toLong()) }
                    .semantics { contentDescription = "Avatar colour ${index + 1}" }
                    .testTag("avatar_color_$index"),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(if (isSelected) 44.dp else 34.dp)
                        .background(colour, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    if (isSelected) Icon(Icons.Rounded.Check, contentDescription = null, tint = VdaaInk)
                }
            }
        }
    }
}

@Composable
private fun ProfileField(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    testTag: String,
    singleLine: Boolean = true,
    help: String? = null
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = singleLine,
        maxLines = if (singleLine) 1 else 4,
        supportingText = help?.let { { Text(it, color = VdaaTextMuted) } },
        shape = VdaaCorners.medium,
        colors = vdaaFieldColors(container = VdaaSurface),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    )
}
