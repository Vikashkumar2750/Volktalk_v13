package com.example.data.payments

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.ConsumeParams
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map

private val Context.storeOwnershipDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "voktalk_store_ownership"
)

enum class StoreCategory(val label: String) {
    COINS("Coins"),
    VIP("VIP"),
    BADGES("Badges"),
    BUNDLES("Bundles")
}

data class StoreItem(
    val id: String,
    val category: StoreCategory,
    val title: String,
    val subtitle: String,
    val fallbackPriceInr: Int,
    val isConsumable: Boolean,
    val isSubscription: Boolean = false,
    val billingPeriodLabel: String = "",
    val coinsGranted: Long = 0L,
    val vipTierGranted: String? = null,
    val vipDaysGranted: Int = 0,
    val badgeIdGranted: String? = null,
    val highlightTag: String? = null,
    val perks: List<String> = emptyList()
) {
    val productType: String
        get() = if (isSubscription) BillingClient.ProductType.SUBS else BillingClient.ProductType.INAPP

    val fallbackFormattedPrice: String
        get() = if (billingPeriodLabel.isNotBlank()) {
            "₹$fallbackPriceInr$billingPeriodLabel"
        } else {
            "₹$fallbackPriceInr"
        }
}

data class StoreOwnershipState(
    val vipTier: String = "",
    val vipExpiresAtEpochMs: Long = 0L,
    val ownedBadgeIds: Set<String> = emptySet(),
    val equippedBadgeId: String = "",
    val profilePhotoPath: String = ""
) {
    val isVipActive: Boolean
        get() = vipTier.isNotBlank() && vipExpiresAtEpochMs > System.currentTimeMillis()
}

object VoktalkStoreCatalog {
    val coinPacks: List<StoreItem> = listOf(
        StoreItem(
            id = "coins_100",
            category = StoreCategory.COINS,
            title = "100 Coins",
            subtitle = "Starter pack for quick room gifts",
            fallbackPriceInr = 29,
            isConsumable = true,
            coinsGranted = 100L
        ),
        StoreItem(
            id = "coins_500",
            category = StoreCategory.COINS,
            title = "500 Coins",
            subtitle = "Popular pack · +50 bonus coins included",
            fallbackPriceInr = 99,
            isConsumable = true,
            coinsGranted = 550L,
            highlightTag = "Popular"
        ),
        StoreItem(
            id = "coins_1200",
            category = StoreCategory.COINS,
            title = "1,200 Coins",
            subtitle = "Best value · +200 bonus coins included",
            fallbackPriceInr = 199,
            isConsumable = true,
            coinsGranted = 1400L,
            highlightTag = "Best value"
        ),
        StoreItem(
            id = "coins_3000",
            category = StoreCategory.COINS,
            title = "3,000 Coins",
            subtitle = "Creator pack · +600 bonus coins included",
            fallbackPriceInr = 449,
            isConsumable = true,
            coinsGranted = 3600L
        )
    )

    // Real Google Play Subscriptions (ProductType.SUBS)
    val vipPasses: List<StoreItem> = listOf(
        StoreItem(
            id = "vip_silver_30",
            category = StoreCategory.VIP,
            title = "Silver VIP",
            subtitle = "Monthly auto-renewing pass · Cancel anytime",
            fallbackPriceInr = 149,
            isConsumable = false,
            isSubscription = true,
            billingPeriodLabel = "/mo",
            coinsGranted = 250L,
            vipTierGranted = "SILVER",
            vipDaysGranted = 30,
            perks = listOf(
                "Premium room removal protection",
                "Silver VIP avatar ring",
                "250 bonus coins included each cycle"
            )
        ),
        StoreItem(
            id = "vip_gold_30",
            category = StoreCategory.VIP,
            title = "Gold VIP",
            subtitle = "Monthly auto-renewing pass · Cancel anytime",
            fallbackPriceInr = 299,
            isConsumable = false,
            isSubscription = true,
            billingPeriodLabel = "/mo",
            coinsGranted = 700L,
            vipTierGranted = "GOLD",
            vipDaysGranted = 30,
            highlightTag = "MOST LOVED",
            perks = listOf(
                "All Silver VIP benefits",
                "Gold VIP profile & avatar aura",
                "700 bonus coins included each cycle"
            )
        ),
        StoreItem(
            id = "vip_diamond_90",
            category = StoreCategory.VIP,
            title = "Diamond VIP",
            subtitle = "Quarterly auto-renewing pass · Cancel anytime",
            fallbackPriceInr = 699,
            isConsumable = false,
            isSubscription = true,
            billingPeriodLabel = "/3 mo",
            coinsGranted = 2000L,
            vipTierGranted = "DIAMOND",
            vipDaysGranted = 90,
            highlightTag = "BEST VIP",
            perks = listOf(
                "All Gold VIP benefits for 3 months",
                "Diamond VIP crown styling",
                "2,000 bonus coins included each cycle"
            )
        )
    )

