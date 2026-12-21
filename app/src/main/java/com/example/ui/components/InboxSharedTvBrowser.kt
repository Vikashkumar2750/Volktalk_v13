package com.example.ui.components

import android.annotation.SuppressLint
import android.graphics.Color as AndroidColor
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloseFullscreen
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.model.Conversation
import com.example.ui.theme.VdaaAccent
import com.example.ui.theme.VdaaError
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
import java.net.URI
import java.util.concurrent.atomic.AtomicBoolean

private data class TvQuickSite(val label: String, val url: String)

private val TV_QUICK_SITES = listOf(
    TvQuickSite("Google", "https://www.google.com/"),
    TvQuickSite("YouTube", "https://m.youtube.com/"),
    TvQuickSite("News", "https://news.google.com/"),
    TvQuickSite("Wikipedia", "https://en.m.wikipedia.org/")
)

/**
 * Pure helper functions for Shared Inbox TV Co-Browse URL sync & noise filtering.
 */
object SharedTvBrowserSyncHelper {
    private val IGNORED_SYNC_HOSTS = setOf(
        "consent.google.com",
        "accounts.google.com",
        "doubleclick.net",
        "googleads.g.doubleclick.net",
        "googlesyndication.com",
        "tpc.googlesyndication.com"
    )

    fun shouldSyncVisitedUrl(
        candidateUrl: String?,
        lastSyncedUrl: String,
        nowMs: Long,
        suppressSyncUntilMs: Long
    ): Boolean {
        if (nowMs < suppressSyncUntilMs) return false
        val clean = candidateUrl?.trim().orEmpty()
        if (clean.isEmpty() || clean == "about:blank") return false
        if (clean == lastSyncedUrl.trim()) return false
        if (!PrivateBrowserUrlResolver.isAllowedNavigationUrl(clean)) return false
        val host = try {
            URI(clean).host?.lowercase().orEmpty()
        } catch (_: Exception) {
            ""
        }
        if (host.isEmpty()) return false
        if (IGNORED_SYNC_HOSTS.any { ignored -> host == ignored || host.endsWith(".$ignored") }) {
            return false
        }
        return true
    }

    fun formatFriendlyUrlPreview(rawUrl: String): String {
        val clean = rawUrl.trim()
        if (clean.isEmpty()) return "google.com"
        return try {
            val uri = URI(clean)
            val host = uri.host?.removePrefix("www.")?.removePrefix("m.").orEmpty()
            val query = uri.rawQuery.orEmpty()
            if (host.contains("google.") && query.contains("q=")) {
                val qParam = query.split("&").firstOrNull { it.startsWith("q=") }?.removePrefix("q=").orEmpty()
                val decoded = java.net.URLDecoder.decode(qParam, "UTF-8").trim()
                if (decoded.isNotEmpty()) "Google Search: \"$decoded\"" else host
            } else {
                val path = uri.path?.takeIf { it.isNotBlank() && it != "/" }.orEmpty()
                (host + path).take(60).ifBlank { clean.take(60) }
            }
        } catch (_: Exception) {
            clean.take(60)
        }
    }
}

/**
 * Incoming Shared TV Invite Banner shown immediately to the other friend so BOTH sides only see
 * the live synced browser after explicit acceptance.
 */
@Composable
fun IncomingSharedTvInviteCard(
    initiatorName: String,
    requestedUrl: String,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = VdaaSurfaceElevated,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.5.dp, VdaaTeal.copy(alpha = 0.7f)),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag("co_browse_incoming_invite_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            VdaaTeal.copy(alpha = 0.14f),
                            VdaaAccent.copy(alpha = 0.10f)
                        )
                    )
                )
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = VdaaTeal.copy(alpha = 0.2f),
                    shape = CircleShape,
                    border = BorderStroke(1.dp, VdaaTeal),
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Tv,
                            contentDescription = "Shared TV Browser invite",
                            tint = VdaaTeal,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "$initiatorName wants to open Shared TV",
                        style = MaterialTheme.typography.titleSmall,
                        color = VdaaTextPrimary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = SharedTvBrowserSyncHelper.formatFriendlyUrlPreview(requestedUrl),
                        style = MaterialTheme.typography.labelMedium,
                        color = VdaaTeal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Accept to browse Google, YouTube & video websites together in real time.",
                        style = MaterialTheme.typography.bodySmall,
                        color = VdaaTextSecondary
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDecline,
                    border = BorderStroke(1.dp, VdaaOutline),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("co_browse_decline_btn")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Decline Shared TV",
                        tint = VdaaTextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Decline", color = VdaaTextSecondary, fontWeight = FontWeight.SemiBold)
                }
                Button(
                    onClick = onAccept,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VdaaTeal,
                        contentColor = VdaaMidnightDeep
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1.3f)
                        .height(48.dp)
                        .testTag("co_browse_accept_btn")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Accept Shared TV",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Accept & Watch", fontWeight = FontWeight.ExtraBold)
                }
            }
        }
    }
}

