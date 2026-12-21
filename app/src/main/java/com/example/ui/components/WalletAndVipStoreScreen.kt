package com.example.ui.components

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MilitaryTech
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.ads.AdManager
import com.example.data.payments.PlayBillingSnapshot
import com.example.data.payments.StoreCategory
import com.example.data.payments.StoreItem
import com.example.data.payments.StoreOwnershipState
import com.example.data.payments.VoktalkStoreCatalog
import com.example.ui.theme.VdaaAccent
import com.example.ui.theme.VdaaAccentContainer
import com.example.ui.theme.VdaaGold
import com.example.ui.theme.VdaaGoldContainer
import com.example.ui.theme.VdaaGreen
import com.example.ui.theme.VdaaMidnight
import com.example.ui.theme.VdaaOutline
import com.example.ui.theme.VdaaSurface
import com.example.ui.theme.VdaaSurfaceElevated
import com.example.ui.theme.VdaaTeal
import com.example.ui.theme.VdaaTealContainer
import com.example.ui.theme.VdaaTextMuted
import com.example.ui.theme.VdaaTextPrimary
import com.example.ui.theme.VdaaTextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun WalletAndVipStoreScreen(
    initialCategory: StoreCategory = StoreCategory.COINS,
    coinBalance: Long,
    isPremiumMember: Boolean,
    ownership: StoreOwnershipState,
    billingState: PlayBillingSnapshot,
    adsEnabled: Boolean,
    statusBannerMessage: String?,
    onBuyItem: (StoreItem) -> Unit,
    onRestorePurchases: () -> Unit,
    onToggleEquipBadge: (String) -> Unit,
    onWatchRewardedAd: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val categories = StoreCategory.entries
    var selectedTab by remember(initialCategory) {
        mutableIntStateOf(categories.indexOf(initialCategory).coerceAtLeast(0))
    }
    val activeCategory = categories[selectedTab]
    val items = remember(activeCategory) { VoktalkStoreCatalog.itemsFor(activeCategory) }
    val showRewardedAdOption = remember(adsEnabled) { AdManager.canServeAds(adsEnabled) }
    val bannerText = statusBannerMessage ?: billingState.statusMessage

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        BackHandler(onBack = onDismiss)

        Surface(
            color = VdaaMidnight,
            modifier = Modifier
                .fillMaxSize()
                .testTag("wallet_vip_store_screen")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(VdaaMidnight)
                    .windowInsetsPadding(WindowInsets.safeDrawing),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    color = VdaaSurface,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 720.dp)
                                .padding(horizontal = 4.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("close_wallet_store_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Back",
                                    tint = VdaaTextPrimary
                                )
                            }
                            Spacer(modifier = Modifier.width(4.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Wallet & VIP Store",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = VdaaTextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Google Play Billing · Coins, VIP & Bundles",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VdaaTextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = onRestorePurchases,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("store_restore_purchases_btn")
                            ) {
                                if (billingState.isQuerying) {
                                    CircularProgressIndicator(
                                        color = VdaaAccent,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(18.dp)
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = "Restore purchases",
                                        tint = VdaaTextSecondary
                                    )
                                }
                            }
                            Surface(
                                color = VdaaGoldContainer,
                                shape = RoundedCornerShape(999.dp),
                                border = BorderStroke(0.75.dp, VdaaGold.copy(alpha = 0.45f)),
                                modifier = Modifier.padding(end = 10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.MonetizationOn,
                                        contentDescription = "Coins",
                                        tint = VdaaGold,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = coinBalance.toString(),
                                        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                        color = VdaaGold,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }

                        TabRow(
                            selectedTabIndex = selectedTab,
                            containerColor = VdaaSurface,
                            contentColor = VdaaAccent,
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 720.dp),
                            indicator = { positions ->
                                if (selectedTab < positions.size) {
                                    TabRowDefaults.SecondaryIndicator(
                                        modifier = Modifier.tabIndicatorOffset(positions[selectedTab]),
                                        color = VdaaAccent
                                    )
                                }
                            }
                        ) {
                            categories.forEachIndexed { index, category ->
                                Tab(
                                    selected = selectedTab == index,
                                    onClick = { selectedTab = index },
                                    modifier = Modifier.testTag("store_tab_${category.name.lowercase()}"),
                                    text = {
                                        Text(
                                            text = category.label,
                                            fontWeight = if (selectedTab == index) FontWeight.Bold else FontWeight.Medium,
                                            color = if (selectedTab == index) VdaaAccent else VdaaTextSecondary,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                )
                            }
                        }
                        HorizontalDivider(color = VdaaOutline.copy(alpha = 0.25f))
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 720.dp),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item(key = "store_balance_hero") {
                        StoreBalanceHeroCard(
                            coinBalance = coinBalance,
                            isPremiumMember = isPremiumMember,
                            ownership = ownership
                        )
                    }

                    if (!bannerText.isNullOrBlank()) {
                        item(key = "store_status_banner") {
                            Surface(
                                color = VdaaAccentContainer.copy(alpha = 0.55f),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(0.75.dp, VdaaAccent.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("play_billing_status_notice")
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Info,
                                        contentDescription = null,
                                        tint = VdaaAccent,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = bannerText,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = VdaaTextPrimary
                                    )
                                }
                            }
                        }
                    }

                    if (activeCategory == StoreCategory.COINS && showRewardedAdOption) {
                        item(key = "store_rewarded_ad") {
                            Surface(
                                color = VdaaSurface,
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(0.75.dp, VdaaTeal.copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Surface(
                                            color = VdaaTealContainer,
                                            shape = CircleShape,
                                            modifier = Modifier.size(40.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Rounded.PlayCircle,
                                                    contentDescription = null,
                                                    tint = VdaaTeal,
                                                    modifier = Modifier.size(22.dp)
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Free Bonus Coins",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = VdaaTextPrimary,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "Watch a short video for +${AdManager.REWARDED_AD_BONUS_COINS} coins",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = VdaaTextSecondary
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    OutlinedButton(
                                        onClick = onWatchRewardedAd,
                                        border = BorderStroke(1.dp, VdaaTeal),
                                        shape = RoundedCornerShape(12.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("store_watch_ad_btn")
                                    ) {
                                        Text(
                                            text = "Watch",
                                            color = VdaaTeal,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }
                        }
                    }

                    items(items, key = { it.id }) { item ->
                        val isOwnedBadge = item.category == StoreCategory.BADGES &&
                            item.badgeIdGranted != null &&
                            item.badgeIdGranted in ownership.ownedBadgeIds
                        val isEquippedBadge = isOwnedBadge &&
                            item.badgeIdGranted == ownership.equippedBadgeId
                        val isActiveSubscription = item.isSubscription &&
                            (item.id in billingState.activeSubscriptionIds ||
                                (ownership.isVipActive && ownership.vipTier == item.vipTierGranted))

                        StoreItemCard(
                            item = item,
                            displayPrice = billingState.formattedPriceFor(item),
                            isOwnedBadge = isOwnedBadge,
                            isEquippedBadge = isEquippedBadge,
                            isActiveVipTier = isActiveSubscription,
                            onBuy = { onBuyItem(item) },
                            onToggleEquip = {
                                item.badgeIdGranted?.let(onToggleEquipBadge)
                            }
                        )
                    }

                    if (activeCategory == StoreCategory.VIP) {
                        item(key = "manage_play_subscriptions") {
                            OutlinedButton(
                                onClick = {
                                    val subUrl = "https://play.google.com/store/account/subscriptions?package=${context.packageName}"
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(subUrl)))
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, VdaaOutline.copy(alpha = 0.6f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .testTag("manage_play_subscriptions_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.OpenInNew,
                                    contentDescription = null,
                                    tint = VdaaAccent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Manage Subscriptions in Google Play",
                                    color = VdaaAccent,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        item(key = "vip_subscription_disclosure") {
                            Text(
                                text = "VIP subscriptions auto-renew through Google Play unless cancelled at least 24 hours before the end of the current period. Manage or cancel anytime in Google Play → Subscriptions.",
                                style = MaterialTheme.typography.labelSmall,
                                color = VdaaTextMuted,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                        }
                    }

                    item(key = "store_footer_note") {
                        Text(
                            text = "Payments secured by Google Play Billing. Prices include applicable taxes where required. Refunds follow Google Play policies.\nContact: contact@voktalk.com · Support: support@techaasvik.com\nPowered by Techaasvik",
                            style = MaterialTheme.typography.labelSmall,
                            color = VdaaTextMuted,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StoreBalanceHeroCard(
    coinBalance: Long,
    isPremiumMember: Boolean,
    ownership: StoreOwnershipState
) {
    val vipStatusText = remember(ownership, isPremiumMember) {
        when {
            ownership.isVipActive -> {
                val dateFmt = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
                "${ownership.vipTier} VIP · Active till ${dateFmt.format(Date(ownership.vipExpiresAtEpochMs))}"
            }
            isPremiumMember -> "Premium Protection Active"
            else -> "Standard Member"
        }
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, VdaaAccent.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(
                            VdaaAccentContainer,
                            VdaaSurface
                        )
                    )
                )
                .padding(18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AccountBalanceWallet,
                            contentDescription = null,
                            tint = VdaaAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Your Balance",
                            style = MaterialTheme.typography.labelLarge,
                            color = VdaaTextSecondary
                        )
                    }
                    Text(
                        text = "$coinBalance Coins",
                        style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
                        color = VdaaGold,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = vipStatusText,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (ownership.isVipActive || isPremiumMember) VdaaTeal else VdaaTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    color = VdaaSurfaceElevated,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(0.75.dp, VdaaOutline.copy(alpha = 0.45f))
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Verified,
                            contentDescription = null,
                            tint = if (ownership.ownedBadgeIds.isNotEmpty()) VdaaAccent else VdaaTextMuted,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "${ownership.ownedBadgeIds.size} Badges",
                            style = MaterialTheme.typography.labelSmall,
                            color = VdaaTextPrimary,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StoreItemCard(
    item: StoreItem,
    displayPrice: String,
    isOwnedBadge: Boolean,
    isEquippedBadge: Boolean,
    isActiveVipTier: Boolean,
    onBuy: () -> Unit,
    onToggleEquip: () -> Unit
) {
    val isGoldenBadge = VoktalkStoreCatalog.isGoldenBadge(item.id)
    val icon: ImageVector
    val accent: Color
    val iconBg: Color
    when (item.category) {
        StoreCategory.COINS -> {
            icon = Icons.Rounded.MonetizationOn
            accent = VdaaGold
            iconBg = VdaaGoldContainer
        }
        StoreCategory.VIP -> {
            icon = Icons.Rounded.WorkspacePremium
            accent = VdaaAccent
            iconBg = VdaaAccentContainer
        }
        StoreCategory.BADGES -> {
            icon = when (item.id) {
                "badge_gold_sovereign" -> Icons.Rounded.WorkspacePremium
                "badge_gold_phoenix" -> Icons.Rounded.AutoAwesome
                "badge_gold_imperial" -> Icons.Rounded.Verified
                else -> Icons.Rounded.MilitaryTech
            }
            accent = if (isGoldenBadge) Color(0xFFFFD54F) else VdaaTeal
            iconBg = if (isGoldenBadge) Color(0xFF4A3A10) else VdaaTealContainer
        }
        StoreCategory.BUNDLES -> {
            icon = Icons.Rounded.CardGiftcard
            accent = VdaaAccent
            iconBg = VdaaAccentContainer
        }
    }

    Surface(
        color = if (isGoldenBadge) Color(0xFF3E3520) else VdaaSurface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(
            width = if (isGoldenBadge || item.highlightTag != null || isActiveVipTier) 1.25.dp else 0.75.dp,
            color = if (isGoldenBadge) {
                Color(0xFFFFD54F).copy(alpha = 0.78f)
            } else if (item.highlightTag != null || isActiveVipTier) {
                accent.copy(alpha = 0.55f)
            } else {
                VdaaOutline.copy(alpha = 0.4f)
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("store_item_${item.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        color = iconBg,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.size(46.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = VdaaTextPrimary,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            item.highlightTag?.let { tag ->
                                Surface(
                                    color = accent.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = tag,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = accent,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = item.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = VdaaTextSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                when {
                    isOwnedBadge -> {
                        if (isEquippedBadge) {
                            OutlinedButton(
                                onClick = onToggleEquip,
                                border = BorderStroke(1.dp, VdaaGreen.copy(alpha = 0.7f)),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("store_equip_${item.id}")
                            ) {
                                Text(
                                    text = "Equipped",
                                    color = VdaaGreen,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        } else {
                            Button(
                                onClick = onToggleEquip,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = VdaaTeal,
                                    contentColor = Color.White
                                ),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("store_equip_${item.id}")
                            ) {
                                Text(
                                    text = "Equip",
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                    isActiveVipTier -> {
                        OutlinedButton(
                            onClick = onBuy,
                            border = BorderStroke(1.dp, VdaaGreen.copy(alpha = 0.7f)),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("store_buy_${item.id}")
                        ) {
                            Text(
                                text = "Active",
                                color = VdaaGreen,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                    else -> {
                        Button(
                            onClick = onBuy,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (item.category == StoreCategory.COINS) VdaaAccent else accent,
                                contentColor = if (accent == VdaaGold && item.category != StoreCategory.COINS) {
                                    VdaaMidnight
                                } else {
                                    Color.White
                                }
                            ),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("store_buy_${item.id}")
                        ) {
                            Text(
                                text = displayPrice,
                                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }

            if (item.perks.isNotEmpty()) {
                HorizontalDivider(color = VdaaOutline.copy(alpha = 0.25f))
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    item.perks.forEach { perk ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = VdaaTeal,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = perk,
                                style = MaterialTheme.typography.bodySmall,
                                color = VdaaTextSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}