    val badges: List<StoreItem> = listOf(
        StoreItem(
            id = "badge_verified_voice",
            category = StoreCategory.BADGES,
            title = "Verified Voice",
            subtitle = "Clean blue voice crest on your profile",
            fallbackPriceInr = 49,
            isConsumable = false,
            badgeIdGranted = "badge_verified_voice"
        ),
        StoreItem(
            id = "badge_host_star",
            category = StoreCategory.BADGES,
            title = "Host Star",
            subtitle = "Show off your live room hosting status",
            fallbackPriceInr = 79,
            isConsumable = false,
            badgeIdGranted = "badge_host_star",
            highlightTag = "NEW"
        ),
        StoreItem(
            id = "badge_royal_crown",
            category = StoreCategory.BADGES,
            title = "Royal Crown",
            subtitle = "Signature gold crown badge",
            fallbackPriceInr = 129,
            isConsumable = false,
            badgeIdGranted = "badge_royal_crown"
        ),
        StoreItem(
            id = "badge_supporter",
            category = StoreCategory.BADGES,
            title = "Early Supporter",
            subtitle = "Exclusive Voktalk community emblem",
            fallbackPriceInr = 99,
            isConsumable = false,
            badgeIdGranted = "badge_supporter"
        ),
        StoreItem(
            id = "badge_gold_sovereign",
            category = StoreCategory.BADGES,
            title = "Golden Sovereign",
            subtitle = "Luxury 24K brushed gold crest · Premium flair",
            fallbackPriceInr = 149,
            isConsumable = false,
            badgeIdGranted = "badge_gold_sovereign",
            highlightTag = "GOLDEN"
        ),
        StoreItem(
            id = "badge_gold_phoenix",
            category = StoreCategory.BADGES,
            title = "Golden Phoenix",
            subtitle = "Radiant gold wing emblem · Stand out in every room",
            fallbackPriceInr = 199,
            isConsumable = false,
            badgeIdGranted = "badge_gold_phoenix",
            highlightTag = "GOLDEN"
        ),
        StoreItem(
            id = "badge_gold_imperial",
            category = StoreCategory.BADGES,
            title = "Golden Imperial",
            subtitle = "Elite collector gold seal · Limited edition look",
            fallbackPriceInr = 249,
            isConsumable = false,
            badgeIdGranted = "badge_gold_imperial",
            highlightTag = "GOLDEN"
        )
    )

    val bundles: List<StoreItem> = listOf(
        StoreItem(
            id = "bundle_starter",
            category = StoreCategory.BUNDLES,
            title = "Starter Bundle",
            subtitle = "Coins + Verified Voice badge",
            fallbackPriceInr = 119,
            isConsumable = true,
            coinsGranted = 600L,
            badgeIdGranted = "badge_verified_voice",
            perks = listOf("600 Coins", "Verified Voice Badge", "Save ₹29")
        ),
        StoreItem(
            id = "bundle_creator",
            category = StoreCategory.BUNDLES,
            title = "Creator Bundle",
            subtitle = "30-day Silver VIP perk + Coins + Host Star badge",
            fallbackPriceInr = 249,
            isConsumable = true,
            coinsGranted = 1200L,
            vipTierGranted = "SILVER",
            vipDaysGranted = 30,
            badgeIdGranted = "badge_host_star",
            highlightTag = "SAVE 35%",
            perks = listOf("1,200 Coins", "30-Day Silver VIP Perk", "Host Star Badge")
        ),
        StoreItem(
            id = "bundle_legend",
            category = StoreCategory.BUNDLES,
            title = "Legend Bundle",
            subtitle = "30-day Gold VIP perk + 3,000 Coins + Royal Crown",
            fallbackPriceInr = 549,
            isConsumable = true,
            coinsGranted = 3000L,
            vipTierGranted = "GOLD",
            vipDaysGranted = 30,
            badgeIdGranted = "badge_royal_crown",
            highlightTag = "ULTIMATE",
            perks = listOf("3,000 Coins", "30-Day Gold VIP Perk", "Royal Crown Badge")
        )
    )