/**
 * Waiting Card shown to the initiator while awaiting the other friend's explicit acceptance.
 * Lets the initiator pick/change the Google search or URL, while keeping the live browser gated
 * until the peer accepts.
 */
@Composable
fun WaitingForPeerSharedTvPanel(
    friendName: String,
    currentRequestedUrl: String,
    onUpdatePendingUrl: (String) -> Unit,
    onCancelRequest: () -> Unit,
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current
    var addressInput by remember(currentRequestedUrl) { mutableStateOf(currentRequestedUrl) }
    var urlError by remember { mutableStateOf<String?>(null) }

    fun submitUrl(raw: String) {
        val safe = PrivateBrowserUrlResolver.resolveSafeUrl(raw)
        if (safe == null) {
            urlError = "Enter a public website URL or search term."
            return
        }
        urlError = null
        addressInput = safe
        focusManager.clearFocus()
        onUpdatePendingUrl(safe)
    }

    Surface(
        color = VdaaSurface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, VdaaGold.copy(alpha = 0.55f)),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag("co_browse_waiting_panel")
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
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.HourglassTop,
                        contentDescription = "Waiting for acceptance",
                        tint = VdaaGold,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = "Waiting for $friendName to Accept TV",
                            style = MaterialTheme.typography.titleSmall,
                            color = VdaaTextPrimary,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Both of you will see the live browser once $friendName accepts.",
                            style = MaterialTheme.typography.labelSmall,
                            color = VdaaTextSecondary
                        )
                    }
                }
                IconButton(
                    onClick = onCancelRequest,
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("co_browse_cancel_pending_btn")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Cancel Shared TV invite",
                        tint = VdaaTextSecondary
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedTextField(
                    value = addressInput,
                    onValueChange = {
                        addressInput = it
                        urlError = null
                    },
                    placeholder = {
                        Text(
                            text = "Search Google or enter URL (YouTube, etc.)",
                            style = MaterialTheme.typography.bodySmall,
                            color = VdaaTextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodySmall.copy(color = VdaaTextPrimary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = { submitUrl(addressInput) }),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = VdaaTeal,
                        unfocusedBorderColor = VdaaOutline.copy(alpha = 0.55f),
                        focusedContainerColor = VdaaMidnightDeep,
                        unfocusedContainerColor = VdaaMidnightDeep
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("co_browse_pending_url_input")
                )
                IconButton(
                    onClick = { submitUrl(addressInput) },
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(VdaaTeal)
                        .testTag("co_browse_pending_go_btn")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = "Update TV link",
                        tint = VdaaMidnightDeep
                    )
                }
            }

            if (!urlError.isNullOrBlank()) {
                Text(
                    text = urlError.orEmpty(),
                    style = MaterialTheme.typography.labelSmall,
                    color = VdaaError
                )
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(TV_QUICK_SITES) { site ->
                    Surface(
                        color = VdaaSurfaceElevated,
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, VdaaOutline.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable { submitUrl(site.url) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Public,
                                contentDescription = null,
                                tint = VdaaTeal,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = site.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = VdaaTextPrimary,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Synchronized Shared TV Browser Window active ONLY when BOTH friends have accepted.
 * Supports Google search, YouTube, and any HTTPS video website with fullscreen HTML5 video
 * support, bidirectional URL sync, video play/pause sync, and split-vs-expanded view modes.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun InboxSharedTvBrowserWindow(
    conversation: Conversation,
    currentUserId: String,
    friendName: String,
    isExpandedFullscreen: Boolean,
    onToggleExpandedFullscreen: () -> Unit,
    onNavigateUrl: (String) -> Unit,
    onSyncPlayback: (playing: Boolean, positionSec: Long) -> Unit,
    onCloseTv: () -> Unit,
    adsEnabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val hostActivity = remember(context) {
        var ctx = context
        while (ctx is android.content.ContextWrapper) {
            if (ctx is android.app.Activity) break
            ctx = ctx.baseContext
        }
        ctx as? android.app.Activity
    }
    val openedAtMs = remember(conversation.id) { System.currentTimeMillis() }
    val handleCloseTv = {
        val elapsedSec = ((System.currentTimeMillis() - openedAtMs) / 1000L).coerceAtLeast(0L)
        onCloseTv()
        com.example.data.ads.AdManager.maybeShowPostBrowserInterstitial(
            activity = hostActivity,
            browserDurationSeconds = elapsedSec,
            adsEnabled = adsEnabled
        )
    }
    val focusManager = LocalFocusManager.current
    val isHost = conversation.isCoBrowseHost(currentUserId)
    val hostDisplayName = conversation.coBrowseInitiatorName.ifBlank { friendName }
    val isHostRef = remember { AtomicBoolean(isHost) }
    isHostRef.set(isHost)

    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var customVideoContainerRef by remember { mutableStateOf<FrameLayout?>(null) }
    var activeCustomVideoView by remember { mutableStateOf<View?>(null) }
    var customViewCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }

    val syncedUrl = conversation.coBrowseUrl.ifBlank { PrivateBrowserUrlResolver.DEFAULT_HOME_URL }
    var addressInput by remember { mutableStateOf(syncedUrl) }
    var loadProgress by remember { mutableIntStateOf(0) }
    var canGoBack by remember { mutableStateOf(false) }
    var canGoForward by remember { mutableStateOf(false) }
    var urlError by remember { mutableStateOf<String?>(null) }

    var lastAppliedRemoteUrl by remember { mutableStateOf(syncedUrl) }
    var lastAppliedRemoteNonce by remember { mutableLongStateOf(conversation.coBrowseNonce) }
    var suppressSyncUntilMs by remember { mutableLongStateOf(0L) }

    val latestSyncedUrl by rememberUpdatedState(syncedUrl)
    val latestOnNavigateUrl by rememberUpdatedState(onNavigateUrl)

    fun navigateLocalAndSync(raw: String) {
        if (!isHost) return
        val safeUrl = PrivateBrowserUrlResolver.resolveSafeUrl(raw)
        if (safeUrl == null) {
            urlError = "Blocked unsafe or local URL. Enter a public website or search term."
            return
        }
        urlError = null
        addressInput = safeUrl
        lastAppliedRemoteUrl = safeUrl
        suppressSyncUntilMs = System.currentTimeMillis() + 1800L
        focusManager.clearFocus()
        webViewRef?.loadUrl(safeUrl)
        latestOnNavigateUrl(safeUrl)
    }

    fun pushVideoPlayPauseToBoth(play: Boolean) {
        if (!isHost) return
        val view = webViewRef ?: return
        val js = if (play) {
            "(function(){var v=document.querySelector('video');if(v){try{v.play();}catch(e){}return Math.floor(v.currentTime||0);}return 0;})();"
        } else {
            "(function(){var v=document.querySelector('video');if(v){try{v.pause();}catch(e){}return Math.floor(v.currentTime||0);}return 0;})();"
        }
        view.evaluateJavascript(js) { rawResult ->
            val pos = rawResult?.trim()?.trim('"')?.toDoubleOrNull()?.toLong()?.coerceIn(0L, 86400L) ?: 0L
            onSyncPlayback(play, pos)
        }
    }

    // Apply incoming URL & video playback sync changes pushed by the TV host
    LaunchedEffect(conversation.coBrowseUrl, conversation.coBrowseNonce, conversation.coBrowsePlaying, conversation.coBrowsePositionSec) {
        val view = webViewRef ?: return@LaunchedEffect
        val incomingUrl = conversation.coBrowseUrl.trim()
        val isFromHost = !isHost && conversation.coBrowseUpdatedBy.isNotBlank() && conversation.coBrowseUpdatedBy != currentUserId
        if (incomingUrl.isNotBlank() &&
            incomingUrl != lastAppliedRemoteUrl &&
            PrivateBrowserUrlResolver.isAllowedNavigationUrl(incomingUrl)
        ) {
            lastAppliedRemoteUrl = incomingUrl
            lastAppliedRemoteNonce = conversation.coBrowseNonce
            addressInput = incomingUrl
            suppressSyncUntilMs = System.currentTimeMillis() + 3000L
            if (view.url?.trim() != incomingUrl) {
                view.loadUrl(incomingUrl)
            }
        } else if (isFromHost && conversation.coBrowseNonce != lastAppliedRemoteNonce) {
            lastAppliedRemoteNonce = conversation.coBrowseNonce
            val safeSec = conversation.coBrowsePositionSec.coerceIn(0L, 86400L)
            val syncJs = if (conversation.coBrowsePlaying) {
                "(function(){var v=document.querySelector('video');if(v){if(Math.abs((v.currentTime||0)-$safeSec)>3){v.currentTime=$safeSec;}try{v.play();}catch(e){}}})();"
            } else {
                "(function(){var v=document.querySelector('video');if(v){if(Math.abs((v.currentTime||0)-$safeSec)>3){v.currentTime=$safeSec;}try{v.pause();}catch(e){}}})();"
            }
            view.evaluateJavascript(syncJs, null)
        }
    }

    BackHandler(enabled = activeCustomVideoView != null || isExpandedFullscreen) {
        if (activeCustomVideoView != null) {
            try {
                customViewCallback?.onCustomViewHidden()
            } catch (_: Throwable) {
            }
            activeCustomVideoView = null
            customViewCallback = null
            customVideoContainerRef?.removeAllViews()
        } else {
            onToggleExpandedFullscreen()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            try {
                customViewCallback?.onCustomViewHidden()
            } catch (_: Throwable) {
            }
            val view = webViewRef
            try {
                view?.stopLoading()
                view?.loadUrl("about:blank")
                view?.destroy()
            } catch (_: Throwable) {
            }
            webViewRef = null
            activeCustomVideoView = null
            customViewCallback = null
        }
    }

    Surface(
        color = VdaaMidnightDeep,
        shape = if (isExpandedFullscreen) RoundedCornerShape(0.dp) else RoundedCornerShape(bottomStart = 18.dp, bottomEnd = 18.dp),
        border = if (isExpandedFullscreen) null else BorderStroke(1.dp, VdaaTeal.copy(alpha = 0.55f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("co_browse_live_browser_window")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // 1. Live TV Sync Header Bar
            Surface(
                color = VdaaSurface,
                border = BorderStroke(1.dp, VdaaOutline.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            color = (if (isHost) VdaaGreen else VdaaGold).copy(alpha = 0.18f),
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(1.dp, (if (isHost) VdaaGreen else VdaaGold).copy(alpha = 0.6f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = if (isHost) Icons.Rounded.Tv else Icons.Rounded.Lock,
                                    contentDescription = if (isHost) "TV Host" else "Viewer Only",
                                    tint = if (isHost) VdaaGreen else VdaaGold,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = if (isHost) "TV HOST" else "VIEWER ONLY",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isHost) VdaaGreen else VdaaGold,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                        val actorLabel = if (isHost) {
                            "You control TV · $friendName watching"
                        } else {
                            "$hostDisplayName is controlling TV"
                        }
                        Text(
                            text = actorLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = VdaaTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        if (isHost) {
                            IconButton(
                                onClick = { pushVideoPlayPauseToBoth(play = !conversation.coBrowsePlaying) },
                                modifier = Modifier
                                    .size(38.dp)
                                    .testTag("co_browse_video_sync_btn")
                            ) {
                                Icon(
                                    imageVector = if (conversation.coBrowsePlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = if (conversation.coBrowsePlaying) "Sync pause video" else "Sync play video",
                                    tint = VdaaGold,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        } else {
                            IconButton(
                                onClick = { webViewRef?.reload() },
                                modifier = Modifier
                                    .size(38.dp)
                                    .testTag("co_browse_viewer_reload_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "Refresh TV stream",
                                    tint = VdaaTextSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        IconButton(
                            onClick = onToggleExpandedFullscreen,
                            modifier = Modifier
                                .size(38.dp)
                                .testTag("co_browse_expand_btn")
                        ) {
                            Icon(
                                imageVector = if (isExpandedFullscreen) Icons.Rounded.CloseFullscreen else Icons.Rounded.OpenInFull,
                                contentDescription = if (isExpandedFullscreen) "Split view with chat" else "Expand TV browser",
                                tint = VdaaTeal,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(
                            onClick = handleCloseTv,
                            modifier = Modifier
                                .size(38.dp)
                                .testTag("co_browse_close_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = if (isHost) "Close Shared TV for both" else "Leave Shared TV",
                                tint = VdaaError,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }
            }

            if (isHost) {
                // 2. Host-Only Search & URL Address Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(VdaaMidnight)
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    IconButton(
                        onClick = { webViewRef?.goBack() },
                        enabled = canGoBack,
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("co_browse_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = if (canGoBack) VdaaTextPrimary else VdaaTextMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = { webViewRef?.goForward() },
                        enabled = canGoForward,
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("co_browse_forward_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = "Forward",
                            tint = if (canGoForward) VdaaTextPrimary else VdaaTextMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    OutlinedTextField(
                        value = addressInput,
                        onValueChange = {
                            addressInput = it
                            urlError = null
                        },
                        placeholder = {
                            Text(
                                text = "Search Google, YouTube or URL...",
                                style = MaterialTheme.typography.bodySmall,
                                color = VdaaTextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodySmall.copy(color = VdaaTextPrimary),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                        keyboardActions = KeyboardActions(onGo = { navigateLocalAndSync(addressInput) }),
                        shape = RoundedCornerShape(10.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = VdaaTeal,
                            unfocusedBorderColor = VdaaOutline.copy(alpha = 0.55f),
                            focusedContainerColor = VdaaSurface,
                            unfocusedContainerColor = VdaaSurface
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("co_browse_url_input")
                    )

                    IconButton(
                        onClick = {
                            if (addressInput.trim() != latestSyncedUrl) {
                                navigateLocalAndSync(addressInput)
                            } else {
                                webViewRef?.reload()
                            }
                        },
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("co_browse_go_btn")
                    ) {
                        Icon(
                            imageVector = if (addressInput.trim() != latestSyncedUrl) Icons.Rounded.Search else Icons.Rounded.Refresh,
                            contentDescription = "Go or reload",
                            tint = VdaaTeal,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                // Host-Only Quick Site Shortcuts Row
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(VdaaMidnight)
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(TV_QUICK_SITES) { site ->
                        Surface(
                            color = VdaaSurfaceElevated,
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(1.dp, VdaaOutline.copy(alpha = 0.4f)),
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable { navigateLocalAndSync(site.url) }
                        ) {
                            Text(
                                text = site.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = VdaaTextPrimary,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            } else {
                // 2. Viewer-Only Read-Only Address Strip (no search or navigation controls)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(VdaaMidnight)
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .testTag("co_browse_viewer_readonly_bar"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Public,
                        contentDescription = "Currently viewing",
                        tint = VdaaTeal,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = SharedTvBrowserSyncHelper.formatFriendlyUrlPreview(syncedUrl),
                        style = MaterialTheme.typography.labelSmall,
                        color = VdaaTextPrimary,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "Read-only",
                        style = MaterialTheme.typography.labelSmall,
                        color = VdaaGold,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (!urlError.isNullOrBlank()) {
                Text(
                    text = urlError.orEmpty(),
                    style = MaterialTheme.typography.labelSmall,
                    color = VdaaError,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(VdaaError.copy(alpha = 0.14f))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }

            if (loadProgress in 1..99) {
                LinearProgressIndicator(
                    progress = { loadProgress / 100f },
                    color = VdaaTeal,
                    trackColor = VdaaSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.5.dp)
                )
            }

            // 3. Synchronized Hardware-Accelerated WebView + Fullscreen HTML5 Video Host
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(Color.White)
            ) {
                AndroidView(
                    factory = { ctx ->
                        val rootContainer = FrameLayout(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                        }
                        val videoHost = FrameLayout(ctx).apply {
                            layoutParams = FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            setBackgroundColor(AndroidColor.BLACK)
                            visibility = View.GONE
                        }
                        val webView = WebView(ctx).apply {
                            layoutParams = FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            setBackgroundColor(AndroidColor.WHITE)
                            setLayerType(View.LAYER_TYPE_HARDWARE, null)
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.mediaPlaybackRequiresUserGesture = false
                            settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                            settings.allowFileAccess = false
                            settings.allowContentAccess = false
                            settings.setSupportZoom(true)
                            settings.builtInZoomControls = true
                            settings.displayZoomControls = false
                            settings.useWideViewPort = true
                            settings.loadWithOverviewMode = true
                            settings.userAgentString =
                                "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
                            try {
                                CookieManager.getInstance().setAcceptCookie(true)
                                CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                            } catch (_: Throwable) {
                            }

                            webChromeClient = object : WebChromeClient() {
                                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                    loadProgress = newProgress
                                }

                                override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                                    if (view == null) return
                                    activeCustomVideoView = view
                                    customViewCallback = callback
                                    videoHost.removeAllViews()
                                    videoHost.addView(
                                        view,
                                        FrameLayout.LayoutParams(
                                            ViewGroup.LayoutParams.MATCH_PARENT,
                                            ViewGroup.LayoutParams.MATCH_PARENT
                                        )
                                    )
                                    videoHost.visibility = View.VISIBLE
                                }

                                override fun onHideCustomView() {
                                    activeCustomVideoView = null
                                    customViewCallback = null
                                    videoHost.removeAllViews()
                                    videoHost.visibility = View.GONE
                                }
                            }

                            // Lock direct touch interaction for Viewer Only so only the TV Host can operate the page
                            setOnTouchListener { _, _ -> !isHostRef.get() }

                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(
                                    view: WebView?,
                                    request: WebResourceRequest?
                                ): Boolean {
                                    val nextUrl = request?.url?.toString()
                                    if (!PrivateBrowserUrlResolver.isAllowedNavigationUrl(nextUrl)) {
                                        return true
                                    }
                                    // Viewer-only mode: block any viewer-triggered navigation outside host-driven loads
                                    if (!isHostRef.get()) {
                                        val isMainFrame = request?.isForMainFrame == true
                                        val withinHostLoadWindow = System.currentTimeMillis() < suppressSyncUntilMs
                                        val matchesSynced = nextUrl?.trim() == latestSyncedUrl.trim()
                                        return isMainFrame && !withinHostLoadWindow && !matchesSynced
                                    }
                                    if (request?.isForMainFrame == true &&
                                        SharedTvBrowserSyncHelper.shouldSyncVisitedUrl(
                                            candidateUrl = nextUrl,
                                            lastSyncedUrl = latestSyncedUrl,
                                            nowMs = System.currentTimeMillis(),
                                            suppressSyncUntilMs = suppressSyncUntilMs
                                        )
                                    ) {
                                        val clean = nextUrl!!.trim()
                                        addressInput = clean
                                        lastAppliedRemoteUrl = clean
                                        suppressSyncUntilMs = System.currentTimeMillis() + 1400L
                                        latestOnNavigateUrl(clean)
                                    }
                                    return false
                                }

                                override fun doUpdateVisitedHistory(
                                    view: WebView?,
                                    url: String?,
                                    isReload: Boolean
                                ) {
                                    super.doUpdateVisitedHistory(view, url, isReload)
                                    if (!isHostRef.get()) return
                                    if (!isReload && SharedTvBrowserSyncHelper.shouldSyncVisitedUrl(
                                            candidateUrl = url,
                                            lastSyncedUrl = latestSyncedUrl,
                                            nowMs = System.currentTimeMillis(),
                                            suppressSyncUntilMs = suppressSyncUntilMs
                                        )
                                    ) {
                                        val clean = url!!.trim()
                                        addressInput = clean
                                        lastAppliedRemoteUrl = clean
                                        suppressSyncUntilMs = System.currentTimeMillis() + 1400L
                                        latestOnNavigateUrl(clean)
                                    }
                                }

                                override fun onPageFinished(view: WebView?, url: String?) {
                                    super.onPageFinished(view, url)
                                    if (!url.isNullOrBlank() && url != "about:blank") {
                                        addressInput = url
                                    }
                                    canGoBack = view?.canGoBack() == true
                                    canGoForward = view?.canGoForward() == true
                                }
                            }

                            webViewRef = this
                            val initial = if (PrivateBrowserUrlResolver.isAllowedNavigationUrl(syncedUrl)) {
                                syncedUrl
                            } else {
                                PrivateBrowserUrlResolver.DEFAULT_HOME_URL
                            }
                            lastAppliedRemoteUrl = initial
                            suppressSyncUntilMs = System.currentTimeMillis() + 3000L
                            loadUrl(initial)
                        }

                        customVideoContainerRef = videoHost
                        rootContainer.addView(webView)
                        rootContainer.addView(videoHost)
                        rootContainer
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }

            // 4. Policy-Safe Slim Horizontal Banner outside the WebView viewport (hidden during HTML5 fullscreen video)
            if (activeCustomVideoView == null) {
                AdMobCompactBanner(
                    adsEnabled = adsEnabled,
                    adUnitId = com.example.data.ads.AdManager.browserBannerAdUnitId,
                    placementTag = "admob_shared_tv_browser_banner",
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                )
            }
        }
    }
}
