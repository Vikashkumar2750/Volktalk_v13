package com.example.data.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.Person
import androidx.core.app.RemoteInput
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import java.util.concurrent.ConcurrentHashMap

/**
 * WhatsApp-style Android system notification drawer manager for:
 * 1. Incoming 1-to-1 friend messages (MessagingStyle + inline Direct Reply + clean app logo).
 * 2. Incoming 1-to-1 voice calls (high-priority call heads-up notification with clean app logo).
 * 3. Online friend alerts & inbox screenshot alerts.
 */
object VdaaSystemNotificationManager {
    private const val TAG = "VdaaSysNotif"

    const val CHANNEL_FRIEND_MESSAGES = "vdaa_friend_messages_high"
    const val CHANNEL_INCOMING_CALLS = "vdaa_incoming_calls_high"
    const val CHANNEL_FRIEND_ACTIVITY = "vdaa_friend_activity_alerts"

    const val EXTRA_OPEN_CONVERSATION_ID = "extra_open_conversation_id"
    const val EXTRA_OPEN_TAB = "extra_open_tab"
    const val EXTRA_OPEN_INCOMING_CALL = "extra_open_incoming_call"

    const val ACTION_DIRECT_REPLY = "com.example.action.DIRECT_REPLY"
    const val KEY_DIRECT_REPLY = "key_voktalk_direct_reply"
    const val EXTRA_REPLY_CONVERSATION_ID = "extra_reply_conversation_id"
    const val EXTRA_REPLY_PARTICIPANT_IDS = "extra_reply_participant_ids"
    const val EXTRA_REPLY_PEER_ID = "extra_reply_peer_id"
    const val EXTRA_REPLY_PEER_NAME = "extra_reply_peer_name"
    const val EXTRA_REPLY_NOTIF_ID = "extra_reply_notif_id"

    private const val MESSAGE_GROUP_KEY = "com.example.vdaa.FRIEND_MESSAGES"
    private const val INCOMING_CALL_NOTIFICATION_ID = 4201
    private const val MESSAGE_NOTIFICATION_BASE_ID = 50000
    private const val ONLINE_NOTIFICATION_BASE_ID = 60000
    private const val OFFLINE_NOTIFICATION_BASE_ID = 62000
    private const val SCREENSHOT_NOTIFICATION_BASE_ID = 65000
    private const val ACCENT_COLOR_INT = 0xFF6C5CE7.toInt()

    private data class QueuedDrawerMessage(
        val senderId: String,
        val senderName: String,
        val text: String,
        val timestampMs: Long,
        val fromSelf: Boolean = false
    )

    private val conversationHistory = ConcurrentHashMap<String, MutableList<QueuedDrawerMessage>>()
    @Volatile
    private var cachedAppLogoBitmap: Bitmap? = null

