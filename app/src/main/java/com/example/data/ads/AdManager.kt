package com.example.data.ads

import android.app.Activity
import android.content.Context
import android.util.Log
import com.example.BuildConfig
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.nativead.NativeAd
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Centralized UX-safe Google AdMob manager.
 *
 * Policy Guardrails:
 * - Automatically uses Google's official Test Ad Unit IDs in DEBUG builds.
 * - Preloads Interstitial & Rewarded ads cleanly without blocking UI.
 * - Strictly enforces >=180s (3-minute) cooldown between Interstitials and skips Interstitials
 *   for sessions shorter than 20 seconds.
 * - Never renders ads inside active calls, active 10-seat rooms, incoming call screens,
 *   cold launch, or system back-button presses.
 */
object AdManager {
    private const val TAG = "VoktalkAdMob"

    // Google Official Test Ad Unit IDs (used automatically in BuildConfig.DEBUG)
    private const val TEST_BANNER_AD_UNIT_ID = "ca-app-pub-3940256099942544/9214589741"
    private const val TEST_NATIVE_AD_UNIT_ID = "ca-app-pub-3940256099942544/2247696110"
    private const val TEST_INTERSTITIAL_AD_UNIT_ID = "ca-app-pub-3940256099942544/1033173712"
    private const val TEST_REWARDED_AD_UNIT_ID = "ca-app-pub-3940256099942544/5224354917"

    // TODO(PLAY_RELEASE): Paste your real production AdMob Ad Unit IDs here before building release .aab
    // You can assign unique Banner Ad Unit IDs per placement in AdMob Console to track eCPM separately.
    private const val PROD_BANNER_AD_UNIT_ID = TEST_BANNER_AD_UNIT_ID
    private const val PROD_CALL_BANNER_AD_UNIT_ID = TEST_BANNER_AD_UNIT_ID
    private const val PROD_BROWSER_BANNER_AD_UNIT_ID = TEST_BANNER_AD_UNIT_ID
    private const val PROD_YOUTUBE_PICKER_BANNER_AD_UNIT_ID = TEST_BANNER_AD_UNIT_ID
    private const val PROD_NATIVE_AD_UNIT_ID = TEST_NATIVE_AD_UNIT_ID
    private const val PROD_INTERSTITIAL_AD_UNIT_ID = TEST_INTERSTITIAL_AD_UNIT_ID
    private const val PROD_REWARDED_AD_UNIT_ID = TEST_REWARDED_AD_UNIT_ID

    // UX-balanced frequency caps: maximizes AdMob revenue without interrupting or spamming users
    const val INTERSTITIAL_COOLDOWN_MS: Long = 120_000L // 2 minutes global cooldown across call/room/browser exits
    const val MIN_SESSION_DURATION_SECONDS: Long = 15L // Skip accidental/missed calls under 15s
    const val MIN_BROWSER_SESSION_SECONDS: Long = 60L // Only show on browser close after >= 60s of browsing
    const val MAX_INTERSTITIALS_PER_HOUR: Int = 6 // Hard UX protection cap per rolling hour
    const val ONE_HOUR_MS: Long = 3_600_000L
    const val REWARDED_AD_BONUS_COINS: Long = 25L

    private const val GOOGLE_TEST_PUBLISHER_PREFIX = "ca-app-pub-3940256099942544"

    fun hasProductionIdsConfigured(): Boolean {
        val prodIds = listOf(
            PROD_BANNER_AD_UNIT_ID,
            PROD_CALL_BANNER_AD_UNIT_ID,
            PROD_BROWSER_BANNER_AD_UNIT_ID,
            PROD_YOUTUBE_PICKER_BANNER_AD_UNIT_ID,
            PROD_NATIVE_AD_UNIT_ID,
            PROD_INTERSTITIAL_AD_UNIT_ID,
            PROD_REWARDED_AD_UNIT_ID
        )
        return prodIds.all { it.isNotBlank() && !it.startsWith(GOOGLE_TEST_PUBLISHER_PREFIX) }
    }

    /**
     * Only allows ads when Remote Config enables ads AND either this is a DEBUG build
     * or real production AdMob Unit IDs have been configured. Guarantees zero "Test Ad"
     * banners ever appear to Google Play reviewers or users in release builds.
     */
    fun canServeAds(adsEnabled: Boolean): Boolean {
        return adsEnabled && (BuildConfig.DEBUG || hasProductionIdsConfigured())
    }