    val inAppItems: List<StoreItem> = coinPacks + badges + bundles
    val subscriptionItems: List<StoreItem> = vipPasses
    val allItems: List<StoreItem> = inAppItems + subscriptionItems

    fun findById(id: String): StoreItem? = allItems.firstOrNull { it.id == id }

    fun itemsFor(category: StoreCategory): List<StoreItem> = when (category) {
        StoreCategory.COINS -> coinPacks
        StoreCategory.VIP -> vipPasses
        StoreCategory.BADGES -> badges
        StoreCategory.BUNDLES -> bundles
    }

    fun badgeLabel(badgeId: String): String = when (badgeId) {
        "badge_verified_voice" -> "Verified Voice"
        "badge_host_star" -> "Host Star"
        "badge_royal_crown" -> "Royal Crown"
        "badge_supporter" -> "Early Supporter"
        "badge_gold_sovereign" -> "Golden Sovereign"
        "badge_gold_phoenix" -> "Golden Phoenix"
        "badge_gold_imperial" -> "Golden Imperial"
        else -> ""
    }

    fun isGoldenBadge(badgeId: String): Boolean = badgeId in setOf(
        "badge_gold_sovereign",
        "badge_gold_phoenix",
        "badge_gold_imperial"
    )
}

class StoreOwnershipStore(
    context: Context,
    private val userId: String
) {
    private val appContext = context.applicationContext

    private val vipTierKey = stringPreferencesKey("vip_tier_$userId")
    private val vipExpiryKey = longPreferencesKey("vip_expiry_$userId")
    private val ownedBadgesKey = stringSetPreferencesKey("owned_badges_$userId")
    private val equippedBadgeKey = stringPreferencesKey("equipped_badge_$userId")
    private val processedTokensKey = stringSetPreferencesKey("processed_purchase_tokens_$userId")
    private val profilePhotoKey = stringPreferencesKey("profile_photo_path_$userId")

    val ownershipFlow: Flow<StoreOwnershipState> = appContext.storeOwnershipDataStore.data.map { prefs ->
        StoreOwnershipState(
            vipTier = prefs[vipTierKey].orEmpty(),
            vipExpiresAtEpochMs = prefs[vipExpiryKey] ?: 0L,
            ownedBadgeIds = prefs[ownedBadgesKey].orEmpty(),
            equippedBadgeId = prefs[equippedBadgeKey].orEmpty(),
            profilePhotoPath = prefs[profilePhotoKey].orEmpty()
        )
    }

    suspend fun saveProfilePhotoPath(path: String) {
        appContext.storeOwnershipDataStore.edit { prefs ->
            prefs[profilePhotoKey] = path
        }
    }

    /**
     * Marks a Google Play purchase token as processed so restoring already-active
     * subscriptions never double-credits bonus coins or extends expiry twice.
     * Returns true only the first time a token is recorded.
     */
    suspend fun recordPurchaseIfNew(item: StoreItem, purchaseToken: String): Boolean {
        var applied = false
        appContext.storeOwnershipDataStore.edit { prefs ->
            val processed = prefs[processedTokensKey].orEmpty()
            val tokenKey = purchaseToken.trim()
            if (tokenKey.isNotBlank() && tokenKey in processed) {
                applied = false
                return@edit
            }
            if (tokenKey.isNotBlank()) {
                val trimmed = (processed + tokenKey).toList().takeLast(60).toSet()
                prefs[processedTokensKey] = trimmed
            }
            item.vipTierGranted?.let { tier ->
                val now = System.currentTimeMillis()
                val currentExpiry = prefs[vipExpiryKey] ?: 0L
                val base = if (currentExpiry > now) currentExpiry else now
                val additionalMs = item.vipDaysGranted.coerceAtLeast(1) * 86_400_000L
                prefs[vipTierKey] = tier
                prefs[vipExpiryKey] = base + additionalMs
            }
            item.badgeIdGranted?.let { badgeId ->
                val current = prefs[ownedBadgesKey].orEmpty()
                prefs[ownedBadgesKey] = current + badgeId
                if (prefs[equippedBadgeKey].isNullOrBlank()) {
                    prefs[equippedBadgeKey] = badgeId
                }
            }
            applied = true
        }
        return applied
    }

    suspend fun toggleEquipBadge(badgeId: String) {
        appContext.storeOwnershipDataStore.edit { prefs ->
            val owned = prefs[ownedBadgesKey].orEmpty()
            if (badgeId !in owned) return@edit
            val current = prefs[equippedBadgeKey].orEmpty()
            prefs[equippedBadgeKey] = if (current == badgeId) "" else badgeId
        }
    }
}

