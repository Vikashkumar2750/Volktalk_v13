package com.example.data.jitsi

import android.util.Log
import com.example.data.model.UserProfile
import com.example.data.model.VoiceRoom
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Coordinates tap-time Jitsi JWT pre-fetching and silent WebRTC SDK pre-connection BEFORE
 * Compose UI navigation to VoiceRoomScreen completes.
 *
 * When a user taps a room card or submits a room code:
 * 1. If a dynamic JWT endpoint is configured, JWT + TURN/STUN credentials are pre-fetched
 *    immediately into JitsiTokenFetcher's deduplicated TTL cache.
 * 2. When no other voice session is active, JitsiConferenceBridge starts connecting silently
 *    (muted) on MainActivity's persistent JitsiMeetView before VoiceRoomScreen finishes mounting.
 * 3. Once VoiceRoomViewModel mounts, it claims the live/connecting session in 0ms; if navigation
 *    aborts or times out unclaimed, the orphan safety guard cleanly closes the pre-connection.
 */
class JitsiRoomPreconnector(
    private val scope: CoroutineScope,
    private val jitsiBridge: JitsiConferenceBridge,
    private val currentUserId: String,
    private val isSafetyAdmin: Boolean
) {
    private var preconnectJob: Job? = null
    private var orphanCleanupJob: Job? = null

    @Volatile
    private var activeTargetJitsiRoom: String? = null

    @Volatile
    private var claimedJitsiRoom: String? = null

    fun prefetchJwtOnly(
        room: VoiceRoom,
        profile: UserProfile?,
        config: JitsiServerConfig,
        isStealthMode: Boolean = false
    ) {
        if (!canUserPreconnectRoom(room)) return
        if (!config.hasDynamicTokenService) return
        val jitsiRoomName = jitsiRoomNameForCode(room.roomCode)
        val persona = resolvePersona(profile, isStealthMode)
        val role = resolveRole(room)
        JitsiTokenFetcher.prefetchMediaCredentials(
            scope = scope,
            config = config,
            roomName = jitsiRoomName,
            displayName = persona,
            role = role
        )
    }

    fun prefetchAndConnectRoom(
        room: VoiceRoom,
        profile: UserProfile?,
        config: JitsiServerConfig,
        isStealthMode: Boolean = false,
        canConnectBridgeNow: Boolean = true,
        hasAudioPermission: Boolean = true
    ) {
        if (!canUserPreconnectRoom(room)) return
        val jitsiRoomName = jitsiRoomNameForCode(room.roomCode)
        val persona = resolvePersona(profile, isStealthMode)
        val role = resolveRole(room)
        startPreconnect(
            jitsiRoomName = jitsiRoomName,
            persona = persona,
            role = role,
            config = config,
            canConnectBridgeNow = canConnectBridgeNow,
            hasAudioPermission = hasAudioPermission
        )
    }

    fun prefetchAndConnectByCode(
        roomCode: String,
        profile: UserProfile?,
        config: JitsiServerConfig,
        isStealthMode: Boolean = false,
        canConnectBridgeNow: Boolean = true,
        hasAudioPermission: Boolean = true
    ) {
        val cleanCode = roomCode.trim()
        if (cleanCode.length < 4) return
        val jitsiRoomName = jitsiRoomNameForCode(cleanCode)
        val persona = resolvePersona(profile, isStealthMode)
        val role = if (isSafetyAdmin) "safety_admin" else "listener"
        startPreconnect(
            jitsiRoomName = jitsiRoomName,
            persona = persona,
            role = role,
            config = config,
            canConnectBridgeNow = canConnectBridgeNow,
            hasAudioPermission = hasAudioPermission
        )
    }

    fun markRoomClaimed(jitsiRoomName: String) {
        val normalized = jitsiRoomName.trim().lowercase()
        if (normalized.isEmpty()) return
        claimedJitsiRoom = normalized
        orphanCleanupJob?.cancel()
        orphanCleanupJob = null
        jitsiBridge.claimSilentPreconnect(normalized)
    }

    fun cancelPreconnect(roomCodeOrJitsiName: String? = null) {
        val targetName = roomCodeOrJitsiName?.trim()?.lowercase()?.let { raw ->
            if (raw.startsWith("vdaa-room-")) raw else jitsiRoomNameForCode(raw)
        }
        if (targetName == null || activeTargetJitsiRoom == targetName) {
            preconnectJob?.cancel()
            preconnectJob = null
            orphanCleanupJob?.cancel()
            orphanCleanupJob = null
            activeTargetJitsiRoom = null
            jitsiBridge.abortSilentPreconnectIfUnclaimed(targetName)
        }
    }

    fun dispose() {
        preconnectJob?.cancel()
        preconnectJob = null
        orphanCleanupJob?.cancel()
        orphanCleanupJob = null
        activeTargetJitsiRoom = null
        claimedJitsiRoom = null
    }

    private fun startPreconnect(
        jitsiRoomName: String,
        persona: String,
        role: String,
        config: JitsiServerConfig,
        canConnectBridgeNow: Boolean,
        hasAudioPermission: Boolean = true
    ) {
        val normalizedRoom = jitsiRoomName.trim().lowercase()
        if (normalizedRoom.isEmpty()) return

        if (canConnectBridgeNow && jitsiBridge.isRoomJoinedOrConnecting(normalizedRoom)) {
            activeTargetJitsiRoom = normalizedRoom
            return
        }

        // Cancel any previous superseded tap preconnect (for a different room)
        if (activeTargetJitsiRoom != null && activeTargetJitsiRoom != normalizedRoom) {
            preconnectJob?.cancel()
            orphanCleanupJob?.cancel()
        }
        activeTargetJitsiRoom = normalizedRoom
        if (claimedJitsiRoom != normalizedRoom) {
            claimedJitsiRoom = null
        }

        // Fast synchronous path: static/community server or already-cached JWT -> connect on tap frame!
        val cachedCreds = JitsiTokenFetcher.getCachedMediaCredentials(
            config = config,
            roomName = normalizedRoom,
            role = role,
            userIdOverride = currentUserId
        )
        if (!config.hasDynamicTokenService || cachedCreds != null) {
            if (!canConnectBridgeNow) return
            val targetServer = cachedCreds?.serverUrlOverride?.takeIf { it.isNotBlank() } ?: config.serverUrl
            val jwt = cachedCreds?.jwtToken ?: config.jwtToken
            val iceServers = cachedCreds?.iceServers ?: emptyList()
            jitsiBridge.joinAudioConference(
                serverUrl = targetServer,
                roomName = normalizedRoom,
                displayName = persona,
                jwtToken = jwt,
                startMuted = true,
                iceServers = iceServers,
                silentPreconnect = true,
                hasAudioPermission = hasAudioPermission
            )
            scheduleOrphanGuard(normalizedRoom)
            return
        }

        // Dynamic JWT path: pre-fetch JWT immediately on IO thread and start silent SDK connection as soon as it returns
        preconnectJob?.cancel()
        preconnectJob = scope.launch(Dispatchers.IO) {
            try {
                val result = JitsiTokenFetcher.resolveMediaCredentials(
                    config = config,
                    roomName = normalizedRoom,
                    displayName = persona,
                    role = role,
                    forceRefresh = false
                )
                val resolved = result.getOrNull() ?: return@launch
                if (activeTargetJitsiRoom != normalizedRoom) return@launch
                if (!canConnectBridgeNow) return@launch
                if (jitsiBridge.isRoomJoinedOrConnecting(normalizedRoom)) return@launch

                val targetServer = resolved.serverUrlOverride.ifBlank { config.serverUrl }
                scope.launch(Dispatchers.Main.immediate) {
                    if (activeTargetJitsiRoom != normalizedRoom) return@launch
                    if (jitsiBridge.isRoomJoinedOrConnecting(normalizedRoom)) return@launch
                    jitsiBridge.joinAudioConference(
                        serverUrl = targetServer,
                        roomName = normalizedRoom,
                        displayName = persona,
                        jwtToken = resolved.jwtToken,
                        startMuted = true,
                        iceServers = resolved.iceServers,
                        silentPreconnect = true,
                        hasAudioPermission = hasAudioPermission
                    )
                    scheduleOrphanGuard(normalizedRoom)
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                Log.w(TAG, "Silent room preconnect failed for $normalizedRoom: ${e.message}")
            }
        }
    }

    private fun scheduleOrphanGuard(jitsiRoomName: String) {
        orphanCleanupJob?.cancel()
        orphanCleanupJob = scope.launch {
            delay(ORPHAN_PRECONNECT_TIMEOUT_MS)
            if (claimedJitsiRoom != jitsiRoomName) {
                jitsiBridge.abortSilentPreconnectIfUnclaimed(jitsiRoomName)
                if (activeTargetJitsiRoom == jitsiRoomName) {
                    activeTargetJitsiRoom = null
                }
            }
        }
    }

    private fun canUserPreconnectRoom(room: VoiceRoom): Boolean {
        if (room.roomCode.isBlank()) return false
        if (room.status == "closed" || room.status == "suspended") return false
        if (isSafetyAdmin) return true
        val isTempBanned = room.ownerId != currentUserId && room.isTempBanned(currentUserId)
        return currentUserId !in room.bannedUids && !isTempBanned
    }

    private fun resolvePersona(profile: UserProfile?, isStealthMode: Boolean): String =
        if (isStealthMode && isSafetyAdmin) {
            "Vdaa_AudioMonitor"
        } else {
            profile?.publicPersonaName?.takeIf { it.isNotBlank() } ?: "Vdaa_Listener"
        }

    private fun resolveRole(room: VoiceRoom): String = when {
        isSafetyAdmin -> "safety_admin"
        room.ownerId == currentUserId -> "owner"
        room.isEffectiveRoomAdmin(currentUserId) -> "room_admin"
        else -> "listener"
    }

    companion object {
        private const val TAG = "JitsiRoomPreconnector"
        private const val ORPHAN_PRECONNECT_TIMEOUT_MS = 15_000L

        fun jitsiRoomNameForCode(roomCode: String): String =
            "vdaa-room-${roomCode.trim().lowercase()}"
    }
}
