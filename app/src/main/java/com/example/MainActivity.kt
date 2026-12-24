package com.example

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.ui.platform.ComposeView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PhoneInTalk
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.ads.AdManager
import com.example.ui.theme.VdaaSurface
import com.example.data.audio.CallPreferencesStore
import com.example.data.audio.VdaaVoiceCallService
import com.example.data.audio.VdaaWebRtcAudioManager
import com.example.data.audio.VoiceAudioEngine
import com.example.data.auth.AuthManager
import com.example.data.auth.authStateFlow
import com.example.data.config.RemoteConfigManager
import com.example.data.firebase.UiState
import com.example.data.jitsi.JitsiConferenceBridge
import com.example.data.jitsi.JitsiConfigStore
import com.example.data.jitsi.JitsiConnectionWarmer
import com.example.data.jitsi.JitsiRoomPreconnector
import com.example.data.jitsi.JitsiSessionPhase
import com.example.data.jitsi.JitsiTokenFetcher
import com.example.data.model.CallSession
import com.example.data.model.FriendPresenceTransition
import com.example.data.model.VoiceRoom
import com.example.data.model.detectFriendPresenceTransitions
import com.example.data.model.findIncomingPendingCall
import com.example.data.notifications.VdaaSystemNotificationManager
import com.example.data.repository.ProfileWalletRepository
import com.example.data.repository.RoomRepository
import com.example.data.repository.SocialMatchRepository
import com.example.data.security.DeviceIntegrityGuard
import com.example.data.theme.ThemePreferencesStore
import com.example.ui.components.AvatarBubble
import com.example.ui.components.FloatingMiniRoomBar
import com.example.ui.components.ScreenShareBlackFrameMonitor
import com.example.ui.components.ShareRoomToFriendsDialog
import com.example.ui.components.ShareablePrivateBrowserOverlay
import com.example.ui.components.SyncedCallYouTubeAudioPlayer
import com.example.ui.components.VdaaLiveBadge
import com.example.ui.components.VdaaMotion
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CallEndedSummaryData
import com.example.ui.screens.CallEndedSummaryScreen
import com.example.data.learn.LearnRepository
import com.example.ui.screens.LearnAndGrowScreen
import com.example.ui.screens.HomeDiscoverScreen
import com.example.ui.screens.NameSetupScreen
import com.example.ui.screens.PrivateCallStage
import com.example.ui.screens.PrivateFriendCallScreen
import com.example.ui.screens.ProfileAdminScreen
import com.example.ui.screens.RandomCallScreen
import com.example.ui.screens.RoomLobbyScreen
import com.example.ui.screens.SocialInboxScreen
import com.example.ui.screens.VoiceRoomScreen
import com.example.ui.theme.VdaaAccent
import com.example.ui.theme.VdaaError
import com.example.ui.theme.VdaaGold
import com.example.ui.theme.VdaaMidnight
import com.example.ui.theme.VdaaMidnightDeep
import com.example.ui.theme.VdaaOutline
import com.example.ui.theme.VdaaSurfaceElevated
import com.example.ui.theme.VdaaTalkTheme
import com.example.ui.theme.VdaaTeal
import com.example.ui.theme.VdaaTextMuted
import com.example.ui.theme.VdaaTextPrimary
import com.example.ui.theme.VdaaTextSecondary
import com.example.ui.viewmodel.HomeDiscoverViewModel
import com.example.ui.viewmodel.IncomingMessageAlert
import com.example.ui.viewmodel.LearnViewModel
import com.example.ui.viewmodel.ProfileAdminViewModel
import com.example.ui.viewmodel.RandomCallViewModel
import com.example.ui.viewmodel.SocialInboxViewModel
import com.example.ui.viewmodel.VoiceRoomViewModel
import com.facebook.common.logging.FLog
import com.facebook.common.logging.FLogDefaultLoggingDelegate
import com.facebook.common.logging.LoggingDelegate
import com.facebook.react.modules.core.PermissionListener
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import com.example.ui.components.PassThroughJitsiContainer
import java.net.URL
import org.jitsi.meet.sdk.JitsiMeet
import org.jitsi.meet.sdk.JitsiMeetActivityDelegate
import org.jitsi.meet.sdk.JitsiMeetActivityInterface
import org.jitsi.meet.sdk.JitsiMeetConferenceOptions
import org.jitsi.meet.sdk.JitsiMeetView
import org.jitsi.meet.sdk.log.JitsiMeetBaseLogHandler
import org.jitsi.meet.sdk.log.JitsiMeetDefaultLogHandler
import org.jitsi.meet.sdk.log.JitsiMeetLogger
import timber.log.Timber

private class VdaaReactFLogDelegate(
    private val delegate: LoggingDelegate = FLogDefaultLoggingDelegate.getInstance()
) : LoggingDelegate by delegate {
    private fun isBenignGiphyViewEventMismatch(tag: String?, msg: String?): Boolean {
        return tag == "UIManagerModuleConstantsHelper" &&
            msg != null &&
            msg.contains("RTNGiphyVideoView")
    }

    override fun e(tag: String, msg: String) {
        if (isBenignGiphyViewEventMismatch(tag, msg)) {
            delegate.d(tag, msg)
        } else {
            delegate.e(tag, msg)
        }
    }

    override fun e(tag: String, msg: String, tr: Throwable) {
        if (isBenignGiphyViewEventMismatch(tag, msg)) {
            delegate.d(tag, msg, tr)
        } else {
            delegate.e(tag, msg, tr)
        }
    }

    override fun log(priority: Int, tag: String, msg: String) {
        if (priority >= Log.ERROR && isBenignGiphyViewEventMismatch(tag, msg)) {
            delegate.log(Log.DEBUG, tag, msg)
        } else {
            delegate.log(priority, tag, msg)
        }
    }
}

private object VdaaJitsiLogHandler : JitsiMeetBaseLogHandler() {
    @Volatile
    private var installed = false

    fun installOnce() {
        if (installed) return
        synchronized(this) {
            if (installed) return
            runCatching {
                val baseDelegate = FLogDefaultLoggingDelegate.getInstance()
                baseDelegate.setApplicationTag("VoktalkRN")
                FLog.setLoggingDelegate(VdaaReactFLogDelegate(baseDelegate))
            }
            runCatching {
                // Add first so JitsiMeetLogger.<clinit>() executes and plants JitsiMeetDefaultLogHandler,
                // then immediately remove the default handler so only VdaaJitsiLogHandler remains.
                JitsiMeetLogger.addHandler(this)
                Timber.forest()
                    .filterIsInstance<JitsiMeetDefaultLogHandler>()
                    .forEach { JitsiMeetLogger.removeHandler(it) }
            }
            installed = true
        }
    }

    override fun getDefaultTag(): String = "JitsiMeetSDK"

    override fun doLog(priority: Int, tag: String, message: String) {
        val resolvedTag = tag.takeIf { it.isNotBlank() } ?: defaultTag
        // Public Jitsi servers advertise a server-side dynamicBrandingUrl that Jitsi's config
        // whitelist cannot override; headless audio-only rooms ignore branding assets completely.
        if (priority >= Log.ERROR && message.contains("[app:dynamic-branding]")) {
            Log.println(Log.DEBUG, resolvedTag, message)
            return
        }
        Log.println(priority, resolvedTag, message)
    }
}

class MainActivity : AppCompatActivity(), JitsiMeetActivityInterface {

    internal var nativeJitsiMeetView: JitsiMeetView? = null

    @Volatile
    internal var activeVoiceAudioEngine: VoiceAudioEngine? = null

    @Volatile
    internal var isVoiceAudioSessionActive: Boolean = false

    @Volatile
    internal var keepJitsiHostAlive: Boolean = false

    @Volatile
    internal var isVolumeKeyControlActive: Boolean = false

    internal var revealJitsiVideoSurface by mutableStateOf(false)

    private val _pendingNotificationConversationId = MutableStateFlow<String?>(null)
    internal val pendingNotificationConversationId = _pendingNotificationConversationId.asStateFlow()

    internal fun consumePendingNotificationConversationId() {
        _pendingNotificationConversationId.value = null
    }

    private fun handleNotificationIntent(intent: Intent?) {
        val convId = intent?.getStringExtra(VdaaSystemNotificationManager.EXTRA_OPEN_CONVERSATION_ID)
        if (!convId.isNullOrBlank()) {
            _pendingNotificationConversationId.value = convId
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // Ensure React Native's applicationContext-backed ReactTextView always resolves an AppCompat theme
        applicationContext.setTheme(R.style.Theme_VdaaTalk)
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        VdaaJitsiLogHandler.installOnce()
        VdaaSystemNotificationManager.ensureChannels(applicationContext)
        RemoteConfigManager.initializeAndFetch()
        AdManager.initialize(applicationContext, RemoteConfigManager.config.value.adsEnabled)
        handleNotificationIntent(intent)
        val bootCallPrefsStore = CallPreferencesStore(applicationContext)
        VdaaWebRtcAudioManager.configureBeforeJitsiInit(applicationContext, bootCallPrefsStore)

        // Initialize Jitsi default conference options & host a single native JitsiMeetView
        // BEFORE onResume() runs JitsiMeetActivityDelegate.onHostResume(this). Keeping it at
        // full size & alpha=1f behind the opaque ComposeView ensures React Native + WebRTC
        // initialize reliably without alpha=0f rendering culling or Compose recomposition resets.
        try {
            val giphyDisabledConfig = Bundle().apply {
                putBoolean("enabled", false)
            }
            val analyticsDisabledConfig = Bundle().apply {
                putBoolean("disabled", true)
            }
            val defaultOptions = JitsiMeetConferenceOptions.Builder()
                .setServerURL(URL(RemoteConfigManager.DEFAULT_JITSI_SERVER_URL))
                .setAudioOnly(false)
                .setVideoMuted(true)
                .setAudioMuted(false)
                .setFeatureFlag("welcomepage.enabled", false)
                .setFeatureFlag("prejoinpage.enabled", false)
                .setFeatureFlag("call-integration.enabled", false)
                .setFeatureFlag("pip.enabled", false)
                .setFeatureFlag("notifications.enabled", false)
                .setConfigOverride("dynamicBrandingUrl", "")
                .setConfigOverride("brandingDataUrl", "")
                .setConfigOverride("disableThirdPartyRequests", true)
                .setConfigOverride("disableDeepLinking", true)
                .setConfigOverride("enableWelcomePage", false)
                .setConfigOverride("prejoinPageEnabled", false)
                .setConfigOverride("giphy", giphyDisabledConfig)
                .setConfigOverride("analytics", analyticsDisabledConfig)
                .build()
            JitsiMeet.setDefaultConferenceOptions(defaultOptions)
        } catch (_: Throwable) {
        }

        // Pre-warm audio/Jitsi server DNS + TLS handshake on app start so room & call joins connect faster
        Thread {
            try {
                val targetUrl = com.example.data.jitsi.JitsiConfigStore.latestResolvedConfig.serverUrl
                    .ifBlank { com.example.data.jitsi.JitsiServerConfig.DEFAULT_COMMUNITY_URL }
                val conn = (java.net.URL(targetUrl).openConnection() as java.net.HttpURLConnection).apply {
                    requestMethod = "HEAD"
                    connectTimeout = 4000
                    readTimeout = 4000
                    instanceFollowRedirects = true
                }
                conn.connect()
                conn.responseCode
                conn.disconnect()
            } catch (_: Throwable) {
            }
        }.start()

        val rootContainer = FrameLayout(this)
        val jitsiContainer = PassThroughJitsiContainer(this)
        try {
            val meetView = JitsiMeetView(this).apply {
                isClickable = false
                isFocusable = false
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
            }
            nativeJitsiMeetView = meetView
            jitsiContainer.jitsiMeetView = meetView
            jitsiContainer.addView(
                meetView,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            )
            rootContainer.addView(
                jitsiContainer,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            )
        } catch (_: Throwable) {
            nativeJitsiMeetView = null
        }

        val themeStore = ThemePreferencesStore(applicationContext)
        val composeView = ComposeView(this).apply {
            setContent {
                val isDarkMode by themeStore.isDarkModeFlow.collectAsStateWithLifecycle(initialValue = true)
                val themeScope = rememberCoroutineScope()
                VdaaTalkTheme(
                    darkTheme = isDarkMode,
                    onToggleTheme = {
                        val nextDark = !isDarkMode
                        themeScope.launch { themeStore.setDarkMode(nextDark) }
                    }
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(if (revealJitsiVideoSurface) Color.Transparent else VdaaMidnight)
                    ) {
                        AppNavigation()
                    }
                }
            }
        }
        rootContainer.addView(
            composeView,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )
        setContentView(rootContainer)
    }

