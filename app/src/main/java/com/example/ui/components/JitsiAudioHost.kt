package com.example.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.jitsi.JitsiBridgeState
import com.example.data.jitsi.JitsiConferenceBridge
import com.example.data.jitsi.JitsiMeetViewListener
import com.example.data.jitsi.JitsiServerConfig
import com.example.data.jitsi.JitsiSessionPhase
import com.example.ui.theme.VdaaError
import com.example.ui.theme.VdaaGold
import com.example.ui.theme.VdaaMidnightDeep
import com.example.ui.theme.VdaaSurface
import com.example.ui.theme.VdaaSurfaceElevated
import com.example.ui.theme.VdaaTeal
import com.example.ui.theme.VdaaTextPrimary
import com.example.ui.theme.VdaaTextSecondary
import org.jitsi.meet.sdk.JitsiMeetActivityDelegate
import org.jitsi.meet.sdk.JitsiMeetActivityInterface
import org.jitsi.meet.sdk.JitsiMeetView

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * Pass-through FrameLayout container so the embedded JitsiMeetView receives full viewport
 * layout dimensions for its React Native surface without ever intercepting user touches
 * or appearing in accessibility focus traversal.
 */
internal class PassThroughJitsiContainer(context: Context) : FrameLayout(context) {
    var jitsiMeetView: JitsiMeetView? = null

    init {
        isClickable = false
        isFocusable = false
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
    }

    override fun onInterceptTouchEvent(ev: MotionEvent?): Boolean = false
    override fun dispatchTouchEvent(ev: MotionEvent?): Boolean = false
}

/**
 * Fallback Compose host for JitsiMeetView when not already hosted natively by MainActivity.
 * Keeps alpha = 1f (behind opaque Compose UI) so Android/React Native never culls rendering.
 */
@Composable
fun JitsiAudioBridgeHost(
    bridge: JitsiConferenceBridge,
    modifier: Modifier = Modifier,
    listener: JitsiMeetViewListener? = null
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(bridge, listener) {
        if (listener != null) {
            bridge.addListener(listener)
        }
        onDispose {
            if (listener != null) {
                bridge.removeListener(listener)
            }
        }
    }

    DisposableEffect(lifecycleOwner, context) {
        val activity = context.findActivity()
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && activity is JitsiMeetActivityInterface) {
                runCatching { JitsiMeetActivityDelegate.onHostResume(activity) }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        AndroidView(
            factory = { ctx ->
                val activity = ctx.findActivity()
                val container = PassThroughJitsiContainer(ctx)
                if (activity is JitsiMeetActivityInterface) {
                    val meetView = JitsiMeetView(activity).apply {
                        isClickable = false
                        isFocusable = false
                        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
                    }
                    container.jitsiMeetView = meetView
                    container.addView(
                        meetView,
                        FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                    )
                    meetView.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
                        override fun onViewAttachedToWindow(v: View) {
                            v.post {
                                runCatching { JitsiMeetActivityDelegate.onHostResume(activity) }
                            }
                        }

                        override fun onViewDetachedFromWindow(v: View) = Unit
                    })
                    meetView.post {
                        runCatching { JitsiMeetActivityDelegate.onHostResume(activity) }
                    }
                    bridge.attachView(meetView)
                }
                container
            },
            onRelease = { container ->
                container.jitsiMeetView?.let { meetView ->
                    bridge.detachView(meetView, disposeView = true)
                }
                container.jitsiMeetView = null
            },
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
fun JitsiBridgeStatusPill(
    state: JitsiBridgeState,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val (tint, icon, label) = when (state.phase) {
        JitsiSessionPhase.CONNECTED -> Triple(
            VdaaTeal,
            Icons.Rounded.GraphicEq,
            "Voice Live · ${state.participantCount}"
        )
        JitsiSessionPhase.CONNECTING -> Triple(
            VdaaTeal,
            Icons.Rounded.GraphicEq,
            "Audio Ready"
        )
        JitsiSessionPhase.ERROR -> Triple(
            VdaaError,
            Icons.Rounded.WarningAmber,
            "Audio Issue"
        )
        else -> Triple(
            VdaaTextSecondary,
            Icons.Rounded.GraphicEq,
            "Standby"
        )
    }

    Surface(
        color = VdaaSurfaceElevated,
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.45f)),
        modifier = modifier
            .testTag("jitsi_bridge_status_pill")
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = VdaaTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun JitsiEndpointDialog(
    config: JitsiServerConfig,
    onDismiss: () -> Unit,
    onSave: (serverUrl: String, jwtToken: String, tokenEndpointUrl: String) -> Unit
) {
    var serverUrl by remember(config.serverUrl) { mutableStateOf(config.serverUrl) }
    var tokenEndpointUrl by remember(config.tokenEndpointUrl) { mutableStateOf(config.tokenEndpointUrl) }
    var jwtToken by remember(config.jwtToken) { mutableStateOf(config.jwtToken) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = VdaaSurface,
        title = { Text("Jitsi WebRTC Endpoint", color = VdaaTextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Uses jitsi-meet-sdk audio-only WebRTC bridge. Use Community Live for zero-login testing or point to your docker-jitsi-meet VPS with a Token Service URL or manual JWT.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = VdaaTextSecondary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = {
                            serverUrl = JitsiServerConfig.DEFAULT_COMMUNITY_URL
                            jwtToken = ""
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Community", style = MaterialTheme.typography.labelSmall)
                    }
                    OutlinedButton(
                        onClick = { serverUrl = JitsiServerConfig.SELF_HOSTED_VPS_URL },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Voktalk VPS", style = MaterialTheme.typography.labelSmall)
                    }
                    OutlinedButton(
                        onClick = { serverUrl = JitsiServerConfig.PUBLIC_SANDBOX_URL },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Jitsi.org", style = MaterialTheme.typography.labelSmall)
                    }
                }
                OutlinedTextField(
                    value = serverUrl,
                    onValueChange = { serverUrl = it },
                    label = { Text("Jitsi Server URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = tokenEndpointUrl,
                    onValueChange = { tokenEndpointUrl = it },
                    label = { Text("JWT Token Service URL (Railway / Vercel / Supabase)") },
                    placeholder = { Text("https://.../api/jitsi-token") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = jwtToken,
                    onValueChange = { jwtToken = it },
                    label = { Text("Optional Manual Jitsi JWT Override") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(serverUrl, jwtToken, tokenEndpointUrl) },
                colors = ButtonDefaults.buttonColors(containerColor = VdaaTeal, contentColor = VdaaMidnightDeep)
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = VdaaTextSecondary) }
        }
    )
}
