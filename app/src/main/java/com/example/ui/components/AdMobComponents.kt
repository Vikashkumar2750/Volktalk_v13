package com.example.ui.components

import android.graphics.Color as AndroidColor
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button as AndroidButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.ads.AdManager
import com.example.ui.theme.VdaaAccent
import com.example.ui.theme.VdaaGold
import com.example.ui.theme.VdaaMidnightDeep
import com.example.ui.theme.VdaaOutline
import com.example.ui.theme.VdaaSurface
import com.example.ui.theme.VdaaTextPrimary
import com.example.ui.theme.VdaaTextSecondary
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdLoader
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.nativead.NativeAd
import com.google.android.gms.ads.nativead.NativeAdView

/**
 * Anchored Adaptive Banner for Home / Discover Lobby ONLY.
 * Never place inside active 1-to-1 calls or 10-seat voice rooms.
 * Maintains safe lifecycle disposal via DisposableEffect.
 */
@Composable
fun AdMobAnchoredBanner(
    adsEnabled: Boolean,
    modifier: Modifier = Modifier
) {
    if (!AdManager.canServeAds(adsEnabled)) return
    val context = LocalContext.current
    var adLoaded by remember { mutableStateOf(false) }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .testTag("admob_home_anchored_banner"),
        contentAlignment = Alignment.Center
    ) {
        val adWidthDp = maxWidth.value.toInt().coerceAtLeast(320)
        val adView = remember(context, adWidthDp) {
            AdView(context).apply {
                adUnitId = AdManager.bannerAdUnitId
                setAdSize(AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(context, adWidthDp))
                adListener = object : AdListener() {
                    override fun onAdLoaded() {
                        adLoaded = true
                    }

                    override fun onAdFailedToLoad(error: LoadAdError) {
                        adLoaded = false
                    }
                }
                loadAd(AdRequest.Builder().build())
            }
        }

        DisposableEffect(adView) {
            onDispose {
                try {
                    adView.destroy()
                } catch (_: Exception) {
                }
            }
        }

        if (adLoaded) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                AndroidView(
                    factory = { adView },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

/**
 * Slim 320x50dp Compact Horizontal Banner designed for non-intrusive placements:
 * - 1-to-1 Voice Call screen (strictly separated from controls & hidden during incoming ringing)
 * - YouTube Video Search/Picker dialog (never overlaid on top of the active YouTube player)
 * - Friends Shared TV / Private Browser toolbar footer (outside the WebView viewport)
 * - Post-Call / Post-Room Summary screen
 *
 * Collapses cleanly to 0dp when ads are disabled or unfilled, and disposes via DisposableEffect.
 */
@Composable
fun AdMobCompactBanner(
    adsEnabled: Boolean,
    adUnitId: String = AdManager.bannerAdUnitId,
    placementTag: String = "admob_compact_banner",
    modifier: Modifier = Modifier
) {
    if (!AdManager.canServeAds(adsEnabled)) return
    val context = LocalContext.current
    var adLoaded by remember(adUnitId) { mutableStateOf(false) }

    val adView = remember(context, adUnitId) {
        AdView(context).apply {
            this.adUnitId = adUnitId
            setAdSize(AdSize.BANNER)
            adListener = object : AdListener() {
                override fun onAdLoaded() {
                    adLoaded = true
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    adLoaded = false
                }
            }
            try {
                loadAd(AdRequest.Builder().build())
            } catch (_: Exception) {
                adLoaded = false
            }
        }
    }

    DisposableEffect(adView) {
        onDispose {
            try {
                adView.destroy()
            } catch (_: Exception) {
            }
        }
    }

    if (adLoaded) {
        androidx.compose.material3.Surface(
            color = VdaaSurface.copy(alpha = 0.88f),
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, VdaaOutline.copy(alpha = 0.30f)),
            modifier = modifier
                .fillMaxWidth()
                .testTag(placementTag)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp),
                contentAlignment = Alignment.Center
            ) {
                AndroidView(
                    factory = { adView },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

/**
 * In-feed NativeAd card for the Home / Discover room list (rendered after every 4 room cards).
 * Styled cleanly to match Voktalk's Material 3 room cards with a high-contrast "Ad" badge
 * and strict NativeAd.destroy() disposal on unmount.
 */
@Composable
fun AdMobInFeedNativeCard(
    adsEnabled: Boolean,
    adSlotKey: Int,
    modifier: Modifier = Modifier
) {
    if (!AdManager.canServeAds(adsEnabled)) return
    val context = LocalContext.current
    var loadedNativeAd by remember(adSlotKey) {
        mutableStateOf(AdManager.getCachedNativeAd(adSlotKey))
    }

    DisposableEffect(context, adSlotKey, adsEnabled) {
        var disposed = false
        val cached = AdManager.getCachedNativeAd(adSlotKey)
        if (cached != null) {
            loadedNativeAd = cached
        } else {
            try {
                val loader = AdLoader.Builder(context.applicationContext, AdManager.nativeAdUnitId)
                    .forNativeAd { nativeAd ->
                        AdManager.cacheNativeAd(adSlotKey, nativeAd)
                        if (!disposed) {
                            loadedNativeAd = nativeAd
                        }
                    }
                    .withAdListener(object : AdListener() {
                        override fun onAdFailedToLoad(error: LoadAdError) {
                            if (!disposed && AdManager.getCachedNativeAd(adSlotKey) == null) {
                                loadedNativeAd = null
                            }
                        }
                    })
                    .build()
                loader.loadAd(AdRequest.Builder().build())
            } catch (_: Exception) {
                loadedNativeAd = AdManager.getCachedNativeAd(adSlotKey)
            }
        }

        onDispose {
            disposed = true
        }
    }

    val nativeAd = loadedNativeAd ?: return

    val surfaceColor = VdaaSurface.toArgb()
    val primaryTextColor = VdaaTextPrimary.toArgb()
    val secondaryTextColor = VdaaTextSecondary.toArgb()
    val accentColor = VdaaAccent.toArgb()
    val goldColor = VdaaGold.toArgb()
    val darkBadgeText = VdaaMidnightDeep.toArgb()

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = VdaaSurface),
        border = BorderStroke(1.dp, VdaaOutline.copy(alpha = 0.45f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("admob_native_card_$adSlotKey")
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
            AndroidView(
                modifier = Modifier.fillMaxWidth(),
                factory = { ctx ->
                    val dp = { v: Int ->
                        TypedValue.applyDimension(
                            TypedValue.COMPLEX_UNIT_DIP,
                            v.toFloat(),
                            ctx.resources.displayMetrics
                        ).toInt()
                    }

                    val adView = NativeAdView(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        )
                        setBackgroundColor(surfaceColor)
                    }

                    val root = LinearLayout(ctx).apply {
                        orientation = LinearLayout.VERTICAL
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        )
                    }

                    // Top Row: High-contrast "Ad" badge + Advertiser
                    val badgeRow = LinearLayout(ctx).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                    }
                    val adBadge = TextView(ctx).apply {
                        text = "Ad"
                        setTextColor(darkBadgeText)
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
                        setTypeface(null, Typeface.BOLD)
                        setPadding(dp(7), dp(2), dp(7), dp(2))
                        background = GradientDrawable().apply {
                            setColor(goldColor)
                            cornerRadius = dp(6).toFloat()
                        }
                    }
                    val advertiserView = TextView(ctx).apply {
                        setTextColor(secondaryTextColor)
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                        maxLines = 1
                        ellipsize = TextUtils.TruncateAt.END
                        setPadding(dp(8), 0, 0, 0)
                    }
                    badgeRow.addView(adBadge)
                    badgeRow.addView(advertiserView)
                    root.addView(badgeRow)

                    // Middle Row: Icon + Headline + Body
                    val contentRow = LinearLayout(ctx).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        setPadding(0, dp(10), 0, dp(10))
                    }
                    val iconView = ImageView(ctx).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(44), dp(44)).apply {
                            marginEnd = dp(12)
                        }
                        scaleType = ImageView.ScaleType.CENTER_CROP
                    }
                    val textColumn = LinearLayout(ctx).apply {
                        orientation = LinearLayout.VERTICAL
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    }
                    val headlineView = TextView(ctx).apply {
                        setTextColor(primaryTextColor)
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
                        setTypeface(null, Typeface.BOLD)
                        maxLines = 2
                        ellipsize = TextUtils.TruncateAt.END
                    }
                    val bodyView = TextView(ctx).apply {
                        setTextColor(secondaryTextColor)
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                        maxLines = 2
                        ellipsize = TextUtils.TruncateAt.END
                        setPadding(0, dp(3), 0, 0)
                    }
                    textColumn.addView(headlineView)
                    textColumn.addView(bodyView)
                    contentRow.addView(iconView)
                    contentRow.addView(textColumn)
                    root.addView(contentRow)

                    // CTA Button
                    val ctaButton = AndroidButton(ctx).apply {
                        setTextColor(AndroidColor.WHITE)
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                        setTypeface(null, Typeface.BOLD)
                        isAllCaps = false
                        minimumHeight = dp(44)
                        background = GradientDrawable().apply {
                            setColor(accentColor)
                            cornerRadius = dp(12).toFloat()
                        }
                        layoutParams = LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            dp(44)
                        )
                    }
                    root.addView(ctaButton)
                    adView.addView(root)

                    adView.headlineView = headlineView
                    adView.bodyView = bodyView
                    adView.advertiserView = advertiserView
                    adView.iconView = iconView
                    adView.callToActionView = ctaButton
                    adView
                },
                update = { adView ->
                    if (adView.tag !== nativeAd) {
                        (adView.headlineView as? TextView)?.text = nativeAd.headline.orEmpty()
                        val bodyTv = adView.bodyView as? TextView
                        if (nativeAd.body.isNullOrBlank()) {
                            bodyTv?.visibility = android.view.View.GONE
                        } else {
                            bodyTv?.visibility = android.view.View.VISIBLE
                            bodyTv?.text = nativeAd.body
                        }
                        val advTv = adView.advertiserView as? TextView
                        advTv?.text = nativeAd.advertiser?.takeIf { it.isNotBlank() } ?: "Sponsored"
                        val iconIv = adView.iconView as? ImageView
                        val iconDrawable = nativeAd.icon?.drawable
                        if (iconDrawable != null) {
                            iconIv?.visibility = android.view.View.VISIBLE
                            iconIv?.setImageDrawable(iconDrawable)
                        } else {
                            iconIv?.visibility = android.view.View.GONE
                        }
                        val ctaBtn = adView.callToActionView as? AndroidButton
                        if (nativeAd.callToAction.isNullOrBlank()) {
                            ctaBtn?.visibility = android.view.View.GONE
                        } else {
                            ctaBtn?.visibility = android.view.View.VISIBLE
                            ctaBtn?.text = nativeAd.callToAction
                        }
                        adView.setNativeAd(nativeAd)
                        adView.tag = nativeAd
                    }
                }
            )
        }
    }
}