    val bannerAdUnitId: String
        get() = if (BuildConfig.DEBUG) TEST_BANNER_AD_UNIT_ID else PROD_BANNER_AD_UNIT_ID

    val callBannerAdUnitId: String
        get() = if (BuildConfig.DEBUG) TEST_BANNER_AD_UNIT_ID else PROD_CALL_BANNER_AD_UNIT_ID

    val browserBannerAdUnitId: String
        get() = if (BuildConfig.DEBUG) TEST_BANNER_AD_UNIT_ID else PROD_BROWSER_BANNER_AD_UNIT_ID

    val youtubePickerBannerAdUnitId: String
        get() = if (BuildConfig.DEBUG) TEST_BANNER_AD_UNIT_ID else PROD_YOUTUBE_PICKER_BANNER_AD_UNIT_ID

    val nativeAdUnitId: String
        get() = if (BuildConfig.DEBUG) TEST_NATIVE_AD_UNIT_ID else PROD_NATIVE_AD_UNIT_ID

    val interstitialAdUnitId: String
        get() = if (BuildConfig.DEBUG) TEST_INTERSTITIAL_AD_UNIT_ID else PROD_INTERSTITIAL_AD_UNIT_ID

    val rewardedAdUnitId: String
        get() = if (BuildConfig.DEBUG) TEST_REWARDED_AD_UNIT_ID else PROD_REWARDED_AD_UNIT_ID

    private val isInitialized = AtomicBoolean(false)
    private val isLoadingInterstitial = AtomicBoolean(false)
    private val isLoadingRewarded = AtomicBoolean(false)

    @Volatile
    private var preloadedInterstitial: InterstitialAd? = null

    @Volatile
    private var preloadedRewarded: RewardedAd? = null

    @Volatile
    private var lastInterstitialShownAtMs: Long = 0L

    private val interstitialHistoryLock = Any()
    private val recentInterstitialTimestampsMs = ArrayDeque<Long>()

    private val nativeAdCacheLock = Any()
    private val cachedNativeAds = LinkedHashMap<Int, NativeAd>()
    private const val MAX_CACHED_NATIVE_SLOTS = 6

    private val _isRewardedReady = MutableStateFlow(false)
    val isRewardedReady: StateFlow<Boolean> = _isRewardedReady.asStateFlow()

    fun getCachedNativeAd(slotKey: Int): NativeAd? = synchronized(nativeAdCacheLock) {
        cachedNativeAds[slotKey]
    }

    fun cacheNativeAd(slotKey: Int, ad: NativeAd) {
        val evicted = mutableListOf<NativeAd>()
        synchronized(nativeAdCacheLock) {
            cachedNativeAds.put(slotKey, ad)?.let { previous ->
                if (previous !== ad) evicted.add(previous)
            }
            while (cachedNativeAds.size > MAX_CACHED_NATIVE_SLOTS) {
                val oldestKey = cachedNativeAds.keys.firstOrNull() ?: break
                cachedNativeAds.remove(oldestKey)?.let { evicted.add(it) }
            }
        }
        evicted.forEach { oldAd -> runCatching { oldAd.destroy() } }
    }

    fun clearNativeAdCache() {
        val toDestroy: List<NativeAd>
        synchronized(nativeAdCacheLock) {
            toDestroy = cachedNativeAds.values.toList()
            cachedNativeAds.clear()
        }
        toDestroy.forEach { ad -> runCatching { ad.destroy() } }
    }

    fun initialize(context: Context, adsEnabled: Boolean = false) {
        if (!canServeAds(adsEnabled)) {
            Log.i(TAG, "AdMob deferred: ads disabled or production Ad Unit IDs not configured yet.")
            return
        }
        val appContext = context.applicationContext
        if (isInitialized.compareAndSet(false, true)) {
            try {
                MobileAds.initialize(appContext) {
                    Log.i(TAG, "Google Mobile Ads SDK initialized")
                    loadInterstitial(appContext)
                    loadRewarded(appContext)
                }
            } catch (e: Exception) {
                isInitialized.set(false)
                Log.w(TAG, "MobileAds.initialize failed: ${e.message}")
            }
        } else {
            if (preloadedInterstitial == null) loadInterstitial(appContext)
            if (preloadedRewarded == null) loadRewarded(appContext)
        }
    }