    @SuppressLint("RestrictedApi")
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val activeForVolume = isVolumeKeyControlActive || isVoiceAudioSessionActive
        if (activeForVolume &&
            (event.keyCode == KeyEvent.KEYCODE_VOLUME_UP || event.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN)
        ) {
            if (event.action == KeyEvent.ACTION_DOWN) {
                val direction = if (event.keyCode == KeyEvent.KEYCODE_VOLUME_UP) {
                    AudioManager.ADJUST_RAISE
                } else {
                    AudioManager.ADJUST_LOWER
                }
                activeVoiceAudioEngine?.adjustCallVolumeByHardwareKey(direction)
            }
            // Consume both ACTION_DOWN and ACTION_UP so Android's coarse default key handler
            // never overrides our fine-grained 2%-100% voice/call attenuation.
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    override fun requestPermissions(
        permissions: Array<String>,
        requestCode: Int,
        listener: PermissionListener?
    ) {
        JitsiMeetActivityDelegate.requestPermissions(this, permissions, requestCode, listener)
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        JitsiMeetActivityDelegate.onRequestPermissionsResult(requestCode, permissions, grantResults)
    }

    @Suppress("DEPRECATION")
    @Deprecated("Required by JitsiMeetActivityDelegate")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        JitsiMeetActivityDelegate.onActivityResult(this, requestCode, resultCode, data)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleNotificationIntent(intent)
        JitsiMeetActivityDelegate.onNewIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        JitsiMeetActivityDelegate.onHostResume(this)
    }

    override fun onPause() {
        super.onPause()
        // Keep WebRTC/Jitsi two-way audio & silent pre-connections running while minimized or
        // during transient permission/system overlays. Only pause the React host when truly idle.
        if (!isVoiceAudioSessionActive && !keepJitsiHostAlive) {
            JitsiMeetActivityDelegate.onHostPause(this)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        VdaaWebRtcAudioManager.clearOnDestroy()
        if (!isChangingConfigurations) {
            try {
                val activeUid = Firebase.auth.currentUser?.uid
                if (!activeUid.isNullOrBlank()) {
                    val db = FirebaseFirestore.getInstance(getString(R.string.firestore_database_id))
                    ProfileWalletRepository(db).updateUserPresenceFireAndForget(false, expectedUid = activeUid)
                }
            } catch (_: Throwable) {
            }
            if (VdaaVoiceCallService.getActiveOrPersistedRoomId(this) != null) {
                // Keep service/cleanup alive long enough to vacate any speaker seat and exit the room
                // cleanly when the user swipes Voktalk away from Android Recents.
                VdaaVoiceCallService.triggerExitCleanupAndStop(this)
            } else {
                VdaaVoiceCallService.stop(this)
            }
        }
        activeVoiceAudioEngine = null
        isVoiceAudioSessionActive = false
        keepJitsiHostAlive = false
        isVolumeKeyControlActive = false
        try {
            nativeJitsiMeetView?.abort()
            nativeJitsiMeetView?.dispose()
        } catch (_: Throwable) {
        }
        nativeJitsiMeetView = null
        JitsiMeetActivityDelegate.onHostDestroy(this)
    }
}

private data class VdaaNavTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val vdaaTabs = listOf(
    VdaaNavTab("Discover", Icons.Rounded.Explore, Icons.Outlined.Explore, "nav_discover"),
    VdaaNavTab("Rooms", Icons.Rounded.Groups, Icons.Outlined.Groups, "nav_rooms"),
    VdaaNavTab("Call", Icons.Rounded.PhoneInTalk, Icons.Outlined.PhoneInTalk, "nav_random"),
    VdaaNavTab("Inbox", Icons.Rounded.ChatBubble, Icons.Outlined.ChatBubbleOutline, "nav_inbox"),
    VdaaNavTab("Profile", Icons.Rounded.Person, Icons.Outlined.Person, "nav_profile")
)

@Composable
fun AppNavigation() {
    val context = LocalContext.current
    val deviceIntegrity = remember(context) { DeviceIntegrityGuard.evaluate(context) }
    if (deviceIntegrity.isCloned) {
        CloneBlockedScreen(reason = deviceIntegrity.reason)
        return
    }

    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val auth = Firebase.auth
    // Enforce cache-backed guest session rule BEFORE mounting AuthenticatedVdaaShell:
    // If the user cleared app cache while signed in as a Guest, immediately sign out so the
    // next Guest login creates a brand-new guest account. Google accounts are never affected.
    remember(context) {
        AuthManager.enforceGuestCacheConsistency(context)
        Unit
    }
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)

    LaunchedEffect(Unit) {
        val clearedGuest = AuthManager.enforceGuestCacheConsistency(context)
        if (!clearedGuest && auth.currentUser == null) {
            AuthManager.attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = {},
                onUnauthenticated = {},
                scope = scope
            )
        }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        key(user.uid) {
            AuthenticatedVdaaShell(
                currentUserId = user.uid,
                deviceIdHash = deviceIntegrity.deviceIdHash
            )
        }
    }
}

@Composable
private fun CloneBlockedScreen(reason: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VdaaMidnight)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = VdaaSurface,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, VdaaError.copy(alpha = 0.7f)),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp)
                .testTag("clone_blocked_screen")
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Warning,
                    contentDescription = "App cloning blocked",
                    tint = VdaaError,
                    modifier = Modifier.size(48.dp)
                )
                Text(
                    text = "Cloned App Detected",
                    style = MaterialTheme.typography.headlineSmall,
                    color = VdaaTextPrimary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = reason.ifBlank {
                        "Running Voktalk inside an app cloner, dual-app space, or virtual container is not permitted. All server features are disabled."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = VdaaTextSecondary
                )
                Text(
                    text = "Please uninstall the cloned copy and use the official Voktalk app directly on your primary device profile.",
                    style = MaterialTheme.typography.labelMedium,
                    color = VdaaGold
                )
            }
        }
    }
}

