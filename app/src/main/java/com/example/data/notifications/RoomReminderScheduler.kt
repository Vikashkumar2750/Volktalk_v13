package com.example.data.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.roomReminderDataStore: DataStore<Preferences> by preferencesDataStore(name = "voktalk_room_reminders")

data class ScheduledRoomReminder(
    val roomId: String,
    val roomTitle: String,
    val roomCode: String,
    val triggerAtEpochMs: Long
)

/**
 * Zero-server local room reminders using AlarmManager.setAndAllowWhileIdle (no SCHEDULE_EXACT_ALARM
 * special permission required) backed by Jetpack DataStore.
 */
object RoomReminderScheduler {
    const val ACTION_ROOM_REMINDER = "com.example.action.ROOM_REMINDER"
    const val EXTRA_ROOM_ID = "extra_reminder_room_id"
    const val EXTRA_ROOM_TITLE = "extra_reminder_room_title"
    const val EXTRA_ROOM_CODE = "extra_reminder_room_code"

    private val KEY_REMINDERS_JSON = stringPreferencesKey("scheduled_room_reminders_json")

    fun observeReminders(context: Context): Flow<List<ScheduledRoomReminder>> {
        return context.applicationContext.roomReminderDataStore.data.map { prefs ->
            val now = System.currentTimeMillis()
            parseReminders(prefs[KEY_REMINDERS_JSON].orEmpty())
                .filter { it.triggerAtEpochMs > now }
                .sortedBy { it.triggerAtEpochMs }
        }
    }

    suspend fun scheduleReminder(
        context: Context,
        roomId: String,
        roomTitle: String,
        roomCode: String,
        delayMinutes: Long
    ): ScheduledRoomReminder {
        val appCtx = context.applicationContext
        val safeDelay = delayMinutes.coerceIn(1L, 24L * 60L)
        val triggerAtMs = System.currentTimeMillis() + safeDelay * 60_000L
        val reminder = ScheduledRoomReminder(
            roomId = roomId.trim(),
            roomTitle = roomTitle.trim().ifBlank { "Voktalk Voice Room" }.take(80),
            roomCode = roomCode.trim().take(24),
            triggerAtEpochMs = triggerAtMs
        )

        val alarmManager = appCtx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
        val pendingIntent = buildPendingIntent(appCtx, reminder)
        alarmManager?.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            triggerAtMs,
            pendingIntent
        )

        appCtx.roomReminderDataStore.edit { prefs ->
            val now = System.currentTimeMillis()
            val existing = parseReminders(prefs[KEY_REMINDERS_JSON].orEmpty())
                .filter { it.roomId != reminder.roomId && it.triggerAtEpochMs > now }
            prefs[KEY_REMINDERS_JSON] = serializeReminders(existing + reminder)
        }
        return reminder
    }

    suspend fun cancelReminder(context: Context, roomId: String) {
        val appCtx = context.applicationContext
        val cleanRoomId = roomId.trim()
        val alarmManager = appCtx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
        val dummy = ScheduledRoomReminder(cleanRoomId, "", "", 0L)
        alarmManager?.cancel(buildPendingIntent(appCtx, dummy))
        appCtx.roomReminderDataStore.edit { prefs ->
            val existing = parseReminders(prefs[KEY_REMINDERS_JSON].orEmpty())
                .filterNot { it.roomId == cleanRoomId }
            prefs[KEY_REMINDERS_JSON] = serializeReminders(existing)
        }
    }

    private fun buildPendingIntent(context: Context, reminder: ScheduledRoomReminder): PendingIntent {
        val intent = Intent(context, RoomReminderReceiver::class.java).apply {
            action = ACTION_ROOM_REMINDER
            putExtra(EXTRA_ROOM_ID, reminder.roomId)
            putExtra(EXTRA_ROOM_TITLE, reminder.roomTitle)
            putExtra(EXTRA_ROOM_CODE, reminder.roomCode)
        }
        val reqCode = 71000 + (reminder.roomId.hashCode() and 0x0FFF)
        return PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    internal fun parseReminders(raw: String): List<ScheduledRoomReminder> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("roomId")
                    val trigger = obj.optLong("triggerAtEpochMs", 0L)
                    if (id.isNotBlank() && trigger > 0L) {
                        add(
                            ScheduledRoomReminder(
                                roomId = id,
                                roomTitle = obj.optString("roomTitle"),
                                roomCode = obj.optString("roomCode"),
                                triggerAtEpochMs = trigger
                            )
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    internal fun serializeReminders(items: List<ScheduledRoomReminder>): String {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("roomId", item.roomId)
                    put("roomTitle", item.roomTitle)
                    put("roomCode", item.roomCode)
                    put("triggerAtEpochMs", item.triggerAtEpochMs)
                }
            )
        }
        return arr.toString()
    }

    fun formatReminderCountdown(
        triggerAtEpochMs: Long,
        nowMs: Long = System.currentTimeMillis()
    ): String {
        val deltaMs = (triggerAtEpochMs - nowMs).coerceAtLeast(0L)
        val totalMinutes = deltaMs / 60_000L
        return when {
            totalMinutes < 1L -> "Starting soon"
            totalMinutes < 60L -> "in ${totalMinutes}m"
            else -> {
                val hours = totalMinutes / 60L
                val remMinutes = totalMinutes % 60L
                if (remMinutes == 0L) "in ${hours}h" else "in ${hours}h ${remMinutes}m"
            }
        }
    }
}