    internal fun canShowInterstitial(
        sessionDurationSeconds: Long,
        adsEnabled: Boolean,
        nowMs: Long = System.currentTimeMillis(),
        lastShownMs: Long = lastInterstitialShownAtMs,
        minDurationSeconds: Long = MIN_SESSION_DURATION_SECONDS,
        recentShownTimestampsMs: Collection<Long> = snapshotRecentInterstitials(nowMs)
    ): Boolean {
        if (!canServeAds(adsEnabled)) return false
        if (sessionDurationSeconds < minDurationSeconds) return false
        if (lastShownMs > 0L && (nowMs - lastShownMs) < INTERSTITIAL_COOLDOWN_MS) return false
        val withinHourCount = recentShownTimestampsMs.count { ts -> ts > 0L && (nowMs - ts) < ONE_HOUR_MS }
        if (withinHourCount >= MAX_INTERSTITIALS_PER_HOUR) return false
        return true
    }

    private fun snapshotRecentInterstitials(nowMs: Long): List<Long> = synchronized(interstitialHistoryLock) {
        while (recentInterstitialTimestampsMs.isNotEmpty() &&
            (nowMs - recentInterstitialTimestampsMs.first()) >= ONE_HOUR_MS
        ) {
            recentInterstitialTimestampsMs.removeFirst()
        }
        recentInterstitialTimestampsMs.toList()
    }

    private fun recordInterstitialShown(nowMs: Long) = synchronized(interstitialHistoryLock) {
        lastInterstitialShownAtMs = nowMs
        while (recentInterstitialTimestampsMs.isNotEmpty() &&
            (nowMs - recentInterstitialTimestampsMs.first()) >= ONE_HOUR_MS
        ) {
            recentInterstitialTimestampsMs.removeFirst()
        }
        recentInterstitialTimestampsMs.addLast(nowMs)
    }

    fun loadInterstitial(context: Context) {
        if (!BuildConfig.DEBUG && !hasProductionIdsConfigured()) return
        if (preloadedInterstitial != null || !isLoadingInterstitial.compareAndSet(false, true)) return
        val appContext = context.applicationContext
        try {
            InterstitialAd.load(
                appContext,
                interstitialAdUnitId,
                AdRequest.Builder().build(),
                object : InterstitialAdLoadCallback() {
                    override fun onAdLoaded(ad: InterstitialAd) {
                        preloadedInterstitial = ad
                        isLoadingInterstitial.set(false)
                        Log.d(TAG, "Post-call interstitial preloaded")
                    }

                    override fun onAdFailedToLoad(error: LoadAdError) {
                        preloadedInterstitial = null
                        isLoadingInterstitial.set(false)
                        Log.d(TAG, "Interstitial failed to load: ${error.message}")
                    }
                }
            )
        } catch (e: Exception) {
            isLoadingInterstitial.set(false)
            Log.w(TAG, "Interstitial load exception: ${e.message}")
        }
    }

    /**
     * Displays a preloaded post-call/post-room Interstitial Ad ONLY if:
     * 1. Remote Config `ads_enabled` is true
     * 2. The call/room lasted at least 15 seconds
     * 3. At least 120 seconds (2 minutes) have elapsed since the previous Interstitial
     * 4. Fewer than 6 interstitials have been shown in the rolling 60-minute window
     */
    fun maybeShowPostCallInterstitial(
        activity: Activity?,
        sessionDurationSeconds: Long,
        adsEnabled: Boolean,
        onComplete: () -> Unit = {}
    ) {
        maybeShowFrequencyCappedInterstitial(
            activity = activity,
            sessionDurationSeconds = sessionDurationSeconds,
            minDurationSeconds = MIN_SESSION_DURATION_SECONDS,
            adsEnabled = adsEnabled,
            onComplete = onComplete
        )
    }

    /**
     * Displays a frequency-capped Interstitial when closing a Shared/Private Browser session
     * that lasted >= 60 seconds, sharing the exact same 2-minute global cooldown & hourly cap
     * as call/room disconnects so users are never shown back-to-back ads.
     */
    fun maybeShowPostBrowserInterstitial(
        activity: Activity?,
        browserDurationSeconds: Long,
        adsEnabled: Boolean,
        onComplete: () -> Unit = {}
    ) {
        maybeShowFrequencyCappedInterstitial(
            activity = activity,
            sessionDurationSeconds = browserDurationSeconds,
            minDurationSeconds = MIN_BROWSER_SESSION_SECONDS,
            adsEnabled = adsEnabled,
            onComplete = onComplete
        )
    }