@Composable
private fun AuthenticatedVdaaShell(
    currentUserId: String,
    deviceIdHash: String = ""
) {
    val hostContext = LocalContext.current
    val shellContext = hostContext.applicationContext
    val mainActivity = hostContext as? MainActivity
    val shellScope = rememberCoroutineScope()
    val sharedJitsiBridge = remember(currentUserId) { JitsiConferenceBridge(shellContext) }
    val sharedAudioEngine = remember(currentUserId) { VoiceAudioEngine(shellContext) }
    val activityMeetView = mainActivity?.nativeJitsiMeetView
    DisposableEffect(sharedJitsiBridge, activityMeetView) {
        if (activityMeetView != null) {
            sharedJitsiBridge.attachView(activityMeetView, ownedByActivity = true)
        }
        onDispose {
            if (activityMeetView != null) {
                sharedJitsiBridge.detachView(activityMeetView, disposeView = false)
            }
        }
    }
    // Pre-boot the Jitsi React Native + Hermes + WebRTC stack in idle standby right after
    // first frame renders so tapping any room later skips the 2.5–4.5s cold-start stall.
    LaunchedEffect(sharedJitsiBridge, activityMeetView) {
        if (activityMeetView != null) {
            delay(250L)
            mainActivity?.let { act -> runCatching { JitsiMeetActivityDelegate.onHostResume(act) } }
            sharedJitsiBridge.warmUpEngine()
        }
    }
    DisposableEffect(sharedJitsiBridge, sharedAudioEngine) {
        VdaaWebRtcAudioManager.setSampleConsumer { pcm, rate, ch ->
            sharedAudioEngine.offerWebRtcAudioSamples(pcm, rate, ch)
        }
        onDispose {
            VdaaWebRtcAudioManager.setSampleConsumer(null)
            JitsiTokenFetcher.clearCache()
            sharedJitsiBridge.dispose()
            sharedAudioEngine.releasePlayback()
        }
    }

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var activeRoomId by rememberSaveable { mutableStateOf<String?>(null) }
    var activeRoomStealth by rememberSaveable { mutableStateOf(false) }
    var roomSessionNonce by rememberSaveable { mutableIntStateOf(0) }
    var isRoomMinimized by rememberSaveable { mutableStateOf(false) }
    var showMiniShareDialog by remember { mutableStateOf(false) }
    var liveRoomJoinedAtMs by rememberSaveable { mutableLongStateOf(0L) }
    var callEndedSummary by remember { mutableStateOf<CallEndedSummaryData?>(null) }
    var showLearnAndGrow by rememberSaveable { mutableStateOf(false) }

    val remoteConfig by RemoteConfigManager.config.collectAsStateWithLifecycle()
    LaunchedEffect(remoteConfig.adsEnabled) {
        if (remoteConfig.adsEnabled) {
            AdManager.initialize(shellContext, adsEnabled = true)
        }
    }

    // Persistent shell ViewModels so Inbox, Discover, Random Call & Profile stay responsive while staying live in a Room
    val homeVm: HomeDiscoverViewModel = viewModel(
        key = "${currentUserId}_home",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                HomeDiscoverViewModel(
                    profileRepo = ProfileWalletRepository(db),
                    roomRepo = RoomRepository(db),
                    currentUserId = currentUserId,
                    audioEngine = sharedAudioEngine,
                    deviceIdHash = deviceIdHash,
                    appContext = app.applicationContext
                )
            }
        }
    )

    val randomVm: RandomCallViewModel = viewModel(
        key = "${currentUserId}_random",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                RandomCallViewModel(
                    currentUserId = currentUserId,
                    profileRepo = ProfileWalletRepository(db),
                    socialRepo = SocialMatchRepository(db),
                    audioEngine = sharedAudioEngine,
                    jitsiConfigStore = JitsiConfigStore(app),
                    jitsiBridge = sharedJitsiBridge,
                    callPrefsStore = CallPreferencesStore(app)
                )
            }
        }
    )

    val socialVm: SocialInboxViewModel = viewModel(
        key = "${currentUserId}_social",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                SocialInboxViewModel(currentUserId, ProfileWalletRepository(db), SocialMatchRepository(db))
            }
        }
    )

    val profileVm: ProfileAdminViewModel = viewModel(
        key = "${currentUserId}_profile",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                ProfileAdminViewModel(
                    currentUserId = currentUserId,
                    profileRepo = ProfileWalletRepository(db),
                    roomRepo = RoomRepository(db),
                    socialRepo = SocialMatchRepository(db),
                    jitsiConfigStore = JitsiConfigStore(app),
                    audioEngine = sharedAudioEngine,
                    appContext = app,
                    callPrefsStore = CallPreferencesStore(app)
                )
            }
        }
    )

    val learnVm: LearnViewModel = viewModel(
        key = "${currentUserId}_learn",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                LearnViewModel(
                    repository = LearnRepository(db, app.applicationContext),
                    currentUserId = currentUserId,
                    isAdmin = homeVm.isSafetyAdmin,
                    adminEmail = Firebase.auth.currentUser?.email.orEmpty()
                )
            }
        }
    )

    val sharedRoomPreconnector = remember(currentUserId, sharedJitsiBridge, homeVm.isSafetyAdmin) {
        JitsiRoomPreconnector(
            scope = shellScope,
            jitsiBridge = sharedJitsiBridge,
            currentUserId = currentUserId,
            isSafetyAdmin = homeVm.isSafetyAdmin
        )
    }
    DisposableEffect(sharedRoomPreconnector) {
        onDispose { sharedRoomPreconnector.dispose() }
    }

    // Keep VoiceRoomViewModel alive whenever activeRoomId != null (even when minimized to browse Inbox/Discover)
    val activeRoomVm: VoiceRoomViewModel? = activeRoomId?.let { roomId ->
        val launchStealth = activeRoomStealth
        viewModel(
            key = "${currentUserId}_room_${roomId}_${launchStealth}_$roomSessionNonce",
            factory = viewModelFactory {
                initializer {
                    val app = checkNotNull(this[APPLICATION_KEY])
                    val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                    VoiceRoomViewModel(
                        roomId = roomId,
                        currentUserId = currentUserId,
                        profileRepo = ProfileWalletRepository(db),
                        roomRepo = RoomRepository(db),
                        socialRepo = SocialMatchRepository(db),
                        audioEngine = sharedAudioEngine,
                        jitsiConfigStore = JitsiConfigStore(app),
                        jitsiBridge = sharedJitsiBridge,
                        initialStealthMode = launchStealth,
                        preconnector = sharedRoomPreconnector,
                        appContext = app.applicationContext,
                        initialRoom = homeVm.findLoadedRoom(roomId)
                    )
                }
            }
        )
    }

    val homeProfileState by homeVm.myProfile.collectAsStateWithLifecycle()
    val isSavingOnboarding by homeVm.isSavingOnboarding.collectAsStateWithLifecycle()
    val onboardingError by homeVm.onboardingError.collectAsStateWithLifecycle()

    val onboardingProfile = (homeProfileState as? UiState.Success)?.data
    if (onboardingProfile != null && !onboardingProfile.onboardingCompleted) {
        NameSetupScreen(
            profile = onboardingProfile,
            isSaving = isSavingOnboarding,
            errorMessage = onboardingError,
            onCompleteSetup = homeVm::completeNameOnboarding
        )
        return
    }

    val callSessions by randomVm.callSessions.collectAsStateWithLifecycle()
    val acceptingCallId by randomVm.acceptingSessionIdFlow.collectAsStateWithLifecycle()
    val pendingSecondsLeft by randomVm.pendingSecondsLeft.collectAsStateWithLifecycle()
    val outgoingDirectCallTarget by randomVm.outgoingDirectCallTarget.collectAsStateWithLifecycle()
    val callTimerSeconds by randomVm.callTimerSeconds.collectAsStateWithLifecycle()
    val isCallMicMuted by randomVm.isMicMuted.collectAsStateWithLifecycle()
    val callMicLevel by randomVm.micLevel.collectAsStateWithLifecycle()
    val callSpeakerphoneOn by randomVm.speakerphoneOn.collectAsStateWithLifecycle()
    val callAudioOutputLabel by randomVm.audioOutputLabel.collectAsStateWithLifecycle()
    val callMasterVolume by randomVm.masterVolume.collectAsStateWithLifecycle()
    val callJitsiState by randomVm.jitsiState.collectAsStateWithLifecycle()
    val randomFriendIds by randomVm.friendIds.collectAsStateWithLifecycle()
    val callFeedback by randomVm.feedback.collectAsStateWithLifecycle()
    val callWalletState by randomVm.walletState.collectAsStateWithLifecycle()
    val activeCallGiftEffect by randomVm.activeGiftEffect.collectAsStateWithLifecycle()
    val jitsiConfig by randomVm.jitsiConfig.collectAsStateWithLifecycle()
    val myProfile by randomVm.myProfile.collectAsStateWithLifecycle()
    val homeRoomsState by homeVm.filteredRooms.collectAsStateWithLifecycle()
    val requestsState by socialVm.friendRequestsState.collectAsStateWithLifecycle()
    val friendshipsState by socialVm.friendshipsState.collectAsStateWithLifecycle()
    val profilesByUid by socialVm.profilesByUid.collectAsStateWithLifecycle()
    val unreadConversationsCount by socialVm.unreadConversationCount.collectAsStateWithLifecycle()
    val callAudioPrefs by profileVm.callAudioPrefs.collectAsStateWithLifecycle()
    val myNotifications by homeVm.notifications.collectAsStateWithLifecycle()

    val activeConversationId by socialVm.activeConversationId.collectAsStateWithLifecycle()
    val inAppMessageBanner by socialVm.inAppMessageBanner.collectAsStateWithLifecycle()
    val pendingNotificationConvId = mainActivity?.pendingNotificationConversationId
        ?.collectAsStateWithLifecycle()?.value

    val friendshipsList = remember(friendshipsState) {
        (friendshipsState as? UiState.Success)?.data ?: emptyList()
    }

    // Sync App Sound toggle to global VoiceAudioEngine
    LaunchedEffect(callAudioPrefs.soundsEnabled) {
        sharedAudioEngine.setAppSoundsEnabled(callAudioPrefs.soundsEnabled)
    }

    // Global online presence heartbeat (marks user online while app is foregrounded, offline on background/close)
    val presenceRepo = remember(shellContext) {
        val db = FirebaseFirestore.getInstance(shellContext.getString(R.string.firestore_database_id))
        ProfileWalletRepository(db)
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    val presenceScope = rememberCoroutineScope()
    var isAppForeground by remember { mutableStateOf(true) }
    DisposableEffect(lifecycleOwner, presenceRepo, currentUserId) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    isAppForeground = true
                    presenceRepo.updateUserPresenceFireAndForget(true, expectedUid = currentUserId)
                }
                Lifecycle.Event.ON_STOP -> {
                    isAppForeground = false
                    presenceRepo.updateUserPresenceFireAndForget(false, expectedUid = currentUserId)
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        presenceRepo.updateUserPresenceFireAndForget(true, expectedUid = currentUserId)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            presenceRepo.updateUserPresenceFireAndForget(false, expectedUid = currentUserId)
        }
    }
    LaunchedEffect(isAppForeground, presenceRepo, currentUserId) {
        while (isActive && isAppForeground) {
            presenceRepo.updateUserPresence(true, expectedUid = currentUserId)
            delay(30_000L)
        }
    }

    // Pre-warm DNS + TLS connections to the Jitsi server and token APIs on launch & foreground resume
    LaunchedEffect(
        isAppForeground,
        jitsiConfig.serverUrl,
        jitsiConfig.tokenEndpointUrl,
        remoteConfig.voiceTokenEndpoint
    ) {
        if (isAppForeground) {
            JitsiConnectionWarmer.warmEndpoints(
                scope = shellScope,
                serverUrl = jitsiConfig.serverUrl,
                tokenEndpointUrl = jitsiConfig.tokenEndpointUrl,
                voiceTokenEndpointUrl = remoteConfig.voiceTokenEndpoint
            )
        }
    }

    // Proactively prefetch JWT/ICE credentials for the top 3 active rooms when dynamic tokens are enabled
    val hasActiveVoiceCall = remember(callSessions) { callSessions.any { it.status == "active" } }
    LaunchedEffect(
        homeRoomsState,
        myProfile?.publicPersonaName,
        jitsiConfig.serverUrl,
        jitsiConfig.tokenEndpointUrl,
        activeRoomId,
        hasActiveVoiceCall
    ) {
        if (!jitsiConfig.hasDynamicTokenService || activeRoomId != null || hasActiveVoiceCall) return@LaunchedEffect
        val topRooms = (homeRoomsState as? UiState.Success)?.data
            ?.filter { it.status == "active" || it.status == "locked" }
            ?.take(3)
            .orEmpty()
        topRooms.forEach { room ->
            sharedRoomPreconnector.prefetchJwtOnly(
                room = room,
                profile = myProfile,
                config = jitsiConfig,
                isStealthMode = homeVm.isSafetyAdmin
            )
        }
    }

    // Periodic lightweight tick so abrupt friend disconnects (stale lastSeenEpochMs) also fire
    // offline notifications promptly even without an explicit ON_STOP write from the peer device.
    var presenceEvalTick by remember(currentUserId) { mutableLongStateOf(0L) }
    LaunchedEffect(currentUserId) {
        while (isActive) {
            delay(10_000L)
            presenceEvalTick += 1L
        }
    }

    // Notify user immediately when any friend comes online OR goes offline (suppressed during cold-launch hydration)
    val friendOnlineSnapshot = remember(currentUserId) { mutableMapOf<String, Boolean>() }
    var friendOnlineInitialized by remember(currentUserId) { mutableStateOf(false) }
    val shellMountedAtMs = remember(currentUserId) { System.currentTimeMillis() }
    LaunchedEffect(
        friendshipsList,
        profilesByUid,
        presenceEvalTick,
        callAudioPrefs.notificationsEnabled,
        callAudioPrefs.soundsEnabled
    ) {
        if (friendshipsList.isEmpty() || profilesByUid.isEmpty()) return@LaunchedEffect
        val nowMs = System.currentTimeMillis()
        val currentMap = mutableMapOf<String, Pair<String, Boolean>>()
        friendshipsList.forEach { f ->
            val peerId = if (f.user1Id == currentUserId) f.user2Id else f.user1Id
            val peerName = if (f.user1Id == currentUserId) f.user2Name else f.user1Name
            val profile = profilesByUid[peerId]
            val resolvedName = peerName.ifBlank { profile?.publicPersonaName ?: "Friend" }
            val online = profile?.isCurrentlyOnline(nowMs) == true
            currentMap[peerId] = resolvedName to online
        }
        val transitions = detectFriendPresenceTransitions(
            previousOnlineByUid = friendOnlineSnapshot,
            currentFriends = currentMap,
            initialized = friendOnlineInitialized
        )
        val pastStartupHydrationWindow = (nowMs - shellMountedAtMs) >= 5_000L
        if (!friendOnlineInitialized) {
            friendOnlineInitialized = true
        } else if (callAudioPrefs.notificationsEnabled && pastStartupHydrationWindow) {
            transitions.forEach { change ->
                when (change.transition) {
                    FriendPresenceTransition.CAME_ONLINE -> {
                        VdaaSystemNotificationManager.showFriendOnlineNotification(
                            context = shellContext,
                            friendId = change.friendId,
                            friendName = change.friendName,
                            notificationsEnabled = callAudioPrefs.notificationsEnabled,
                            soundEnabled = callAudioPrefs.soundsEnabled
                        )
                    }
                    FriendPresenceTransition.WENT_OFFLINE -> {
                        VdaaSystemNotificationManager.showFriendOfflineNotification(
                            context = shellContext,
                            friendId = change.friendId,
                            friendName = change.friendName,
                            notificationsEnabled = callAudioPrefs.notificationsEnabled,
                            soundEnabled = callAudioPrefs.soundsEnabled
                        )
                    }
                }
            }
        }
    }

    // Push system notification to BOTH users whenever a new screenshot_alert notification arrives
    val seenScreenshotNotifIds = remember(currentUserId) { mutableSetOf<String>() }
    var screenshotNotifInitialized by remember(currentUserId) { mutableStateOf(false) }
    LaunchedEffect(myNotifications, callAudioPrefs.notificationsEnabled, callAudioPrefs.soundsEnabled) {
        val screenshotAlerts = myNotifications.filter { it.type == "screenshot_alert" }
        if (!screenshotNotifInitialized) {
            screenshotAlerts.forEach { seenScreenshotNotifIds.add(it.id) }
            screenshotNotifInitialized = true
        } else {
            screenshotAlerts.forEach { notif ->
                if (seenScreenshotNotifIds.add(notif.id) && callAudioPrefs.notificationsEnabled) {
                    VdaaSystemNotificationManager.showScreenshotNotification(
                        context = shellContext,
                        conversationId = notif.roomId,
                        actorName = notif.actorName.ifBlank { "Someone" },
                        notificationsEnabled = callAudioPrefs.notificationsEnabled,
                        soundEnabled = callAudioPrefs.soundsEnabled
                    )
                }
            }
        }
    }

    val activeCall = remember(callSessions, acceptingCallId) {
        callSessions.firstOrNull { it.status == "active" }
            ?: acceptingCallId?.let { id ->
                callSessions.firstOrNull { it.id == id && it.status == "pending" }
            }
    }
    val callFriendIds = remember(friendshipsList, randomFriendIds, currentUserId) {
        val fromShell = friendshipsList.mapNotNull { f ->
            val peer = if (f.user1Id == currentUserId) f.user2Id else f.user1Id
            peer.takeIf { it.isNotBlank() }
        }.toSet()
        fromShell + randomFriendIds
    }
    val canShareScreenInActiveCall = remember(activeCall, currentUserId, callFriendIds) {
        RandomCallViewModel.canShareScreenInCall(activeCall, currentUserId, callFriendIds)
    }
    var isRemoteScreenViewerMinimized by remember(activeCall?.id) { mutableStateOf(false) }
    var showPrivateBrowserInCall by rememberSaveable(activeCall?.id) { mutableStateOf(false) }
    var isRemoteScreenProtected by remember(activeCall?.id) { mutableStateOf(false) }
    var isRemoteScreenInitialLoading by remember(activeCall?.id) { mutableStateOf(false) }
    var consecutiveBlackSamples by remember(activeCall?.id) { mutableIntStateOf(0) }
    var remoteScreenRefreshNonce by remember(activeCall?.id) { mutableIntStateOf(0) }
    val remoteCallMediaAudio by sharedJitsiBridge.remoteCallMediaAudio.collectAsStateWithLifecycle()
    var callSharedMediaMuted by remember(activeCall?.id) { mutableStateOf(false) }
    var callSharedMediaVolume by remember(activeCall?.id) { mutableFloatStateOf(1.0f) }
    var callSharedMediaResyncNonce by remember(activeCall?.id) { mutableIntStateOf(0) }

    LaunchedEffect(activeCall?.id, callJitsiState.remoteScreenSharingActive) {
        if (activeCall == null) {
            showPrivateBrowserInCall = false
        }
        if (activeCall == null || !callJitsiState.remoteScreenSharingActive) {
            isRemoteScreenViewerMinimized = false
            isRemoteScreenProtected = false
            isRemoteScreenInitialLoading = false
            consecutiveBlackSamples = 0
        } else {
            // Automatically pop open live screen-share viewer when friend begins sharing
            isRemoteScreenViewerMinimized = false
            isRemoteScreenInitialLoading = true
            isRemoteScreenProtected = false
            consecutiveBlackSamples = 0
        }
    }
    val activeDirectFriendCall = remember(activeCall) {
        activeCall?.takeIf { it.callType == "group" }
    }
    val pendingDirectFriendCall = remember(callSessions, activeCall?.id) {
        callSessions
            .filter { it.status == "pending" && it.callType == "group" && it.id != activeCall?.id }
            .maxByOrNull { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
    }
    val isOutgoingPrivateCall = outgoingDirectCallTarget != null ||
        (pendingDirectFriendCall != null && !pendingDirectFriendCall.hasPendingActionFor(currentUserId))
    val isIncomingPrivateCall = pendingDirectFriendCall != null &&
        pendingDirectFriendCall.hasPendingActionFor(currentUserId)
    val showRemoteScreenOverlayForRandomFriendCall = activeDirectFriendCall == null &&
        activeCall != null &&
        canShareScreenInActiveCall &&
        callJitsiState.remoteScreenSharingActive &&
        !isRemoteScreenViewerMinimized
    val showFullScreenPrivateCall = activeDirectFriendCall != null ||
        isOutgoingPrivateCall ||
        (isIncomingPrivateCall && (activeRoomId == null || isRoomMinimized)) ||
        showRemoteScreenOverlayForRandomFriendCall
    val isShowingLiveScreenShareVideo = showFullScreenPrivateCall &&
        canShareScreenInActiveCall &&
        callJitsiState.remoteScreenSharingActive &&
        !isRemoteScreenViewerMinimized &&
        !showPrivateBrowserInCall
    DisposableEffect(mainActivity, activityMeetView, isShowingLiveScreenShareVideo) {
        mainActivity?.revealJitsiVideoSurface = isShowingLiveScreenShareVideo
        if (isShowingLiveScreenShareVideo) {
            mainActivity?.let { act -> runCatching { JitsiMeetActivityDelegate.onHostResume(act) } }
            activityMeetView?.post {
                activityMeetView.requestLayout()
                activityMeetView.invalidate()
            }
            sharedJitsiBridge.refreshRemoteVideoFocus()
        }
        onDispose {
            mainActivity?.revealJitsiVideoSurface = false
        }
    }
    // Lightweight monitor while watching a remote shared screen: auto-clears the non-blocking
    // syncing pill after ~2s and only surfaces a subtle top hint if PixelCopy.SUCCESS genuinely
    // confirms solid-black FLAG_SECURE pixels (never obstructing the live WebRTC video surface).
    LaunchedEffect(isShowingLiveScreenShareVideo, activityMeetView, remoteScreenRefreshNonce) {
        if (!isShowingLiveScreenShareVideo) {
            isRemoteScreenProtected = false
            isRemoteScreenInitialLoading = false
            consecutiveBlackSamples = 0
            return@LaunchedEffect
        }
        var totalSamples = 0
        while (isActive) {
            delay(1_000L)
            totalSamples += 1
            if (totalSamples >= 2 && isRemoteScreenInitialLoading) {
                isRemoteScreenInitialLoading = false
            }
            ScreenShareBlackFrameMonitor.sampleViewSurface(activityMeetView) { isBlack ->
                if (isBlack) {
                    val nextCount = consecutiveBlackSamples + 1
                    consecutiveBlackSamples = nextCount
                    isRemoteScreenProtected = ScreenShareBlackFrameMonitor.evaluateBlackScreenTransition(
                        consecutiveBlackSamples = nextCount,
                        isCurrentlyProtected = isRemoteScreenProtected
                    )
                    if (totalSamples >= 2) {
                        isRemoteScreenInitialLoading = false
                    }
                } else {
                    consecutiveBlackSamples = 0
                    isRemoteScreenInitialLoading = false
                    isRemoteScreenProtected = false
                }
            }
        }
    }
    LaunchedEffect(showFullScreenPrivateCall, callFeedback) {
        val msg = callFeedback
        if (showFullScreenPrivateCall && !msg.isNullOrBlank()) {
            android.widget.Toast.makeText(shellContext, msg, android.widget.Toast.LENGTH_SHORT).show()
            randomVm.clearFeedback()
        }
    }
    var hasCallAudioPermission by remember {
        mutableStateOf(
            androidx.core.content.ContextCompat.checkSelfPermission(
                hostContext,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
        )
    }
    var upfrontPermissionsRequested by rememberSaveable(currentUserId) { mutableStateOf(false) }
    val upfrontPermissionsLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        if (results.containsKey(Manifest.permission.RECORD_AUDIO)) {
            hasCallAudioPermission = results[Manifest.permission.RECORD_AUDIO] == true
        }
    }
    val callAudioPermLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { granted -> hasCallAudioPermission = granted }

    // Request all required runtime permissions (Microphone + Background Call Notification on Android 13+)
    // upfront once right after login & name setup so users aren't interrupted when entering rooms or taking seats.
    LaunchedEffect(currentUserId, upfrontPermissionsRequested) {
        if (!upfrontPermissionsRequested) {
            upfrontPermissionsRequested = true
            val missing = mutableListOf<String>()
            if (androidx.core.content.ContextCompat.checkSelfPermission(
                    hostContext,
                    Manifest.permission.RECORD_AUDIO
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                missing.add(Manifest.permission.RECORD_AUDIO)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                androidx.core.content.ContextCompat.checkSelfPermission(
                    hostContext,
                    Manifest.permission.BLUETOOTH_CONNECT
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                missing.add(Manifest.permission.BLUETOOTH_CONNECT)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                androidx.core.content.ContextCompat.checkSelfPermission(
                    hostContext,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                missing.add(Manifest.permission.POST_NOTIFICATIONS)
            }
            if (missing.isNotEmpty()) {
                upfrontPermissionsLauncher.launch(missing.toTypedArray())
            }
        }
    }

    val pendingAnyCall = remember(callSessions, activeCall?.id) {
        callSessions
            .filter { it.status == "pending" && it.id != activeCall?.id }
            .maxByOrNull { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
    }

    LaunchedEffect(
        activeCall?.id,
        activeCall?.status,
        canShareScreenInActiveCall,
        hasCallAudioPermission,
        myProfile?.publicPersonaName,
        jitsiConfig.serverUrl,
        jitsiConfig.jwtToken,
        jitsiConfig.tokenEndpointUrl
    ) {
        val currentHasPerm = androidx.core.content.ContextCompat.checkSelfPermission(
            hostContext,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (currentHasPerm != hasCallAudioPermission) {
            hasCallAudioPermission = currentHasPerm
        }
        randomVm.syncActiveCall(activeCall, currentHasPerm, jitsiConfig)
    }

    // Pre-warm Jitsi audio connection silently while ringing so tapping Answer connects instantaneously
    LaunchedEffect(
        pendingAnyCall?.id,
        activeCall?.id,
        activeRoomId,
        hasCallAudioPermission,
        myProfile?.publicPersonaName,
        jitsiConfig.serverUrl,
        jitsiConfig.jwtToken,
        jitsiConfig.tokenEndpointUrl
    ) {
        randomVm.syncPendingCall(
            pendingCall = pendingAnyCall,
            hasAudioPermission = hasCallAudioPermission,
            config = jitsiConfig,
            hasActiveCall = activeCall != null,
            hasActiveRoom = activeRoomId != null
        )
    }

    // Collect live VoiceRoom state when active (for FloatingMiniRoomBar, Inbox sharing & hardware volume key routing)
    val activeRoomState = activeRoomVm?.roomState?.collectAsStateWithLifecycle()?.value
    val activeRoom = (activeRoomState as? UiState.Success)?.data
    val activeSeatsState = activeRoomVm?.seatsState?.collectAsStateWithLifecycle()?.value
    val activeSeats = (activeSeatsState as? UiState.Success)?.data ?: emptyList()
    val myActiveSeat = activeSeats.firstOrNull { it.occupantId == currentUserId }
    val hasJoinedLiveRoom = activeRoomVm?.hasJoinedLiveCall?.collectAsStateWithLifecycle()?.value ?: false
    val roomDeafened = activeRoomVm?.deafened?.collectAsStateWithLifecycle()?.value ?: false
    val roomJitsiState = activeRoomVm?.jitsiState?.collectAsStateWithLifecycle()?.value

    LaunchedEffect(activeRoomId, activeRoom?.title) {
        randomVm.setActiveRoomGuard(
            inRoom = activeRoomId != null,
            roomTitle = activeRoom?.title
        )
    }

    LaunchedEffect(activeRoomId, hasJoinedLiveRoom) {
        if (activeRoomId != null && hasJoinedLiveRoom && liveRoomJoinedAtMs == 0L) {
            liveRoomJoinedAtMs = System.currentTimeMillis()
        } else if (activeRoomId == null) {
            liveRoomJoinedAtMs = 0L
        }
    }

    // Keep room audio & mic monitor synchronized even when minimized to Inbox / Discover
    if (activeRoomVm != null && isRoomMinimized) {
        LaunchedEffect(
            hasJoinedLiveRoom,
            hasCallAudioPermission,
            roomJitsiState?.phase,
            roomJitsiState?.sdkAudioMuted,
            myActiveSeat?.occupantId,
            myActiveSeat?.micPermission,
            activeRoom?.announcementLocked,
            activeRoom?.bigBossTakeoverActive
        ) {
            activeRoomVm.syncMicMonitor(hasCallAudioPermission, myActiveSeat)
        }
    }

    // Route hardware Volume Up / Volume Down keys directly to live Voice Call / Room Audio stream
    // and run VdaaVoiceCallService Foreground Service so two-way audio survives app minimization.
    val hasLiveVoiceSession = (activeRoomId != null && hasJoinedLiveRoom) || (activeCall != null)
    val liveSessionNotificationTitle = remember(activeRoom?.title, activeCall?.id, currentUserId) {
        when {
            activeCall != null -> {
                val peer = if (activeCall.callerId == currentUserId) activeCall.calleeName else activeCall.callerName
                "1-to-1 Voice Call • ${peer.ifBlank { "Voktalk Call" }}"
            }
            activeRoom != null -> "Voice Room • ${activeRoom.title.ifBlank { "Live Lounge" }}"
            else -> "Voktalk Live Audio"
        }
    }
    val liveSessionNotificationSubtitle = remember(
        myActiveSeat?.canSpeak,
        activeCall?.id,
        roomDeafened,
        callJitsiState.isLocalScreenSharing
    ) {
        when {
            activeCall != null && callJitsiState.isLocalScreenSharing ->
                "Sharing your screen with friend • Tap to return"
            activeCall != null -> "Voice active in background • Tap to return"
            roomDeafened -> "Room audio deafened • Tap to return"
            myActiveSeat?.canSpeak == true -> "Speaking on Seat #${myActiveSeat.seatNumber} • Audio active in background"
            myActiveSeat != null -> "Seated (Muted) • Listening in background"
            else -> "Listening live in background • Tap to return"
        }
    }

    // Startup orphan self-heal: if an aggressive OEM SIGKILLed the app from Recents before exit
    // cleanup finished, automatically vacate the leftover seat and remove the user from that room.
    LaunchedEffect(currentUserId, shellContext) {
        val persisted = VdaaVoiceCallService.getPersistedActiveRoom(shellContext)
        if (persisted != null) {
            val (staleRoomId, staleUserId) = persisted
            if (staleUserId == currentUserId && activeRoomId != staleRoomId) {
                VdaaVoiceCallService.performRoomExitCleanup(
                    context = shellContext,
                    explicitRoomId = staleRoomId,
                    explicitUid = staleUserId
                )
            }
        }
    }

    // Keep service updated & persisted with activeRoomId so swiping app away from Recents removes
    // the user from their room & releases any speaker seat reliably.
    LaunchedEffect(activeRoomId, currentUserId) {
        VdaaVoiceCallService.setActiveRoom(shellContext, activeRoomId, currentUserId)
    }

    LaunchedEffect(hasLiveVoiceSession, activeRoomId, currentUserId, liveSessionNotificationTitle, liveSessionNotificationSubtitle) {
        if (hasLiveVoiceSession || activeRoomId != null) {
            VdaaVoiceCallService.startOrUpdate(
                context = shellContext,
                title = liveSessionNotificationTitle,
                subtitle = liveSessionNotificationSubtitle,
                roomId = activeRoomId,
                userId = currentUserId
            )
        } else {
            VdaaVoiceCallService.stop(shellContext)
        }
    }

    val isVolumeControlActive = activeRoomId != null || activeCall != null || showFullScreenPrivateCall
    val shouldKeepJitsiHostAlive = hasLiveVoiceSession || activeRoomId != null || pendingAnyCall != null || showFullScreenPrivateCall
    DisposableEffect(mainActivity, sharedAudioEngine, hasLiveVoiceSession, shouldKeepJitsiHostAlive, isVolumeControlActive) {
        mainActivity?.activeVoiceAudioEngine = sharedAudioEngine
        mainActivity?.isVoiceAudioSessionActive = hasLiveVoiceSession
        mainActivity?.keepJitsiHostAlive = shouldKeepJitsiHostAlive
        mainActivity?.isVolumeKeyControlActive = isVolumeControlActive
        mainActivity?.volumeControlStream = if (isVolumeControlActive) {
            AudioManager.STREAM_VOICE_CALL
        } else {
            AudioManager.USE_DEFAULT_STREAM_TYPE
        }
        if (isVolumeControlActive) {
            sharedAudioEngine.refreshSystemCallVolume()
        }
        onDispose {
            mainActivity?.isVoiceAudioSessionActive = false
            mainActivity?.keepJitsiHostAlive = false
            mainActivity?.isVolumeKeyControlActive = false
            mainActivity?.volumeControlStream = AudioManager.USE_DEFAULT_STREAM_TYPE
        }
    }

    val incomingCall = remember(callSessions, currentUserId) {
        findIncomingPendingCall(callSessions, currentUserId)
    }

    // Track whether the Inbox tab is currently visible so WhatsApp-style drawer & over-the-app banners
    // fire for every new incoming friend message except the exact thread currently open on screen.
    val isViewingInbox = !showFullScreenPrivateCall && (activeRoomId == null || isRoomMinimized) && selectedTab == 3
    LaunchedEffect(isViewingInbox, activeConversationId) {
        socialVm.setInboxForegroundState(isViewingInbox)
        if (isViewingInbox && !activeConversationId.isNullOrBlank()) {
            VdaaSystemNotificationManager.cancelFriendMessageNotification(shellContext, activeConversationId!!)
        }
    }

    // Post WhatsApp-style Android system drawer notification with inline Reply whenever a friend sends a private message
    LaunchedEffect(socialVm, shellContext, callAudioPrefs.notificationsEnabled, callAudioPrefs.soundsEnabled) {
        socialVm.systemMessageAlerts.collect { alert ->
            VdaaSystemNotificationManager.showFriendMessageNotification(
                context = shellContext,
                conversationId = alert.conversationId,
                senderId = alert.senderId,
                senderName = alert.senderName,
                messageText = alert.messagePreview,
                timestampMs = alert.timestampMs,
                participantIds = alert.participantIds,
                notificationsEnabled = callAudioPrefs.notificationsEnabled,
                soundEnabled = callAudioPrefs.soundsEnabled
            )
        }
    }

    // Open friend chat directly when tapping a WhatsApp-style message notification in the mobile drawer
    LaunchedEffect(pendingNotificationConvId) {
        val convId = pendingNotificationConvId ?: return@LaunchedEffect
        if (activeRoomId != null) {
            isRoomMinimized = true
        }
        selectedTab = 3
        socialVm.selectConversation(convId)
        VdaaSystemNotificationManager.cancelFriendMessageNotification(shellContext, convId)
        mainActivity?.consumePendingNotificationConversationId()
    }

    // Post high-priority Android mobile drawer call notification whenever an incoming 1-to-1 call arrives
    LaunchedEffect(incomingCall?.id, shellContext, callAudioPrefs.notificationsEnabled, callAudioPrefs.soundsEnabled) {
        val call = incomingCall
        if (call != null) {
            val callerName = if (call.callerId == currentUserId) call.calleeName else call.callerName
            VdaaSystemNotificationManager.showIncomingCallNotification(
                context = shellContext,
                callId = call.id,
                callerName = callerName,
                isDirectFriendCall = call.callType == "group",
                notificationsEnabled = callAudioPrefs.notificationsEnabled,
                soundEnabled = callAudioPrefs.soundsEnabled
            )
        } else {
            VdaaSystemNotificationManager.cancelIncomingCallNotification(shellContext)
        }
    }

    val hasActiveOrPendingCall = remember(callSessions, currentUserId) {
        callSessions.any { it.status == "active" || it.hasPendingActionFor(currentUserId) }
    }
    val pendingRequestCount = remember(requestsState, currentUserId) {
        ((requestsState as? UiState.Success)?.data ?: emptyList())
            .count { it.receiverId == currentUserId && it.status == "pending" }
    }
    val inboxBadgeCount = pendingRequestCount + unreadConversationsCount

    fun preconnectTappedRoom(room: VoiceRoom, stealth: Boolean, jwtOnly: Boolean) {
        if (activeRoomId == room.id) return
        val canConnectNow = activeRoomId == null && activeCall == null && !showFullScreenPrivateCall
        val hasMicPerm = androidx.core.content.ContextCompat.checkSelfPermission(
            hostContext,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (jwtOnly || !canConnectNow) {
            sharedRoomPreconnector.prefetchJwtOnly(
                room = room,
                profile = myProfile,
                config = jitsiConfig,
                isStealthMode = stealth
            )
        } else {
            mainActivity?.let { act -> runCatching { JitsiMeetActivityDelegate.onHostResume(act) } }
            sharedRoomPreconnector.prefetchAndConnectRoom(
                room = room,
                profile = myProfile,
                config = jitsiConfig,
                isStealthMode = stealth,
                canConnectBridgeNow = true,
                hasAudioPermission = hasMicPerm
            )
        }
    }

    fun preconnectRoomCode(code: String, stealth: Boolean) {
        val canConnectNow = activeRoomId == null && activeCall == null && !showFullScreenPrivateCall
        if (canConnectNow) {
            mainActivity?.let { act -> runCatching { JitsiMeetActivityDelegate.onHostResume(act) } }
        }
        val hasMicPerm = androidx.core.content.ContextCompat.checkSelfPermission(
            hostContext,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        sharedRoomPreconnector.prefetchAndConnectByCode(
            roomCode = code,
            profile = myProfile,
            config = jitsiConfig,
            isStealthMode = stealth,
            canConnectBridgeNow = canConnectNow,
            hasAudioPermission = hasMicPerm
        )
    }

    fun openOrSwitchRoom(targetRoomId: String, stealth: Boolean) {
        activeCall?.let { randomVm.endCall(it.id) }
        if (activeRoomId == targetRoomId) {
            isRoomMinimized = false
            return
        }
        mainActivity?.let { act -> runCatching { JitsiMeetActivityDelegate.onHostResume(act) } }
        val targetRoom = homeVm.findLoadedRoom(targetRoomId)
        val hasMicPerm = androidx.core.content.ContextCompat.checkSelfPermission(
            hostContext,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        val currentVm = activeRoomVm
        if (currentVm != null) {
            if (currentVm.isCurrentUserLockedOnSeat()) {
                isRoomMinimized = false
                currentVm.notifyLockedOnSeatBlocked()
                return
            }
            // Pre-fetch the next room's JWT in parallel while leaving the current room
            targetRoom?.let {
                sharedRoomPreconnector.prefetchJwtOnly(
                    room = it,
                    profile = myProfile,
                    config = jitsiConfig,
                    isStealthMode = stealth
                )
            }
            currentVm.leaveRoom {
                // Start silent Jitsi SDK connection for target room BEFORE Compose switches screens
                targetRoom?.let {
                    sharedRoomPreconnector.prefetchAndConnectRoom(
                        room = it,
                        profile = myProfile,
                        config = jitsiConfig,
                        isStealthMode = stealth,
                        canConnectBridgeNow = true,
                        hasAudioPermission = hasMicPerm
                    )
                }
                roomSessionNonce += 1
                activeRoomStealth = stealth
                activeRoomId = targetRoomId
                isRoomMinimized = false
            }
        } else {
            // Start JWT pre-fetch & silent SDK connection BEFORE UI navigation completes
            targetRoom?.let {
                sharedRoomPreconnector.prefetchAndConnectRoom(
                    room = it,
                    profile = myProfile,
                    config = jitsiConfig,
                    isStealthMode = stealth,
                    canConnectBridgeNow = true,
                    hasAudioPermission = hasMicPerm
                )
            }
            roomSessionNonce += 1
            activeRoomStealth = stealth
            activeRoomId = targetRoomId
            isRoomMinimized = false
        }
    }

    fun startPrivateFriendCall(friendId: String, friendName: String) {
        if (friendId.isBlank() || friendId == currentUserId) return
        mainActivity?.let { act -> runCatching { JitsiMeetActivityDelegate.onHostResume(act) } }
        sharedRoomPreconnector.cancelPreconnect()
        if (!hasCallAudioPermission) {
            callAudioPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
        val currentVm = activeRoomVm
        if (currentVm != null) {
            if (currentVm.isCurrentUserLockedOnSeat()) {
                isRoomMinimized = false
                currentVm.notifyLockedOnSeatBlocked()
                return
            }
            currentVm.leaveRoom {
                roomSessionNonce += 1
                activeRoomId = null
                activeRoomStealth = false
                isRoomMinimized = false
                randomVm.startDirectFriendCall(friendId, friendName, hasCallAudioPermission)
            }
        } else {
            randomVm.startDirectFriendCall(friendId, friendName, hasCallAudioPermission)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Fallback Compose host only when MainActivity's native JitsiMeetView isn't present (e.g. Robolectric tests)
        if (activityMeetView == null) {
            com.example.ui.components.JitsiAudioBridgeHost(bridge = sharedJitsiBridge)
        }

        if (showFullScreenPrivateCall) {
            val activeFullScreenSession = activeDirectFriendCall
                ?: activeCall?.takeIf { showRemoteScreenOverlayForRandomFriendCall }
            val directSession = activeFullScreenSession ?: pendingDirectFriendCall
            val partnerId = when {
                directSession != null -> if (directSession.callerId == currentUserId) directSession.calleeId else directSession.callerId
                outgoingDirectCallTarget != null -> outgoingDirectCallTarget!!.friendId
                else -> ""
            }
            val partnerName = when {
                directSession != null -> if (directSession.callerId == currentUserId) directSession.calleeName else directSession.callerName
                outgoingDirectCallTarget != null -> outgoingDirectCallTarget!!.friendName
                else -> "Friend"
            }
            val privateStage = when {
                activeFullScreenSession != null -> PrivateCallStage.CONNECTED
                isIncomingPrivateCall -> PrivateCallStage.INCOMING_RINGING
                else -> PrivateCallStage.DIALING_OUTGOING
            }
            val canShareNow = RandomCallViewModel.canShareScreenInCall(
                activeFullScreenSession,
                currentUserId,
                callFriendIds
            )
            val remoteSharerName = if (canShareNow && callJitsiState.remoteScreenSharingActive) {
                callJitsiState.remoteScreenSharingName?.ifBlank { partnerName.ifBlank { "Friend" } }
                    ?: partnerName.ifBlank { "Friend" }
            } else {
                null
            }
            PrivateFriendCallScreen(
                partnerId = partnerId,
                partnerName = partnerName,
                stage = privateStage,
                activeSession = activeFullScreenSession,
                pendingSecondsLeft = pendingSecondsLeft,
                callTimerSeconds = callTimerSeconds,
                isMicMuted = isCallMicMuted,
                micLevel = callMicLevel,
                speakerphoneOn = callSpeakerphoneOn,
                audioOutputLabel = callAudioOutputLabel,
                masterVolume = callMasterVolume,
                jitsiState = callJitsiState,
                coinBalance = callWalletState.coinBalance,
                isSafetyAdmin = randomVm.isSafetyAdmin,
                activeGiftEffect = activeCallGiftEffect,
                onToggleMic = {
                    val hasPerm = androidx.core.content.ContextCompat.checkSelfPermission(
                        hostContext,
                        Manifest.permission.RECORD_AUDIO
                    ) == PackageManager.PERMISSION_GRANTED
                    if (!hasPerm && isCallMicMuted) {
                        callAudioPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    } else {
                        randomVm.toggleMic(hasPerm)
                    }
                },
                onSelectSpeaker = { speakerOn -> randomVm.setSpeakerphone(speakerOn) },
                onSetMasterVolume = { vol -> randomVm.setMasterVolume(vol) },
                noiseCancellationEnabled = callAudioPrefs.noiseCancellationEnabled,
                farFieldVoiceBoostEnabled = callAudioPrefs.farFieldVoiceBoostEnabled,
                onToggleNoiseCancellation = randomVm::setNoiseCancellationEnabled,
                onToggleFarFieldVoiceBoost = randomVm::setFarFieldVoiceBoostEnabled,
                onAcceptIncoming = {
                    mainActivity?.let { act -> runCatching { JitsiMeetActivityDelegate.onHostResume(act) } }
                    if (!hasCallAudioPermission) {
                        callAudioPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                    pendingDirectFriendCall?.let {
                        randomVm.acceptMatch(it, hasCallAudioPermission, jitsiConfig)
                    }
                },
                onDeclineOrCancel = {
                    randomVm.cancelPendingDirectCall(pendingDirectFriendCall?.id)
                },
                onEndCall = {
                    val endedDuration = callTimerSeconds
                    val endedPartner = partnerName.ifBlank { "Friend" }
                    activeFullScreenSession?.let {
                        callEndedSummary = CallEndedSummaryData(
                            title = endedPartner,
                            subtitle = if (it.callType == "group") "Private 1-to-1 Voice Call" else "1-to-1 Voice Call",
                            durationSeconds = endedDuration,
                            isVoiceRoom = false
                        )
                        randomVm.endCall(it.id)
                    }
                },
                onReconnectAudio = {
                    randomVm.reconnectJitsi(activeFullScreenSession, hasCallAudioPermission, jitsiConfig)
                },
                onSendGift = { gift ->
                    activeFullScreenSession?.let { randomVm.sendGiftToCallPartner(it, gift) }
                },
                onDismissGiftEffect = { effectId -> randomVm.dismissCurrentGiftEffect(effectId) },
                isSelfHosted = remoteConfig.isSelfHosted || jitsiConfig.isSelfHosted,
                canShareScreen = canShareNow,
                isLocalScreenSharing = callJitsiState.isLocalScreenSharing,
                remoteScreenSharingName = remoteSharerName,
                isRemoteScreenViewerMinimized = isRemoteScreenViewerMinimized,
                isRemoteScreenProtected = isRemoteScreenProtected,
                isRemoteScreenInitialLoading = isRemoteScreenInitialLoading,
                onToggleScreenShare = {
                    mainActivity?.let { act -> runCatching { JitsiMeetActivityDelegate.onHostResume(act) } }
                    randomVm.toggleScreenShare(activeFullScreenSession, callFriendIds)
                },
                onSetRemoteScreenViewerMinimized = { minimized ->
                    isRemoteScreenViewerMinimized = minimized
                },
                onRefreshRemoteScreen = {
                    sharedJitsiBridge.refreshRemoteVideoFocus()
                    isRemoteScreenInitialLoading = true
                    isRemoteScreenProtected = false
                    consecutiveBlackSamples = 0
                    remoteScreenRefreshNonce += 1
                },
                onOpenPrivateBrowser = {
                    showPrivateBrowserInCall = true
                },
                remoteCallMediaAudio = if (canShareNow) remoteCallMediaAudio else null,
                sharedMediaMuted = callSharedMediaMuted,
                sharedMediaVolume = callSharedMediaVolume,
                onToggleSharedMediaMuted = {
                    val nextMuted = !callSharedMediaMuted
                    callSharedMediaMuted = nextMuted
                    sharedAudioEngine.setYouTubeStageActive(
                        active = remoteCallMediaAudio != null,
                        muted = nextMuted
                    )
                },
                onSetSharedMediaVolume = { vol ->
                    val clamped = vol.coerceIn(0f, 1f)
                    callSharedMediaVolume = clamped
                    if (clamped > 0.01f && callSharedMediaMuted) {
                        callSharedMediaMuted = false
                    }
                    sharedAudioEngine.setYouTubeVolume(clamped, muted = callSharedMediaMuted)
                },
                onResyncSharedMedia = {
                    callSharedMediaResyncNonce += 1
                },
                feedbackMessage = callFeedback,
                adsEnabled = remoteConfig.adsEnabled
            )
        } else if (activeRoomVm != null && !isRoomMinimized) {
            VoiceRoomScreen(
                viewModel = activeRoomVm,
                currentUserId = currentUserId,
                onExitRoom = {
                    if (hasJoinedLiveRoom) {
                        val elapsedSeconds = if (liveRoomJoinedAtMs > 0L) {
                            ((System.currentTimeMillis() - liveRoomJoinedAtMs) / 1000L).coerceAtLeast(1L)
                        } else {
                            0L
                        }
                        callEndedSummary = CallEndedSummaryData(
                            title = activeRoom?.title?.ifBlank { "Voice Room" } ?: "Voice Room",
                            subtitle = activeRoom?.category?.ifBlank { "10-Seat Audio Room" } ?: "10-Seat Audio Room",
                            durationSeconds = elapsedSeconds,
                            isVoiceRoom = true
                        )
                    }
                    liveRoomJoinedAtMs = 0L
                    roomSessionNonce += 1
                    activeRoomId = null
                    activeRoomStealth = false
                    isRoomMinimized = false
                },
                mountJitsiHost = false,
                unreadInboxCount = inboxBadgeCount,
                friendships = friendshipsList,
                onMinimizeRoom = { isRoomMinimized = true },
                onOpenInboxInRoom = {
                    isRoomMinimized = true
                    selectedTab = 3
                },
                onShareRoomToFriend = { friendId, friendName, room, note, onDone ->
                    socialVm.shareRoomToFriend(friendId, friendName, room, note) { ok, _ ->
                        onDone(ok)
                    }
                },
                disposeAudioOnUnmount = false,
                isSelfHosted = remoteConfig.isSelfHosted,
                adsEnabled = remoteConfig.adsEnabled
            )
        } else if (callEndedSummary != null) {
            CallEndedSummaryScreen(
                summary = callEndedSummary!!,
                adsEnabled = remoteConfig.adsEnabled,
                onBackToLobby = { callEndedSummary = null }
            )
        } else if (showLearnAndGrow) {
            LearnAndGrowScreen(
                viewModel = learnVm,
                isAdmin = homeVm.isSafetyAdmin,
                onClose = { showLearnAndGrow = false }
            )
        } else {
            // Ensure system Back returns to Home (Discover, tab 0) from any other tab before closing the app
            BackHandler(enabled = selectedTab != 0) {
                selectedTab = 0
            }
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useRail = maxWidth >= 600.dp
                val isPrivateChatFullScreen = selectedTab == 3 && activeConversationId != null
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    containerColor = VdaaMidnight,
                    contentWindowInsets = if (isPrivateChatFullScreen) {
                        WindowInsets(0, 0, 0, 0)
                    } else {
                        WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
                    },
                    bottomBar = {
                        if (!isPrivateChatFullScreen) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                // Docked Floating Mini-Room Player when user minimized a live Voice Room
                                AnimatedVisibility(
                                    visible = activeRoomVm != null && isRoomMinimized && activeRoom != null,
                                    enter = slideInVertically(initialOffsetY = { it }) + fadeIn(tween(VdaaMotion.QuickRevealMs)),
                                    exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(tween(VdaaMotion.QuickExitMs))
                                ) {
                                    activeRoom?.let { miniRoom ->
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .then(if (useRail) Modifier.navigationBarsPadding() else Modifier),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            FloatingMiniRoomBar(
                                                room = miniRoom,
                                                mySeat = myActiveSeat,
                                                isAudioConnected = roomJitsiState?.phase == JitsiSessionPhase.CONNECTED || hasJoinedLiveRoom,
                                                isDeafened = roomDeafened,
                                                onExpand = { isRoomMinimized = false },
                                                onToggleMic = myActiveSeat?.let { seat ->
                                                    { activeRoomVm?.toggleMyMic(seat) }
                                                },
                                                onShareRoom = { showMiniShareDialog = true },
                                                onLeaveRoom = {
                                                    val currentRoomVm = activeRoomVm
                                                    if (currentRoomVm != null && currentRoomVm.isCurrentUserLockedOnSeat()) {
                                                        isRoomMinimized = false
                                                        currentRoomVm.notifyLockedOnSeatBlocked()
                                                    } else if (currentRoomVm != null) {
                                                        val wasJoined = hasJoinedLiveRoom
                                                        val roomTitle = miniRoom.title.ifBlank { "Voice Room" }
                                                        val roomCategory = miniRoom.category.ifBlank { "10-Seat Audio Room" }
                                                        val elapsedSeconds = if (liveRoomJoinedAtMs > 0L) {
                                                            ((System.currentTimeMillis() - liveRoomJoinedAtMs) / 1000L).coerceAtLeast(1L)
                                                        } else {
                                                            0L
                                                        }
                                                        currentRoomVm.leaveRoom {
                                                            if (wasJoined) {
                                                                callEndedSummary = CallEndedSummaryData(
                                                                    title = roomTitle,
                                                                    subtitle = roomCategory,
                                                                    durationSeconds = elapsedSeconds,
                                                                    isVoiceRoom = true
                                                                )
                                                            }
                                                            liveRoomJoinedAtMs = 0L
                                                            roomSessionNonce += 1
                                                            activeRoomId = null
                                                            activeRoomStealth = false
                                                            isRoomMinimized = false
                                                        }
                                                    }
                                                },
                                                modifier = Modifier.widthIn(max = 640.dp)
                                            )
                                        }
                                    }
                                }
                                if (!useRail) {
                                    HorizontalDivider(thickness = 0.5.dp, color = VdaaOutline.copy(alpha = 0.30f))
                                    NavigationBar(
                                        containerColor = VdaaMidnightDeep,
                                        tonalElevation = 0.dp,
                                        modifier = Modifier.navigationBarsPadding()
                                    ) {
                                        vdaaTabs.forEachIndexed { idx, tab ->
                                            val selected = selectedTab == idx
                                            NavigationBarItem(
                                                selected = selected,
                                                onClick = { selectedTab = idx },
                                                icon = {
                                                    VdaaNavTabIcon(
                                                        tabIndex = idx,
                                                        selected = selected,
                                                        tab = tab,
                                                        hasCallBadge = hasActiveOrPendingCall,
                                                        pendingRequestCount = inboxBadgeCount
                                                    )
                                                },
                                                label = {
                                                    Text(
                                                        text = tab.label,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                        maxLines = 1,
                                                        softWrap = false,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                },
                                                colors = NavigationBarItemDefaults.colors(
                                                    selectedIconColor = VdaaAccent,
                                                    selectedTextColor = VdaaAccent,
                                                    indicatorColor = VdaaAccent.copy(alpha = 0.14f),
                                                    unselectedIconColor = VdaaTextMuted,
                                                    unselectedTextColor = VdaaTextMuted
                                                ),
                                                modifier = Modifier.testTag(tab.testTag)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        if (useRail) {
                            NavigationRail(containerColor = VdaaMidnightDeep) {
                                vdaaTabs.forEachIndexed { idx, tab ->
                                    val selected = selectedTab == idx
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { selectedTab = idx },
                                        icon = {
                                            VdaaNavTabIcon(
                                                tabIndex = idx,
                                                selected = selected,
                                                tab = tab,
                                                hasCallBadge = hasActiveOrPendingCall,
                                                pendingRequestCount = inboxBadgeCount
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = tab.label,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        },
                                        colors = NavigationRailItemDefaults.colors(
                                            selectedIconColor = VdaaAccent,
                                            selectedTextColor = VdaaAccent,
                                            indicatorColor = VdaaAccent.copy(alpha = 0.14f),
                                            unselectedIconColor = VdaaTextMuted,
                                            unselectedTextColor = VdaaTextMuted
                                        ),
                                        modifier = Modifier.testTag(tab.testTag)
                                    )
                                }
                            }
                        }

                        Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                            when (selectedTab) {
                                0 -> HomeDiscoverScreen(
                                    viewModel = homeVm,
                                    onEnterRoom = { roomId, stealth -> openOrSwitchRoom(roomId, stealth) },
                                    onNavigateToRooms = { selectedTab = 1 },
                                    onNavigateToRandomCall = { selectedTab = 2 },
                                    onNavigateToProfile = { selectedTab = 4 },
                                    onRoomTapped = { room, stealth, jwtOnly -> preconnectTappedRoom(room, stealth, jwtOnly) },
                                    onRoomCodeSubmitted = { code, stealth -> preconnectRoomCode(code, stealth) },
                                    onRoomCodeJoinFailed = { code -> sharedRoomPreconnector.cancelPreconnect(code) },
                                    currentUserId = currentUserId,
                                    friendships = friendshipsList,
                                    profilesByUid = profilesByUid,
                                    unreadInboxCount = inboxBadgeCount,
                                    onNavigateToInbox = { selectedTab = 3 },
                                    onStartDirectFriendCall = { friendId, friendName ->
                                        startPrivateFriendCall(friendId, friendName)
                                    },
                                    onOpenFriendChat = { friendId, friendName ->
                                        socialVm.startConversationWithFriend(friendId, friendName)
                                        selectedTab = 3
                                    },
                                    onOpenLearnAndGrow = { showLearnAndGrow = true },
                                    adsEnabled = remoteConfig.adsEnabled,
                                    modifier = Modifier.fillMaxSize()
                                )
                                1 -> RoomLobbyScreen(
                                    viewModel = homeVm,
                                    currentUserId = currentUserId,
                                    onEnterRoom = { roomId, stealth -> openOrSwitchRoom(roomId, stealth) },
                                    onNavigateToProfile = { selectedTab = 4 },
                                    onRoomTapped = { room, stealth, jwtOnly -> preconnectTappedRoom(room, stealth, jwtOnly) },
                                    onRoomCodeSubmitted = { code, stealth -> preconnectRoomCode(code, stealth) },
                                    onRoomCodeJoinFailed = { code -> sharedRoomPreconnector.cancelPreconnect(code) },
                                    modifier = Modifier.fillMaxSize()
                                )
                                2 -> RandomCallScreen(
                                    viewModel = randomVm,
                                    currentUserId = currentUserId,
                                    friendships = friendshipsList,
                                    isSelfHosted = remoteConfig.isSelfHosted,
                                    onCallEndedWithSummary = { summary -> callEndedSummary = summary },
                                    onOpenRemoteScreenViewer = { isRemoteScreenViewerMinimized = false },
                                    onOpenPrivateBrowser = { showPrivateBrowserInCall = true },
                                    isInActiveRoom = activeRoomId != null,
                                    activeRoomTitle = activeRoom?.title,
                                    onReturnToRoom = if (activeRoomId != null) {
                                        { isRoomMinimized = false }
                                    } else {
                                        null
                                    },
                                    onExitRoomFirst = if (activeRoomId != null) {
                                        {
                                            val currentVm = activeRoomVm
                                            if (currentVm != null && currentVm.isCurrentUserLockedOnSeat()) {
                                                isRoomMinimized = false
                                                currentVm.notifyLockedOnSeatBlocked()
                                            } else if (currentVm != null) {
                                                currentVm.leaveRoom {
                                                    liveRoomJoinedAtMs = 0L
                                                    roomSessionNonce += 1
                                                    activeRoomId = null
                                                    activeRoomStealth = false
                                                    isRoomMinimized = false
                                                }
                                            } else {
                                                liveRoomJoinedAtMs = 0L
                                                roomSessionNonce += 1
                                                activeRoomId = null
                                                activeRoomStealth = false
                                                isRoomMinimized = false
                                            }
                                        }
                                    } else {
                                        null
                                    },
                                    adsEnabled = remoteConfig.adsEnabled,
                                    modifier = Modifier.fillMaxSize()
                                )
                                3 -> SocialInboxScreen(
                                    viewModel = socialVm,
                                    currentUserId = currentUserId,
                                    onNavigateToCall = { selectedTab = 2 },
                                    onStartDirectFriendCall = { friendId, friendName ->
                                        startPrivateFriendCall(friendId, friendName)
                                    },
                                    activeRoomForSharing = if (activeRoomId != null) activeRoom else null,
                                    onJoinSharedRoom = { targetRoomId ->
                                        if (targetRoomId == activeRoomId) {
                                            isRoomMinimized = false
                                        } else {
                                            homeVm.findLoadedRoom(targetRoomId)?.let { room ->
                                                preconnectTappedRoom(room, stealth = false, jwtOnly = false)
                                            }
                                            homeVm.joinRoom(targetRoomId) { enteredId, stealth ->
                                                openOrSwitchRoom(enteredId, stealth)
                                            }
                                        }
                                    },
                                    adsEnabled = remoteConfig.adsEnabled,
                                    modifier = Modifier.fillMaxSize()
                                )
                                else -> ProfileAdminScreen(
                                    viewModel = profileVm,
                                    onEnterRoomFromAdmin = { roomId, stealth -> openOrSwitchRoom(roomId, stealth) },
                                    onRoomTapped = { room, stealth -> preconnectTappedRoom(room, stealth, jwtOnly = false) },
                                    onOpenLearnAndGrow = { showLearnAndGrow = true },
                                    adsEnabled = remoteConfig.adsEnabled,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }
                }
            }

            if (showMiniShareDialog && activeRoom != null) {
                ShareRoomToFriendsDialog(
                    room = activeRoom,
                    currentUserId = currentUserId,
                    friendships = friendshipsList,
                    onShareToFriend = { friendId, friendName, note, onDone ->
                        socialVm.shareRoomToFriend(friendId, friendName, activeRoom, note) { ok, _ ->
                            onDone(ok)
                        }
                    },
                    onOpenInboxWhileStaying = {
                        showMiniShareDialog = false
                        selectedTab = 3
                    },
                    onDismiss = { showMiniShareDialog = false }
                )
            }
        }

        if (showPrivateBrowserInCall && activeCall != null && canShareScreenInActiveCall) {
            val browserPartnerName = activeCall.partnerNameFor(currentUserId).ifBlank { "Friend" }
            ShareablePrivateBrowserOverlay(
                partnerName = browserPartnerName,
                isMicMuted = isCallMicMuted,
                isLocalScreenSharing = callJitsiState.isLocalScreenSharing,
                onToggleMic = {
                    val hasPerm = androidx.core.content.ContextCompat.checkSelfPermission(
                        hostContext,
                        Manifest.permission.RECORD_AUDIO
                    ) == PackageManager.PERMISSION_GRANTED
                    if (!hasPerm && isCallMicMuted) {
                        callAudioPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    } else {
                        randomVm.toggleMic(hasPerm)
                    }
                },
                onToggleScreenShare = {
                    mainActivity?.let { act -> runCatching { JitsiMeetActivityDelegate.onHostResume(act) } }
                    randomVm.toggleScreenShare(activeCall, callFriendIds)
                },
                onClose = { showPrivateBrowserInCall = false },
                speakerphoneOn = callSpeakerphoneOn,
                onSelectSpeaker = { speakerOn -> randomVm.setSpeakerphone(speakerOn) },
                onYouTubeMediaStateChanged = { videoId, playing, positionSeconds, title ->
                    sharedJitsiBridge.broadcastCallMediaAudioSync(
                        userId = currentUserId,
                        videoId = videoId,
                        playing = playing,
                        positionSeconds = positionSeconds,
                        title = title
                    )
                    sharedAudioEngine.setYouTubeStageActive(
                        active = !videoId.isNullOrBlank() && playing,
                        muted = false
                    )
                },
                statusMessage = callFeedback,
                adsEnabled = remoteConfig.adsEnabled,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Synced companion YouTube stereo audio player on the friend's device while watching
        // (or listening in Audio View to) a 1-to-1 shared screen playing YouTube in Private Browser.
        if (activeCall != null && canShareScreenInActiveCall && remoteCallMediaAudio != null) {
            SyncedCallYouTubeAudioPlayer(
                mediaSync = remoteCallMediaAudio,
                localMuted = callSharedMediaMuted,
                localVolume = callSharedMediaVolume,
                resyncNonce = callSharedMediaResyncNonce,
                onActiveStateChanged = { active, muted ->
                    sharedAudioEngine.setYouTubeStageActive(active = active, muted = muted)
                    if (active) {
                        sharedAudioEngine.setYouTubeVolume(callSharedMediaVolume, muted = muted)
                    }
                },
                modifier = Modifier.align(Alignment.TopStart)
            )
        }

        // Root-level Incoming Call Heads-Up Banner — visible over ALL screens including active Voice Rooms
        // for direct friend calls; random matches are suppressed while staying in a room.
        val showFloatingIncomingCallBanner = incomingCall != null &&
            !showFullScreenPrivateCall &&
            (activeRoomId == null || incomingCall.callType == "group") &&
            ((activeRoomId != null && !isRoomMinimized) || selectedTab != 2)
        androidx.compose.animation.AnimatedVisibility(
            visible = showFloatingIncomingCallBanner,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            incomingCall?.let { call ->
                IncomingCallBanner(
                    session = call,
                    currentUserId = currentUserId,
                    secondsLeft = pendingSecondsLeft,
                    onAccept = {
                        mainActivity?.let { act -> runCatching { JitsiMeetActivityDelegate.onHostResume(act) } }
                        sharedRoomPreconnector.cancelPreconnect()
                        if (!hasCallAudioPermission) {
                            callAudioPermLauncher.launch(android.Manifest.permission.RECORD_AUDIO)
                        }
                        if (call.callType == "group") {
                            val currentVm = activeRoomVm
                            if (currentVm != null && !currentVm.isCurrentUserLockedOnSeat()) {
                                currentVm.leaveRoom {
                                    roomSessionNonce += 1
                                    activeRoomId = null
                                    activeRoomStealth = false
                                    isRoomMinimized = false
                                    randomVm.acceptMatch(call, hasCallAudioPermission, jitsiConfig)
                                }
                            } else {
                                randomVm.acceptMatch(call, hasCallAudioPermission, jitsiConfig)
                            }
                        } else if (activeRoomId == null) {
                            randomVm.acceptMatch(call, hasCallAudioPermission, jitsiConfig)
                            selectedTab = 2
                        } else {
                            randomVm.acceptMatch(call, hasCallAudioPermission, jitsiConfig)
                        }
                    },
                    onDecline = { randomVm.rejectMatch(call.id) }
                )
            }
        }

        // Root-level WhatsApp-style Over-the-App Friend Message Notification Banner (visible over rooms & all tabs)
        androidx.compose.animation.AnimatedVisibility(
            visible = callAudioPrefs.notificationsEnabled &&
                inAppMessageBanner != null &&
                !showFloatingIncomingCallBanner &&
                !showFullScreenPrivateCall,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            inAppMessageBanner?.let { alert ->
                IncomingFriendMessageBanner(
                    alert = alert,
                    onOpenChat = {
                        socialVm.dismissInAppMessageBanner()
                        VdaaSystemNotificationManager.cancelFriendMessageNotification(shellContext, alert.conversationId)
                        if (activeRoomId != null) {
                            isRoomMinimized = true
                        }
                        selectedTab = 3
                        socialVm.selectConversation(alert.conversationId)
                    },
                    onDismiss = { socialVm.dismissInAppMessageBanner() }
                )
            }
        }
    }
}

@Composable
private fun VdaaNavTabIcon(
    tabIndex: Int,
    selected: Boolean,
    tab: VdaaNavTab,
    hasCallBadge: Boolean,
    pendingRequestCount: Int
) {
    val icon: @Composable () -> Unit = {
        Icon(
            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
            contentDescription = tab.label
        )
    }
    when {
        tabIndex == 2 && hasCallBadge -> {
            BadgedBox(badge = { Badge(containerColor = VdaaTeal) }) { icon() }
        }
        tabIndex == 3 && pendingRequestCount > 0 -> {
            BadgedBox(
                badge = {
                    Badge(containerColor = VdaaAccent, contentColor = Color.White) {
                        Text(pendingRequestCount.coerceAtMost(99).toString())
                    }
                }
            ) { icon() }
        }
        else -> icon()
    }
}

@Composable
internal fun IncomingCallBanner(
    session: CallSession,
    currentUserId: String,
    secondsLeft: Int = 30,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
    modifier: Modifier = Modifier
) {
    val partnerName = if (session.callerId == currentUserId) session.calleeName else session.callerName
    val isDirectCall = session.callType == "group"

    Surface(
        color = VdaaSurfaceElevated,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, VdaaGold),
        shadowElevation = 8.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("incoming_call_banner")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    AvatarBubble(name = partnerName, size = 40.dp)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        VdaaLiveBadge(
                            label = if (isDirectCall) "INCOMING VOICE CALL · ${secondsLeft}s" else "RANDOM MATCH · ${secondsLeft}s",
                            color = VdaaGold
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = partnerName,
                            style = MaterialTheme.typography.titleMedium,
                            color = VdaaTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDecline,
                    border = BorderStroke(1.dp, VdaaError),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("incoming_call_decline_btn")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CallEnd,
                        contentDescription = null,
                        tint = VdaaError,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Decline",
                        color = VdaaError,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Button(
                    onClick = onAccept,
                    colors = ButtonDefaults.buttonColors(containerColor = VdaaTeal, contentColor = VdaaMidnightDeep),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("incoming_call_accept_btn")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PhoneInTalk,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Answer · ${secondsLeft}s",
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
internal fun IncomingFriendMessageBanner(
    alert: IncomingMessageAlert,
    onOpenChat: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = VdaaSurfaceElevated,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, VdaaTeal.copy(alpha = 0.75f)),
        shadowElevation = 8.dp,
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenChat)
            .testTag("incoming_friend_message_banner")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AvatarBubble(name = alert.senderName, size = 40.dp)
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = alert.senderName,
                        style = MaterialTheme.typography.titleSmall,
                        color = VdaaTextPrimary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Text(
                        text = "MESSAGE",
                        style = MaterialTheme.typography.labelSmall,
                        color = VdaaTeal,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = alert.messagePreview,
                    style = MaterialTheme.typography.bodySmall,
                    color = VdaaTextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("dismiss_friend_message_banner_btn")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Dismiss message notification",
                    tint = VdaaTextMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