sealed class PlayBillingLaunchResult {
    data object Launched : PlayBillingLaunchResult()
    data class Unavailable(val message: String) : PlayBillingLaunchResult()
}

data class PlayBillingSnapshot(
    val isConnected: Boolean = false,
    val isQuerying: Boolean = false,
    val productsById: Map<String, ProductDetails> = emptyMap(),
    val activeSubscriptionIds: Set<String> = emptySet(),
    val statusMessage: String? = null
) {
    val hasLiveCatalog: Boolean get() = productsById.isNotEmpty()

    fun formattedPriceFor(item: StoreItem): String {
        val details = productsById[item.id] ?: return item.fallbackFormattedPrice
        return if (item.isSubscription) {
            val phase = details.subscriptionOfferDetails
                ?.firstOrNull()
                ?.pricingPhases
                ?.pricingPhaseList
                ?.lastOrNull()
            if (phase != null) {
                "${phase.formattedPrice}${item.billingPeriodLabel}"
            } else {
                item.fallbackFormattedPrice
            }
        } else {
            details.oneTimePurchaseOfferDetails?.formattedPrice ?: item.fallbackFormattedPrice
        }
    }
}

/**
 * Google Play Billing Library (v9.2.1, compliant with Google Play's v8+ mandate) manager
 * handling:
 * - Consumable Coin Recharges & Bundles (`ProductType.INAPP` + `consumeAsync`)
 * - Non-consumable Profile Badges (`ProductType.INAPP` + `acknowledgePurchase`)
 * - Auto-renewing VIP Subscriptions (`ProductType.SUBS` + `offerToken` + `acknowledgePurchase`)
 */