    private fun getAppLogoBitmap(context: Context): Bitmap? {
        cachedAppLogoBitmap?.let { return it }
        return try {
            val raw = BitmapFactory.decodeResource(context.resources, R.drawable.app_icon_foreground_img)
                ?: return null
            val size = 192
            val badged = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(badged)
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#0B1120")
                style = Paint.Style.FILL
            }
            val radius = size / 2f
            canvas.drawCircle(radius, radius, radius, bgPaint)
            val inset = size * 0.14f
            val dest = RectF(inset, inset, size - inset, size - inset)
            val logoPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            canvas.drawBitmap(raw, null, dest, logoPaint)
            cachedAppLogoBitmap = badged
            badged
        } catch (_: Exception) {
            null
        }
    }

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return

        if (nm.getNotificationChannel(CHANNEL_FRIEND_MESSAGES) == null) {
            val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            val audioAttrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION_COMMUNICATION_INSTANT)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            val msgChannel = NotificationChannel(
                CHANNEL_FRIEND_MESSAGES,
                "Friend Messages",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Clean WhatsApp-style notifications with inline reply for friend messages."
                enableVibration(true)
                vibrationPattern = longArrayOf(0L, 160L, 90L, 160L)
                setShowBadge(true)
                setSound(soundUri, audioAttrs)
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            }
            nm.createNotificationChannel(msgChannel)
        }

        if (nm.getNotificationChannel(CHANNEL_INCOMING_CALLS) == null) {
            val ringUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            val audioAttrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            val callChannel = NotificationChannel(
                CHANNEL_INCOMING_CALLS,
                "Incoming Voice Calls",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Alerts for incoming 1-to-1 voice calls from friends and matches."
                enableVibration(true)
                vibrationPattern = longArrayOf(0L, 380L, 240L, 380L)
                setShowBadge(true)
                setSound(ringUri, audioAttrs)
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            }
            nm.createNotificationChannel(callChannel)
        }

        if (nm.getNotificationChannel(CHANNEL_FRIEND_ACTIVITY) == null) {
            val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            val audioAttrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            val activityChannel = NotificationChannel(
                CHANNEL_FRIEND_ACTIVITY,
                "Friend Activity & Alerts",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Alerts when friends come online, go offline, or take chat screenshots."
                setShowBadge(true)
                setSound(soundUri, audioAttrs)
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            }
            nm.createNotificationChannel(activityChannel)
        }
    }

    private fun hasPostNotificationsPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun notificationIdForConversation(conversationId: String): Int {
        return MESSAGE_NOTIFICATION_BASE_ID + (conversationId.hashCode() and 0x7FFF)
    }

    fun showFriendMessageNotification(
        context: Context,
        conversationId: String,
        senderId: String,
        senderName: String,
        messageText: String,
        timestampMs: Long = System.currentTimeMillis(),
        participantIds: List<String> = emptyList(),
        notificationsEnabled: Boolean = true,
        soundEnabled: Boolean = true
    ) {
        if (!notificationsEnabled) return
        val appCtx = context.applicationContext
        if (!hasPostNotificationsPermission(appCtx)) return
        ensureChannels(appCtx)

        val cleanSender = senderName.ifBlank { "Friend" }
        val cleanText = messageText.ifBlank { "Sent you a message" }

        val history = conversationHistory.getOrPut(conversationId) { mutableListOf() }
        synchronized(history) {
            history.add(
                QueuedDrawerMessage(
                    senderId = senderId.ifBlank { cleanSender },
                    senderName = cleanSender,
                    text = cleanText,
                    timestampMs = timestampMs,
                    fromSelf = false
                )
            )
            while (history.size > 6) {
                history.removeAt(0)
            }
        }

        postMessageNotificationInternal(
            appCtx = appCtx,
            conversationId = conversationId,
            peerId = senderId,
            peerName = cleanSender,
            latestPreview = cleanText,
            participantIds = participantIds,
            silent = !soundEnabled
        )
    }

    fun appendSelfReplyToNotification(
        context: Context,
        conversationId: String,
        peerId: String,
        peerName: String,
        replyText: String,
        participantIds: List<String>
    ) {
        val appCtx = context.applicationContext
        if (!hasPostNotificationsPermission(appCtx)) return
        ensureChannels(appCtx)

        val history = conversationHistory.getOrPut(conversationId) { mutableListOf() }
        synchronized(history) {
            history.add(
                QueuedDrawerMessage(
                    senderId = "self",
                    senderName = "You",
                    text = replyText,
                    timestampMs = System.currentTimeMillis(),
                    fromSelf = true
                )
            )
            while (history.size > 6) {
                history.removeAt(0)
            }
        }

        postMessageNotificationInternal(
            appCtx = appCtx,
            conversationId = conversationId,
            peerId = peerId,
            peerName = peerName.ifBlank { "Friend" },
            latestPreview = "You: $replyText",
            participantIds = participantIds,
            silent = true
        )
    }

    private fun postMessageNotificationInternal(
        appCtx: Context,
        conversationId: String,
        peerId: String,
        peerName: String,
        latestPreview: String,
        participantIds: List<String>,
        silent: Boolean
    ) {
        val history = conversationHistory[conversationId] ?: return
        val selfPerson = Person.Builder()
            .setName("You")
            .setKey("self")
            .build()
        val style = NotificationCompat.MessagingStyle(selfPerson)
            .setConversationTitle(peerName)
        synchronized(history) {
            history.forEach { item ->
                val person = if (item.fromSelf) {
                    selfPerson
                } else {
                    Person.Builder()
                        .setName(item.senderName)
                        .setKey(item.senderId)
                        .build()
                }
                style.addMessage(item.text, item.timestampMs, person)
            }
        }

        val notifId = notificationIdForConversation(conversationId)
        val openIntent = Intent(appCtx, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_CONVERSATION_ID, conversationId)
            putExtra(EXTRA_OPEN_TAB, 3)
        }
        val pendingIntent = PendingIntent.getActivity(
            appCtx,
            notifId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val remoteInput = RemoteInput.Builder(KEY_DIRECT_REPLY)
            .setLabel("Reply to $peerName...")
            .build()
        val replyIntent = Intent(appCtx, DirectReplyReceiver::class.java).apply {
            action = ACTION_DIRECT_REPLY
            putExtra(EXTRA_REPLY_CONVERSATION_ID, conversationId)
            putExtra(EXTRA_REPLY_PEER_ID, peerId)
            putExtra(EXTRA_REPLY_PEER_NAME, peerName)
            putExtra(EXTRA_REPLY_NOTIF_ID, notifId)
            putStringArrayListExtra(EXTRA_REPLY_PARTICIPANT_IDS, ArrayList(participantIds))
        }
        val replyFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        val replyPendingIntent = PendingIntent.getBroadcast(
            appCtx,
            notifId + 1000,
            replyIntent,
            replyFlags
        )
        val replyAction = NotificationCompat.Action.Builder(
            R.drawable.ic_stat_voktalk,
            "Reply",
            replyPendingIntent
        )
            .addRemoteInput(remoteInput)
            .setAllowGeneratedReplies(true)
            .setSemanticAction(NotificationCompat.Action.SEMANTIC_ACTION_REPLY)
            .build()

        val builder = NotificationCompat.Builder(appCtx, CHANNEL_FRIEND_MESSAGES)
            .setSmallIcon(R.drawable.ic_stat_voktalk)
            .setColor(ACCENT_COLOR_INT)
            .setContentTitle(peerName)
            .setContentText(latestPreview)
            .setStyle(style)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setGroup(MESSAGE_GROUP_KEY)
            .setContentIntent(pendingIntent)
            .addAction(replyAction)
            .setSilent(silent)

        if (!silent) {
            builder.setDefaults(NotificationCompat.DEFAULT_ALL)
        }
        getAppLogoBitmap(appCtx)?.let { builder.setLargeIcon(it) }

        try {
            NotificationManagerCompat.from(appCtx).notify(notifId, builder.build())
        } catch (se: SecurityException) {
            Log.w(TAG, "POST_NOTIFICATIONS permission denied while posting message notification", se)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to post friend message notification", e)
        }
    }

    fun cancelFriendMessageNotification(context: Context, conversationId: String) {
        if (conversationId.isBlank()) return
        conversationHistory.remove(conversationId)
        try {
            NotificationManagerCompat.from(context.applicationContext)
                .cancel(notificationIdForConversation(conversationId))
        } catch (_: Exception) {
        }
    }

    fun showIncomingCallNotification(
        context: Context,
        callId: String,
        callerName: String,
        isDirectFriendCall: Boolean,
        notificationsEnabled: Boolean = true,
        soundEnabled: Boolean = true
    ) {
        if (!notificationsEnabled) return
        val appCtx = context.applicationContext
        if (!hasPostNotificationsPermission(appCtx)) return
        ensureChannels(appCtx)

        val cleanCaller = callerName.ifBlank { "Friend" }
        val openIntent = Intent(appCtx, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_INCOMING_CALL, callId)
        }
        val pendingIntent = PendingIntent.getActivity(
            appCtx,
            INCOMING_CALL_NOTIFICATION_ID,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(appCtx, CHANNEL_INCOMING_CALLS)
            .setSmallIcon(R.drawable.ic_stat_voktalk)
            .setColor(ACCENT_COLOR_INT)
            .setContentTitle(cleanCaller)
            .setContentText(
                if (isDirectFriendCall) "Incoming voice call • Tap to answer"
                else "Incoming match call • Tap to answer"
            )
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setSilent(!soundEnabled)

        if (soundEnabled) {
            builder.setDefaults(NotificationCompat.DEFAULT_ALL)
        }
        getAppLogoBitmap(appCtx)?.let { builder.setLargeIcon(it) }

        try {
            NotificationManagerCompat.from(appCtx).notify(INCOMING_CALL_NOTIFICATION_ID, builder.build())
        } catch (se: SecurityException) {
            Log.w(TAG, "POST_NOTIFICATIONS denied for incoming call notification", se)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to post incoming call notification", e)
        }
    }

    fun cancelIncomingCallNotification(context: Context) {
        try {
            NotificationManagerCompat.from(context.applicationContext)
                .cancel(INCOMING_CALL_NOTIFICATION_ID)
        } catch (_: Exception) {
        }
    }

    fun showFriendOnlineNotification(
        context: Context,
        friendId: String,
        friendName: String,
        notificationsEnabled: Boolean = true,
        soundEnabled: Boolean = true
    ) {
        if (!notificationsEnabled) return
        val appCtx = context.applicationContext
        if (!hasPostNotificationsPermission(appCtx)) return
        ensureChannels(appCtx)

        val cleanName = friendName.ifBlank { "Your friend" }
        val hashSlot = friendId.hashCode() and 0x0FFF
        val notifId = ONLINE_NOTIFICATION_BASE_ID + hashSlot
        val offlineNotifId = OFFLINE_NOTIFICATION_BASE_ID + hashSlot
        val openIntent = Intent(appCtx, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_TAB, 3)
        }
        val pendingIntent = PendingIntent.getActivity(
            appCtx,
            notifId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(appCtx, CHANNEL_FRIEND_ACTIVITY)
            .setSmallIcon(R.drawable.ic_stat_voktalk)
            .setColor(ACCENT_COLOR_INT)
            .setContentTitle(cleanName)
            .setContentText("$cleanName is online now")
            .setCategory(NotificationCompat.CATEGORY_SOCIAL)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setSilent(!soundEnabled)

        getAppLogoBitmap(appCtx)?.let { builder.setLargeIcon(it) }

        try {
            val nm = NotificationManagerCompat.from(appCtx)
            nm.cancel(offlineNotifId)
            nm.notify(notifId, builder.build())
        } catch (se: SecurityException) {
            Log.w(TAG, "POST_NOTIFICATIONS denied for friend online notification", se)
        } catch (_: Exception) {
        }
    }

    fun showFriendOfflineNotification(
        context: Context,
        friendId: String,
        friendName: String,
        notificationsEnabled: Boolean = true,
        soundEnabled: Boolean = true
    ) {
        if (!notificationsEnabled) return
        val appCtx = context.applicationContext
        if (!hasPostNotificationsPermission(appCtx)) return
        ensureChannels(appCtx)

        val cleanName = friendName.ifBlank { "Your friend" }
        val hashSlot = friendId.hashCode() and 0x0FFF
        val onlineNotifId = ONLINE_NOTIFICATION_BASE_ID + hashSlot
        val notifId = OFFLINE_NOTIFICATION_BASE_ID + hashSlot
        val openIntent = Intent(appCtx, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_TAB, 3)
        }
        val pendingIntent = PendingIntent.getActivity(
            appCtx,
            notifId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(appCtx, CHANNEL_FRIEND_ACTIVITY)
            .setSmallIcon(R.drawable.ic_stat_voktalk)
            .setColor(ACCENT_COLOR_INT)
            .setContentTitle(cleanName)
            .setContentText("$cleanName went offline")
            .setCategory(NotificationCompat.CATEGORY_SOCIAL)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setSilent(!soundEnabled)

        getAppLogoBitmap(appCtx)?.let { builder.setLargeIcon(it) }

        try {
            val nm = NotificationManagerCompat.from(appCtx)
            nm.cancel(onlineNotifId)
            nm.notify(notifId, builder.build())
        } catch (se: SecurityException) {
            Log.w(TAG, "POST_NOTIFICATIONS denied for friend offline notification", se)
        } catch (_: Exception) {
        }
    }

    fun showScreenshotNotification(
        context: Context,
        conversationId: String,
        actorName: String,
        notificationsEnabled: Boolean = true,
        soundEnabled: Boolean = true
    ) {
        if (!notificationsEnabled) return
        val appCtx = context.applicationContext
        if (!hasPostNotificationsPermission(appCtx)) return
        ensureChannels(appCtx)

        val cleanActor = actorName.ifBlank { "Someone" }
        val notifId = SCREENSHOT_NOTIFICATION_BASE_ID + (conversationId.hashCode() and 0x0FFF)
        val openIntent = Intent(appCtx, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_CONVERSATION_ID, conversationId)
            putExtra(EXTRA_OPEN_TAB, 3)
        }
        val pendingIntent = PendingIntent.getActivity(
            appCtx,
            notifId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(appCtx, CHANNEL_FRIEND_ACTIVITY)
            .setSmallIcon(R.drawable.ic_stat_voktalk)
            .setColor(ACCENT_COLOR_INT)
            .setContentTitle("Chat Screenshot Alert")
            .setContentText("Screenshot taken by $cleanActor")
            .setCategory(NotificationCompat.CATEGORY_SOCIAL)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setSilent(!soundEnabled)

        getAppLogoBitmap(appCtx)?.let { builder.setLargeIcon(it) }

        try {
            NotificationManagerCompat.from(appCtx).notify(notifId, builder.build())
        } catch (se: SecurityException) {
            Log.w(TAG, "POST_NOTIFICATIONS denied for screenshot notification", se)
        } catch (_: Exception) {
        }
    }

    fun showRoomReminderNotification(
        context: Context,
        roomId: String,
        roomTitle: String,
        roomCode: String = "",
        notificationsEnabled: Boolean = true,
        soundEnabled: Boolean = true
    ) {
        if (!notificationsEnabled) return
        val appCtx = context.applicationContext
        if (!hasPostNotificationsPermission(appCtx)) return
        ensureChannels(appCtx)

        val cleanTitle = roomTitle.trim().ifBlank { "Voktalk Voice Room" }
        val subtitle = if (roomCode.isNotBlank()) {
            "Reminder for $cleanTitle (Code: $roomCode) • Tap to join"
        } else {
            "Reminder for $cleanTitle • Tap to join now"
        }
        val notifId = 71000 + (roomId.hashCode() and 0x0FFF)
        val openIntent = Intent(appCtx, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_TAB, 0)
        }
        val pendingIntent = PendingIntent.getActivity(
            appCtx,
            notifId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(appCtx, CHANNEL_FRIEND_ACTIVITY)
            .setSmallIcon(R.drawable.ic_stat_voktalk)
            .setColor(ACCENT_COLOR_INT)
            .setContentTitle("Room Reminder • $cleanTitle")
            .setContentText(subtitle)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setSilent(!soundEnabled)

        getAppLogoBitmap(appCtx)?.let { builder.setLargeIcon(it) }

        try {
            NotificationManagerCompat.from(appCtx).notify(notifId, builder.build())
        } catch (se: SecurityException) {
            Log.w(TAG, "POST_NOTIFICATIONS denied for room reminder notification", se)
        } catch (_: Exception) {
        }
    }
}
