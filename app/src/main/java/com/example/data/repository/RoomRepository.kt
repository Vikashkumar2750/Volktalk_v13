package com.example.data.repository

import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.AdminVoteOutcome
import com.example.data.model.AuditLog
import com.example.data.model.GiftItem
import com.example.data.model.PremiumProtectedException
import com.example.data.model.RoomActiveGame
import com.example.data.model.RoomHandRaise
import com.example.data.model.RoomInvite
import com.example.data.model.RoomMessage
import com.example.data.model.RoomPresence
import com.example.data.model.RoomSeat
import com.example.data.model.RoomSeatOffer
import com.example.data.model.RoomYouTubeQueueItem
import com.example.data.model.SeatVoteOutcome
import com.example.data.model.SpicyCardState
import com.example.data.model.TypingStatus
import com.example.data.model.UserProfile
import com.example.data.model.VdaaProgression
import com.example.data.model.VoiceRoom
import com.example.data.moderation.HindiProfanityFilter
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlin.random.Random

class RoomAccountBannedException(message: String) : IllegalStateException(message)

class RoomRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing rooms.")
    }

    private suspend fun checkServerRoomBanReason(
        uid: String,
        owner: UserProfile? = null,
        deviceIdHash: String = "",
        isBypass: Boolean = false
    ): String? {
        if (isBypass) return null
        val defaultReason =
            "This device already has 3 registered accounts. Extra accounts are banned from creating or entering voice rooms."
        val profileRef = db.collection("profiles").document(uid)
        val profileSnap = runCatching { profileRef.get(Source.SERVER).await() }.getOrNull()
            ?: runCatching { profileRef.get().await() }.getOrNull()

        val profileBanned = profileSnap?.getBoolean("roomBanned") == true
        val profileReason = profileSnap?.getString("roomBanReason").orEmpty()
        val profileHash = profileSnap?.getString("deviceIdHash").orEmpty().trim()
        val hashesToCheck = buildList {
            if (profileHash.isNotBlank()) add(profileHash.take(64))
            val fallbackHash = owner?.deviceIdHash.orEmpty().trim()
            if (fallbackHash.isNotBlank()) add(fallbackHash.take(64))
            val argHash = deviceIdHash.trim()
            if (argHash.isNotBlank()) add(argHash.take(64))
        }.distinct()

        for (hash in hashesToCheck) {
            val regSnap = runCatching { db.collection("device_registry").document(hash).get(Source.SERVER).await() }.getOrNull()
                ?: runCatching { db.collection("device_registry").document(hash).get().await() }.getOrNull()
            val bannedUids = regSnap?.get("bannedUids") as? List<*>
            if (bannedUids != null && bannedUids.any { it == uid }) {
                return profileReason.ifBlank { owner?.roomBanReason.orEmpty() }.ifBlank { defaultReason }
            }
        }

        if (profileBanned || (!com.example.data.security.DeviceIntegrityGuard.isEmulator() && owner?.roomBanned == true)) {
            return profileReason.ifBlank { owner?.roomBanReason.orEmpty() }.ifBlank { defaultReason }
        }
        return null
    }

    private suspend fun ensureNoActiveRoomLockAndClearStale(
        uid: String,
        blockIfOwningActiveRoom: Boolean,
        activeRoomConflictMessage: String
    ): Result<Unit> {
        val activeLockRef = db.collection("user_active_rooms").document(uid)
        val existingOwned = runCatching {
            db.collection("rooms")
                .whereEqualTo("ownerId", uid)
                .whereIn("status", listOf("active", "locked"))
                .get(Source.SERVER)
                .await()
        }.getOrNull() ?: runCatching {
            db.collection("rooms")
                .whereEqualTo("ownerId", uid)
                .whereIn("status", listOf("active", "locked"))
                .get()
                .await()
        }.getOrNull()

        if (blockIfOwningActiveRoom && existingOwned != null && !existingOwned.isEmpty) {
            val activeRoomTitle = existingOwned.documents.firstOrNull()?.getString("title").orEmpty()
            return Result.failure(
                IllegalStateException(
                    if (activeRoomTitle.isNotBlank()) {
                        "You already own an active room (\"$activeRoomTitle\"). Close it first before creating another."
                    } else {
                        activeRoomConflictMessage
                    }
                )
            )
        }

        val lockSnap = runCatching { activeLockRef.get(Source.SERVER).await() }.getOrNull()
            ?: runCatching { activeLockRef.get().await() }.getOrNull()
        if (lockSnap != null && lockSnap.exists() && lockSnap.getBoolean("active") == true) {
            val lockedRoomId = lockSnap.getString("roomId").orEmpty().trim()
            val lockedRoomStillActive = if (lockedRoomId.isNotBlank()) {
                val roomSnap = runCatching { db.collection("rooms").document(lockedRoomId).get(Source.SERVER).await() }.getOrNull()
                    ?: runCatching { db.collection("rooms").document(lockedRoomId).get().await() }.getOrNull()
                val st = roomSnap?.getString("status").orEmpty()
                roomSnap != null && roomSnap.exists() && st != "closed" && st != "suspended"
            } else {
                false
            }
            if (lockedRoomStillActive) {
                return Result.failure(IllegalStateException(activeRoomConflictMessage))
            }
            runCatching {
                activeLockRef.update(
                    mapOf(
                        "active" to false,
                        "roomId" to "",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        }
        return Result.success(Unit)
    }

    fun observePublicRooms(): Flow<List<VoiceRoom>> = flow {
        val uid = requireUserId()
        val path = "rooms"
        emitAll(
            db.collection("rooms")
                .whereEqualTo("visibility", "public")
                .snapshots()
                .map { snap ->
                    snap.toObjects(VoiceRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { (it.status == "active" || it.status == "locked") && !it.isLoungeOrSanctuary }
                        .sortedWith(compareByDescending<VoiceRoom> { it.isGlobalRoom }.thenByDescending { it.memberCount })
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    /**
     * BIG BOSS Super Admin live room observer: sees ALL public, private, and locked rooms.
     */
    fun observeAllLiveRoomsForAdmin(): Flow<List<VoiceRoom>> = flow {
        val uid = requireUserId()
        val path = "rooms"
        emitAll(
            db.collection("rooms")
                .snapshots()
                .map { snap ->
                    snap.toObjects(VoiceRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { (it.status == "active" || it.status == "locked") && !it.isLoungeOrSanctuary }
                        .sortedWith(compareByDescending<VoiceRoom> { it.isGlobalRoom }.thenByDescending { it.memberCount })
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeMyRooms(uid: String): Flow<List<VoiceRoom>> = flow {
        val path = "rooms"
        emitAll(
            db.collection("rooms")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(VoiceRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { it.status != "closed" && it.status != "suspended" }
                        .sortedByDescending { it.updatedAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeOwnedRooms(ownerId: String): Flow<List<VoiceRoom>> = flow {
        val path = "rooms"
        emitAll(
            db.collection("rooms")
                .whereEqualTo("ownerId", ownerId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(VoiceRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareBy<VoiceRoom> { it.status == "closed" || it.status == "suspended" }
                                .thenByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                        )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == ownerId) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeRoom(roomId: String): Flow<VoiceRoom?> = flow {
        val uid = requireUserId()
        val path = "rooms/$roomId"
        emitAll(
            db.collection("rooms").document(roomId)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(VoiceRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(firestoreError ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeRoomSeats(roomId: String): Flow<List<RoomSeat>> = flow {
        val uid = requireUserId()
        val path = "rooms/$roomId/seats"
        emitAll(
            db.collection("rooms").document(roomId).collection("seats")
                .whereEqualTo("roomId", roomId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(RoomSeat::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.seatNumber }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeRoomMessages(roomId: String): Flow<List<RoomMessage>> = flow {
        val uid = requireUserId()
        val path = "rooms/$roomId/messages"
        emitAll(
            db.collection("rooms").document(roomId).collection("messages")
                .whereEqualTo("roomId", roomId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(RoomMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt ?: Timestamp(0, 0) }
                        .takeLast(80)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeAuditLogs(): Flow<List<AuditLog>> = flow {
        val uid = requireUserId()
        val path = "audit_logs"
        emitAll(
            db.collection("audit_logs")
                .snapshots()
                .map { snap ->
                    snap.toObjects(AuditLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                        .take(50)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createRoom(
        owner: UserProfile,
        title: String,
        description: String,
        category: String,
        visibility: String,
        backgroundThemeId: String = "midnight_obsidian",
        minLevelRequired: Long = VdaaProgression.ROOM_CREATION_MIN_LEVEL,
        isSafetyAdminBypass: Boolean = false,
        bypassMinLevelCheck: Boolean = false,
        deviceIdHash: String = ""
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val banReason = checkServerRoomBanReason(
            uid = uid,
            owner = owner,
            deviceIdHash = deviceIdHash,
            isBypass = isSafetyAdminBypass
        )
        if (banReason != null) {
            return Result.failure(RoomAccountBannedException(banReason))
        }
        val allowedToCreate = VdaaProgression.canCreateVoiceRoom(
            userLevel = owner.level,
            minLevelRequired = minLevelRequired,
            isSafetyAdmin = isSafetyAdminBypass,
            hasAllNormalUserFeatures = bypassMinLevelCheck
        )
        if (!allowedToCreate) {
            return Result.failure(
                IllegalStateException("Level $minLevelRequired is required to create a room (you are Level ${owner.level}).")
            )
        }
        // Strict rule: 1 unique user can only create and own 1 active room at a time (Big Boss exempt)
        if (!isSafetyAdminBypass) {
            val lockCheck = ensureNoActiveRoomLockAndClearStale(
                uid = uid,
                blockIfOwningActiveRoom = true,
                activeRoomConflictMessage = "One user can create only 1 active room at a time. Close your existing room first."
            )
            if (lockCheck.isFailure) {
                return Result.failure(lockCheck.exceptionOrNull()!!)
            }
        }
        val cleanTitle = title.trim().take(80)
        if (cleanTitle.length < 3) {
            return Result.failure(IllegalArgumentException("Room title must be at least 3 characters."))
        }
        val cleanDesc = description.trim().take(300)
        val moderationCheck = HindiProfanityFilter.checkRoomMetadata(cleanTitle, cleanDesc)
        if (moderationCheck.isBlocked) {
            return Result.failure(IllegalArgumentException(moderationCheck.message))
        }
        val roomRef = db.collection("rooms").document()
        val roomId = roomRef.id
        val roomCode = "VD${Random.nextInt(100000, 999999)}"
        val cleanTheme = backgroundThemeId.trim().ifBlank { "midnight_obsidian" }.take(40)
        val roomPayload = mapOf(
            "ownerId" to uid,
            "ownerUsername" to owner.publicPersonaName.ifBlank { "Vdaa Host" }.take(50),
            "title" to cleanTitle,
            "description" to description.trim().take(300),
            "roomCode" to roomCode,
            "category" to category.ifBlank { "Chill" }.take(30),
            "backgroundThemeId" to cleanTheme,
            "visibility" to if (visibility == "private") "private" else "public",
            "status" to "active",
            "roomLockMode" to VoiceRoom.LOCK_MODE_OPEN,
            "maxMembers" to 50L,
            "maxSpeakers" to 10L,
            "memberCount" to 1L,
            "speakerCount" to 0L,
            "announcementLocked" to false,
            "announcementText" to "",
            "announcementBy" to "",
            "memberUids" to listOf(uid),
            "approvedMemberUids" to emptyList<String>(),
            "adminUids" to emptyList<String>(),
            "bannedUids" to emptyList<String>(),
            "tempBans" to emptyMap<String, Long>(),
            "tempBanNames" to emptyMap<String, String>(),
            "adminVoteMap" to emptyMap<String, List<String>>(),
            "tempAdmins" to emptyMap<String, Long>(),
            "tempAdminCooldowns" to emptyMap<String, Long>(),
            "bigBossTakeoverActive" to false,
            "bigBossBroadcastAudioUrl" to "",
            "bigBossArrivalNonce" to 0L,
            "bigBossArrivalPhrase" to "",
            "bigBossArrivalAudioUrl" to "",
            "peakConcurrentListeners" to 1L,
            "totalRoomJoins" to 1L,
            "totalSeatDurationSeconds" to 0L,
            "completedSeatSessions" to 0L,
            "totalMessagesSent" to 0L,
            "totalGiftsReceived" to 0L,
            "totalGiftCoinsReceived" to 0L,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        return try {
            // Write the parent room document first so Firestore security rules'
            // get(/rooms/{roomId}) check succeeds for all 10 speaker seats.
            roomRef.set(roomPayload).await()

            // Register the 1-active-room lock document for this user
            if (!isSafetyAdminBypass) {
                val activeLockRef = db.collection("user_active_rooms").document(uid)
                val cleanDeviceHash = deviceIdHash.ifBlank { owner.deviceIdHash }.take(64)
                runCatching {
                    val existingLock = activeLockRef.get().await()
                    if (existingLock.exists()) {
                        activeLockRef.update(
                            mapOf(
                                "roomId" to roomId,
                                "deviceIdHash" to cleanDeviceHash,
                                "active" to true,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    } else {
                        activeLockRef.set(
                            mapOf(
                                "ownerId" to uid,
                                "roomId" to roomId,
                                "deviceIdHash" to cleanDeviceHash,
                                "active" to true,
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                }
            }

            val batch = db.batch()
            for (seatNum in 1..10) {
                val seatRef = roomRef.collection("seats").document(seatNum.toString())
                batch.set(
                    seatRef,
                    mapOf(
                        "roomId" to roomId,
                        "seatNumber" to seatNum.toLong(),
                        "occupantId" to "",
                        "occupantName" to "",
                        "occupantLevel" to 0L,
                        "occupantPremium" to false,
                        "seatLocked" to false,
                        "occupantLocked" to false,
                        "micPermission" to "allowed",
                        "seatedAtEpochMs" to 0L,
                        "voteUids" to emptyList<String>(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            val sysMsgRef = roomRef.collection("messages").document()
            batch.set(
                sysMsgRef,
                mapOf(
                    "roomId" to roomId,
                    "senderId" to uid,
                    "senderName" to owner.publicPersonaName.ifBlank { "Vdaa Host" }.take(50),
                    "senderLevel" to owner.level.coerceIn(1L, 200L),
                    "senderRole" to "owner",
                    "messageType" to "system",
                    "content" to "Room $roomCode opened! Up to 50 members and 10 speaker seats.",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(roomId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, roomRef.path)
            Result.failure(e)
        }
    }

    suspend fun joinRoomById(
        roomId: String,
        isAdminBypass: Boolean = false,
        isStealthMode: Boolean = false
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val banReason = checkServerRoomBanReason(uid = uid, isBypass = isAdminBypass)
        if (banReason != null) {
            return Result.failure(RoomAccountBannedException(banReason))
        }
        val roomRef = db.collection("rooms").document(roomId)
        return try {
            if (isAdminBypass && isStealthMode) {
                // Stealth / Ghost entry for BIG BOSS: verify room exists without mutating memberUids or memberCount
                val snap = roomRef.get().await()
                if (!snap.exists()) return Result.failure(IllegalStateException("Room not found."))
                val room = snap.toObject(VoiceRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: return Result.failure(IllegalStateException("Invalid room data."))
                if (room.status == "closed" || room.status == "suspended") {
                    return Result.failure(IllegalStateException("This room is ${room.status}."))
                }
                return Result.success(Unit)
            }
            db.runTransaction { tx ->
                val snap = tx.get(roomRef)
                if (!snap.exists()) throw IllegalStateException("Room not found.")
                val room = snap.toObject(VoiceRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: throw IllegalStateException("Invalid room data.")
                if (room.status == "closed" || room.status == "suspended") {
                    throw IllegalStateException("This room is ${room.status}.")
                }
                if (uid in room.bannedUids && !isAdminBypass) {
                    throw IllegalStateException("You were removed from this room and cannot rejoin.")
                }
                val tempBanExpiry = room.activeTempBanExpiresAt(uid)
                if (tempBanExpiry != null && !isAdminBypass && uid != room.ownerId) {
                    val remainingSec = ((tempBanExpiry - System.currentTimeMillis()) / 1000L).coerceAtLeast(1L)
                    val mins = remainingSec / 60L
                    val secs = remainingSec % 60L
                    throw IllegalStateException(
                        "You are temporarily banned from this room for ${mins}m ${secs}s."
                    )
                }
                val canEnter = room.canUserEnterRoom(uid, isSafetyAdmin = isAdminBypass) ||
                    (room.effectiveLockMode != VoiceRoom.LOCK_MODE_FULL && uid in room.memberUids)
                if (!canEnter) {
                    val lockMsg = when (room.effectiveLockMode) {
                        VoiceRoom.LOCK_MODE_FULL ->
                            "Room is fully locked for all users, admins, and members by the Room Owner."
                        else ->
                            "Room is locked. Only Room Owner, Room Admins, and approved Room Members can enter."
                    }
                    throw IllegalStateException(lockMsg)
                }
                if (uid !in room.memberUids) {
                    if (room.memberUids.size >= VdaaProgression.MAX_ROOM_MEMBERS) {
                        if (!isAdminBypass) {
                            throw IllegalStateException("Room has reached the 50-member capacity limit.")
                        }
                        // Safety Admin can still enter a full 50-member room without overflowing the 50-entry memberUids rule limit
                        return@runTransaction
                    }
                    val updated = (room.memberUids + uid).distinct()
                    val nextCount = updated.size.toLong().coerceAtMost(50L)
                    val nextPeak = maxOf(room.peakConcurrentListeners, room.memberCount, nextCount).coerceAtMost(50L)
                    val nextJoins = (room.totalRoomJoins + 1L).coerceAtMost(1_000_000L)
                    tx.update(
                        roomRef,
                        mapOf(
                            "memberUids" to updated,
                            "memberCount" to nextCount,
                            "peakConcurrentListeners" to nextPeak,
                            "totalRoomJoins" to nextJoins,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, roomRef.path)
            Result.failure(e)
        }
    }

    suspend fun joinRoomByCode(
        code: String,
        isAdminBypass: Boolean = false,
        isStealthMode: Boolean = false
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val normalized = code.trim().uppercase()
        if (normalized.length < 4) {
            return Result.failure(IllegalArgumentException("Enter a valid room or invite code (e.g. VD883921)."))
        }
        return try {
            val match = if (isAdminBypass) {
                db.collection("rooms").get().await().documents.firstOrNull {
                    it.getString("roomCode")?.equals(normalized, ignoreCase = true) == true &&
                        it.getString("status") != "closed" &&
                        it.getString("status") != "suspended"
                }
            } else {
                val publicSnap = db.collection("rooms")
                    .whereEqualTo("visibility", "public")
                    .get()
                    .await()
                val mySnap = db.collection("rooms")
                    .whereArrayContains("memberUids", uid)
                    .get()
                    .await()
                val approvedSnap = db.collection("rooms")
                    .whereArrayContains("approvedMemberUids", uid)
                    .get()
                    .await()
                (mySnap.documents + approvedSnap.documents + publicSnap.documents).firstOrNull {
                    it.getString("roomCode")?.equals(normalized, ignoreCase = true) == true &&
                        it.getString("status") != "closed" &&
                        it.getString("status") != "suspended"
                }
            }
            if (match != null) {
                val joinRes = joinRoomById(match.id, isAdminBypass = isAdminBypass, isStealthMode = isStealthMode)
                if (joinRes.isFailure) return Result.failure(joinRes.exceptionOrNull()!!)
                return Result.success(match.id)
            }

            if (!normalized.matches(Regex("^[A-Za-z0-9_\\-]+$"))) {
                return Result.failure(IllegalStateException("No active room found with code $normalized."))
            }

            val inviteRef = db.collection("room_invites").document(normalized)
            val inviteSnap = inviteRef.get().await()
            if (!inviteSnap.exists()) {
                return Result.failure(IllegalStateException("No active room or invite found with code $normalized."))
            }
            val invite = inviteSnap.toObject(RoomInvite::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.failure(IllegalStateException("Invalid invite code."))
            if (!invite.active || invite.uses >= invite.maxUses || invite.roomId.isBlank()) {
                return Result.failure(IllegalStateException("Invite $normalized has expired or reached max uses."))
            }

            val redemptionRef = db.collection("room_invite_redemptions").document("${invite.roomId}_$uid")
            if (!redemptionRef.get().await().exists()) {
                db.runTransaction { tx ->
                    val freshInvite = tx.get(inviteRef)
                    val parsed = freshInvite.toObject(RoomInvite::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?: throw IllegalStateException("Invite no longer valid.")
                    if (!parsed.active || parsed.uses >= parsed.maxUses) {
                        throw IllegalStateException("Invite $normalized has reached its use limit.")
                    }
                    tx.set(
                        redemptionRef,
                        mapOf(
                            "roomId" to parsed.roomId,
                            "userId" to uid,
                            "inviteCode" to normalized,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                    tx.update(
                        inviteRef,
                        mapOf(
                            "uses" to (parsed.uses + 1L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }.await()
            }

            val joinRes = joinRoomById(invite.roomId, isAdminBypass = isAdminBypass, isStealthMode = isStealthMode)
            if (joinRes.isFailure) return Result.failure(joinRes.exceptionOrNull()!!)
            Result.success(invite.roomId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "room_invites/$normalized")
            Result.failure(e)
        }
    }

    suspend fun createRoomInvite(
        room: VoiceRoom,
        maxUses: Long = 25L
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val code = "VDINV${Random.nextInt(100000, 999999)}"
        val inviteRef = db.collection("room_invites").document(code)
        return try {
            inviteRef.set(
                mapOf(
                    "roomId" to room.id,
                    "roomCode" to room.roomCode.ifBlank { "VD0000" }.take(12),
                    "roomTitle" to room.title.ifBlank { "Voice Room" }.take(80),
                    "createdBy" to uid,
                    "maxUses" to maxUses.coerceIn(1L, 100L),
                    "uses" to 0L,
                    "active" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(code)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, inviteRef.path)
            Result.failure(e)
        }
    }

    suspend fun leaveRoom(roomId: String, forceOverride: Boolean = false): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val roomRef = db.collection("rooms").document(roomId)
        val isSafetyAdmin = ProfileWalletRepository(db, auth).isCurrentUserSafetyAdmin()
        var blockedBySeatLock = false
        return try {
            val seatsQuery = roomRef.collection("seats").whereEqualTo("roomId", roomId)
            val seatsSnap = try {
                seatsQuery.get(Source.SERVER).await()
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Exception) {
                seatsQuery.get().await()
            }
            val mySeats = seatsSnap.documents.filter { it.getString("occupantId") == uid }
            if (!forceOverride && !isSafetyAdmin) {
                val lockedSeat = mySeats.firstOrNull { it.getBoolean("occupantLocked") == true }
                if (lockedSeat != null) {
                    blockedBySeatLock = true
                    val seatNum = lockedSeat.getLong("seatNumber") ?: 1L
                    return Result.failure(
                        IllegalStateException("You are locked on Seat #$seatNum by the room owner/admin and cannot leave the seat or room until unlocked.")
                    )
                }
            }

            suspend fun runLeaveTransaction() {
                db.runTransaction { tx ->
                    val roomSnap = tx.get(roomRef)
                    if (!roomSnap.exists()) return@runTransaction
                    val room = roomSnap.toObject(VoiceRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?: return@runTransaction

                    // Firestore requires all transaction reads before any writes
                    val freshSeats = mySeats.map { seatDoc -> seatDoc.reference to tx.get(seatDoc.reference) }
                    val canClearLockedSeat = isSafetyAdmin ||
                        room.ownerId == uid ||
                        room.isEffectiveRoomAdmin(uid)

                    val isRoomClosedOrSuspended = room.status == "closed" || room.status == "suspended"
                    val isMember = uid in room.memberUids
                    val currentlySeated = freshSeats.filter { (_, snap) ->
                        snap.exists() && snap.getString("occupantId") == uid
                    }
                    if (!isMember && currentlySeated.isEmpty()) {
                        return@runTransaction
                    }

                    var clearedCount = 0L
                    var totalElapsedSec = 0L
                    var completedDelta = 0L
                    currentlySeated.forEach { (seatRef, freshSeat) ->
                        val isLocked = freshSeat.getBoolean("occupantLocked") == true
                        if (isLocked && !canClearLockedSeat) {
                            if (!forceOverride) {
                                blockedBySeatLock = true
                                val seatNum = freshSeat.getLong("seatNumber") ?: 1L
                                throw IllegalStateException("You are locked on Seat #$seatNum by the room owner/admin and cannot leave the room until unlocked.")
                            }
                            // Under forceOverride (e.g. Recents swipe) for a non-admin locked on seat,
                            // skip mutating the locked seat so Firestore rules don't reject memberUids removal.
                            return@forEach
                        }
                        val seatedAt = freshSeat.getLong("seatedAtEpochMs") ?: 0L
                        if (seatedAt > 0L) {
                            val elapsedSec = ((System.currentTimeMillis() - seatedAt) / 1000L).coerceIn(1L, 86400L)
                            totalElapsedSec = (totalElapsedSec + elapsedSec).coerceAtMost(86400L)
                            completedDelta = 1L
                        }
                        tx.update(
                            seatRef,
                            mapOf(
                                "occupantId" to "",
                                "occupantName" to "",
                                "occupantLevel" to 0L,
                                "occupantPremium" to false,
                                "occupantLocked" to false,
                                "micPermission" to "allowed",
                                "seatedAtEpochMs" to 0L,
                                "voteUids" to emptyList<String>(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        clearedCount += 1L
                    }

                    if (!isRoomClosedOrSuspended && (isMember || clearedCount > 0L)) {
                        val nextMembers = room.memberUids.filter { it != uid }
                        val nextSpeakerCount = (room.speakerCount - clearedCount).coerceAtLeast(0L)
                        val roomUpdates = mutableMapOf<String, Any>(
                            "memberUids" to nextMembers,
                            "memberCount" to nextMembers.size.toLong(),
                            "speakerCount" to nextSpeakerCount,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                        if (completedDelta > 0L) {
                            roomUpdates["totalSeatDurationSeconds"] =
                                (room.totalSeatDurationSeconds + totalElapsedSec).coerceAtMost(100_000_000L)
                            roomUpdates["completedSeatSessions"] =
                                (room.completedSeatSessions + completedDelta).coerceAtMost(1_000_000L)
                        }
                        tx.update(roomRef, roomUpdates)
                    }
                }.await()
            }

            try {
                runLeaveTransaction()
            } catch (e: FirebaseFirestoreException) {
                if (!blockedBySeatLock && (
                        e.code == FirebaseFirestoreException.Code.ABORTED ||
                            e.code == FirebaseFirestoreException.Code.FAILED_PRECONDITION
                        )
                ) {
                    runLeaveTransaction()
                } else {
                    throw e
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, roomRef.path)
            Result.failure(e)
        } finally {
            if (!blockedBySeatLock) {
                withContext(NonCancellable) {
                    try {
                        roomRef.collection("presence").document(uid).delete().await()
                    } catch (_: Exception) {
                    }
                    try {
                        roomRef.collection("typing").document(uid).set(
                            mapOf(
                                "userId" to uid,
                                "displayName" to "",
                                "typing" to false,
                                "updatedAtEpochMs" to System.currentTimeMillis(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    } catch (_: Exception) {
                    }
                }
            }
        }
    }

    /**
     * Safely vacates a stale/ghost speaker seat whose occupant disappeared offline (e.g. OEM SIGKILL).
     * Verifies inside a transaction that [expectedOccupantId] still occupies [seatNumber] so a
     * newly seated user is never evicted, and strictly follows room role Firestore permissions.
     */
    suspend fun vacateGhostSeat(
        roomId: String,
        seatNumber: Int,
        expectedOccupantId: String,
        actorIsSafetyAdmin: Boolean = false
    ): Result<Unit> {
        val actorUid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (expectedOccupantId.isBlank() || expectedOccupantId == actorUid) return Result.success(Unit)
        val roomRef = db.collection("rooms").document(roomId)
        val seatRef = roomRef.collection("seats").document(seatNumber.toString())
        return try {
            db.runTransaction { tx ->
                val roomSnap = tx.get(roomRef)
                val seatSnap = tx.get(seatRef)
                if (!roomSnap.exists() || !seatSnap.exists()) return@runTransaction
                val room = roomSnap.toObject(VoiceRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: return@runTransaction
                if (room.status == "closed" || room.status == "suspended") return@runTransaction
                val currentOccupant = seatSnap.getString("occupantId").orEmpty()
                if (currentOccupant != expectedOccupantId) return@runTransaction

                val canVacate = actorIsSafetyAdmin ||
                    room.ownerId == actorUid ||
                    (room.isEffectiveRoomAdmin(actorUid) && expectedOccupantId != room.ownerId)
                if (!canVacate) return@runTransaction

                val seatedAt = seatSnap.getLong("seatedAtEpochMs") ?: 0L
                val elapsedSec = if (seatedAt > 0L) {
                    ((System.currentTimeMillis() - seatedAt) / 1000L).coerceIn(1L, 86400L)
                } else 0L

                tx.update(
                    seatRef,
                    mapOf(
                        "occupantId" to "",
                        "occupantName" to "",
                        "occupantLevel" to 0L,
                        "occupantPremium" to false,
                        "occupantLocked" to false,
                        "micPermission" to "allowed",
                        "seatedAtEpochMs" to 0L,
                        "voteUids" to emptyList<String>(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                val roomUpdates = mutableMapOf<String, Any>(
                    "speakerCount" to (room.speakerCount - 1L).coerceAtLeast(0L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (elapsedSec > 0L) {
                    roomUpdates["totalSeatDurationSeconds"] =
                        (room.totalSeatDurationSeconds + elapsedSec).coerceAtMost(100_000_000L)
                    roomUpdates["completedSeatSessions"] =
                        (room.completedSeatSessions + 1L).coerceAtMost(1_000_000L)
                }
                // Safety Admin can also prune the offline user from room.memberUids directly
                if (actorIsSafetyAdmin && expectedOccupantId in room.memberUids) {
                    val nextMembers = room.memberUids.filter { it != expectedOccupantId }
                    roomUpdates["memberUids"] = nextMembers
                    roomUpdates["memberCount"] = nextMembers.size.toLong()
                }
                tx.update(roomRef, roomUpdates)
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun takeSeat(
        roomId: String,
        seatNumber: Int,
        profile: UserProfile,
        isSafetyAdminBypass: Boolean = false,
        startMuted: Boolean = false
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val roomRef = db.collection("rooms").document(roomId)
        val seatRef = roomRef.collection("seats").document(seatNumber.toString())
        return try {
            val allSeats = roomRef.collection("seats").whereEqualTo("roomId", roomId).get().await()
            val existingSeat = allSeats.documents.firstOrNull { it.getString("occupantId") == uid }
            if (existingSeat != null) {
                return Result.failure(IllegalStateException("You are already on Seat #${existingSeat.getLong("seatNumber")}. Leave it first."))
            }
            val currentSpeakers = allSeats.documents.count { !it.getString("occupantId").isNullOrBlank() }
            if (currentSpeakers >= VdaaProgression.MAX_ROOM_SPEAKERS && !isSafetyAdminBypass) {
                return Result.failure(IllegalStateException("All 10 speaker seats are occupied."))
            }
            db.runTransaction { tx ->
                val roomSnap = tx.get(roomRef)
                val seatSnap = tx.get(seatRef)
                val room = roomSnap.toObject(VoiceRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: throw IllegalStateException("Room unavailable.")
                if (room.status == "closed" || room.status == "suspended") {
                    throw IllegalStateException("Room is no longer active.")
                }
                if (uid in room.bannedUids && !isSafetyAdminBypass) {
                    throw IllegalStateException("You are removed from this room.")
                }
                if (room.isTempBanned(uid) && !isSafetyAdminBypass && uid != room.ownerId) {
                    throw IllegalStateException("You are temporarily banned from this room for 10 minutes.")
                }
                val seat = seatSnap.toObject(RoomSeat::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: throw IllegalStateException("Seat unavailable.")
                if (seat.seatLocked && !isSafetyAdminBypass) {
                    throw IllegalStateException("Seat #$seatNumber is locked by room moderation.")
                }
                if (seat.occupantId.isNotBlank() && !isSafetyAdminBypass) {
                    throw IllegalStateException("Seat #$seatNumber was just taken.")
                }
                val initialMic = when {
                    room.announcementLocked && !isSafetyAdminBypass -> "announcement_locked"
                    startMuted -> "self_muted"
                    else -> "allowed"
                }
                val cleanName = profile.publicPersonaName.ifBlank { "Vdaa_Speaker" }.take(50)
                val cleanLevel = profile.level.coerceIn(1L, 200L)
                tx.update(
                    seatRef,
                    mapOf(
                        "occupantId" to uid,
                        "occupantName" to cleanName,
                        "occupantLevel" to cleanLevel,
                        "occupantPremium" to (profile.premiumMember || isSafetyAdminBypass),
                        "occupantLocked" to false,
                        "micPermission" to initialMic,
                        "seatedAtEpochMs" to System.currentTimeMillis(),
                        "voteUids" to emptyList<String>(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                val roomUpdates = mutableMapOf<String, Any>(
                    "speakerCount" to (currentSpeakers + 1).toLong().coerceAtMost(10L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (uid !in room.memberUids && room.memberUids.size < VdaaProgression.MAX_ROOM_MEMBERS) {
                    val nextMembers = (room.memberUids + uid).distinct()
                    val nextCount = nextMembers.size.toLong().coerceAtMost(50L)
                    val nextPeak = maxOf(room.peakConcurrentListeners, room.memberCount, nextCount).coerceAtMost(50L)
                    roomUpdates["memberUids"] = nextMembers
                    roomUpdates["memberCount"] = nextCount
                    if (nextPeak > room.peakConcurrentListeners) {
                        roomUpdates["peakConcurrentListeners"] = nextPeak
                    }
                }
                tx.update(roomRef, roomUpdates)
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, seatRef.path)
            Result.failure(e)
        }
    }

    /**
     * Atomically moves an already-seated user from [fromSeatNumber] to an empty unlocked [toSeatNumber]
     * in a single Firestore transaction with zero popups, zero system chat messages, and preserved
     * mic state & seated duration.
     */
    suspend fun switchSeatSilently(
        roomId: String,
        fromSeatNumber: Int,
        toSeatNumber: Int,
        profile: UserProfile,
        isSafetyAdminBypass: Boolean = false
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (fromSeatNumber == toSeatNumber) return Result.success(Unit)
        val roomRef = db.collection("rooms").document(roomId)
        val fromSeatRef = roomRef.collection("seats").document(fromSeatNumber.toString())
        val toSeatRef = roomRef.collection("seats").document(toSeatNumber.toString())
        return try {
            db.runTransaction { tx ->
                val roomSnap = tx.get(roomRef)
                val fromSnap = tx.get(fromSeatRef)
                val toSnap = tx.get(toSeatRef)
                val room = roomSnap.toObject(VoiceRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: throw IllegalStateException("Room unavailable.")
                if (room.status == "closed" || room.status == "suspended") {
                    throw IllegalStateException("Room is no longer active.")
                }
                if (uid in room.bannedUids && !isSafetyAdminBypass) {
                    throw IllegalStateException("You are removed from this room.")
                }
                val fromSeat = fromSnap.toObject(RoomSeat::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: throw IllegalStateException("Current seat unavailable.")
                if (fromSeat.occupantId != uid) {
                    throw IllegalStateException("Seat state changed.")
                }
                if (fromSeat.occupantLocked && !isSafetyAdminBypass) {
                    throw IllegalStateException("You are locked on Seat #$fromSeatNumber by the room owner/admin and cannot move until unlocked.")
                }
                val toSeat = toSnap.toObject(RoomSeat::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: throw IllegalStateException("Target seat unavailable.")
                if (toSeat.seatLocked && !isSafetyAdminBypass) {
                    throw IllegalStateException("Seat #$toSeatNumber is locked by room moderation.")
                }
                if (toSeat.occupantId.isNotBlank()) {
                    throw IllegalStateException("Seat #$toSeatNumber was just taken.")
                }

                val preservedMic = when {
                    room.announcementLocked && !isSafetyAdminBypass -> "announcement_locked"
                    fromSeat.micPermission.isNotBlank() -> fromSeat.micPermission
                    else -> "allowed"
                }
                val cleanName = profile.publicPersonaName.ifBlank { fromSeat.occupantName.ifBlank { "Vdaa_Speaker" } }.take(50)
                val cleanLevel = profile.level.coerceIn(1L, 200L)
                val preservedSeatedAt = if (fromSeat.seatedAtEpochMs > 0L) fromSeat.seatedAtEpochMs else System.currentTimeMillis()

                tx.update(
                    fromSeatRef,
                    mapOf(
                        "occupantId" to "",
                        "occupantName" to "",
                        "occupantLevel" to 0L,
                        "occupantPremium" to false,
                        "occupantLocked" to false,
                        "micPermission" to "allowed",
                        "seatedAtEpochMs" to 0L,
                        "voteUids" to emptyList<String>(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.update(
                    toSeatRef,
                    mapOf(
                        "occupantId" to uid,
                        "occupantName" to cleanName,
                        "occupantLevel" to cleanLevel,
                        "occupantPremium" to (profile.premiumMember || isSafetyAdminBypass),
                        "occupantLocked" to false,
                        "micPermission" to preservedMic,
                        "seatedAtEpochMs" to preservedSeatedAt,
                        "voteUids" to emptyList<String>(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, toSeatRef.path)
            Result.failure(e)
        }
    }

    suspend fun leaveSeat(roomId: String, seatNumber: Int): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val roomRef = db.collection("rooms").document(roomId)
        val seatRef = roomRef.collection("seats").document(seatNumber.toString())
        return try {
            val allSeats = roomRef.collection("seats").whereEqualTo("roomId", roomId).get().await()
            val occupiedCount = allSeats.documents.count { !it.getString("occupantId").isNullOrBlank() }
            db.runTransaction { tx ->
                val roomSnap = tx.get(roomRef)
                val seatSnap = tx.get(seatRef)
                val room = roomSnap.toObject(VoiceRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                val seat = seatSnap.toObject(RoomSeat::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: return@runTransaction
                if (seat.occupantId != uid) return@runTransaction
                if (seat.occupantLocked) {
                    throw IllegalStateException("You are locked on Seat #$seatNumber by the room owner/admin and cannot step down until unlocked.")
                }
                val elapsedSec = if (seat.seatedAtEpochMs > 0L) {
                    ((System.currentTimeMillis() - seat.seatedAtEpochMs) / 1000L).coerceIn(1L, 86400L)
                } else 0L
                tx.update(
                    seatRef,
                    mapOf(
                        "occupantId" to "",
                        "occupantName" to "",
                        "occupantLevel" to 0L,
                        "occupantPremium" to false,
                        "occupantLocked" to false,
                        "micPermission" to "allowed",
                        "seatedAtEpochMs" to 0L,
                        "voteUids" to emptyList<String>(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                val roomUpdates = mutableMapOf<String, Any>(
                    "speakerCount" to (occupiedCount - 1).coerceAtLeast(0).toLong(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (room != null && elapsedSec > 0L) {
                    roomUpdates["totalSeatDurationSeconds"] = (room.totalSeatDurationSeconds + elapsedSec).coerceAtMost(100_000_000L)
                    roomUpdates["completedSeatSessions"] = (room.completedSeatSessions + 1L).coerceAtMost(1_000_000L)
                }
                tx.update(roomRef, roomUpdates)
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, seatRef.path)
            Result.failure(e)
        }
    }

    suspend fun toggleOwnMic(roomId: String, seat: RoomSeat): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (seat.occupantId != uid) {
            return Result.failure(IllegalStateException("You can only toggle your own microphone."))
        }
        if (seat.micPermission !in listOf("allowed", "self_muted")) {
            return Result.failure(
                IllegalStateException("Microphone cannot be unmuted: ${seat.micPermission.replace('_', ' ')} takes precedence.")
            )
        }
        val nextPermission = if (seat.micPermission == "allowed") "self_muted" else "allowed"
        val seatRef = db.collection("rooms").document(roomId).collection("seats").document(seat.seatNumber.toString())
        return try {
            seatRef.update(
                mapOf(
                    "micPermission" to nextPermission,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(nextPermission)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, seatRef.path)
            Result.failure(e)
        }
    }

    suspend fun setOwnMicMuted(roomId: String, seat: RoomSeat, muted: Boolean): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (seat.occupantId != uid) {
            return Result.failure(IllegalStateException("You can only control your own microphone."))
        }
        if (seat.micPermission !in listOf("allowed", "self_muted")) {
            return if (muted) {
                Result.success(seat.micPermission)
            } else {
                Result.failure(
                    IllegalStateException("Microphone cannot be unmuted: ${seat.micPermission.replace('_', ' ')} takes precedence.")
                )
            }
        }
        val nextPermission = if (muted) "self_muted" else "allowed"
        if (seat.micPermission == nextPermission) {
            return Result.success(nextPermission)
        }
        val seatRef = db.collection("rooms").document(roomId).collection("seats").document(seat.seatNumber.toString())
        return try {
            seatRef.update(
                mapOf(
                    "micPermission" to nextPermission,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(nextPermission)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, seatRef.path)
            Result.failure(e)
        }
    }

    suspend fun moderateSeat(
        roomId: String,
        seat: RoomSeat,
        newLock: Boolean? = null,
        newOccupantLocked: Boolean? = null,
        newMicPermission: String? = null,
        kickFromSeat: Boolean = false,
        actorIsSafetyAdmin: Boolean = false,
        roomOwnerId: String? = null
    ): Result<Unit> {
        val actorUid = requireUserId()
        val roomRef = db.collection("rooms").document(roomId)
        val resolvedOwnerId = roomOwnerId?.takeIf { it.isNotBlank() } ?: try {
            roomRef.get().await().getString("ownerId").orEmpty()
        } catch (_: Exception) {
            ""
        }
        // Strict rule: No Room Admin can remove, mute, freeze, or moderate the Room Owner.
        if (seat.occupied &&
            resolvedOwnerId.isNotBlank() &&
            seat.occupantId == resolvedOwnerId &&
            actorUid != resolvedOwnerId &&
            !actorIsSafetyAdmin
        ) {
            return Result.failure(
                IllegalStateException("Room Admins cannot moderate, mute, freeze, or remove the Room Owner.")
            )
        }
        if (!actorIsSafetyAdmin &&
            newMicPermission == "allowed" &&
            seat.micPermission in listOf("platform_muted", "announcement_locked")
        ) {
            return Result.failure(
                IllegalStateException("Only Safety Admin can lift ${seat.micPermission.replace('_', ' ')}.")
            )
        }
        val seatRef = roomRef.collection("seats").document(seat.seatNumber.toString())
        return try {
            val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
            if (newLock != null) updates["seatLocked"] = newLock
            if (newOccupantLocked != null) updates["occupantLocked"] = newOccupantLocked
            if (newMicPermission != null) updates["micPermission"] = newMicPermission
            if (kickFromSeat) {
                updates["occupantId"] = ""
                updates["occupantName"] = ""
                updates["occupantLevel"] = 0L
                updates["occupantPremium"] = false
                updates["occupantLocked"] = false
                updates["micPermission"] = "allowed"
                updates["seatedAtEpochMs"] = 0L
                updates["voteUids"] = emptyList<String>()
            }
            seatRef.update(updates).await()
            if (kickFromSeat && seat.occupied) {
                val remaining = roomRef.collection("seats").whereEqualTo("roomId", roomId).get().await()
                    .documents.count { !it.getString("occupantId").isNullOrBlank() }
                val elapsedSec = if (seat.seatedAtEpochMs > 0L) {
                    ((System.currentTimeMillis() - seat.seatedAtEpochMs) / 1000L).coerceIn(1L, 86400L)
                } else 0L
                db.runTransaction { tx ->
                    val roomSnap = tx.get(roomRef)
                    val roomObj = roomSnap.toObject(VoiceRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    val roomUpdates = mutableMapOf<String, Any>(
                        "speakerCount" to remaining.toLong().coerceAtMost(10L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    if (roomObj != null && elapsedSec > 0L) {
                        roomUpdates["totalSeatDurationSeconds"] = (roomObj.totalSeatDurationSeconds + elapsedSec).coerceAtMost(100_000_000L)
                        roomUpdates["completedSeatSessions"] = (roomObj.completedSeatSessions + 1L).coerceAtMost(1_000_000L)
                    }
                    tx.update(roomRef, roomUpdates)
                }.await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, seatRef.path)
            Result.failure(e)
        }
    }

    /**
     * Seat Voting System:
     * - Any user in the room can vote for any seated user (except themselves and the Room Owner).
     * - Room Owners CANNOT be removed by voting; Room Admins CAN be removed by voting.
     * - Strictly 1 active vote per user at a time across the room (voting on another seat moves
     *   their previous vote automatically; tapping the same seat withdraws their vote).
     * - When a seated user accumulates 5 unique votes, they are removed from the seat AND the room
     *   with a 10-minute temporary ban (visible to the Room Owner in Room Settings to lift early).
     */
    suspend fun toggleVoteForSeat(
        roomId: String,
        targetSeatNumber: Int
    ): Result<SeatVoteOutcome> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val roomRef = db.collection("rooms").document(roomId)
        val seatRefs = (1..10).associateWith { num ->
            roomRef.collection("seats").document(num.toString())
        }
        val targetSeatRef = seatRefs[targetSeatNumber]
            ?: return Result.failure(IllegalArgumentException("Invalid seat #$targetSeatNumber"))
        return try {
            var votedOutUid = ""
            val outcome = db.runTransaction { tx ->
                val roomSnap = tx.get(roomRef)
                val seatSnaps = seatRefs.mapValues { (_, ref) -> tx.get(ref) }
                val room = roomSnap.toObject(VoiceRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: throw IllegalStateException("Room unavailable.")
                if (room.status == "closed" || room.status == "suspended") {
                    throw IllegalStateException("Room is no longer active.")
                }
                if (uid in room.bannedUids || room.isTempBanned(uid)) {
                    throw IllegalStateException("You cannot vote in this room.")
                }
                val seatsByNum = seatSnaps.mapValues { (_, snap) ->
                    snap.toObject(RoomSeat::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                val targetSeat = seatsByNum[targetSeatNumber]
                    ?: throw IllegalStateException("Seat unavailable.")
                if (!targetSeat.occupied) {
                    throw IllegalStateException("Seat #$targetSeatNumber is currently empty.")
                }
                if (targetSeat.occupantId == uid) {
                    throw IllegalStateException("You cannot vote on your own seat.")
                }
                if (targetSeat.occupantId == room.ownerId) {
                    throw IllegalStateException("Room Owner cannot be removed by voting.")
                }

                // Enforce strictly 1 active vote per user across all 10 seats in the room
                seatsByNum.forEach { (num, seatObj) ->
                    if (num != targetSeatNumber && seatObj != null && uid in seatObj.voteUids) {
                        val cleaned = seatObj.voteUids.filter { it != uid }
                        tx.update(
                            seatRefs.getValue(num),
                            mapOf(
                                "voteUids" to cleaned,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }

                val existingVotes = targetSeat.voteUids.filter { it.isNotBlank() }.distinct()
                if (uid in existingVotes) {
                    val remainingVotes = existingVotes.filter { it != uid }
                    tx.update(
                        targetSeatRef,
                        mapOf(
                            "voteUids" to remainingVotes,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    SeatVoteOutcome(
                        addedVote = false,
                        removedFromSeat = false,
                        voteCount = remainingVotes.size,
                        targetName = targetSeat.occupantName,
                        seatNumber = targetSeatNumber
                    )
                } else {
                    val nextVotes = (existingVotes + uid).distinct()
                    if (nextVotes.size >= RoomSeat.AUTO_UNSEAT_VOTE_THRESHOLD) {
                        // 5 unique votes reached -> remove from seat & room with a 10-minute temporary ban
                        val nowMs = System.currentTimeMillis()
                        val banUntilMs = nowMs + RoomSeat.VOTE_TEMP_BAN_DURATION_MS
                        val targetUid = targetSeat.occupantId
                        votedOutUid = targetUid
                        val targetCleanName = targetSeat.occupantName.ifBlank { "User" }.take(50)
                        val occupiedCount = seatsByNum.values.count { it?.occupied == true }
                        val elapsedSec = if (targetSeat.seatedAtEpochMs > 0L) {
                            ((nowMs - targetSeat.seatedAtEpochMs) / 1000L).coerceIn(1L, 86400L)
                        } else 0L
                        tx.update(
                            targetSeatRef,
                            mapOf(
                                "occupantId" to "",
                                "occupantName" to "",
                                "occupantLevel" to 0L,
                                "occupantPremium" to false,
                                "occupantLocked" to false,
                                "micPermission" to "allowed",
                                "seatedAtEpochMs" to 0L,
                                "voteUids" to emptyList<String>(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        val nextMembers = room.memberUids.filter { it != targetUid }
                        val nextTempBans = room.tempBans.filterValues { it > nowMs }.toMutableMap().apply {
                            put(targetUid, banUntilMs)
                        }
                        val nextTempBanNames = room.tempBanNames.filterKeys { it in nextTempBans }.toMutableMap().apply {
                            put(targetUid, targetCleanName)
                        }
                        val roomUpdates = mutableMapOf<String, Any>(
                            "memberUids" to nextMembers,
                            "memberCount" to nextMembers.size.toLong(),
                            "speakerCount" to (occupiedCount - 1).coerceAtLeast(0).toLong(),
                            "tempBans" to nextTempBans,
                            "tempBanNames" to nextTempBanNames,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                        if (elapsedSec > 0L) {
                            roomUpdates["totalSeatDurationSeconds"] = (room.totalSeatDurationSeconds + elapsedSec).coerceAtMost(100_000_000L)
                            roomUpdates["completedSeatSessions"] = (room.completedSeatSessions + 1L).coerceAtMost(1_000_000L)
                        }
                        tx.update(roomRef, roomUpdates)
                        SeatVoteOutcome(
                            addedVote = true,
                            removedFromSeat = true,
                            voteCount = 0,
                            targetName = targetCleanName,
                            seatNumber = targetSeatNumber
                        )
                    } else {
                        tx.update(
                            targetSeatRef,
                            mapOf(
                                "voteUids" to nextVotes,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        SeatVoteOutcome(
                            addedVote = true,
                            removedFromSeat = false,
                            voteCount = nextVotes.size,
                            targetName = targetSeat.occupantName,
                            seatNumber = targetSeatNumber
                        )
                    }
                }
            }.await()
            if (outcome.removedFromSeat && votedOutUid.isNotBlank()) {
                try {
                    roomRef.collection("messages").document().set(
                        mapOf(
                            "roomId" to roomId,
                            "senderId" to uid,
                            "senderName" to "Room Vote",
                            "senderLevel" to 1L,
                            "senderRole" to "listener",
                            "messageType" to "system",
                            "content" to "${outcome.targetName} was removed for 10 min by room vote (5/5).".take(300),
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } catch (_: Exception) {
                }
            }
            Result.success(outcome)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, targetSeatRef.path)
            Result.failure(e)
        }
    }

    /**
     * Allows the Room Owner (or Safety Admin) to lift a 10-minute temporary vote ban early.
     */
    suspend fun removeTempBan(
        room: VoiceRoom,
        targetUserId: String,
        isSafetyAdmin: Boolean = false
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (room.ownerId != uid && !isSafetyAdmin) {
            return Result.failure(IllegalStateException("Only the Room Owner can remove temporary bans."))
        }
        val roomRef = db.collection("rooms").document(room.id)
        return try {
            val nowMs = System.currentTimeMillis()
            val nextBans = room.tempBans.filter { (k, exp) -> k != targetUserId && exp > nowMs }
            val nextNames = room.tempBanNames.filterKeys { it in nextBans }
            roomRef.update(
                mapOf(
                    "tempBans" to nextBans,
                    "tempBanNames" to nextNames,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, roomRef.path)
            Result.failure(e)
        }
    }

    /**
     * Vote-to-Admin system:
     * - Users inside a room can vote for another present user (not owner or existing permanent admin)
     *   to become a temporary Room Admin.
     * - Reaching 7 unique votes promotes the target to Room Admin for 30 minutes.
     * - After those 30 minutes expire, that user cannot be voted as admin again in the same room
     *   for 1 hour. Attempting to vote during the active 30m window or 1-hour cooldown posts a clear
     *   system error message inside the room chat.
     */
    suspend fun voteForTempRoomAdmin(
        roomId: String,
        targetUserId: String,
        targetName: String,
        voterLevel: Long = 1L
    ): Result<AdminVoteOutcome> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (targetUserId.isBlank() || targetUserId == uid) {
            return Result.failure(IllegalStateException("You cannot vote for yourself to become admin."))
        }
        val cleanTargetName = targetName.trim().ifBlank { "User" }.take(50)
        val roomRef = db.collection("rooms").document(roomId)
        return try {
            var chatSystemMessage: String? = null
            val outcome = db.runTransaction { tx ->
                val snap = tx.get(roomRef)
                val room = snap.toObject(VoiceRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: throw IllegalStateException("Room unavailable.")
                if (room.status == "closed" || room.status == "suspended") {
                    throw IllegalStateException("Room is no longer active.")
                }
                if (uid in room.bannedUids || room.isTempBanned(uid)) {
                    throw IllegalStateException("You cannot vote in this room.")
                }
                if (targetUserId == room.ownerId) {
                    throw IllegalStateException("The Room Owner already has full room control.")
                }
                if (targetUserId in room.adminUids) {
                    throw IllegalStateException("$cleanTargetName is already a permanent Room Admin.")
                }

                val nowMs = System.currentTimeMillis()
                // Guard: if target is currently a voted admin (30m) OR within the 1-hour cooldown after 30m expires
                if (room.isActiveTempAdmin(targetUserId, nowMs) || room.isInTempAdminCooldown(targetUserId, nowMs)) {
                    val cooldownMsg =
                        "Cannot vote up to 1 hour for $cleanTargetName who is already an admin of this room with voting in the last 30 min."
                    chatSystemMessage = cooldownMsg
                    return@runTransaction AdminVoteOutcome(
                        addedVote = false,
                        promotedToTempAdmin = false,
                        blockedByCooldown = true,
                        voteCount = 0,
                        targetName = cleanTargetName,
                        message = cooldownMsg
                    )
                }

                // Prune expired temp admins & expired cooldowns
                val nextTempAdmins = room.tempAdmins.filterValues { it > nowMs }.toMutableMap()
                val nextCooldowns = room.tempAdminCooldowns.filterValues { it > nowMs }.toMutableMap()
                val nextVoteMap = room.adminVoteMap
                    .mapValues { (_, list) -> list.filter { it.isNotBlank() }.distinct() }
                    .filterValues { it.isNotEmpty() }
                    .toMutableMap()

                val currentVotes = nextVoteMap[targetUserId].orEmpty()
                if (uid in currentVotes) {
                    val remaining = currentVotes.filter { it != uid }
                    if (remaining.isEmpty()) nextVoteMap.remove(targetUserId) else nextVoteMap[targetUserId] = remaining
                    tx.update(
                        roomRef,
                        mapOf(
                            "adminVoteMap" to nextVoteMap,
                            "tempAdmins" to nextTempAdmins,
                            "tempAdminCooldowns" to nextCooldowns,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    AdminVoteOutcome(
                        addedVote = false,
                        promotedToTempAdmin = false,
                        voteCount = remaining.size,
                        targetName = cleanTargetName,
                        message = "Admin vote withdrawn for $cleanTargetName (${remaining.size}/${VoiceRoom.VOTE_ADMIN_THRESHOLD})."
                    )
                } else {
                    val updatedVotes = (currentVotes + uid).distinct()
                    if (updatedVotes.size >= VoiceRoom.VOTE_ADMIN_THRESHOLD) {
                        nextVoteMap.remove(targetUserId)
                        val adminExpiresAt = nowMs + VoiceRoom.VOTE_ADMIN_DURATION_MS
                        val cooldownExpiresAt = adminExpiresAt + VoiceRoom.VOTE_ADMIN_COOLDOWN_MS
                        nextTempAdmins[targetUserId] = adminExpiresAt
                        nextCooldowns[targetUserId] = cooldownExpiresAt
                        tx.update(
                            roomRef,
                            mapOf(
                                "adminVoteMap" to nextVoteMap,
                                "tempAdmins" to nextTempAdmins,
                                "tempAdminCooldowns" to nextCooldowns,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        val promoMsg = "$cleanTargetName received 7/7 votes and is now a Room Admin for 30 minutes!"
                        chatSystemMessage = promoMsg
                        AdminVoteOutcome(
                            addedVote = true,
                            promotedToTempAdmin = true,
                            voteCount = VoiceRoom.VOTE_ADMIN_THRESHOLD,
                            targetName = cleanTargetName,
                            message = promoMsg
                        )
                    } else {
                        nextVoteMap[targetUserId] = updatedVotes
                        tx.update(
                            roomRef,
                            mapOf(
                                "adminVoteMap" to nextVoteMap,
                                "tempAdmins" to nextTempAdmins,
                                "tempAdminCooldowns" to nextCooldowns,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        AdminVoteOutcome(
                            addedVote = true,
                            promotedToTempAdmin = false,
                            voteCount = updatedVotes.size,
                            targetName = cleanTargetName,
                            message = "Voted $cleanTargetName for Admin (${updatedVotes.size}/${VoiceRoom.VOTE_ADMIN_THRESHOLD})."
                        )
                    }
                }
            }.await()

            chatSystemMessage?.let { sysText ->
                runCatching {
                    roomRef.collection("messages").document().set(
                        mapOf(
                            "roomId" to roomId,
                            "senderId" to uid,
                            "senderName" to "Admin Vote",
                            "senderLevel" to voterLevel.coerceIn(1L, 200L),
                            "senderRole" to "listener",
                            "messageType" to "system",
                            "content" to sysText.take(300),
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(outcome)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, roomRef.path)
            Result.failure(e)
        }
    }

    /**
     * Allows Room Owner or Room Admin to offer a speaker seat to any present user in the room.
     */
    suspend fun offerSeatToUser(
        room: VoiceRoom,
        targetUserId: String,
        targetName: String,
        offeredByName: String,
        seatNumber: Int,
        isSafetyAdmin: Boolean = false
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val canOffer = isSafetyAdmin || room.ownerId == uid || room.isEffectiveRoomAdmin(uid)
        if (!canOffer) {
            return Result.failure(IllegalStateException("Only Room Owner or Admins can offer seats."))
        }
        if (targetUserId.isBlank() || targetUserId == uid) {
            return Result.failure(IllegalArgumentException("Select another user in the room."))
        }
        val offerRef = db.collection("rooms").document(room.id)
            .collection("seat_offers").document(targetUserId)
        val cleanTarget = targetName.ifBlank { "Listener" }.take(50)
        val cleanOfferer = offeredByName.ifBlank { "Host" }.take(50)
        val boundedSeat = seatNumber.coerceIn(1, 10).toLong()
        return try {
            offerRef.set(
                mapOf(
                    "roomId" to room.id,
                    "targetUserId" to targetUserId,
                    "targetName" to cleanTarget,
                    "offeredByUid" to uid,
                    "offeredByName" to cleanOfferer,
                    "seatNumber" to boundedSeat,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            try {
                db.collection("users").document(targetUserId).collection("notifications").document().set(
                    mapOf(
                        "userId" to targetUserId,
                        "type" to "seat_offer",
                        "title" to "Seat #$boundedSeat Offered".take(80),
                        "body" to "$cleanOfferer invited you to take Seat #$boundedSeat in ${room.title}.".take(240),
                        "actorId" to uid,
                        "actorName" to cleanOfferer,
                        "roomId" to room.id.take(128),
                        "read" to false,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } catch (_: Exception) {
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, offerRef.path)
            Result.failure(e)
        }
    }

    fun observeMySeatOffer(roomId: String, uid: String): Flow<RoomSeatOffer?> = flow {
        val path = "rooms/$roomId/seat_offers/$uid"
        emitAll(
            db.collection("rooms").document(roomId)
                .collection("seat_offers").document(uid)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(RoomSeatOffer::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(firestoreError ?: error, OperationType.GET, path)
                    }
                    emit(null)
                }
        )
    }

    suspend fun clearSeatOffer(roomId: String, targetUserId: String): Result<Unit> {
        if (roomId.isBlank() || targetUserId.isBlank()) return Result.success(Unit)
        val offerRef = db.collection("rooms").document(roomId)
            .collection("seat_offers").document(targetUserId)
        return try {
            offerRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // --- ROOM TYPING INDICATORS ---
    suspend fun setRoomTyping(roomId: String, displayName: String, typing: Boolean) {
        val uid = auth.currentUser?.uid ?: return
        if (roomId.isBlank()) return
        val typingRef = db.collection("rooms").document(roomId)
            .collection("typing").document(uid)
        try {
            if (!typing) {
                typingRef.delete().await()
            } else {
                typingRef.set(
                    mapOf(
                        "userId" to uid,
                        "displayName" to displayName.trim().ifBlank { "User" }.take(50),
                        "typing" to true,
                        "updatedAtEpochMs" to System.currentTimeMillis(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        } catch (_: Exception) {
        }
    }

    fun observeRoomTyping(roomId: String): Flow<List<TypingStatus>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("rooms").document(roomId)
                .collection("typing")
                .snapshots()
                .map { snap ->
                    val now = System.currentTimeMillis()
                    snap.toObjects(TypingStatus::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { it.userId != uid && it.isActivelyTyping(now) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    emit(emptyList())
                }
        )
    }

    /**
     * Strict room removal policy:
     * - Room Owners and Room Admins may remove/mute users from SEATS only — NEVER from the room.
     * - Only BIG BOSS Safety Admin can remove/ban a user from the entire room.
     */
    suspend fun removeMemberFromRoom(
        room: VoiceRoom,
        targetUserId: String,
        targetIsPremium: Boolean,
        actorIsSafetyAdmin: Boolean,
        reason: String = "Moderator removal"
    ): Result<Unit> {
        val actorUid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (!actorIsSafetyAdmin) {
            return Result.failure(
                IllegalStateException("Room Owners and Admins can mute or remove users from seats only, not from the room.")
            )
        }
        val roomRef = db.collection("rooms").document(room.id)
        return try {
            val seatsSnap = roomRef.collection("seats").whereEqualTo("roomId", room.id).get().await()
            val targetSeat = seatsSnap.documents.firstOrNull { it.getString("occupantId") == targetUserId }
            val nextMembers = room.memberUids.filter { it != targetUserId }
            val batch = db.batch()
            var seatElapsedSec = 0L
            if (targetSeat != null) {
                val seatedAt = targetSeat.getLong("seatedAtEpochMs") ?: 0L
                if (seatedAt > 0L) {
                    seatElapsedSec = ((System.currentTimeMillis() - seatedAt) / 1000L).coerceIn(1L, 86400L)
                }
                batch.update(
                    targetSeat.reference,
                    mapOf(
                        "occupantId" to "",
                        "occupantName" to "",
                        "occupantLevel" to 0L,
                        "occupantPremium" to false,
                        "occupantLocked" to false,
                        "micPermission" to "allowed",
                        "seatedAtEpochMs" to 0L,
                        "voteUids" to emptyList<String>(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            val nextBanned = (room.bannedUids + targetUserId).distinct().take(100)
            val roomUpdates = mutableMapOf<String, Any>(
                "memberUids" to nextMembers,
                "bannedUids" to nextBanned,
                "memberCount" to nextMembers.size.toLong(),
                "speakerCount" to if (targetSeat != null) (room.speakerCount - 1L).coerceAtLeast(0L) else room.speakerCount,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (seatElapsedSec > 0L) {
                roomUpdates["totalSeatDurationSeconds"] = (room.totalSeatDurationSeconds + seatElapsedSec).coerceAtMost(100_000_000L)
                roomUpdates["completedSeatSessions"] = (room.completedSeatSessions + 1L).coerceAtMost(1_000_000L)
            }
            batch.update(roomRef, roomUpdates)
            val logRef = db.collection("audit_logs").document()
            batch.set(
                logRef,
                mapOf(
                    "actorId" to actorUid,
                    "actorEmail" to (auth.currentUser?.email ?: "safety_admin"),
                    "targetId" to targetUserId,
                    "roomId" to room.id,
                    "action" to "remove_member_override",
                    "reason" to reason.take(200),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, roomRef.path)
            Result.failure(e)
        }
    }

    suspend fun toggleRoomLock(room: VoiceRoom): Result<Unit> {
        val nextMode = if (room.effectiveLockMode == VoiceRoom.LOCK_MODE_OPEN) {
            VoiceRoom.LOCK_MODE_ADMINS_MEMBERS
        } else {
            VoiceRoom.LOCK_MODE_OPEN
        }
        return setRoomLockMode(room, nextMode, isSafetyAdmin = false)
    }

    suspend fun setRoomLockMode(
        room: VoiceRoom,
        lockMode: String,
        isSafetyAdmin: Boolean = false
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (room.ownerId != uid && !isSafetyAdmin) {
            return Result.failure(IllegalStateException("Only the Room Owner can change room lock policies."))
        }
        val cleanMode = when (lockMode) {
            VoiceRoom.LOCK_MODE_FULL -> VoiceRoom.LOCK_MODE_FULL
            VoiceRoom.LOCK_MODE_ADMINS_MEMBERS -> VoiceRoom.LOCK_MODE_ADMINS_MEMBERS
            else -> VoiceRoom.LOCK_MODE_OPEN
        }
        // Global policy: Room Lock is disabled by default for all Room Owners unless enabled by BIG BOSS Super Admin.
        if (!isSafetyAdmin && cleanMode != VoiceRoom.LOCK_MODE_OPEN) {
            val settingsSnap = try {
                db.collection("platform_settings").document("runtime").get().await()
            } catch (_: Exception) {
                null
            }
            val lockEnabledForOwners = settingsSnap?.getBoolean("roomLockEnabledForOwners") == true
            if (!lockEnabledForOwners) {
                return Result.failure(
                    IllegalStateException("Room Lock is currently disabled by Platform Super Admin.")
                )
            }
        }
        val nextStatus = if (cleanMode == VoiceRoom.LOCK_MODE_OPEN) "active" else "locked"
        val roomRef = db.collection("rooms").document(room.id)
        return try {
            roomRef.update(
                mapOf(
                    "status" to nextStatus,
                    "roomLockMode" to cleanMode,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, roomRef.path)
            Result.failure(e)
        }
    }

    fun observeRoomPresence(roomId: String): Flow<List<RoomPresence>> = flow {
        val uid = requireUserId()
        val path = "rooms/$roomId/presence"
        emitAll(
            db.collection("rooms")
                .document(roomId)
                .collection("presence")
                .snapshots()
                .map { snap ->
                    snap.toObjects(RoomPresence::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                    }
                    emit(emptyList())
                }
        )
    }

    suspend fun pingRoomPresence(roomId: String, displayName: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val ref = db.collection("rooms").document(roomId).collection("presence").document(uid)
        return try {
            ref.set(
                mapOf(
                    "roomId" to roomId,
                    "userId" to uid,
                    "displayName" to displayName.trim().take(50),
                    "lastActiveEpochMs" to System.currentTimeMillis(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun clearRoomPresence(roomId: String, targetUserId: String? = null): Result<Unit> {
        val uid = targetUserId?.takeIf { it.isNotBlank() }
            ?: auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Not signed in"))
        val ref = db.collection("rooms").document(roomId).collection("presence").document(uid)
        return try {
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateRoomSettings(
        room: VoiceRoom,
        title: String,
        description: String,
        visibility: String,
        backgroundThemeId: String? = null,
        youtubeEnabled: Boolean? = null,
        autoWipeChatMinutes: Long? = null,
        isSafetyAdmin: Boolean = false
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (room.ownerId != uid && !isSafetyAdmin) {
            return Result.failure(IllegalStateException("Only the Room Owner can edit room settings."))
        }
        val cleanTitle = title.trim().take(80)
        if (cleanTitle.length < 3) {
            return Result.failure(IllegalArgumentException("Room title must be at least 3 characters."))
        }
        val cleanDesc = description.trim().take(300)
        val moderationCheck = HindiProfanityFilter.checkRoomMetadata(cleanTitle, cleanDesc)
        if (moderationCheck.isBlocked) {
            return Result.failure(IllegalArgumentException(moderationCheck.message))
        }
        val cleanVisibility = if (visibility == "private") "private" else "public"
        val roomRef = db.collection("rooms").document(room.id)
        val payload = mutableMapOf<String, Any>(
            "title" to cleanTitle,
            "description" to cleanDesc,
            "visibility" to cleanVisibility,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (!backgroundThemeId.isNullOrBlank()) {
            payload["backgroundThemeId"] = backgroundThemeId.trim().take(40)
        }
        if (autoWipeChatMinutes != null) {
            val allowedAutoWipe = if (autoWipeChatMinutes in setOf(0L, 5L, 15L, 60L)) autoWipeChatMinutes else 0L
            payload["autoWipeChatMinutes"] = allowedAutoWipe
        }
        if (youtubeEnabled != null) {
            payload["youtubeEnabled"] = youtubeEnabled
            if (!youtubeEnabled) {
                payload["youtubeVideoId"] = ""
                payload["youtubeVideoTitle"] = ""
                payload["youtubeChannelTitle"] = ""
                payload["youtubeThumbnailUrl"] = ""
                payload["youtubePlaying"] = false
                payload["youtubePositionSeconds"] = 0L
                payload["youtubeUpdatedAtEpochMs"] = 0L
                payload["youtubeStartedBy"] = ""
            }
        }
        return try {
            roomRef.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, roomRef.path)
            Result.failure(e)
        }
    }

    suspend fun setRoomYouTubeEnabled(
        room: VoiceRoom,
        enabled: Boolean,
        isSafetyAdmin: Boolean = false
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (room.ownerId != uid && !isSafetyAdmin) {
            return Result.failure(IllegalStateException("Only the Room Owner can enable or disable YouTube playback."))
        }
        val roomRef = db.collection("rooms").document(room.id)
        val payload = mutableMapOf<String, Any>(
            "youtubeEnabled" to enabled,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (!enabled) {
            payload["youtubeVideoId"] = ""
            payload["youtubeVideoTitle"] = ""
            payload["youtubeChannelTitle"] = ""
            payload["youtubeThumbnailUrl"] = ""
            payload["youtubePlaying"] = false
            payload["youtubePositionSeconds"] = 0L
            payload["youtubeUpdatedAtEpochMs"] = 0L
            payload["youtubeStartedBy"] = ""
        }
        return try {
            roomRef.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, roomRef.path)
            Result.failure(e)
        }
    }

    suspend fun setRoomYouTubeVideo(
        room: VoiceRoom,
        videoId: String,
        title: String,
        channelTitle: String,
        thumbnailUrl: String,
        startedBy: String,
        isSeatedOnSeatOne: Boolean = false,
        isSafetyAdmin: Boolean = false
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (!canUserControlYouTubePlayback(room, uid, isSeatedOnSeatOne, isSafetyAdmin)) {
            return Result.failure(
                IllegalStateException("Only the Room Owner or Admin seated on Seat #1 can play or change YouTube songs.")
            )
        }
        if (!room.youtubeEnabled) {
            return Result.failure(IllegalStateException("Enable YouTube playback in Room Settings first."))
        }
        val cleanId = videoId.trim()
        if (!com.example.data.youtube.YouTubeRoomService.isValidVideoId(cleanId)) {
            return Result.failure(IllegalArgumentException("Invalid YouTube video ID."))
        }
        val cleanThumb = thumbnailUrl.trim()
            .takeIf { it.startsWith("https://") && it.length <= 300 }
            ?: com.example.data.youtube.YouTubeRoomService.thumbnailUrlFor(cleanId)
        val roomRef = db.collection("rooms").document(room.id)
        val payload = mapOf(
            "youtubeVideoId" to cleanId,
            "youtubeVideoTitle" to title.trim().ifBlank { "YouTube Video" }.take(160),
            "youtubeChannelTitle" to channelTitle.trim().ifBlank { "YouTube" }.take(80),
            "youtubeThumbnailUrl" to cleanThumb,
            "youtubePlaying" to true,
            "youtubePositionSeconds" to 0L,
            "youtubeUpdatedAtEpochMs" to System.currentTimeMillis(),
            "youtubeStartedBy" to startedBy.trim().ifBlank { "Seat #1 Host" }.take(60),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        return try {
            roomRef.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, roomRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateRoomYouTubePlayback(
        room: VoiceRoom,
        playing: Boolean,
        positionSeconds: Long,
        isSeatedOnSeatOne: Boolean = false,
        isSafetyAdmin: Boolean = false
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (!canUserControlYouTubePlayback(room, uid, isSeatedOnSeatOne, isSafetyAdmin)) {
            return Result.failure(
                IllegalStateException("Only the Room Owner or Admin seated on Seat #1 can pause or resume YouTube songs.")
            )
        }
        if (!room.youtubeEnabled || room.youtubeVideoId.isBlank()) {
            return Result.failure(IllegalStateException("No YouTube video is currently loaded."))
        }
        val safePosition = positionSeconds.coerceIn(0L, 86_400L)
        val roomRef = db.collection("rooms").document(room.id)
        val payload = mapOf(
            "youtubePlaying" to playing,
            "youtubePositionSeconds" to safePosition,
            "youtubeUpdatedAtEpochMs" to System.currentTimeMillis(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        return try {
            roomRef.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, roomRef.path)
            Result.failure(e)
        }
    }

    suspend fun clearRoomYouTubeVideo(
        room: VoiceRoom,
        isSeatedOnSeatOne: Boolean = false,
        isSafetyAdmin: Boolean = false
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (!canUserControlYouTubePlayback(room, uid, isSeatedOnSeatOne, isSafetyAdmin)) {
            return Result.failure(
                IllegalStateException("Only the Room Owner or Admin seated on Seat #1 can stop YouTube playback.")
            )
        }
        val roomRef = db.collection("rooms").document(room.id)
        val payload = mapOf(
            "youtubeVideoId" to "",
            "youtubeVideoTitle" to "",
            "youtubeChannelTitle" to "",
            "youtubeThumbnailUrl" to "",
            "youtubePlaying" to false,
            "youtubePositionSeconds" to 0L,
            "youtubeUpdatedAtEpochMs" to 0L,
            "youtubeStartedBy" to "",
            "updatedAt" to FieldValue.serverTimestamp()
        )
        return try {
            roomRef.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, roomRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateRoomBackgroundTheme(
        room: VoiceRoom,
        themeId: String,
        isSafetyAdmin: Boolean = false
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (room.ownerId != uid && !isSafetyAdmin) {
            return Result.failure(IllegalStateException("Only the Room Owner or BIG BOSS can change the room theme."))
        }
        val cleanTheme = themeId.trim().ifBlank { "midnight_obsidian" }.take(40)
        val roomRef = db.collection("rooms").document(room.id)
        return try {
            roomRef.update(
                mapOf(
                    "backgroundThemeId" to cleanTheme,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, roomRef.path)
            Result.failure(e)
        }
    }

    suspend fun toggleRoomAdmin(
        room: VoiceRoom,
        ownerLevel: Long,
        targetUserId: String,
        isSafetyAdmin: Boolean = false,
        hasAllNormalUserFeatures: Boolean = false
    ): Result<Boolean> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (room.ownerId != uid && !isSafetyAdmin) {
            return Result.failure(IllegalStateException("Only the Room Owner or BIG BOSS can appoint or revoke Room Admins."))
        }
        if (targetUserId == uid || targetUserId.isBlank()) {
            return Result.failure(IllegalArgumentException("Select another room member."))
        }
        val isCurrentlyAdmin = targetUserId in room.adminUids
        val maxSlots = VdaaProgression.maxAdminSlotsForOwnerLevel(ownerLevel, hasAllNormalUserFeatures)
        if (!isSafetyAdmin && !isCurrentlyAdmin && room.adminUids.size >= maxSlots) {
            return Result.failure(
                IllegalStateException("Room Admin slot limit reached ($maxSlots slots at Level $ownerLevel).")
            )
        }
        val nextAdmins = if (isCurrentlyAdmin) {
            room.adminUids.filter { it != targetUserId }
        } else {
            (room.adminUids + targetUserId).distinct()
        }
        val roomRef = db.collection("rooms").document(room.id)
        return try {
            roomRef.update(
                mapOf(
                    "adminUids" to nextAdmins,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(!isCurrentlyAdmin)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, roomRef.path)
            Result.failure(e)
        }
    }

    /**
     * Room Owner, Room Admins, or BIG BOSS can grant/revoke permanent Room Member status.
     * Approved Room Members can enter the room even while it is LOCKED.
     */
    suspend fun toggleApprovedRoomMember(
        room: VoiceRoom,
        targetUserId: String,
        isSafetyAdmin: Boolean = false
    ): Result<Boolean> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val canManage = isSafetyAdmin || room.ownerId == uid || room.isEffectiveRoomAdmin(uid)
        if (!canManage) {
            return Result.failure(IllegalStateException("Only the Room Owner or Room Admin can manage Room Members."))
        }
        if (targetUserId.isBlank() || targetUserId == room.ownerId) {
            return Result.failure(IllegalArgumentException("Select a room participant other than the owner."))
        }
        val isAlreadyApproved = targetUserId in room.approvedMemberUids
        val nextApproved = if (isAlreadyApproved) {
            room.approvedMemberUids.filter { it != targetUserId }
        } else {
            (room.approvedMemberUids + targetUserId).distinct().take(200)
        }
        val roomRef = db.collection("rooms").document(room.id)
        return try {
            roomRef.update(
                mapOf(
                    "approvedMemberUids" to nextApproved,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(!isAlreadyApproved)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, roomRef.path)
            Result.failure(e)
        }
    }

    suspend fun sendRoomMessage(
        roomId: String,
        sender: UserProfile,
        roleLabel: String,
        messageType: String,
        content: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val cleanContent = content.trim().take(300)
        if (cleanContent.isEmpty()) return Result.failure(IllegalArgumentException("Message cannot be empty."))
        val moderationCheck = HindiProfanityFilter.checkChatMessage(cleanContent)
        if (moderationCheck.isBlocked) {
            return Result.failure(IllegalArgumentException(moderationCheck.message))
        }
        val msgRef = db.collection("rooms").document(roomId).collection("messages").document()
        return try {
            msgRef.set(
                mapOf(
                    "roomId" to roomId,
                    "senderId" to uid,
                    "senderName" to sender.publicPersonaName.take(50),
                    "senderLevel" to sender.level,
                    "senderRole" to roleLabel,
                    "messageType" to messageType,
                    "content" to cleanContent,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            if (messageType != "system") {
                try {
                    val roomRef = db.collection("rooms").document(roomId)
                    db.runTransaction { tx ->
                        val roomSnap = tx.get(roomRef)
                        if (roomSnap.exists()) {
                            val currentMsgs = roomSnap.getLong("totalMessagesSent") ?: 0L
                            tx.update(
                                roomRef,
                                mapOf(
                                    "totalMessagesSent" to (currentMsgs + 1L).coerceAtMost(1_000_000L),
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        }
                    }.await()
                } catch (_: Exception) {
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, msgRef.path)
            Result.failure(e)
        }
    }

    suspend fun sendMentionNotifications(
        room: VoiceRoom,
        sender: UserProfile,
        mentionedUserIds: List<String>,
        messageContent: String
    ) {
        val uid = auth.currentUser?.uid ?: return
        val senderName = sender.publicPersonaName.ifBlank { "Vdaa_User" }.take(50)
        val preview = messageContent.trim().take(150)
        val targets = mentionedUserIds.filter { it.isNotBlank() && it != uid }.distinct().take(5)
        if (targets.isEmpty()) return

        for (targetUid in targets) {
            try {
                db.collection("users").document(targetUid).collection("notifications").document()
                    .set(
                        mapOf(
                            "userId" to targetUid,
                            "type" to "room_mention",
                            "title" to "@Mention in ${room.title.ifBlank { "Voice Room" }}".take(80),
                            "body" to "$senderName: $preview".take(240),
                            "actorId" to uid,
                            "actorName" to senderName,
                            "roomId" to room.id.take(128),
                            "read" to false,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
            } catch (_: Exception) {
            }
        }
    }

    suspend fun sendGiftInRoom(
        roomId: String,
        sender: UserProfile,
        receiverId: String,
        receiverName: String,
        gift: GiftItem,
        senderRole: String = "member",
        isSafetyAdminBypass: Boolean = false
    ): Result<RoomMessage> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val walletRef = db.collection("users").document(uid).collection("private").document("wallet")
        val txRef = db.collection("users").document(uid).collection("wallet_transactions").document()
        val msgRef = db.collection("rooms").document(roomId).collection("messages").document()
        val profileRef = db.collection("profiles").document(uid)
        val giftCost = if (isSafetyAdminBypass) 0L else gift.coins.coerceIn(0L, 100_000L)
        val xpBonusSafe = gift.xpBonus.coerceIn(0L, 25L)
        val senderNameSafe = sender.publicPersonaName.trim().ifBlank { "Vdaa_User" }.take(50)
        val senderRoleSafe = senderRole.trim().ifBlank { "listener" }.take(30)
        val receiverNameSafe = receiverName.trim().ifBlank { "Host" }.take(50)
        val giftNameSafe = gift.name.trim().ifBlank { "Gift" }.take(50)
        val contentText = "${gift.emoji} Sent $giftNameSafe to $receiverNameSafe (+${xpBonusSafe} XP)".take(300)

        return try {
            var awardedLevel = sender.level.coerceIn(1L, 200L)
            db.runTransaction { tx ->
                // Firestore transactions require all reads before writes
                val walletSnap = if (giftCost > 0L) tx.get(walletRef) else null
                val profSnap = tx.get(profileRef)

                if (giftCost > 0L && walletSnap != null) {
                    val balance = (walletSnap.getLong("coinBalance") ?: 0L).coerceAtLeast(0L)
                    val spent = (walletSnap.getLong("totalSpentCoins") ?: 0L).coerceAtLeast(0L)
                    if (!walletSnap.exists() || balance < giftCost) {
                        throw IllegalStateException("Insufficient coins ($balance available, $giftCost needed).")
                    }
                    tx.update(
                        walletRef,
                        mapOf(
                            "coinBalance" to (balance - giftCost).coerceIn(0L, 10_000_000L),
                            "totalSpentCoins" to (spent + giftCost).coerceIn(0L, 10_000_000L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    tx.set(
                        txRef,
                        mapOf(
                            "userId" to uid,
                            "txType" to "gift_sent",
                            "amount" to -giftCost,
                            "description" to "Sent ${gift.emoji} $giftNameSafe to $receiverNameSafe".take(120),
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                if (profSnap.exists()) {
                    val rawExistingXp = profSnap.getLong("totalXp") ?: 0L
                    val rawExistingLevel = profSnap.getLong("level") ?: 1L
                    val currentXp = rawExistingXp.coerceAtLeast(0L)
                    val currentLevel = rawExistingLevel.coerceIn(1L, 200L)
                    val nextXp = (currentXp + xpBonusSafe).coerceAtMost(10_000_000L)
                    val rawComputedLevel = maxOf(currentLevel, VdaaProgression.computeLevelFromTotalXp(nextXp))
                    val nextLevel = minOf(rawComputedLevel, (currentLevel + 10L).coerceAtMost(200L))
                    awardedLevel = nextLevel

                    if (rawExistingLevel in 0L..200L && rawExistingXp in 0L..10_000_000L) {
                        tx.update(
                            profileRef,
                            mapOf(
                                "totalXp" to nextXp,
                                "level" to nextLevel,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }

                tx.set(
                    msgRef,
                    mapOf(
                        "roomId" to roomId,
                        "senderId" to uid,
                        "senderName" to senderNameSafe,
                        "senderLevel" to awardedLevel.coerceIn(1L, 200L),
                        "senderRole" to senderRoleSafe,
                        "messageType" to "gift",
                        "content" to contentText,
                        "giftName" to giftNameSafe,
                        "giftCoins" to giftCost,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            try {
                val roomRef = db.collection("rooms").document(roomId)
                db.runTransaction { tx ->
                    val roomSnap = tx.get(roomRef)
                    if (roomSnap.exists()) {
                        val currentGifts = roomSnap.getLong("totalGiftsReceived") ?: 0L
                        val currentCoins = roomSnap.getLong("totalGiftCoinsReceived") ?: 0L
                        tx.update(
                            roomRef,
                            mapOf(
                                "totalGiftsReceived" to (currentGifts + 1L).coerceAtMost(1_000_000L),
                                "totalGiftCoinsReceived" to (currentCoins + giftCost.coerceIn(0L, 10_000L)).coerceAtMost(100_000_000L),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }.await()
            } catch (_: Exception) {
            }
            if (receiverId.isNotBlank() && receiverId != uid) {
                try {
                    val costLabel = if (giftCost > 0L) "($giftCost coins)" else "(Free Gift)"
                    db.collection("users").document(receiverId).collection("notifications").document()
                        .set(
                            mapOf(
                                "userId" to receiverId,
                                "type" to "gift_received",
                                "title" to "${gift.emoji} Gift Received!".take(80),
                                "body" to "${senderNameSafe.take(30)} sent you $giftNameSafe $costLabel".take(240),
                                "actorId" to uid,
                                "actorName" to senderNameSafe,
                                "read" to false,
                                "createdAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                } catch (_: Exception) {
                }
            }
            Result.success(
                RoomMessage(
                    id = msgRef.id,
                    roomId = roomId,
                    senderId = uid,
                    senderName = senderNameSafe,
                    senderLevel = awardedLevel,
                    senderRole = senderRoleSafe,
                    messageType = "gift",
                    content = contentText,
                    giftName = giftNameSafe,
                    giftCoins = giftCost
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, msgRef.path)
            Result.failure(e)
        }
    }

    // --- SAFETY ADMIN ("BIG BOSS") OPERATIONS ---
    suspend fun safetyMuteAll(roomId: String, reason: String): Result<Unit> {
        val actorUid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val roomRef = db.collection("rooms").document(roomId)
        return try {
            val seats = roomRef.collection("seats").whereEqualTo("roomId", roomId).get().await()
            val batch = db.batch()
            for (doc in seats.documents) {
                if (!doc.getString("occupantId").isNullOrBlank()) {
                    batch.update(
                        doc.reference,
                        mapOf(
                            "micPermission" to "platform_muted",
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }
            val logRef = db.collection("audit_logs").document()
            batch.set(
                logRef,
                mapOf(
                    "actorId" to actorUid,
                    "actorEmail" to (auth.currentUser?.email ?: "safety_admin"),
                    "targetId" to "",
                    "roomId" to roomId,
                    "action" to "mute_all",
                    "reason" to reason.ifBlank { "Safety Admin mute all" }.take(200),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, roomRef.path)
            Result.failure(e)
        }
    }

    suspend fun safetyStartAnnouncement(roomId: String, announcementText: String): Result<Unit> {
        val actorUid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val actorEmail = auth.currentUser?.email ?: "Safety Admin"
        val cleanText = announcementText.trim().take(200)
        if (cleanText.length < 3) return Result.failure(IllegalArgumentException("Enter an announcement message."))
        val roomRef = db.collection("rooms").document(roomId)
        return try {
            val seats = roomRef.collection("seats").whereEqualTo("roomId", roomId).get().await()
            val batch = db.batch()
            batch.update(
                roomRef,
                mapOf(
                    "announcementLocked" to true,
                    "announcementText" to cleanText,
                    "announcementBy" to actorEmail.take(60),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            for (doc in seats.documents) {
                if (!doc.getString("occupantId").isNullOrBlank()) {
                    batch.update(
                        doc.reference,
                        mapOf(
                            "micPermission" to "announcement_locked",
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }
            val msgRef = roomRef.collection("messages").document()
            batch.set(
                msgRef,
                mapOf(
                    "roomId" to roomId,
                    "senderId" to actorUid,
                    "senderName" to "BIG BOSS ADMIN",
                    "senderLevel" to 99L,
                    "senderRole" to "safety_admin",
                    "messageType" to "system",
                    "content" to "📢 ANNOUNCEMENT: $cleanText",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            val logRef = db.collection("audit_logs").document()
            batch.set(
                logRef,
                mapOf(
                    "actorId" to actorUid,
                    "actorEmail" to actorEmail,
                    "targetId" to "",
                    "roomId" to roomId,
                    "action" to "announcement_started",
                    "reason" to cleanText,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, roomRef.path)
            Result.failure(e)
        }
    }

    suspend fun safetyEndAnnouncement(roomId: String): Result<Unit> {
        val actorUid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val actorEmail = auth.currentUser?.email ?: "Safety Admin"
        val roomRef = db.collection("rooms").document(roomId)
        return try {
            val seats = roomRef.collection("seats").whereEqualTo("roomId", roomId).get().await()
            val batch = db.batch()
            batch.update(
                roomRef,
                mapOf(
                    "announcementLocked" to false,
                    "announcementText" to "",
                    "announcementBy" to "",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            for (doc in seats.documents) {
                if (doc.getString("micPermission") == "announcement_locked") {
                    batch.update(
                        doc.reference,
                        mapOf(
                            "micPermission" to "allowed",
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }
            val logRef = db.collection("audit_logs").document()
            batch.set(
                logRef,
                mapOf(
                    "actorId" to actorUid,
                    "actorEmail" to actorEmail,
                    "targetId" to "",
                    "roomId" to roomId,
                    "action" to "announcement_ended",
                    "reason" to "Announcement completed; eligible mics restored",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, roomRef.path)
            Result.failure(e)
        }
    }

    suspend fun closeRoom(roomId: String, isSafetyAdmin: Boolean, reason: String): Result<Unit> {
        val actorUid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val roomRef = db.collection("rooms").document(roomId)
        return try {
            val roomSnap = roomRef.get().await()
            val existingTotalSeatSec = roomSnap.getLong("totalSeatDurationSeconds") ?: 0L
            val existingCompletedSessions = roomSnap.getLong("completedSeatSessions") ?: 0L
            val seatsSnap = roomRef.collection("seats").whereEqualTo("roomId", roomId).get().await()
            val batch = db.batch()
            var addedSeatSec = 0L
            var addedSessions = 0L
            val nowMs = System.currentTimeMillis()
            for (doc in seatsSnap.documents) {
                if (!doc.getString("occupantId").isNullOrBlank()) {
                    val seatedAt = doc.getLong("seatedAtEpochMs") ?: 0L
                    if (seatedAt > 0L) {
                        addedSeatSec += ((nowMs - seatedAt) / 1000L).coerceIn(1L, 86400L)
                        addedSessions += 1L
                    }
                    batch.update(
                        doc.reference,
                        mapOf(
                            "occupantId" to "",
                            "occupantName" to "",
                            "occupantLevel" to 0L,
                            "occupantPremium" to false,
                            "occupantLocked" to false,
                            "micPermission" to "allowed",
                            "seatedAtEpochMs" to 0L,
                            "voteUids" to emptyList<String>(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }
            val closeUpdates = mutableMapOf<String, Any>(
                "status" to "closed",
                "memberUids" to emptyList<String>(),
                "memberCount" to 0L,
                "speakerCount" to 0L,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (addedSessions > 0L) {
                closeUpdates["totalSeatDurationSeconds"] = (existingTotalSeatSec + addedSeatSec).coerceAtMost(100_000_000L)
                closeUpdates["completedSeatSessions"] = (existingCompletedSessions + addedSessions).coerceAtMost(1_000_000L)
            }
            batch.update(roomRef, closeUpdates)
            if (isSafetyAdmin) {
                val logRef = db.collection("audit_logs").document()
                batch.set(
                    logRef,
                    mapOf(
                        "actorId" to actorUid,
                        "actorEmail" to (auth.currentUser?.email ?: "safety_admin"),
                        "targetId" to "",
                        "roomId" to roomId,
                        "action" to "close_room",
                        "reason" to reason.ifBlank { "Closed by Safety Admin" }.take(200),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            val roomOwnerId = roomSnap.getString("ownerId").orEmpty()
            if (roomOwnerId.isNotBlank()) {
                runCatching {
                    val lockRef = db.collection("user_active_rooms").document(roomOwnerId)
                    val lockSnap = lockRef.get().await()
                    if (lockSnap.exists()) {
                        lockRef.update(
                            mapOf(
                                "active" to false,
                                "roomId" to "",
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, roomRef.path)
            Result.failure(e)
        }
    }

    suspend fun safetyGlobalAnnouncement(text: String): Result<Int> {
        requireUserId()
        val clean = text.trim().take(200)
        if (clean.length < 3) return Result.failure(IllegalArgumentException("Enter an announcement message."))
        return try {
            val roomsSnap = db.collection("rooms").get().await()
            val liveRoomIds = roomsSnap.documents
                .filter { it.getString("status") in listOf("active", "locked") }
                .map { it.id }
            var successCount = 0
            for (rid in liveRoomIds) {
                if (safetyStartAnnouncement(rid, clean).isSuccess) {
                    successCount++
                }
            }
            Result.success(successCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "rooms")
            Result.failure(e)
        }
    }

    suspend fun safetyEndAllAnnouncements(): Result<Int> {
        requireUserId()
        return try {
            val roomsSnap = db.collection("rooms").get().await()
            val announcedRoomIds = roomsSnap.documents
                .filter { it.getBoolean("announcementLocked") == true }
                .map { it.id }
            var successCount = 0
            for (rid in announcedRoomIds) {
                if (safetyEndAnnouncement(rid).isSuccess) {
                    successCount++
                }
            }
            Result.success(successCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "rooms")
            Result.failure(e)
        }
    }

    /**
     * Broadcasts the dramatic "Big Boss is coming!" entry sound/voice to every active listener in [roomId].
     */
    suspend fun triggerBigBossArrival(
        roomId: String,
        phrase: String = "Attention everyone! Big Boss is coming!",
        audioUrl: String = ""
    ): Result<Unit> {
        val actorUid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val actorEmail = auth.currentUser?.email ?: "safety_admin"
        val roomRef = db.collection("rooms").document(roomId)
        val cleanPhrase = phrase.trim().ifBlank { "Attention everyone! Big Boss is coming!" }.take(180)
        val cleanAudioUrl = audioUrl.trim().take(500)
        return try {
            val snap = roomRef.get().await()
            val currentNonce = snap.getLong("bigBossArrivalNonce") ?: 0L
            val batch = db.batch()
            batch.update(
                roomRef,
                mapOf(
                    "bigBossArrivalNonce" to (currentNonce + 1L),
                    "bigBossArrivalPhrase" to cleanPhrase,
                    "bigBossArrivalAudioUrl" to cleanAudioUrl,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val msgRef = roomRef.collection("messages").document()
            batch.set(
                msgRef,
                mapOf(
                    "roomId" to roomId,
                    "senderId" to actorUid,
                    "senderName" to "BIG BOSS",
                    "senderLevel" to 99L,
                    "senderRole" to "safety_admin",
                    "messageType" to "system",
                    "content" to "👑 $cleanPhrase".take(300),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            val logRef = db.collection("audit_logs").document()
            batch.set(
                logRef,
                mapOf(
                    "actorId" to actorUid,
                    "actorEmail" to actorEmail.take(120),
                    "targetId" to "",
                    "roomId" to roomId,
                    "action" to "big_boss_arrival_sound",
                    "reason" to cleanPhrase.take(200),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, roomRef.path)
            Result.failure(e)
        }
    }

    /**
     * One-tap BIG BOSS Takeover:
     * Mutes all speakers (`announcement_locked`), locks room announcements, sets `bigBossTakeoverActive = true`,
     * and enables BIG BOSS live mic + optional audio/voice announcement broadcast across the room.
     */
    suspend fun bigBossStartTakeover(
        roomId: String,
        announcementText: String = "BIG BOSS has taken over the room microphone.",
        audioUrl: String = ""
    ): Result<Unit> {
        val actorUid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val actorEmail = auth.currentUser?.email ?: "safety_admin"
        val cleanText = announcementText.trim().ifBlank { "BIG BOSS has taken over the room microphone." }.take(200)
        val cleanAudioUrl = audioUrl.trim().take(500)
        val roomRef = db.collection("rooms").document(roomId)
        return try {
            val seats = roomRef.collection("seats").whereEqualTo("roomId", roomId).get().await()
            val batch = db.batch()
            batch.update(
                roomRef,
                mapOf(
                    "announcementLocked" to true,
                    "announcementText" to cleanText,
                    "announcementBy" to actorEmail.take(60),
                    "bigBossTakeoverActive" to true,
                    "bigBossBroadcastAudioUrl" to cleanAudioUrl,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            for (doc in seats.documents) {
                val occ = doc.getString("occupantId")
                if (!occ.isNullOrBlank() && occ != actorUid) {
                    batch.update(
                        doc.reference,
                        mapOf(
                            "micPermission" to "announcement_locked",
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }
            val msgRef = roomRef.collection("messages").document()
            batch.set(
                msgRef,
                mapOf(
                    "roomId" to roomId,
                    "senderId" to actorUid,
                    "senderName" to "BIG BOSS",
                    "senderLevel" to 99L,
                    "senderRole" to "safety_admin",
                    "messageType" to "system",
                    "content" to "🎙️ BIG BOSS TAKEOVER: $cleanText".take(300),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            val logRef = db.collection("audit_logs").document()
            batch.set(
                logRef,
                mapOf(
                    "actorId" to actorUid,
                    "actorEmail" to actorEmail.take(120),
                    "targetId" to "",
                    "roomId" to roomId,
                    "action" to "big_boss_takeover_started",
                    "reason" to cleanText,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, roomRef.path)
            Result.failure(e)
        }
    }

    suspend fun bigBossEndTakeover(roomId: String): Result<Unit> {
        val actorUid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val actorEmail = auth.currentUser?.email ?: "safety_admin"
        val roomRef = db.collection("rooms").document(roomId)
        return try {
            val seats = roomRef.collection("seats").whereEqualTo("roomId", roomId).get().await()
            val batch = db.batch()
            batch.update(
                roomRef,
                mapOf(
                    "announcementLocked" to false,
                    "announcementText" to "",
                    "announcementBy" to "",
                    "bigBossTakeoverActive" to false,
                    "bigBossBroadcastAudioUrl" to "",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            for (doc in seats.documents) {
                if (doc.getString("micPermission") == "announcement_locked") {
                    batch.update(
                        doc.reference,
                        mapOf(
                            "micPermission" to "allowed",
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }
            val logRef = db.collection("audit_logs").document()
            batch.set(
                logRef,
                mapOf(
                    "actorId" to actorUid,
                    "actorEmail" to actorEmail.take(120),
                    "targetId" to "",
                    "roomId" to roomId,
                    "action" to "big_boss_takeover_ended",
                    "reason" to "BIG BOSS released room takeover; eligible mics restored",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, roomRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateRoomActiveGame(
        roomId: String,
        activeGame: RoomActiveGame?,
        clearDebateVotes: Boolean = false
    ): Result<Unit> {
        auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val roomRef = db.collection("rooms").document(roomId)
        return try {
            val updates = mutableMapOf<String, Any?>(
                "activeGame" to activeGame?.toFirestoreMap(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (clearDebateVotes) {
                updates["debateVotes"] = emptyMap<String, String>()
            }
            roomRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, roomRef.path)
            Result.failure(e)
        }
    }

    suspend fun castDebateVote(
        roomId: String,
        side: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val cleanSide = side.trim().uppercase()
        if (cleanSide != "A" && cleanSide != "B") {
            return Result.failure(IllegalArgumentException("Vote side must be A or B"))
        }
        val roomRef = db.collection("rooms").document(roomId)
        return try {
            db.runTransaction { tx ->
                val snap = tx.get(roomRef)
                val room = snap.toObject(VoiceRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: throw IllegalStateException("Room unavailable.")
                if (room.activeGame?.type != "debate") {
                    throw IllegalStateException("No active debate topic right now.")
                }
                val nextVotes = room.debateVotes.toMutableMap()
                if (nextVotes.size >= 50 && uid !in nextVotes) {
                    throw IllegalStateException("Vote limit reached for this round.")
                }
                nextVotes[uid] = cleanSide
                tx.update(
                    roomRef,
                    mapOf(
                        "debateVotes" to nextVotes,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, roomRef.path)
            Result.failure(e)
        }
    }

    suspend fun endRoomGame(
        roomId: String,
        summaryMessage: String,
        senderName: String,
        senderLevel: Long,
        senderRole: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val roomRef = db.collection("rooms").document(roomId)
        return try {
            val batch = db.batch()
            batch.update(
                roomRef,
                mapOf(
                    "activeGame" to null,
                    "debateVotes" to emptyMap<String, String>(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val cleanSummary = summaryMessage.trim().take(280)
            if (cleanSummary.isNotBlank()) {
                val msgRef = roomRef.collection("messages").document()
                batch.set(
                    msgRef,
                    mapOf(
                        "roomId" to roomId,
                        "senderId" to uid,
                        "senderName" to senderName.ifBlank { "Host" }.take(50),
                        "senderLevel" to senderLevel.coerceIn(1L, 200L),
                        "senderRole" to senderRole.ifBlank { "host" }.take(30),
                        "messageType" to "system",
                        "content" to cleanSummary,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, roomRef.path)
            Result.failure(e)
        }
    }

    // --- COLLABORATIVE YOUTUBE SONG QUEUE ---
    fun observeYouTubeQueue(roomId: String): Flow<List<RoomYouTubeQueueItem>> = flow {
        requireUserId()
        val path = "rooms/$roomId/youtube_queue"
        emitAll(
            db.collection("rooms").document(roomId).collection("youtube_queue")
                .snapshots()
                .map { snap ->
                    val raw = snap.toObjects(
                        RoomYouTubeQueueItem::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                    RoomYouTubeQueueItem.sortQueue(raw)
                }
                .catch { e ->
                    if (e is CancellationException) throw e
                    handleFirestoreError(e, OperationType.LIST, path)
                    emit(emptyList())
                }
        )
    }

    suspend fun requestYouTubeSong(
        roomId: String,
        videoId: String,
        title: String,
        channelTitle: String,
        thumbnailUrl: String,
        requesterName: String,
        autoApprove: Boolean = false
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val cleanId = videoId.trim()
        if (cleanId.length != 11) {
            return Result.failure(IllegalArgumentException("Invalid YouTube video ID."))
        }
        val queueCol = db.collection("rooms").document(roomId).collection("youtube_queue")
        return try {
            val existing = queueCol.whereEqualTo("videoId", cleanId).get().await()
                .documents.firstOrNull { it.getString("status") != RoomYouTubeQueueItem.STATUS_PLAYED }
            if (existing != null) {
                // Already queued — upvote it for this user instead of creating duplicates
                queueCol.document(existing.id).update(
                    "upvoteUids", FieldValue.arrayUnion(uid)
                ).await()
                return Result.success(Unit)
            }
            val docRef = queueCol.document()
            docRef.set(
                mapOf(
                    "roomId" to roomId,
                    "videoId" to cleanId,
                    "title" to title.trim().ifBlank { "YouTube Video" }.take(140),
                    "channelTitle" to channelTitle.trim().ifBlank { "YouTube" }.take(80),
                    "thumbnailUrl" to thumbnailUrl.trim().take(400),
                    "requestedByUid" to uid,
                    "requestedByName" to requesterName.trim().ifBlank { "Listener" }.take(50),
                    "upvoteUids" to listOf(uid),
                    "status" to if (autoApprove) RoomYouTubeQueueItem.STATUS_APPROVED else RoomYouTubeQueueItem.STATUS_PENDING,
                    "createdAtEpochMs" to System.currentTimeMillis(),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, queueCol.path)
            Result.failure(e)
        }
    }

    suspend fun toggleYouTubeQueueUpvote(roomId: String, itemId: String): Result<Boolean> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docRef = db.collection("rooms").document(roomId).collection("youtube_queue").document(itemId)
        return try {
            val upvoted = db.runTransaction { tx ->
                val snap = tx.get(docRef)
                val current = (snap.get("upvoteUids") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
                val already = uid in current
                val updated = if (already) current.filterNot { it == uid } else (current + uid).distinct()
                tx.update(docRef, "upvoteUids", updated)
                !already
            }.await()
            Result.success(upvoted)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateYouTubeQueueStatus(roomId: String, itemId: String, status: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (uid.isBlank() || status !in setOf(RoomYouTubeQueueItem.STATUS_PENDING, RoomYouTubeQueueItem.STATUS_APPROVED, RoomYouTubeQueueItem.STATUS_PLAYED)) {
            return Result.failure(IllegalArgumentException("Invalid queue status."))
        }
        val docRef = db.collection("rooms").document(roomId).collection("youtube_queue").document(itemId)
        return try {
            docRef.update("status", status).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun removeYouTubeQueueItem(roomId: String, itemId: String): Result<Unit> {
        auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docRef = db.collection("rooms").document(roomId).collection("youtube_queue").document(itemId)
        return try {
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    // --- RAISE-HAND SEAT WAITLIST ---
    fun observeHandRaises(roomId: String): Flow<List<RoomHandRaise>> = flow {
        requireUserId()
        val path = "rooms/$roomId/hand_raises"
        emitAll(
            db.collection("rooms").document(roomId).collection("hand_raises")
                .snapshots()
                .map { snap ->
                    val raw = snap.toObjects(
                        RoomHandRaise::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                    RoomHandRaise.sortWaitlist(raw)
                }
                .catch { e ->
                    if (e is CancellationException) throw e
                    handleFirestoreError(e, OperationType.LIST, path)
                    emit(emptyList())
                }
        )
    }

    suspend fun raiseHand(roomId: String, displayName: String, level: Long): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docRef = db.collection("rooms").document(roomId).collection("hand_raises").document(uid)
        return try {
            docRef.set(
                mapOf(
                    "roomId" to roomId,
                    "userId" to uid,
                    "displayName" to displayName.trim().ifBlank { "Listener" }.take(50),
                    "level" to level.coerceIn(1L, 200L),
                    "createdAtEpochMs" to System.currentTimeMillis(),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun lowerHand(roomId: String, targetUid: String? = null): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val resolvedUid = targetUid?.takeIf { it.isNotBlank() } ?: uid
        val docRef = db.collection("rooms").document(roomId).collection("hand_raises").document(resolvedUid)
        return try {
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // --- ROOM-LEVEL CASCADING VOICE PROVIDER LOCK ---
    suspend fun updateRoomVoiceProvider(
        roomId: String,
        nextProvider: String,
        expectedEpoch: Long,
        channelId: String = ""
    ): Result<Long> {
        auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val cleanProvider = nextProvider.trim().uppercase()
        if (cleanProvider !in setOf("LIVEKIT", "AGORA", "JITSI")) {
            return Result.failure(IllegalArgumentException("Unsupported voice provider: $nextProvider"))
        }
        val roomRef = db.collection("rooms").document(roomId)
        return try {
            val newEpoch = db.runTransaction { tx ->
                val snap = tx.get(roomRef)
                val currentEpoch = snap.getLong("voiceProviderEpoch") ?: 0L
                val currentProvider = snap.getString("voiceProvider") ?: "JITSI"
                if (currentEpoch > expectedEpoch) {
                    return@runTransaction currentEpoch
                }
                val bumpedEpoch = if (currentProvider == cleanProvider && currentEpoch > 0L) {
                    currentEpoch
                } else {
                    currentEpoch + 1L
                }
                val updateMap = mutableMapOf<String, Any>(
                    "voiceProvider" to cleanProvider,
                    "voiceProviderEpoch" to bumpedEpoch,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (channelId.isNotBlank()) {
                    updateMap["voiceChannelId"] = channelId.trim().take(120)
                }
                tx.update(roomRef, updateMap)
                bumpedEpoch
            }.await()
            Result.success(newEpoch)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, roomRef.path)
            Result.failure(e)
        }
    }

    // --- VELVET SOFA LOUNGE & COUPLE SANCTUARY ---
    suspend fun createOrOpenVelvetLoungeRoom(
        owner: UserProfile,
        isSafetyAdminBypass: Boolean = false,
        deviceIdHash: String = ""
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val banReason = checkServerRoomBanReason(
            uid = uid,
            owner = owner,
            deviceIdHash = deviceIdHash,
            isBypass = isSafetyAdminBypass
        )
        if (banReason != null) {
            return Result.failure(RoomAccountBannedException(banReason))
        }
        return try {
            val publicRooms = db.collection("rooms")
                .whereEqualTo("visibility", "public")
                .get()
                .await()
                .toObjects(VoiceRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            val existingLounge = publicRooms.firstOrNull {
                (it.status == "active" || it.status == "locked") &&
                    (it.roomExperienceType == VoiceRoom.EXPERIENCE_VELVET_LOUNGE ||
                        it.title.contains("Velvet Sofa Lounge", ignoreCase = true))
            }
            if (existingLounge != null) {
                return Result.success(existingLounge.id)
            }
            if (!isSafetyAdminBypass) {
                val lockCheck = ensureNoActiveRoomLockAndClearStale(
                    uid = uid,
                    blockIfOwningActiveRoom = true,
                    activeRoomConflictMessage = "No Velvet Sofa Lounge is live yet. Close your active room first or wait for a host."
                )
                if (lockCheck.isFailure) {
                    return Result.failure(lockCheck.exceptionOrNull()!!)
                }
            }
            val roomRef = db.collection("rooms").document()
            val roomId = roomRef.id
            val roomCode = "VLV${Random.nextInt(100000, 999999)}"
            val payload = mapOf(
                "ownerId" to uid,
                "ownerUsername" to owner.publicPersonaName.ifBlank { "Lounge Host" }.take(50),
                "title" to "ValTalk — Velvet Sofa Lounge",
                "description" to "Ambient sofas, Spicy Cards, Chemistry Meter & Midnight Mystery Window.",
                "roomCode" to roomCode,
                "category" to "Velvet Lounge",
                "backgroundThemeId" to "midnight_obsidian",
                "visibility" to "public",
                "status" to "active",
                "roomLockMode" to VoiceRoom.LOCK_MODE_OPEN,
                "maxMembers" to 50L,
                "maxSpeakers" to 10L,
                "memberCount" to 1L,
                "speakerCount" to 0L,
                "announcementLocked" to false,
                "announcementText" to "",
                "announcementBy" to "",
                "memberUids" to listOf(uid),
                "approvedMemberUids" to emptyList<String>(),
                "adminUids" to emptyList<String>(),
                "bannedUids" to emptyList<String>(),
                "tempBans" to emptyMap<String, Long>(),
                "tempBanNames" to emptyMap<String, String>(),
                "adminVoteMap" to emptyMap<String, List<String>>(),
                "tempAdmins" to emptyMap<String, Long>(),
                "tempAdminCooldowns" to emptyMap<String, Long>(),
                "bigBossTakeoverActive" to false,
                "bigBossBroadcastAudioUrl" to "",
                "bigBossArrivalNonce" to 0L,
                "bigBossArrivalPhrase" to "",
                "bigBossArrivalAudioUrl" to "",
                "peakConcurrentListeners" to 1L,
                "totalRoomJoins" to 1L,
                "totalSeatDurationSeconds" to 0L,
                "completedSeatSessions" to 0L,
                "totalMessagesSent" to 0L,
                "totalGiftsReceived" to 0L,
                "totalGiftCoinsReceived" to 0L,
                "roomExperienceType" to VoiceRoom.EXPERIENCE_VELVET_LOUNGE,
                "sofaColorId" to VoiceRoom.DEFAULT_SOFA_COLOR,
                "moodLightingId" to VoiceRoom.DEFAULT_MOOD_LIGHTING,
                "chemistryScore" to 0L,
                "chemistryPartnerUids" to emptyList<String>(),
                "vipSofaUnlockedUntilEpochMs" to 0L,
                "vipSofaPairUids" to emptyList<String>(),
                "roleplayPromptText" to "",
                "whisperModeEnabled" to false,
                "blindfoldFlirtEnabled" to false,
                "whisperPairUids" to emptyList<String>(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            roomRef.set(payload).await()
            if (!isSafetyAdminBypass) {
                val activeLockRef = db.collection("user_active_rooms").document(uid)
                val cleanDeviceHash = deviceIdHash.ifBlank { owner.deviceIdHash }.take(64)
                runCatching {
                    val existingLock = activeLockRef.get().await()
                    if (existingLock.exists()) {
                        activeLockRef.update(
                            mapOf(
                                "roomId" to roomId,
                                "deviceIdHash" to cleanDeviceHash,
                                "active" to true,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    } else {
                        activeLockRef.set(
                            mapOf(
                                "ownerId" to uid,
                                "roomId" to roomId,
                                "deviceIdHash" to cleanDeviceHash,
                                "active" to true,
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                }
            }
            val batch = db.batch()
            for (seatNum in 1..10) {
                val seatRef = roomRef.collection("seats").document(seatNum.toString())
                batch.set(
                    seatRef,
                    mapOf(
                        "roomId" to roomId,
                        "seatNumber" to seatNum.toLong(),
                        "occupantId" to "",
                        "occupantName" to "",
                        "occupantLevel" to 0L,
                        "occupantPremium" to false,
                        "seatLocked" to false,
                        "occupantLocked" to false,
                        "micPermission" to "allowed",
                        "seatedAtEpochMs" to 0L,
                        "voteUids" to emptyList<String>(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.set(
                roomRef.collection("messages").document(),
                mapOf(
                    "roomId" to roomId,
                    "senderId" to uid,
                    "senderName" to owner.publicPersonaName.ifBlank { "Lounge Host" }.take(50),
                    "senderLevel" to owner.level.coerceIn(1L, 200L),
                    "senderRole" to "owner",
                    "messageType" to "system",
                    "content" to "🛋️ ValTalk — Velvet Sofa Lounge is live! Pick a sofa color, lighting & build chemistry.",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(roomId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "rooms")
            Result.failure(e)
        }
    }

    suspend fun createOrOpenCoupleSanctuaryRoom(
        owner: UserProfile,
        partnerId: String,
        partnerName: String,
        existingSanctuaryRoomId: String = "",
        isSafetyAdminBypass: Boolean = false
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (partnerId.isBlank() || partnerId == uid) {
            return Result.failure(IllegalStateException("Bond with a partner first to open Couple Sanctuary."))
        }
        val banReason = checkServerRoomBanReason(
            uid = uid,
            owner = owner,
            isBypass = isSafetyAdminBypass
        )
        if (banReason != null) {
            return Result.failure(RoomAccountBannedException(banReason))
        }
        return try {
            if (existingSanctuaryRoomId.isNotBlank()) {
                val snap = runCatching { db.collection("rooms").document(existingSanctuaryRoomId).get().await() }.getOrNull()
                val existingStatus = snap?.getString("status").orEmpty()
                if (snap != null && snap.exists() && existingStatus != "closed" && existingStatus != "suspended") {
                    return Result.success(existingSanctuaryRoomId)
                }
            }
            val approvedSnap = db.collection("rooms")
                .whereArrayContains("approvedMemberUids", uid)
                .get()
                .await()
                .toObjects(VoiceRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            val liveSanctuary = approvedSnap.firstOrNull {
                it.roomExperienceType == VoiceRoom.EXPERIENCE_COUPLE_SANCTUARY &&
                    (it.status == "active" || it.status == "locked") &&
                    partnerId in it.approvedMemberUids
            }
            if (liveSanctuary != null) {
                return Result.success(liveSanctuary.id)
            }
            if (!isSafetyAdminBypass) {
                val lockCheck = ensureNoActiveRoomLockAndClearStale(
                    uid = uid,
                    blockIfOwningActiveRoom = false,
                    activeRoomConflictMessage = "Close your active public room first, or ask $partnerName to open your Couple Sanctuary."
                )
                if (lockCheck.isFailure) {
                    return Result.failure(lockCheck.exceptionOrNull()!!)
                }
            }
            val roomRef = db.collection("rooms").document()
            val roomId = roomRef.id
            val roomCode = "CS${Random.nextInt(100000, 999999)}"
            val myName = owner.publicPersonaName.ifBlank { "You" }.take(24)
            val otherName = partnerName.ifBlank { "Partner" }.take(24)
            val title = "💖 $myName & $otherName Sanctuary".take(80)
            val payload = mapOf(
                "ownerId" to uid,
                "ownerUsername" to owner.publicPersonaName.ifBlank { "Host" }.take(50),
                "title" to title,
                "description" to "Private 2-seat Couple Sanctuary — strictly for bonded partners only.",
                "roomCode" to roomCode,
                "category" to "Sanctuary",
                "backgroundThemeId" to "crimson_velvet",
                "visibility" to "private",
                "status" to "locked",
                "roomLockMode" to VoiceRoom.LOCK_MODE_ADMINS_MEMBERS,
                "maxMembers" to 50L,
                "maxSpeakers" to 10L,
                "memberCount" to 1L,
                "speakerCount" to 0L,
                "announcementLocked" to false,
                "announcementText" to "",
                "announcementBy" to "",
                "memberUids" to listOf(uid),
                "approvedMemberUids" to listOf(uid, partnerId).distinct(),
                "adminUids" to listOf(partnerId),
                "bannedUids" to emptyList<String>(),
                "tempBans" to emptyMap<String, Long>(),
                "tempBanNames" to emptyMap<String, String>(),
                "adminVoteMap" to emptyMap<String, List<String>>(),
                "tempAdmins" to emptyMap<String, Long>(),
                "tempAdminCooldowns" to emptyMap<String, Long>(),
                "bigBossTakeoverActive" to false,
                "bigBossBroadcastAudioUrl" to "",
                "bigBossArrivalNonce" to 0L,
                "bigBossArrivalPhrase" to "",
                "bigBossArrivalAudioUrl" to "",
                "peakConcurrentListeners" to 1L,
                "totalRoomJoins" to 1L,
                "totalSeatDurationSeconds" to 0L,
                "completedSeatSessions" to 0L,
                "totalMessagesSent" to 0L,
                "totalGiftsReceived" to 0L,
                "totalGiftCoinsReceived" to 0L,
                "roomExperienceType" to VoiceRoom.EXPERIENCE_COUPLE_SANCTUARY,
                "sofaColorId" to "velvet_crimson",
                "moodLightingId" to "rose_glow",
                "chemistryScore" to 0L,
                "chemistryPartnerUids" to listOf(uid, partnerId).distinct(),
                "vipSofaUnlockedUntilEpochMs" to 0L,
                "vipSofaPairUids" to emptyList<String>(),
                "roleplayPromptText" to "",
                "whisperModeEnabled" to false,
                "blindfoldFlirtEnabled" to false,
                "whisperPairUids" to emptyList<String>(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            roomRef.set(payload).await()
            val batch = db.batch()
            for (seatNum in 1..10) {
                val seatRef = roomRef.collection("seats").document(seatNum.toString())
                batch.set(
                    seatRef,
                    mapOf(
                        "roomId" to roomId,
                        "seatNumber" to seatNum.toLong(),
                        "occupantId" to "",
                        "occupantName" to "",
                        "occupantLevel" to 0L,
                        "occupantPremium" to false,
                        "seatLocked" to (seatNum > 2),
                        "occupantLocked" to false,
                        "micPermission" to "allowed",
                        "seatedAtEpochMs" to 0L,
                        "voteUids" to emptyList<String>(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.set(
                roomRef.collection("messages").document(),
                mapOf(
                    "roomId" to roomId,
                    "senderId" to uid,
                    "senderName" to myName.ifBlank { "Host" }.take(50),
                    "senderLevel" to owner.level.coerceIn(1L, 200L),
                    "senderRole" to "owner",
                    "messageType" to "system",
                    "content" to "💖 Private Couple Sanctuary opened for $myName & $otherName.",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(roomId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "rooms")
            Result.failure(e)
        }
    }

    suspend fun updateVelvetLoungeAtmosphere(
        roomId: String,
        sofaColorId: String? = null,
        moodLightingId: String? = null
    ): Result<Unit> {
        auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
        if (!sofaColorId.isNullOrBlank()) {
            updates["sofaColorId"] = sofaColorId.trim().take(40)
        }
        if (!moodLightingId.isNullOrBlank()) {
            updates["moodLightingId"] = moodLightingId.trim().take(40)
        }
        if (updates.size <= 1) return Result.success(Unit)
        val roomRef = db.collection("rooms").document(roomId)
        return try {
            roomRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, roomRef.path)
            Result.failure(e)
        }
    }

    suspend fun triggerOrAgreeSpicyCard(
        roomId: String,
        promptText: String,
        cardType: String,
        isMidnightExclusive: Boolean
    ): Result<SpicyCardState> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val roomRef = db.collection("rooms").document(roomId)
        return try {
            val resultingState = db.runTransaction { tx ->
                val snap = tx.get(roomRef)
                val parsed = snap.toObject(VoiceRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                val existing = parsed?.spicyCardState
                val nextCard = if (existing != null && existing.active && uid !in existing.agreedUids && existing.agreedUids.size < 2) {
                    val mergedAgreed = (existing.agreedUids + uid).distinct().take(2)
                    existing.copy(agreedUids = mergedAgreed)
                } else {
                    val safeType = when (cardType.lowercase()) {
                        "truth", "dare", "confession" -> cardType.lowercase()
                        else -> "truth"
                    }
                    SpicyCardState(
                        cardId = "sc_${System.currentTimeMillis().toString(36).takeLast(8)}",
                        cardType = safeType,
                        promptText = promptText.trim().take(240),
                        requestedByUid = uid,
                        agreedUids = listOf(uid),
                        active = true,
                        isMidnightExclusive = isMidnightExclusive
                    )
                }
                val cardMap = mapOf(
                    "cardId" to nextCard.cardId,
                    "cardType" to nextCard.cardType,
                    "promptText" to nextCard.promptText,
                    "requestedByUid" to nextCard.requestedByUid,
                    "agreedUids" to nextCard.agreedUids,
                    "active" to nextCard.active,
                    "isMidnightExclusive" to nextCard.isMidnightExclusive
                )
                tx.update(
                    roomRef,
                    mapOf(
                        "spicyCardState" to cardMap,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                nextCard
            }.await()
            Result.success(resultingState)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, roomRef.path)
            Result.failure(e)
        }
    }

    suspend fun dismissSpicyCard(roomId: String): Result<Unit> {
        auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val roomRef = db.collection("rooms").document(roomId)
        return try {
            roomRef.update(
                mapOf(
                    "spicyCardState" to null,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, roomRef.path)
            Result.failure(e)
        }
    }

    suspend fun setRoleplayPrompt(roomId: String, promptText: String): Result<Unit> {
        auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val roomRef = db.collection("rooms").document(roomId)
        return try {
            roomRef.update(
                mapOf(
                    "roleplayPromptText" to promptText.trim().take(240),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, roomRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateChemistryMeter(
        roomId: String,
        nextScore: Int,
        pairUids: List<String>,
        unlockVipSofa: Boolean
    ): Result<Unit> {
        auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val roomRef = db.collection("rooms").document(roomId)
        val clampedScore = nextScore.coerceIn(0, 100).toLong()
        val safePair = pairUids.filter { it.isNotBlank() }.distinct().take(2)
        val updates = mutableMapOf<String, Any>(
            "chemistryScore" to clampedScore,
            "chemistryPartnerUids" to safePair,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (unlockVipSofa) {
            updates["vipSofaUnlockedUntilEpochMs"] = System.currentTimeMillis() + 300_000L
            updates["vipSofaPairUids"] = safePair
        }
        return try {
            roomRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, roomRef.path)
            Result.failure(e)
        }
    }

    suspend fun toggleLoungeFlirtyMode(
        roomId: String,
        whisperModeEnabled: Boolean? = null,
        blindfoldFlirtEnabled: Boolean? = null,
        whisperPairUids: List<String>? = null
    ): Result<Unit> {
        auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
        if (whisperModeEnabled != null) updates["whisperModeEnabled"] = whisperModeEnabled
        if (blindfoldFlirtEnabled != null) updates["blindfoldFlirtEnabled"] = blindfoldFlirtEnabled
        if (whisperPairUids != null) {
            updates["whisperPairUids"] = whisperPairUids.filter { it.isNotBlank() }.distinct().take(2)
        }
        if (updates.size <= 1) return Result.success(Unit)
        val roomRef = db.collection("rooms").document(roomId)
        return try {
            roomRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, roomRef.path)
            Result.failure(e)
        }
    }

    companion object {
        fun canUserControlYouTubePlayback(
            room: VoiceRoom,
            uid: String,
            isSeatedOnSeatOne: Boolean,
            isSafetyAdmin: Boolean
        ): Boolean {
            if (!room.youtubeEnabled) return false
            val hasAllowedRole = isSafetyAdmin || room.ownerId == uid || room.isEffectiveRoomAdmin(uid)
            return hasAllowedRole && isSeatedOnSeatOne
        }

        fun canUserManageRoomGames(
            room: VoiceRoom,
            uid: String,
            isSeatedOnSeatOne: Boolean,
            isSafetyAdmin: Boolean
        ): Boolean {
            if (uid.isBlank()) return false
            if (room.status == "closed" || room.status == "suspended") return false
            return isSafetyAdmin || room.ownerId == uid || room.isEffectiveRoomAdmin(uid) || isSeatedOnSeatOne
        }
    }
}
