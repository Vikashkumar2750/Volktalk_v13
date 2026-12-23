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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import java.io.File
import androidx.compose.material.icons.rounded.AddAPhoto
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Description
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
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.Policy
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ads.AdManager
import com.example.data.auth.AuthManager
import com.example.data.firebase.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch
import com.example.data.model.Friendship
import com.example.data.model.UserProfile
import com.example.data.model.VdaaProgression
import com.example.ui.components.AvatarBubble
import com.example.ui.components.BigBossAdsStudioPanel
import com.example.ui.components.BigBossEntryVoicePanel
import com.example.ui.components.DailyMissionsDashboardDialog
import com.example.ui.components.DailyMissionsEntryCard
import com.example.ui.components.DailyRewardCelebrationOverlay
import com.example.data.payments.PlayBillingLaunchResult
import com.example.data.payments.PlayBillingManager
import com.example.data.payments.PlayBillingSnapshot
import com.example.data.payments.StoreCategory
import com.example.data.payments.StoreItem
import com.example.data.payments.StoreOwnershipState
import com.example.data.payments.StoreOwnershipStore
import com.example.data.payments.VoktalkStoreCatalog
import com.example.ui.components.FollowersFollowingDialog
import com.example.ui.components.OwnedRoomsAnalyticsSection
import com.example.ui.components.ProfileStreakProgressCard
import com.example.ui.components.RoomOwnerAnalyticsDialog
import com.example.ui.components.ThemeModeToggleButton
import com.example.ui.components.UserProfileReportDialog
import com.example.ui.components.VdaaFeedSkeletonList
import com.example.ui.components.VdaaShimmerBox
import com.example.ui.components.VdaaStudioCard
import com.example.ui.components.WalletAndVipStoreScreen
import com.example.ui.components.rememberVdaaShimmerBrush
import com.example.ui.theme.AvatarPalette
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
import com.example.ui.viewmodel.ProfileAdminViewModel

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
                                    colors = ButtonDefaults.buttonColors(containerColor = VdaaAccent, contentColor = Color.White),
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
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(62.dp)
                                            .clickable {
                                                profilePhotoPicker.launch(
                                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                )
                                            }
                                            .testTag("profile_dp_picker_btn")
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
                                                    .size(56.dp)
                                                    .align(Alignment.Center)
                                                    .clip(CircleShape)
                                                    .border(2.dp, if (profile.premiumMember) VdaaGold else VdaaAccent, CircleShape)
                                            )
                                        } else {
                                            Box(modifier = Modifier.align(Alignment.Center)) {
                                                AvatarBubble(
                                                    name = profile.publicPersonaName,
                                                    colorSeed = profile.avatarColorIndex.toInt(),
                                                    size = 56.dp,
                                                    isPremium = profile.premiumMember
                                                )
                                            }
                                        }
                                        Surface(
                                            color = VdaaAccent,
                                            shape = CircleShape,
                                            border = BorderStroke(1.5.dp, VdaaSurface),
                                            modifier = Modifier
                                                .size(22.dp)
                                                .align(Alignment.BottomEnd)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Rounded.AddAPhoto,
                                                    contentDescription = "Change profile photo",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(12.dp)
                                                )
                                            }
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = profile.publicPersonaName,
                                                style = MaterialTheme.typography.titleLarge,
                                                color = VdaaTextPrimary,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            val equippedLabel = VoktalkStoreCatalog.badgeLabel(storeOwnership.equippedBadgeId)
                                            if (equippedLabel.isNotBlank()) {
                                                val isGold = VoktalkStoreCatalog.isGoldenBadge(storeOwnership.equippedBadgeId)
                                                Surface(
                                                    color = if (isGold) Color(0xFF4A3A10) else VdaaAccent.copy(alpha = 0.16f),
                                                    shape = RoundedCornerShape(6.dp),
                                                    border = BorderStroke(
                                                        if (isGold) 1.dp else 0.5.dp,
                                                        if (isGold) Color(0xFFFFD54F) else VdaaAccent.copy(alpha = 0.45f)
                                                    )
                                                ) {
                                                    Text(
                                                        text = equippedLabel,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = if (isGold) Color(0xFFFFD54F) else VdaaAccent,
                                                        fontWeight = FontWeight.Bold,
                                                        maxLines = 1,
                                                        softWrap = false,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                        }
                                        Text(
                                            text = if (profile.anonymousMode) "@${profile.username} · Anonymous" else "@${profile.username}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = VdaaTeal,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { showEditDialog = true },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("edit_profile_btn")
                                    ) {
                                        Icon(Icons.Rounded.Edit, contentDescription = "Edit profile", tint = VdaaTextSecondary)
                                    }
                                    IconButton(
                                        onClick = { AuthManager.signOut(credentialManager, scope) },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("sign_out_btn")
                                    ) {
                                        Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = "Sign out", tint = VdaaAccent)
                                    }
                                }
                            }
                            if (profile.bio.isNotBlank()) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = profile.bio,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = VdaaTextSecondary,
                                    maxLines = 2,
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
                                    accentColor = VdaaTeal,
                                    onClick = { followersDialogInitialTab = 0 },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("profile_followers_pill")
                                )
                                StatSummaryPill(
                                    label = "Following",
                                    value = followingCount.toString(),
                                    accentColor = VdaaAccent,
                                    onClick = { followersDialogInitialTab = 1 },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("profile_following_pill")
                                )
                                StatSummaryPill(
                                    label = "Calls",
                                    value = completedCallsCount.toString(),
                                    accentColor = VdaaAccent,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("profile_calls_pill")
                                )
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { showEditDialog = true },
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, VdaaOutline.copy(alpha = 0.65f)),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .testTag("profile_edit_action_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Edit,
                                        contentDescription = null,
                                        tint = VdaaTextPrimary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Edit profile",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = VdaaTextPrimary,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Button(
                                    onClick = {
                                        walletStoreInitialCategory = StoreCategory.COINS
                                        storeStatusBanner = null
                                        showWalletStore = true
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = VdaaAccent,
                                        contentColor = Color.White
                                    ),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .testTag("profile_wallet_vip_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.WorkspacePremium,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Wallet & VIP",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (profile.accountStatus != "active") {
                                Spacer(modifier = Modifier.height(10.dp))
                                val isSuspended = profile.accountStatus == "suspended"
                                Surface(
                                    color = if (isSuspended) VdaaErrorContainer else VdaaGold.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(12.dp),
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

                // 3c. Clean Grouped Wallet & Preferences Card
                item(key = "profile_call_privacy_settings") {
                    VdaaStudioCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("call_privacy_settings_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Wallet & Preferences",
                                style = MaterialTheme.typography.titleSmall,
                                color = VdaaTextSecondary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(onClick = onOpenLearnAndGrow)
                                    .padding(vertical = 4.dp)
                                    .testTag("profile_open_learn_btn"),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Icon(
                                        Icons.Rounded.School,
                                        contentDescription = null,
                                        tint = VdaaTeal,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Learn & Grow Academy", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                        Text("Daily 5 Words · Grammar · Wisdom · Admin CMS", style = MaterialTheme.typography.labelSmall, color = VdaaTextMuted)
                                    }
                                }
                                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = VdaaTextMuted)
                            }
                            HorizontalDivider(thickness = 0.5.dp, color = VdaaOutline.copy(alpha = 0.25f))
                            // Wallet Coins Row
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        Icons.Rounded.AccountBalanceWallet,
                                        contentDescription = null,
                                        tint = VdaaGold,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Wallet & Store",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = VdaaGold,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "View your coins, VIP & badges inside Wallet",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = VdaaTextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Button(
                                    onClick = {
                                        walletStoreInitialCategory = StoreCategory.COINS
                                        storeStatusBanner = null
                                        showWalletStore = true
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = VdaaAccent, contentColor = Color.White),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("topup_coins_btn")
                                ) {
                                    Text("Open Store", style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
                                }
                            }
                            if (AdManager.canServeAds(adsEnabled)) {
                                OutlinedButton(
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
                                    },
                                    border = BorderStroke(1.dp, VdaaTeal.copy(alpha = 0.65f)),
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("watch_rewarded_ad_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayCircle,
                                        contentDescription = "Watch Rewarded Ad",
                                        tint = VdaaTeal,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Watch Ad for +${AdManager.REWARDED_AD_BONUS_COINS} Bonus Coins",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = VdaaTeal,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            HorizontalDivider(color = VdaaOutline.copy(alpha = 0.25f))

                            // Premium Protection Row
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        Icons.Rounded.WorkspacePremium,
                                        contentDescription = null,
                                        tint = VdaaGold,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = "Premium Protection",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = VdaaTextPrimary,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Switch(
                                    checked = profile.premiumMember,
                                    onCheckedChange = viewModel::togglePremium,
                                    colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = VdaaGold),
                                    modifier = Modifier.testTag("premium_toggle_switch")
                                )
                            }
                            HorizontalDivider(color = VdaaOutline.copy(alpha = 0.25f))

                            // Friend Requests Row
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        Icons.Rounded.PersonAdd,
                                        contentDescription = null,
                                        tint = VdaaTeal,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = "Friend Requests",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = VdaaTextPrimary,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Switch(
                                    checked = profile.allowFriendRequests,
                                    onCheckedChange = viewModel::toggleAllowFriendRequests,
                                    colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = VdaaTeal),
                                    modifier = Modifier.testTag("allow_friend_requests_switch")
                                )
                            }
                            HorizontalDivider(color = VdaaOutline.copy(alpha = 0.25f))

                            // Direct Call Do Not Disturb (DND) Row
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        Icons.Rounded.DoNotDisturbOn,
                                        contentDescription = null,
                                        tint = if (profile.directCallDnd) VdaaGold else VdaaTextMuted,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Direct Call Do Not Disturb",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = VdaaTextPrimary,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "Pause incoming 1-to-1 friend call rings",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = VdaaTextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Switch(
                                    checked = profile.directCallDnd,
                                    onCheckedChange = viewModel::toggleDirectCallDnd,
                                    colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = VdaaGold),
                                    modifier = Modifier.testTag("profile_direct_call_dnd_switch")
                                )
                            }
                            HorizontalDivider(color = VdaaOutline.copy(alpha = 0.25f))

                            // Incognito Listener Mode Row
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        Icons.Rounded.VisibilityOff,
                                        contentDescription = null,
                                        tint = if (callAudioPrefs.incognitoListenerEnabled) VdaaAccent else VdaaTextMuted,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Incognito Listener Mode",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = VdaaTextPrimary,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "Listen silently until you take a seat or chat",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = VdaaTextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Switch(
                                    checked = callAudioPrefs.incognitoListenerEnabled,
                                    onCheckedChange = viewModel::setIncognitoListenerEnabled,
                                    colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = VdaaAccent),
                                    modifier = Modifier.testTag("profile_incognito_listener_switch")
                                )
                            }
                            HorizontalDivider(color = VdaaOutline.copy(alpha = 0.25f))

                            // Notifications On/Off Row
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = if (callAudioPrefs.notificationsEnabled) {
                                            Icons.Rounded.NotificationsActive
                                        } else {
                                            Icons.Rounded.NotificationsOff
                                        },
                                        contentDescription = null,
                                        tint = if (callAudioPrefs.notificationsEnabled) VdaaTeal else VdaaTextMuted,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = "Notifications",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = VdaaTextPrimary,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Switch(
                                    checked = callAudioPrefs.notificationsEnabled,
                                    onCheckedChange = viewModel::setNotificationsEnabled,
                                    colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = VdaaTeal),
                                    modifier = Modifier.testTag("profile_notifications_switch")
                                )
                            }
                            HorizontalDivider(color = VdaaOutline.copy(alpha = 0.25f))

                            // App Sound On/Off Row
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = if (callAudioPrefs.soundsEnabled) {
                                            Icons.Rounded.VolumeUp
                                        } else {
                                            Icons.Rounded.VolumeOff
                                        },
                                        contentDescription = null,
                                        tint = if (callAudioPrefs.soundsEnabled) VdaaAccent else VdaaTextMuted,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = "App Sound",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = VdaaTextPrimary,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Switch(
                                    checked = callAudioPrefs.soundsEnabled,
                                    onCheckedChange = viewModel::setSoundsEnabled,
                                    colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = VdaaAccent),
                                    modifier = Modifier.testTag("profile_app_sound_switch")
                                )
                            }
                            HorizontalDivider(color = VdaaOutline.copy(alpha = 0.25f))

                            // Calling Sound Row
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        Icons.Rounded.PhoneInTalk,
                                        contentDescription = null,
                                        tint = VdaaTeal,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = "Calling Sound",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = VdaaTextPrimary,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Switch(
                                    checked = callAudioPrefs.callingSoundEnabled,
                                    onCheckedChange = viewModel::setCallingSoundEnabled,
                                    colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = VdaaTeal),
                                    modifier = Modifier.testTag("profile_calling_sound_switch")
                                )
                            }
                            HorizontalDivider(color = VdaaOutline.copy(alpha = 0.25f))

                            // Incoming Ringtone Row
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        Icons.Rounded.NotificationsActive,
                                        contentDescription = null,
                                        tint = VdaaAccent,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = "Incoming Ringtone",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = VdaaTextPrimary,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Switch(
                                    checked = callAudioPrefs.receivingToneEnabled,
                                    onCheckedChange = viewModel::setReceivingToneEnabled,
                                    colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = VdaaAccent),
                                    modifier = Modifier.testTag("profile_receiving_tone_switch")
                                )
                            }
                            HorizontalDivider(color = VdaaOutline.copy(alpha = 0.25f))

                            // Noise Cancellation Row
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        Icons.Rounded.GraphicEq,
                                        contentDescription = null,
                                        tint = VdaaTeal,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Noise Cancellation",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = VdaaTextPrimary,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "Suppresses fan, AC & background noise in calls & rooms",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = VdaaTextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Surface(
                                    color = VdaaTeal.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(999.dp),
                                    border = BorderStroke(1.dp, VdaaTeal.copy(alpha = 0.5f)),
                                    modifier = Modifier.testTag("profile_noise_cancellation_auto_badge")
                                ) {
                                    Text(
                                        text = "Auto ON",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = VdaaTeal,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                            HorizontalDivider(color = VdaaOutline.copy(alpha = 0.25f))

                            // Far-Field Voice Boost Row
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        Icons.Rounded.RecordVoiceOver,
                                        contentDescription = null,
                                        tint = VdaaGold,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Far-Field Voice Boost",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = VdaaTextPrimary,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "Amplifies distant & quiet voices cleanly",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = VdaaTextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Switch(
                                    checked = callAudioPrefs.farFieldVoiceBoostEnabled,
                                    onCheckedChange = viewModel::setFarFieldVoiceBoostEnabled,
                                    colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = VdaaGold),
                                    modifier = Modifier.testTag("profile_voice_boost_switch")
                                )
                            }
                        }
                    }
                }
            }
        }

        fun LazyListScope.addAdminConsoleItem() {
            // 4. Visible Safety Admin ("Big Boss") Console
            if (viewModel.isSafetyAdmin) {
                item(key = "profile_admin_console") {
                    VdaaStudioCard(
                        accentBorder = VdaaTeal.copy(alpha = 0.72f),
                        containerColor = if (isDark) VdaaMidnightDeep else VdaaSurface,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Shield, contentDescription = null, tint = VdaaTeal)
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text("BIG BOSS Super Admin Console", style = MaterialTheme.typography.titleLarge, color = VdaaTeal)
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
                                shape = RoundedCornerShape(14.dp),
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
                                                border = BorderStroke(1.dp, if (isCurrent) VdaaTeal else VdaaOutline.copy(alpha = 0.4f)),
                                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("admin_min_level_$lvlPreset")
                                            ) {
                                                Text(
                                                    text = "Lvl $lvlPreset",
                                                    color = if (isCurrent) VdaaTeal else VdaaTextPrimary,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                    Surface(
                                        color = VdaaMidnightDeep,
                                        shape = RoundedCornerShape(12.dp),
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
                                                    checkedThumbColor = Color.White,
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
                                            border = BorderStroke(1.dp, VdaaTeal),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                            modifier = Modifier
                                                .weight(0.8f)
                                                .testTag("admin_end_all_announce_btn")
                                        ) {
                                            Text(
                                                text = "End All",
                                                color = VdaaTeal,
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
                                color = VdaaTeal
                            )
                            liveRooms.take(8).forEach { room ->
                                Surface(
                                    color = VdaaSurface,
                                    shape = RoundedCornerShape(14.dp),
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
                                                Text("Ghost Enter", color = VdaaTeal, fontWeight = FontWeight.Bold)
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
                                                Text("Stats", color = VdaaTeal)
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
                                    Surface(color = VdaaSurface, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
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
                                                    Text("Resolve", color = VdaaTeal)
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
                                                        Text("Restore", color = VdaaTeal)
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
                                    Surface(color = VdaaSurface, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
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
                                                        else -> VdaaTeal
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
                                                        Text("Restore", color = VdaaTeal)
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
                                            color = VdaaTeal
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
                                    text = "Wallet History (${transactions.size})",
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
                                                color = if (tx.amount >= 0) VdaaTeal else VdaaAccent,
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

            // 7. Legal, Privacy & Account Compliance Card (Play Store Mandatory)
            item(key = "profile_legal_compliance_card") {
                VdaaStudioCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("legal_privacy_account_card")
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Legal, Privacy & Account",
                            style = MaterialTheme.typography.titleSmall,
                            color = VdaaTextSecondary,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(bottom = 6.dp)
                        )
                        LegalSettingsRow(
                            icon = Icons.Rounded.Policy,
                            iconTint = VdaaTeal,
                            label = "Privacy Policy",
                            textColor = VdaaTextPrimary,
                            testTag = "open_privacy_policy_btn",
                            onClick = { showPrivacyPolicyDialog = true }
                        )
                        HorizontalDivider(color = VdaaOutline.copy(alpha = 0.22f))
                        LegalSettingsRow(
                            icon = Icons.Rounded.Gavel,
                            iconTint = VdaaGold,
                            label = "Terms & Community Guidelines",
                            textColor = VdaaTextPrimary,
                            testTag = "open_terms_guidelines_btn",
                            onClick = { showTermsDialog = true }
                        )
                        HorizontalDivider(color = VdaaOutline.copy(alpha = 0.22f))
                        LegalSettingsRow(
                            icon = Icons.Rounded.Description,
                            iconTint = VdaaAccent,
                            label = "Open Source Licenses",
                            textColor = VdaaTextPrimary,
                            testTag = "open_licenses_btn",
                            onClick = { showLicensesDialog = true }
                        )
                        HorizontalDivider(color = VdaaOutline.copy(alpha = 0.22f))
                        LegalSettingsRow(
                            icon = Icons.Rounded.DeleteForever,
                            iconTint = VdaaError,
                            label = "Delete Account & Data",
                            textColor = VdaaError,
                            testTag = "open_delete_account_btn",
                            onClick = {
                                viewModel.clearDeleteAccountError()
                                showDeleteAccountDialog = true
                            }
                        )
                        HorizontalDivider(color = VdaaOutline.copy(alpha = 0.22f))
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp, bottom = 2.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "Contact: contact@voktalk.com\nSupport: support@techaasvik.com",
                                style = MaterialTheme.typography.labelSmall,
                                color = VdaaTextSecondary,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                            Text(
                                text = "Powered by Techaasvik",
                                style = MaterialTheme.typography.labelSmall,
                                color = VdaaTextMuted,
                                fontWeight = FontWeight.Medium,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                        }
                    }
                }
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
                }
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
                                shape = RoundedCornerShape(12.dp),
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
private fun LegalSettingsRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: Color,
    label: String,
    textColor: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = textColor,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = label,
            tint = VdaaTextMuted,
            modifier = Modifier.size(20.dp)
        )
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
        color = VdaaSurfaceElevated,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(0.75.dp, VdaaOutline.copy(alpha = 0.40f)),
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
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
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                color = accentColor,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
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

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = VdaaSurface,
        title = { Text("Edit Voktalk Identity", color = VdaaTextPrimary) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AvatarBubble(
                        name = previewName,
                        colorSeed = selectedColorIndex.toInt(),
                        size = 48.dp,
                        isPremium = profile.premiumMember
                    )
                    Column {
                        Text(previewName, style = MaterialTheme.typography.titleMedium, color = VdaaTextPrimary)
                        Text("Choose Avatar Aura", style = MaterialTheme.typography.labelSmall, color = VdaaTextMuted)
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(AvatarPalette) { index, swatchColor ->
                        val isSelected = selectedColorIndex == index.toLong()
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(swatchColor)
                                .border(
                                    width = if (isSelected) 3.dp else 1.dp,
                                    color = if (isSelected) VdaaTextPrimary else VdaaOutline,
                                    shape = CircleShape
                                )
                                .clickable { selectedColorIndex = index.toLong() }
                                .testTag("avatar_color_$index"),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Selected avatar color $index",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it.take(30) },
                    label = { Text("Anonymous Alias (@)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_profile_username_input")
                )
                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it.take(50) },
                    label = { Text("Display Name") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_profile_display_input")
                )
                OutlinedTextField(
                    value = bio,
                    onValueChange = { bio = it.take(250) },
                    label = { Text("Bio") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Anonymous Mode (show @alias)", color = VdaaTextSecondary, style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = anonymousMode, onCheckedChange = { anonymousMode = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(username, displayName, bio, anonymousMode, selectedColorIndex) },
                colors = ButtonDefaults.buttonColors(containerColor = VdaaAccent),
                modifier = Modifier.testTag("save_profile_btn")
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = VdaaTextSecondary) }
        }
    )
}
