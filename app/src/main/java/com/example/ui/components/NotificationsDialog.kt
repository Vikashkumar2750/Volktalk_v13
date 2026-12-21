package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.VdaaNotification
import com.example.ui.theme.VdaaAccent
import com.example.ui.theme.VdaaError
import com.example.ui.theme.VdaaGold
import com.example.ui.theme.VdaaOutline
import com.example.ui.theme.VdaaSurface
import com.example.ui.theme.VdaaSurfaceElevated
import com.example.ui.theme.VdaaTeal
import com.example.ui.theme.VdaaTextMuted
import com.example.ui.theme.VdaaTextPrimary
import com.example.ui.theme.VdaaTextSecondary

@Composable
fun NotificationsDialog(
    notifications: List<VdaaNotification>,
    onMarkRead: (String) -> Unit,
    onMarkAllRead: () -> Unit,
    onDismiss: () -> Unit,
    onOpenRoom: ((String) -> Unit)? = null
) {
    val hasUnread = notifications.any { !it.read }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = VdaaSurface,
        modifier = Modifier.testTag("notifications_dialog"),
        title = {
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
                        imageVector = Icons.Rounded.Notifications,
                        contentDescription = null,
                        tint = VdaaTeal
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Notifications",
                        color = VdaaTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (hasUnread) {
                    TextButton(
                        onClick = onMarkAllRead,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier.testTag("mark_all_notifications_read_btn")
                    ) {
                        Text(
                            text = "Mark read",
                            color = VdaaTeal,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        },
        text = {
            if (notifications.isEmpty()) {
                Surface(
                    color = VdaaSurfaceElevated,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "No notifications yet. Friend requests, gifts, and admin notices appear here.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = VdaaTextSecondary,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(notifications, key = { it.id }) { notif ->
                        val badgeColor = when (notif.type) {
                            "friend_request", "friend_accepted", "room_invite", "bond_accepted", "bond_sanctuary_invite" -> VdaaTeal
                            "gift_received", "bond_request" -> VdaaGold
                            "admin_notice", "bond_shield_off", "lounge_whisper_alert", "bond_unlink_alert" -> VdaaError
                            "lounge_entry_alert" -> VdaaGold
                            "room_mention" -> VdaaAccent
                            else -> VdaaAccent
                        }
                        val typeLabel = when (notif.type) {
                            "friend_request" -> "FRIEND REQ"
                            "friend_accepted" -> "FRIEND"
                            "gift_received" -> "GIFT"
                            "admin_notice" -> "ADMIN"
                            "room_mention" -> "MENTION"
                            "room_invite" -> "INVITE"
                            "bond_request" -> "BOND REQ"
                            "bond_accepted" -> "LOYAL BOND"
                            "bond_unlink_alert" -> "UNLINK 24H"
                            "lounge_entry_alert" -> "LOUNGE ALERT"
                            "lounge_whisper_alert" -> "BOND LOCK"
                            "bond_shield_off" -> "SHIELD OFF"
                            "bond_sanctuary_invite" -> "SANCTUARY"
                            else -> "SYSTEM"
                        }
                        val canOpenRoom = notif.roomId.isNotBlank() && onOpenRoom != null
                        Surface(
                            color = if (!notif.read) VdaaSurfaceElevated else VdaaSurface,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(
                                1.dp,
                                if (!notif.read) badgeColor.copy(alpha = 0.65f) else VdaaOutline.copy(alpha = 0.35f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !notif.read || canOpenRoom) {
                                    if (!notif.read) onMarkRead(notif.id)
                                    if (canOpenRoom) onOpenRoom?.invoke(notif.roomId)
                                }
                                .testTag("notification_item_${notif.id}")
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Surface(
                                            color = badgeColor.copy(alpha = 0.16f),
                                            shape = RoundedCornerShape(6.dp)
                                        ) {
                                            Text(
                                                text = typeLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = badgeColor,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                softWrap = false,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                        if (!notif.read) {
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Surface(
                                                color = VdaaAccent,
                                                shape = CircleShape,
                                                modifier = Modifier.size(8.dp)
                                            ) {
                                                Box(Modifier.size(8.dp))
                                            }
                                        }
                                    }
                                    if (notif.read) {
                                        Text(
                                            text = "Read",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = VdaaTextMuted,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                                Text(
                                    text = notif.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = VdaaTextPrimary,
                                    fontWeight = if (!notif.read) FontWeight.Bold else FontWeight.Medium
                                )
                                Text(
                                    text = notif.body,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = VdaaTextSecondary
                                )
                                if (canOpenRoom) {
                                    Text(
                                        text = "Tap to open room →",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = VdaaTeal,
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
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = VdaaAccent, maxLines = 1, softWrap = false)
            }
        }
    )
}