class PlayBillingManager(
    context: Context,
    private val onPurchaseCompleted: (item: StoreItem, orderRef: String, purchaseToken: String) -> Unit,
    private val onBillingMessage: (message: String) -> Unit
) : PurchasesUpdatedListener {

    companion object {
        private const val TAG = "VoktalkPlayBilling"
    }

    private val appContext = context.applicationContext
    private val _state = MutableStateFlow(PlayBillingSnapshot())
    val state: StateFlow<PlayBillingSnapshot> = _state.asStateFlow()

    private val billingClient: BillingClient = BillingClient.newBuilder(appContext)
        .setListener(this)
        .enableAutoServiceReconnection()
        .enablePendingPurchases(
            PendingPurchasesParams.newBuilder()
                .enableOneTimeProducts()
                .build()
        )
        .build()

    fun connectAndSync() {
        if (billingClient.isReady) {
            queryAllProductsAndPurchases(userInitiatedRestore = false)
            return
        }
        _state.value = _state.value.copy(isQuerying = true, statusMessage = null)
        try {
            billingClient.startConnection(object : BillingClientStateListener {
                override fun onBillingSetupFinished(result: BillingResult) {
                    if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                        _state.value = _state.value.copy(isConnected = true)
                        queryAllProductsAndPurchases(userInitiatedRestore = false)
                    } else {
                        Log.w(TAG, "Billing setup unavailable: ${result.debugMessage}")
                        _state.value = _state.value.copy(
                            isConnected = false,
                            isQuerying = false,
                            statusMessage = "Google Play Billing is unavailable on this device. Install Voktalk from Google Play to purchase."
                        )
                    }
                }

                override fun onBillingServiceDisconnected() {
                    _state.value = _state.value.copy(isConnected = false, isQuerying = false)
                }
            })
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start BillingClient", e)
            _state.value = _state.value.copy(
                isConnected = false,
                isQuerying = false,
                statusMessage = "Could not connect to Google Play Billing."
            )
        }
    }

    fun restorePurchases() {
        if (!billingClient.isReady) {
            connectAndSync()
            onBillingMessage("Connecting to Google Play to restore purchases...")
            return
        }
        queryAllProductsAndPurchases(userInitiatedRestore = true)
    }

    private fun queryAllProductsAndPurchases(userInitiatedRestore: Boolean) {
        _state.value = _state.value.copy(isQuerying = true)

        val inAppProducts = VoktalkStoreCatalog.inAppItems.map { item ->
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(item.id)
                .setProductType(BillingClient.ProductType.INAPP)
                .build()
        }
        val subsProducts = VoktalkStoreCatalog.subscriptionItems.map { item ->
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(item.id)
                .setProductType(BillingClient.ProductType.SUBS)
                .build()
        }

        val mergedMap = LinkedHashMap<String, ProductDetails>()
        var remainingQueries = 2

        fun finishQueryPass() {
            val done = synchronized(mergedMap) {
                remainingQueries -= 1
                remainingQueries <= 0
            }
            if (done) {
                val snapshotMap = synchronized(mergedMap) { mergedMap.toMap() }
                _state.value = _state.value.copy(
                    isConnected = true,
                    isQuerying = false,
                    productsById = snapshotMap,
                    statusMessage = if (snapshotMap.isEmpty()) {
                        "Store products are not live in Google Play Console yet. Create the In-app products & VIP subscriptions in Play Console to enable purchases."
                    } else {
                        null
                    }
                )
            }
        }

        billingClient.queryProductDetailsAsync(
            QueryProductDetailsParams.newBuilder().setProductList(inAppProducts).build()
        ) { result, productDetailsResult ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                synchronized(mergedMap) {
                    productDetailsResult.productDetailsList.forEach { mergedMap[it.productId] = it }
                }
            }
            finishQueryPass()
        }

        billingClient.queryProductDetailsAsync(
            QueryProductDetailsParams.newBuilder().setProductList(subsProducts).build()
        ) { result, productDetailsResult ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                synchronized(mergedMap) {
                    productDetailsResult.productDetailsList.forEach { mergedMap[it.productId] = it }
                }
            }
            finishQueryPass()
        }

        // Restore active INAPP & SUBS purchases
        billingClient.queryPurchasesAsync(
            QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.INAPP).build()
        ) { result, purchases ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                purchases.forEach { handlePurchase(it, silentIfAlreadyProcessed = !userInitiatedRestore) }
            }
        }

        billingClient.queryPurchasesAsync(
            QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.SUBS).build()
        ) { result, purchases ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                val activeSubs = purchases
                    .filter { it.purchaseState == Purchase.PurchaseState.PURCHASED }
                    .flatMap { it.products }
                    .toSet()
                _state.value = _state.value.copy(activeSubscriptionIds = activeSubs)
                purchases.forEach { handlePurchase(it, silentIfAlreadyProcessed = !userInitiatedRestore) }
                if (userInitiatedRestore) {
                    onBillingMessage(
                        if (activeSubs.isNotEmpty() || purchases.isNotEmpty()) {
                            "Purchases synced with Google Play."
                        } else {
                            "No active Google Play purchases found for this account."
                        }
                    )
                }
            } else if (userInitiatedRestore) {
                onBillingMessage("Could not restore purchases right now. Please try again.")
            }
        }
    }

    fun launchPurchase(activity: Activity?, item: StoreItem): PlayBillingLaunchResult {
        if (activity == null || activity.isFinishing || activity.isDestroyed) {
            return PlayBillingLaunchResult.Unavailable("Unable to open Google Play checkout right now.")
        }
        if (!billingClient.isReady) {
            connectAndSync()
            return PlayBillingLaunchResult.Unavailable(
                "Connecting to Google Play Billing. Please try again in a moment."
            )
        }
        val details = _state.value.productsById[item.id]
            ?: return PlayBillingLaunchResult.Unavailable(
                if (item.isSubscription) {
                    "Subscription '${item.id}' is not active in Google Play Console yet. Create it under Monetize → Products → Subscriptions."
                } else {
                    "Product '${item.id}' is not active in Google Play Console yet. Create it under Monetize → Products → In-app products."
                }
            )

        val productParamsBuilder = BillingFlowParams.ProductDetailsParams.newBuilder()
            .setProductDetails(details)

        if (item.isSubscription) {
            val offerToken = details.subscriptionOfferDetails?.firstOrNull()?.offerToken
                ?: return PlayBillingLaunchResult.Unavailable(
                    "No active base plan or offer found for '${item.id}' in Google Play Console."
                )
            productParamsBuilder.setOfferToken(offerToken)
        }

        val flowParams = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(productParamsBuilder.build()))
            .build()

        val result = billingClient.launchBillingFlow(activity, flowParams)
        return if (result.responseCode == BillingClient.BillingResponseCode.OK) {
            PlayBillingLaunchResult.Launched
        } else {
            PlayBillingLaunchResult.Unavailable(
                result.debugMessage.ifBlank { "Google Play checkout could not be started." }
            )
        }
    }

    override fun onPurchasesUpdated(billingResult: BillingResult, purchases: MutableList<Purchase>?) {
        when (billingResult.responseCode) {
            BillingClient.BillingResponseCode.OK -> {
                purchases.orEmpty().forEach { handlePurchase(it, silentIfAlreadyProcessed = false) }
            }
            BillingClient.BillingResponseCode.USER_CANCELED -> {
                onBillingMessage("Purchase cancelled.")
            }
            BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED -> {
                onBillingMessage("You already own this item. Syncing your account...")
                queryAllProductsAndPurchases(userInitiatedRestore = true)
            }
            else -> {
                onBillingMessage(
                    billingResult.debugMessage.ifBlank { "Purchase could not be completed." }
                )
            }
        }
    }

    private fun handlePurchase(purchase: Purchase, silentIfAlreadyProcessed: Boolean) {
        if (purchase.purchaseState != Purchase.PurchaseState.PURCHASED) {
            if (purchase.purchaseState == Purchase.PurchaseState.PENDING && !silentIfAlreadyProcessed) {
                onBillingMessage("Payment pending in Google Play. Items will unlock once confirmed.")
            }
            return
        }

        val item = purchase.products.firstNotNullOfOrNull { VoktalkStoreCatalog.findById(it) } ?: return
        val orderRef = purchase.orderId?.takeIf { it.isNotBlank() } ?: purchase.purchaseToken.take(12)

        if (item.isConsumable) {
            val consumeParams = ConsumeParams.newBuilder()
                .setPurchaseToken(purchase.purchaseToken)
                .build()
            billingClient.consumeAsync(consumeParams) { consumeResult, _ ->
                if (consumeResult.responseCode == BillingClient.BillingResponseCode.OK) {
                    onPurchaseCompleted(item, orderRef, purchase.purchaseToken)
                } else if (!silentIfAlreadyProcessed) {
                    onBillingMessage("Could not finalize purchase. It will retry automatically.")
                }
            }
        } else {
            if (item.isSubscription) {
                _state.value = _state.value.copy(
                    activeSubscriptionIds = _state.value.activeSubscriptionIds + item.id
                )
            }
            if (!purchase.isAcknowledged) {
                val ackParams = AcknowledgePurchaseParams.newBuilder()
                    .setPurchaseToken(purchase.purchaseToken)
                    .build()
                billingClient.acknowledgePurchase(ackParams) { ackResult ->
                    if (ackResult.responseCode == BillingClient.BillingResponseCode.OK) {
                        onPurchaseCompleted(item, orderRef, purchase.purchaseToken)
                    } else if (!silentIfAlreadyProcessed) {
                        onBillingMessage("Could not confirm purchase. Please tap Restore.")
                    }
                }
            } else {
                // Already acknowledged (e.g. restored across reinstall) — idempotently ensure unlocked
                onPurchaseCompleted(item, orderRef, purchase.purchaseToken)
            }
        }
    }

    fun endConnection() {
        try {
            billingClient.endConnection()
        } catch (_: Exception) {
        }
    }
}
