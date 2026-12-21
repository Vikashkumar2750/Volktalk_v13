package com.example.data.audio

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.repository.ProfileWalletRepository
import com.example.data.repository.RoomRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.firestore
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Play-Policy-compliant Foreground Service keeping two-way voice audio (incoming + outgoing)
 * uninterrupted when the user minimizes Voktalk during a live Voice Room or 1-to-1 Voice Call.
 *
 * Also persists the active room ID to SharedPreferences and overrides [onTaskRemoved] so if the
 * user swipes Voktalk away from Android Recents (even while seated), they are automatically
 * removed from their speaker seat and exited from the room. If an aggressive OEM SIGKILLs the
 * process mid-cleanup, the persisted room record allows immediate self-heal on next app launch.
 */
class VdaaVoiceCallService : Service() {

    private var wakeLock: PowerManager.WakeLock? = null
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        isServiceRunning = true
        ensureNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                activeRoomId = null
                releaseWakeLock()
                stopForegroundAndSelf()
                return START_NOT_STICKY
            }
            ACTION_LEAVE_ROOM_AND_STOP -> {
                val explicitRoom = intent.getStringExtra(EXTRA_ROOM_ID)?.trim()?.takeIf { it.isNotBlank() }
                val explicitUid = intent.getStringExtra(EXTRA_USER_ID)?.trim()?.takeIf { it.isNotBlank() }
                serviceScope.launch {
                    try {
                        performRoomExitCleanup(
                            context = applicationContext,
                            explicitRoomId = explicitRoom,
                            explicitUid = explicitUid
                        )
                    } finally {
                        releaseWakeLock()
                        stopForegroundAndSelf()
                    }
                }
                return START_NOT_STICKY
            }
        }

        if (intent?.hasExtra(EXTRA_ROOM_ID) == true) {
            val roomIdExtra = intent.getStringExtra(EXTRA_ROOM_ID)?.trim()?.takeIf { it.isNotBlank() }
            val userIdExtra = intent.getStringExtra(EXTRA_USER_ID)?.trim()?.takeIf { it.isNotBlank() }
            activeRoomId = roomIdExtra
            if (roomIdExtra != null && userIdExtra != null) {
                activeUserId = userIdExtra
                persistActiveRoom(applicationContext, roomIdExtra, userIdExtra)
            }
        }

        val title = intent?.getStringExtra(EXTRA_TITLE)?.takeIf { it.isNotBlank() }
            ?: "Voktalk Live Voice"
        val subtitle = intent?.getStringExtra(EXTRA_SUBTITLE)?.takeIf { it.isNotBlank() }
            ?: "Audio active in background • Tap to return"

        val notification = buildOngoingNotification(title, subtitle)
        val hasMicPerm = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        val fgsType = resolveForegroundServiceType(hasMicPerm)
        try {
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, fgsType)
        } catch (se: SecurityException) {
            Log.w(TAG, "Microphone FGS type unavailable; falling back to mediaPlayback", se)
            try {
                val fallbackType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                } else {
                    0
                }
                ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, fallbackType)
            } catch (fallbackErr: Exception) {
                Log.e(TAG, "Unable to enter foreground for voice service", fallbackErr)
                stopSelf()
                return START_NOT_STICKY
            }
        } catch (e: Exception) {
            Log.e(TAG, "Unexpected foreground start failure", e)
            stopSelf()
            return START_NOT_STICKY
        }

        acquireWakeLock()
        return START_NOT_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        try {
            runBlocking(Dispatchers.IO) {
                try {
                    val db = Firebase.firestore(applicationContext.getString(R.string.firestore_database_id))
                    withTimeoutOrNull(2_000L) {
                        ProfileWalletRepository(db).updateUserPresence(false)
                    }
                } catch (_: Exception) {
                }
                performRoomExitCleanup(context = applicationContext)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Cleanup on task removal encountered issue: ${e.message}")
        } finally {
            releaseWakeLock()
            stopForegroundAndSelf()
        }
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        isServiceRunning = false
        serviceScope.cancel()
        releaseWakeLock()
        super.onDestroy()
    }

    private fun stopForegroundAndSelf() {
        try {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        } catch (_: Exception) {
        }
        stopSelf()
    }

    private fun resolveForegroundServiceType(hasMicPerm: Boolean): Int {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return 0
        val playback = ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && hasMicPerm) {
            playback or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
        } else {
            playback
        }
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Live Voice Rooms & Calls",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Keeps your voice room and 1-to-1 audio calls connected when minimized."
                    setShowBadge(false)
                    setSound(null, null)
                }
                nm.createNotificationChannel(channel)
            }
        }
    }

    private fun buildOngoingNotification(title: String, subtitle: String): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            this,
            1001,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_voktalk)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(contentPendingIntent)
            .build()
    }

    private fun acquireWakeLock() {
        try {
            if (wakeLock?.isHeld == true) return
            val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, WAKE_LOCK_TAG).apply {
                setReferenceCounted(false)
                acquire(MAX_WAKELOCK_MS)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Partial WakeLock unavailable", e)
        }
    }

    private fun releaseWakeLock() {
        try {
            wakeLock?.let {
                if (it.isHeld) it.release()
            }
        } catch (_: Exception) {
        } finally {
            wakeLock = null
        }
    }

    companion object {
        private const val TAG = "VdaaVoiceCallService"
        private const val CHANNEL_ID = "vdaa_live_voice_channel"
        private const val NOTIFICATION_ID = 4091
        private const val WAKE_LOCK_TAG = "VdaaTalk:LiveVoiceAudio"
        private const val MAX_WAKELOCK_MS = 6L * 60L * 60L * 1000L
        private const val EXIT_CLEANUP_TIMEOUT_MS = 6500L

        internal const val PREFS_NAME = "vdaa_active_room_prefs"
        private const val KEY_ACTIVE_ROOM_ID = "active_room_id"
        private const val KEY_ACTIVE_USER_ID = "active_user_id"

        const val ACTION_START_OR_UPDATE = "com.example.action.START_VOICE_SERVICE"
        const val ACTION_STOP = "com.example.action.STOP_VOICE_SERVICE"
        const val ACTION_LEAVE_ROOM_AND_STOP = "com.example.action.LEAVE_ROOM_AND_STOP"
        const val EXTRA_TITLE = "extra_voice_title"
        const val EXTRA_SUBTITLE = "extra_voice_subtitle"
        const val EXTRA_ROOM_ID = "extra_voice_room_id"
        const val EXTRA_USER_ID = "extra_voice_user_id"

        @Volatile
        private var activeRoomId: String? = null

        @Volatile
        private var activeUserId: String? = null

        @Volatile
        private var isServiceRunning: Boolean = false

        private val inFlightCleanupKeys = ConcurrentHashMap.newKeySet<String>()
        private val fallbackCleanupScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        fun persistActiveRoom(context: Context, roomId: String, userId: String) {
            val cleanRoom = roomId.trim()
            val cleanUid = userId.trim()
            if (cleanRoom.isBlank() || cleanUid.isBlank()) return
            activeRoomId = cleanRoom
            activeUserId = cleanUid
            try {
                context.applicationContext
                    .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putString(KEY_ACTIVE_ROOM_ID, cleanRoom)
                    .putString(KEY_ACTIVE_USER_ID, cleanUid)
                    .commit()
            } catch (e: Exception) {
                Log.w(TAG, "Unable to persist active room state: ${e.message}")
            }
        }

        fun clearPersistedActiveRoom(context: Context, expectedRoomId: String? = null) {
            val cleanExpected = expectedRoomId?.trim()?.takeIf { it.isNotBlank() }
            if (cleanExpected == null || activeRoomId == cleanExpected) {
                activeRoomId = null
            }
            try {
                val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                val storedRoom = prefs.getString(KEY_ACTIVE_ROOM_ID, null)?.trim()
                if (cleanExpected == null || storedRoom == cleanExpected) {
                    prefs.edit()
                        .remove(KEY_ACTIVE_ROOM_ID)
                        .remove(KEY_ACTIVE_USER_ID)
                        .commit()
                }
            } catch (e: Exception) {
                Log.w(TAG, "Unable to clear persisted active room state: ${e.message}")
            }
        }

        fun getPersistedActiveRoom(context: Context): Pair<String, String>? {
            return try {
                val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                val roomId = prefs.getString(KEY_ACTIVE_ROOM_ID, null)?.trim().orEmpty()
                val userId = prefs.getString(KEY_ACTIVE_USER_ID, null)?.trim().orEmpty()
                if (roomId.isNotBlank() && userId.isNotBlank()) roomId to userId else null
            } catch (_: Exception) {
                null
            }
        }

        fun getActiveOrPersistedRoomId(context: Context): String? {
            return activeRoomId?.takeIf { it.isNotBlank() } ?: getPersistedActiveRoom(context)?.first
        }

        fun setActiveRoom(context: Context, roomId: String?, userId: String?) {
            val cleanRoom = roomId?.trim()?.takeIf { it.isNotBlank() }
            val cleanUid = userId?.trim()?.takeIf { it.isNotBlank() }
            activeRoomId = cleanRoom
            if (cleanUid != null) {
                activeUserId = cleanUid
            }
            if (cleanRoom != null && cleanUid != null) {
                persistActiveRoom(context, cleanRoom, cleanUid)
            }
        }

        fun setActiveRoomId(roomId: String?) {
            activeRoomId = roomId?.trim()?.takeIf { it.isNotBlank() }
        }

        fun startOrUpdate(
            context: Context,
            title: String,
            subtitle: String,
            roomId: String? = null,
            userId: String? = null
        ) {
            val appCtx = context.applicationContext
            val cleanRoom = roomId?.trim()?.takeIf { it.isNotBlank() }
            val cleanUid = userId?.trim()?.takeIf { it.isNotBlank() }
            if (cleanRoom != null) {
                activeRoomId = cleanRoom
                if (cleanUid != null) {
                    persistActiveRoom(appCtx, cleanRoom, cleanUid)
                }
            }
            val intent = Intent(appCtx, VdaaVoiceCallService::class.java).apply {
                action = ACTION_START_OR_UPDATE
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_SUBTITLE, subtitle)
                if (cleanRoom != null) {
                    putExtra(EXTRA_ROOM_ID, cleanRoom)
                }
                if (cleanUid != null) {
                    putExtra(EXTRA_USER_ID, cleanUid)
                }
            }
            try {
                ContextCompat.startForegroundService(appCtx, intent)
            } catch (e: Exception) {
                Log.w(TAG, "Could not start foreground voice service: ${e.message}")
            }
        }

        /**
         * Triggers idempotent Firestore room/seat exit cleanup and then stops the foreground service.
         * Safe to invoke from [MainActivity.onDestroy] when the user swipes the app away from
         * Recents without racing or preempting [onTaskRemoved].
         */
        fun triggerExitCleanupAndStop(
            context: Context,
            roomId: String? = null,
            userId: String? = null
        ) {
            val appCtx = context.applicationContext
            val persisted = getPersistedActiveRoom(appCtx)
            val resolvedRoom = roomId?.trim()?.takeIf { it.isNotBlank() }
                ?: activeRoomId?.takeIf { it.isNotBlank() }
                ?: persisted?.first
            val resolvedUid = userId?.trim()?.takeIf { it.isNotBlank() }
                ?: activeUserId?.takeIf { it.isNotBlank() }
                ?: persisted?.second

            if (isServiceRunning) {
                val intent = Intent(appCtx, VdaaVoiceCallService::class.java).apply {
                    action = ACTION_LEAVE_ROOM_AND_STOP
                    if (!resolvedRoom.isNullOrBlank()) putExtra(EXTRA_ROOM_ID, resolvedRoom)
                    if (!resolvedUid.isNullOrBlank()) putExtra(EXTRA_USER_ID, resolvedUid)
                }
                try {
                    appCtx.startService(intent)
                    return
                } catch (e: Exception) {
                    Log.w(TAG, "Could not deliver leave-and-stop intent to running service: ${e.message}")
                }
            }

            // Fallback when the foreground service wasn't running: execute cleanup directly on IO
            fallbackCleanupScope.launch {
                try {
                    performRoomExitCleanup(
                        context = appCtx,
                        explicitRoomId = resolvedRoom,
                        explicitUid = resolvedUid
                    )
                } finally {
                    stop(appCtx)
                }
            }
        }

        /**
         * Stops the foreground service notification without erasing persisted orphan-room state.
         */
        fun stop(context: Context) {
            activeRoomId = null
            val appCtx = context.applicationContext
            try {
                appCtx.stopService(Intent(appCtx, VdaaVoiceCallService::class.java))
            } catch (e: Exception) {
                Log.w(TAG, "Could not stop foreground voice service: ${e.message}")
            }
        }

        suspend fun performRoomExitCleanup(
            context: Context,
            explicitRoomId: String? = null,
            explicitUid: String? = null
        ): Boolean {
            val appCtx = context.applicationContext
            val persisted = getPersistedActiveRoom(appCtx)
            val roomToLeave = explicitRoomId?.trim()?.takeIf { it.isNotBlank() }
                ?: activeRoomId?.takeIf { it.isNotBlank() }
                ?: persisted?.first
            val auth = try {
                Firebase.auth
            } catch (_: Exception) {
                null
            }
            val uid = explicitUid?.trim()?.takeIf { it.isNotBlank() }
                ?: auth?.currentUser?.uid?.takeIf { it.isNotBlank() }
                ?: activeUserId?.takeIf { it.isNotBlank() }
                ?: persisted?.second

            if (roomToLeave.isNullOrBlank() || uid.isNullOrBlank()) {
                activeRoomId = null
                return true
            }

            val cleanupKey = "$roomToLeave|$uid"
            if (!inFlightCleanupKeys.add(cleanupKey)) {
                // Another lifecycle callback (e.g. onDestroy vs onTaskRemoved) is already cleaning this room
                return false
            }

            return try {
                var leaveSucceeded = false
                withTimeoutOrNull(EXIT_CLEANUP_TIMEOUT_MS) {
                    val firebaseAuth = auth ?: return@withTimeoutOrNull
                    if (firebaseAuth.currentUser?.uid.isNullOrBlank()) return@withTimeoutOrNull
                    val dbId = appCtx.getString(R.string.firestore_database_id)
                    val db = Firebase.firestore(dbId)
                    val roomRepo = RoomRepository(db, firebaseAuth)
                    try {
                        roomRepo.setRoomTyping(roomToLeave, "", false)
                    } catch (_: Exception) {
                    }
                    try {
                        roomRepo.clearRoomPresence(roomToLeave, uid)
                    } catch (_: Exception) {
                    }
                    try {
                        val res = roomRepo.leaveRoom(roomToLeave, forceOverride = true)
                        leaveSucceeded = res.isSuccess
                    } catch (e: Exception) {
                        Log.w(TAG, "leaveRoom cleanup failed for $roomToLeave: ${e.message}")
                    }
                    try {
                        ProfileWalletRepository(db, firebaseAuth).updateUserPresence(false)
                    } catch (_: Exception) {
                    }
                }
                if (leaveSucceeded) {
                    clearPersistedActiveRoom(appCtx, expectedRoomId = roomToLeave)
                } else {
                    activeRoomId = null
                }
                leaveSucceeded
            } finally {
                inFlightCleanupKeys.remove(cleanupKey)
            }
        }
    }
}