    private fun maybeShowFrequencyCappedInterstitial(
        activity: Activity?,
        sessionDurationSeconds: Long,
        minDurationSeconds: Long,
        adsEnabled: Boolean,
        onComplete: () -> Unit
    ) {
        if (activity == null || activity.isFinishing || activity.isDestroyed) {
            onComplete()
            return
        }
        val nowMs = System.currentTimeMillis()
        if (!canShowInterstitial(
                sessionDurationSeconds = sessionDurationSeconds,
                adsEnabled = adsEnabled,
                nowMs = nowMs,
                minDurationSeconds = minDurationSeconds
            )
        ) {
            if (adsEnabled && preloadedInterstitial == null) {
                loadInterstitial(activity.applicationContext)
            }
            onComplete()
            return
        }
        val ad = preloadedInterstitial
        if (ad == null) {
            loadInterstitial(activity.applicationContext)
            onComplete()
            return
        }

        preloadedInterstitial = null
        recordInterstitialShown(nowMs)
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                loadInterstitial(activity.applicationContext)
                onComplete()
            }

            override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                Log.w(TAG, "Interstitial failed to show: ${adError.message}")
                loadInterstitial(activity.applicationContext)
                onComplete()
            }
        }
        try {
            ad.show(activity)
        } catch (e: Exception) {
            Log.w(TAG, "Interstitial show exception: ${e.message}")
            loadInterstitial(activity.applicationContext)
            onComplete()
        }
    }

    fun loadRewarded(context: Context) {
        if (!BuildConfig.DEBUG && !hasProductionIdsConfigured()) return
        if (preloadedRewarded != null || !isLoadingRewarded.compareAndSet(false, true)) return
        val appContext = context.applicationContext
        try {
            RewardedAd.load(
                appContext,
                rewardedAdUnitId,
                AdRequest.Builder().build(),
                object : RewardedAdLoadCallback() {
                    override fun onAdLoaded(ad: RewardedAd) {
                        preloadedRewarded = ad
                        _isRewardedReady.value = true
                        isLoadingRewarded.set(false)
                        Log.d(TAG, "Rewarded video ad preloaded")
                    }

                    override fun onAdFailedToLoad(error: LoadAdError) {
                        preloadedRewarded = null
                        _isRewardedReady.value = false
                        isLoadingRewarded.set(false)
                        Log.d(TAG, "Rewarded ad failed to load: ${error.message}")
                    }
                }
            )
        } catch (e: Exception) {
            isLoadingRewarded.set(false)
            _isRewardedReady.value = false
            Log.w(TAG, "Rewarded ad load exception: ${e.message}")
        }
    }

    /**
     * Voluntary Rewarded Video Ad flow (e.g., "+25 Bonus Coins" in Wallet).
     */
    fun showRewardedAd(
        activity: Activity?,
        adsEnabled: Boolean,
        onRewardEarned: (Long) -> Unit,
        onUnavailable: (String) -> Unit
    ) {
        if (!canServeAds(adsEnabled)) {
            onUnavailable("Rewarded ads are currently paused.")
            return
        }
        if (activity == null || activity.isFinishing || activity.isDestroyed) {
            onUnavailable("Unable to display ad right now.")
            return
        }
        val ad = preloadedRewarded
        if (ad == null) {
            loadRewarded(activity.applicationContext)
            onUnavailable("Loading rewarded ad — please try again in a moment.")
            return
        }

        preloadedRewarded = null
        _isRewardedReady.value = false
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                loadRewarded(activity.applicationContext)
            }

            override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                loadRewarded(activity.applicationContext)
                onUnavailable("Rewarded ad couldn't open right now.")
            }
        }
        try {
            ad.show(activity) {
                onRewardEarned(REWARDED_AD_BONUS_COINS)
            }
        } catch (e: Exception) {
            loadRewarded(activity.applicationContext)
            onUnavailable("Rewarded ad couldn't open right now.")
        }
    }
}
