package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.VdaaNotification
import com.example.ui.theme.VdaaAccent
import com.example.ui.theme.VdaaCorners
import com.example.ui.theme.VdaaMidnight
import com.example.ui.theme.VdaaSurface
import com.example.ui.theme.VdaaSurfaceElevated
import com.example.ui.theme.VdaaSurfaceHighest
import com.example.ui.theme.VdaaTextPrimary
import com.example.ui.theme.VdaaTextSecondary

/** Everything that happened while you were away. New ones have a coral dot. */
@Composable
fun NotificationsDialog(
    notifications: List<VdaaNotification>,
    onMarkRead: (String) -> Unit,
    onMarkAllRead: () -> Unit,
    onDismiss: () -> Unit,
    onOpenRoom: ((String) -> Unit)? = null
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Scaffold(
            containerColor = VdaaMidnight,
            modifier = Modifier.testTag("notifications_dialog"),
            topBar = {
                VdaaTopBar(title = "Notifications", onBack = onDismiss, modifier = Modifier.windowInsetsTopAndSides()) {
                    if (notifications.any { !it.read }) {
                        TextButton(
                            onClick = onMarkAllRead,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("mark_all_notifications_read_btn")
                        ) { Text("Mark all read", style = MaterialTheme.typography.labelLarge, color = VdaaAccent) }
                    }
                }
            }
        ) { innerPadding ->
            if (notifications.isEmpty()) {
                VdaaEmptyList(
                    icon = Icons.Rounded.Notifications,
                    title = "Nothing new",
                    text = "Friend requests, gifts and room invites show up here.",
                    modifier = Modifier.padding(innerPadding)
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(notifications, key = { it.id }) { notification ->
                        NotificationRow(
                            notification = notification,
                            canOpenRoom = notification.roomId.isNotBlank() && onOpenRoom != null,
                            onClick = {
                                if (!notification.read) onMarkRead(notification.id)
                                if (notification.roomId.isNotBlank()) onOpenRoom?.invoke(notification.roomId)
                            }
                        )
                    }
                }
            }
        }
    }
}

private fun iconFor(type: String): ImageVector = when (type) {
    "friend_request" -> Icons.Rounded.PersonAdd
    "friend_accepted" -> Icons.Rounded.People
    "gift_received" -> Icons.Rounded.CardGiftcard
    "admin_notice" -> Icons.Rounded.Shield
    "room_mention" -> Icons.Rounded.AlternateEmail
    "room_invite", "lounge_entry_alert" -> Icons.Rounded.Mic
    "bond_request", "bond_accepted", "bond_sanctuary_invite" -> Icons.Rounded.Favorite
    "bond_unlink_alert", "lounge_whisper_alert", "bond_shield_off" -> Icons.Rounded.Warning
    else -> Icons.Rounded.Notifications
}

@Composable
private fun NotificationRow(notification: VdaaNotification, canOpenRoom: Boolean, onClick: () -> Unit) {
    val unread = !notification.read
    Surface(
        onClick = onClick,
        enabled = unread || canOpenRoom,
        color = if (unread) VdaaSurfaceElevated else VdaaSurface,
        shape = VdaaCorners.large,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("notification_item_${notification.id}")
    ) {
        Row(modifier = Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Surface(color = VdaaSurfaceHighest, shape = VdaaCorners.medium, modifier = Modifier.size(40.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = iconFor(notification.type),
                        contentDescription = null,
                        tint = if (unread) VdaaTextPrimary else VdaaTextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(notification.title, style = MaterialTheme.typography.titleMedium, color = VdaaTextPrimary)
                Text(notification.body, style = MaterialTheme.typography.bodyMedium, color = VdaaTextSecondary)
                if (canOpenRoom) {
                    Text(
                        text = "Open room",
                        style = MaterialTheme.typography.labelLarge,
                        color = VdaaAccent,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
            if (unread) {
                Box(
                    modifier = Modifier
                        .padding(top = 6.dp)
                        .size(10.dp)
                        .background(VdaaAccent, CircleShape)
                        .semantics { contentDescription = "New" }
                )
            }
        }
    }
}
