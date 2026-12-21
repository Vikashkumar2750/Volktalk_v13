package com.example.data.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Receives scheduled local room reminder alarms and posts a tap-to-join notification
 * via [VdaaSystemNotificationManager].
 */
class RoomReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != RoomReminderScheduler.ACTION_ROOM_REMINDER) return
        val roomId = intent.getStringExtra(RoomReminderScheduler.EXTRA_ROOM_ID).orEmpty()
        val roomTitle = intent.getStringExtra(RoomReminderScheduler.EXTRA_ROOM_TITLE).orEmpty()
            .ifBlank { "Voktalk Voice Room" }
        val roomCode = intent.getStringExtra(RoomReminderScheduler.EXTRA_ROOM_CODE).orEmpty()
        VdaaSystemNotificationManager.showRoomReminderNotification(
            context = context,
            roomId = roomId,
            roomTitle = roomTitle,
            roomCode = roomCode
        )
    }
}
