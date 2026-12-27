package com.example.data.repository

import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.CallGiftEvent
import com.example.data.model.CallReconnectRequest
import com.example.data.model.CallSession
import com.example.data.model.Conversation
import com.example.data.model.FriendRequest
import com.example.data.model.Friendship
import com.example.data.model.GiftItem
import com.example.data.model.MatchQueueEntry
import com.example.data.model.ModerationReport
import com.example.data.model.PartnerBond
import com.example.data.model.PrivateMessage
import com.example.data.model.TypingStatus
import com.example.data.model.UserBlock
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
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class SocialMatchRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google.")
    }

    // --- RANDOM 1-TO-1 MATCHMAKING ---
    fun observeMyQueueEntry(uid: String): Flow<MatchQueueEntry?> = flow {
        val path = "match_queue/$uid"
        emitAll(
            db.collection("match_queue").document(uid)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(MatchQueueEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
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

    fun observeMyCallSessions(uid: String): Flow<List<CallSession>> = flow {
        val path = "call_sessions"
        emitAll(
            db.collection("call_sessions")
                .whereArrayContains("participantIds", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(CallSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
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

    fun observeWaitingQueue(): Flow<List<MatchQueueEntry>> = flow {
        val path = "match_queue"
        emitAll(
            db.collection("match_queue")
                .whereEqualTo("status", "waiting")
                .snapshots()
                .map { snap ->
                    snap.documents.mapNotNull { doc ->
                        doc.toObject(MatchQueueEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    }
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

    private suspend fun loadMatchFilterContext(
        uid: String,
        cachedBlockedIds: Set<String>? = null
    ): Pair<Set<String>, Set<String>> = coroutineScope {
        val blockedDeferred = if (cachedBlockedIds != null) {
            null
        } else {
            async {
                try {
                    db.collection("users").document(uid).collection("blocks").get().await()
                        .documents.map { it.id }.toSet()
                } catch (_: Exception) {
                    emptySet()
                }
            }
        }

        val thirtyMinutesAgoMs = System.currentTimeMillis() - 30L * 60L * 1000L
        val recentDeferred = async {
            try {
                db.collection("call_sessions")
                    .whereArrayContains("participantIds", uid)
                    .get()
                    .await()
                    .documents
                    .mapNotNull { doc ->
                        // Only soft-deprioritize partners from completed recent random calls, never hard-block them
                        if (doc.getString("callType") != "random") return@mapNotNull null
                        val createdMs = doc.getTimestamp("createdAt")?.toDate()?.time ?: 0L
                        if (createdMs < thirtyMinutesAgoMs) return@mapNotNull null
                        val caller = doc.getString("callerId") ?: ""
                        val callee = doc.getString("calleeId") ?: ""
                        if (caller == uid) callee else caller
                    }
                    .filter { it.isNotBlank() }
                    .toSet()
            } catch (_: Exception) {
                emptySet()
            }
        }
        val blockedIds = cachedBlockedIds ?: blockedDeferred?.await().orEmpty()
        val recentPartnerIds = recentDeferred.await()
        blockedIds to recentPartnerIds
    }

    private suspend fun attemptAtomicMatchWithCandidates(
        uid: String,
        profile: UserProfile,
        candidates: List<MatchQueueEntry>,
        requireOwnQueueWaiting: Boolean
    ): String? {
        val myQueueRef = db.collection("match_queue").document(uid)
        for (candidate in candidates) {
            val callRef = db.collection("call_sessions").document()
            val callId = callRef.id
            val confName = "vdaa-random-${UUID.randomUUID().toString().take(8)}"
            val matched = try {
                db.runTransaction { tx ->
                    val mySnap = if (requireOwnQueueWaiting) tx.get(myQueueRef) else null
                    val candRef = db.collection("match_queue").document(candidate.userId)
                    val candSnap = tx.get(candRef)
                    if (requireOwnQueueWaiting && (mySnap == null || !mySnap.exists() || mySnap.getString("status") != "waiting")) {
                        throw IllegalStateException("Caller no longer waiting")
                    }
                    if (!candSnap.exists() || candSnap.getString("status") != "waiting") {
                        throw IllegalStateException("Candidate no longer waiting")
                    }
                    tx.set(
                        callRef,
                        mapOf(
                            "callType" to "random",
                            "conferenceName" to confName,
                            "participantIds" to listOf(uid, candidate.userId),
                            "callerId" to uid,
                            "calleeId" to candidate.userId,
                            "callerName" to profile.publicPersonaName.ifBlank { "Vdaa_User" }.take(50),
                            "calleeName" to candidate.username.ifBlank { "Vdaa_User" }.take(50),
                            "callerAccepted" to true,
                            "calleeAccepted" to false,
                            "status" to "pending",
                            "durationSeconds" to 0L,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    tx.update(
                        candRef,
                        mapOf(
                            "status" to "matched",
                            "callSessionId" to callId,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    if (requireOwnQueueWaiting) {
                        tx.update(
                            myQueueRef,
                            mapOf(
                                "status" to "matched",
                                "callSessionId" to callId,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }.await()
                true
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                false
            }

            if (matched) {
                try {
                    myQueueRef.delete().await()
                } catch (_: Exception) {
                }
                return callId
            }
        }
        return null
    }

    suspend fun tryMatchWaitingCandidate(
        profile: UserProfile,
        language: String,
        interests: List<String>,
        allowAnyLanguageFallback: Boolean = false,
        cachedBlockedIds: Set<String>? = null
    ): Result<String?> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            val (filterContext, waitingSnap) = coroutineScope {
                val filterDeferred = async { loadMatchFilterContext(uid, cachedBlockedIds) }
                val waitingDeferred = async {
                    db.collection("match_queue")
                        .whereEqualTo("status", "waiting")
                        .get()
                        .await()
                }
                filterDeferred.await() to waitingDeferred.await()
            }
            val (blockedIds, recentPartnerIds) = filterContext
            val waitingEntries = waitingSnap.documents.mapNotNull {
                it.toObject(MatchQueueEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            val candidates = selectRandomMatchCandidates(
                entries = waitingEntries,
                currentUserId = uid,
                preferredLanguage = language,
                preferredInterests = interests,
                blockedIds = blockedIds,
                recentPartnerIds = recentPartnerIds,
                nowMs = System.currentTimeMillis(),
                allowAnyLanguageFallback = allowAnyLanguageFallback
            ).take(5)
            if (candidates.isEmpty()) return Result.success(null)
            val matchedCallId = attemptAtomicMatchWithCandidates(
                uid = uid,
                profile = profile,
                candidates = candidates,
                requireOwnQueueWaiting = true
            )
            Result.success(matchedCallId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun enterRandomQueue(
        profile: UserProfile,
        language: String,
        interests: List<String>,
        cachedBlockedIds: Set<String>? = null
    ): Result<String?> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val queueRef = db.collection("match_queue").document(uid)
        return try {
            val (filterContext, waitingSnap, queueExists) = coroutineScope {
                val filterDeferred = async { loadMatchFilterContext(uid, cachedBlockedIds) }
                val waitingDeferred = async {
                    db.collection("match_queue")
                        .whereEqualTo("status", "waiting")
                        .get()
                        .await()
                }
                val ownQueueDeferred = async {
                    try {
                        queueRef.get().await().exists()
                    } catch (_: Exception) {
                        false
                    }
                }
                Triple(filterDeferred.await(), waitingDeferred.await(), ownQueueDeferred.await())
            }
            val (blockedIds, recentPartnerIds) = filterContext
            val waitingEntries = waitingSnap.documents.mapNotNull {
                it.toObject(MatchQueueEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            val candidates = selectRandomMatchCandidates(
                entries = waitingEntries,
                currentUserId = uid,
                preferredLanguage = language,
                preferredInterests = interests,
                blockedIds = blockedIds,
                recentPartnerIds = recentPartnerIds,
                nowMs = System.currentTimeMillis(),
                allowAnyLanguageFallback = false
            ).take(5)

            val matchedCallId = attemptAtomicMatchWithCandidates(
                uid = uid,
                profile = profile,
                candidates = candidates,
                requireOwnQueueWaiting = false
            )
            if (matchedCallId != null) {
                return Result.success(matchedCallId)
            }

            if (!kotlinx.coroutines.currentCoroutineContext().let { ctx ->
                    ctx[kotlinx.coroutines.Job]?.isActive != false
                }
            ) {
                throw CancellationException("Random queue entry cancelled")
            }

            if (queueExists) {
                queueRef.update(
                    mapOf(
                        "username" to profile.publicPersonaName.ifBlank { "Vdaa_User" }.take(50),
                        "level" to profile.level,
                        "language" to language.take(20),
                        "interests" to interests.take(5),
                        "status" to "waiting",
                        "callSessionId" to "",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                queueRef.set(
                    mapOf(
                        "userId" to uid,
                        "username" to profile.publicPersonaName.ifBlank { "Vdaa_User" }.take(50),
                        "level" to profile.level,
                        "language" to language.take(20),
                        "interests" to interests.take(5),
                        "status" to "waiting",
                        "callSessionId" to "",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(null)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, queueRef.path)
            Result.failure(e)
        }
    }

    companion object {
        const val QUEUE_STALE_MS = 10L * 60L * 1000L

        /**
         * Filters and ranks waiting random-call queue entries:
         * - Hard-excludes only self, stale (>10m) entries, and blocked users.
         * - Soft-prioritizes matching language first, fresh non-recent strangers second,
         *   shared interests third, and longest-waiting users fourth — so two online users
         *   are never permanently stranded in the queue just because they called recently.
         */
        fun selectRandomMatchCandidates(
            entries: List<MatchQueueEntry>,
            currentUserId: String,
            preferredLanguage: String,
            preferredInterests: List<String>,
            blockedIds: Set<String>,
            recentPartnerIds: Set<String>,
            nowMs: Long = System.currentTimeMillis(),
            allowAnyLanguageFallback: Boolean = false
        ): List<MatchQueueEntry> {
            val staleCutoffMs = nowMs - QUEUE_STALE_MS
            val cleanPrefLang = preferredLanguage.trim().lowercase().ifBlank { "any" }
            return entries
                .filter { entry ->
                    val updatedMs = entry.updatedAt?.toDate()?.time ?: entry.createdAt?.toDate()?.time ?: 0L
                    val isFresh = updatedMs == 0L || updatedMs >= staleCutoffMs
                    val entryLang = entry.language.trim().lowercase().ifBlank { "any" }
                    val langMatches = cleanPrefLang == "any" || entryLang == "any" || entryLang == cleanPrefLang
                    isFresh &&
                        entry.status == "waiting" &&
                        entry.userId.isNotBlank() &&
                        entry.userId != currentUserId &&
                        entry.userId !in blockedIds &&
                        (langMatches || allowAnyLanguageFallback)
                }
                .sortedWith(
                    compareByDescending<MatchQueueEntry> { entry ->
                        val entryLang = entry.language.trim().lowercase().ifBlank { "any" }
                        cleanPrefLang == "any" || entryLang == "any" || entryLang == cleanPrefLang
                    }
                        .thenByDescending { entry -> entry.userId !in recentPartnerIds }
                        .thenByDescending { entry -> entry.interests.count { it in preferredInterests } }
                        .thenBy { entry -> entry.updatedAt?.toDate()?.time ?: entry.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
                )
        }
    }

    suspend fun cancelRandomQueue(): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val queueRef = db.collection("match_queue").document(uid)
        return try {
            queueRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, queueRef.path)
            Result.failure(e)
        }
    }

    suspend fun acceptCallSession(session: CallSession): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val callRef = db.collection("call_sessions").document(session.id)
        val isCaller = session.callerId == uid
        val peerAlreadyAccepted = if (isCaller) session.calleeAccepted else session.callerAccepted
        return try {
            if (peerAlreadyAccepted && session.status == "pending") {
                // Fast-path single Firestore write (no server transaction lock/read round-trip!)
                // Used for 100% of direct friend calls and the 2nd acceptor of random 1-to-1 calls.
                callRef.update(
                    mapOf(
                        "callerAccepted" to true,
                        "calleeAccepted" to true,
                        "status" to "active",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                db.runTransaction { tx ->
                    val snap = tx.get(callRef)
                    if (!snap.exists()) throw IllegalStateException("Call session no longer exists.")
                    val status = snap.getString("status") ?: "pending"
                    if (status == "ended" || status == "rejected") {
                        throw IllegalStateException("Call session already $status.")
                    }
                    val snapIsCaller = snap.getString("callerId") == uid
                    val callerAcc = if (snapIsCaller) true else (snap.getBoolean("callerAccepted") == true)
                    val calleeAcc = if (!snapIsCaller) true else (snap.getBoolean("calleeAccepted") == true)
                    val nextStatus = if (callerAcc && calleeAcc) "active" else "pending"
                    tx.update(
                        callRef,
                        mapOf(
                            "callerAccepted" to callerAcc,
                            "calleeAccepted" to calleeAcc,
                            "status" to nextStatus,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }.await()
            }
            // Best-effort fire-and-forget cleanup of any leftover match_queue entry without blocking accept
            runCatching { db.collection("match_queue").document(uid).delete() }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, callRef.path)
            Result.failure(e)
        }
    }

    private suspend fun postCallLogMessageForSession(
        callerId: String,
        calleeId: String,
        callerName: String,
        calleeName: String,
        status: String,
        durationSeconds: Long
    ) {
        if (callerId.isBlank() || calleeId.isBlank() || callerId == calleeId) return
        val convId = listOf(callerId, calleeId).sorted().joinToString("_")
        val convRef = db.collection("conversations").document(convId)
        val snap = runCatching { convRef.get().await() }.getOrNull() ?: return
        if (!snap.exists()) return
        val actorUid = auth.currentUser?.uid ?: callerId
        val actorName = (if (actorUid == callerId) callerName else calleeName).ifBlank { "Voktalk" }.take(50)
        val mins = durationSeconds / 60L
        val secs = durationSeconds % 60L
        val durFormatted = String.format(java.util.Locale.US, "%02d:%02d", mins, secs)
        val logText = when {
            status == "rejected" -> "📞 Declined Call"
            durationSeconds > 0L -> "📞 Call Ended · $durFormatted"
            actorUid == calleeId -> "📞 Missed Call"
            else -> "📞 Unanswered Call"
        }
        runCatching {
            val msgRef = convRef.collection("messages").document()
            val batch = db.batch()
            batch.set(
                msgRef,
                mapOf(
                    "conversationId" to convId,
                    "participantIds" to listOf(callerId, calleeId),
                    "senderId" to actorUid,
                    "senderName" to actorName,
                    "content" to logText,
                    "messageType" to "text",
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                convRef,
                mapOf(
                    "lastMessage" to logText,
                    "lastSenderId" to actorUid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
        }
    }

    suspend fun rejectCallSession(sessionId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val callRef = db.collection("call_sessions").document(sessionId)
        return try {
            var logArgs: List<String>? = null
            db.runTransaction { tx ->
                val snap = tx.get(callRef)
                if (!snap.exists()) return@runTransaction
                val status = snap.getString("status") ?: ""
                if (status == "ended" || status == "rejected") return@runTransaction
                val callerId = snap.getString("callerId").orEmpty()
                val calleeId = snap.getString("calleeId").orEmpty()
                val callerName = snap.getString("callerName").orEmpty()
                val calleeName = snap.getString("calleeName").orEmpty()
                if (callerId.isNotBlank() && calleeId.isNotBlank()) {
                    logArgs = listOf(callerId, calleeId, callerName, calleeName)
                }
                tx.update(
                    callRef,
                    mapOf(
                        "status" to "rejected",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            logArgs?.let { args ->
                postCallLogMessageForSession(args[0], args[1], args[2], args[3], "rejected", 0L)
            }
            try {
                db.collection("match_queue").document(uid).delete().await()
            } catch (_: Exception) {
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, callRef.path)
            Result.failure(e)
        }
    }

    suspend fun endCallSession(sessionId: String, durationSeconds: Long): Result<Unit> {
        requireUserId()
        val callRef = db.collection("call_sessions").document(sessionId)
        return try {
            var logArgs: List<String>? = null
            db.runTransaction { tx ->
                val snap = tx.get(callRef)
                if (!snap.exists()) return@runTransaction
                val status = snap.getString("status") ?: ""
                if (status == "ended" || status == "rejected") return@runTransaction
                val callerId = snap.getString("callerId").orEmpty()
                val calleeId = snap.getString("calleeId").orEmpty()
                val callerName = snap.getString("callerName").orEmpty()
                val calleeName = snap.getString("calleeName").orEmpty()
                if (callerId.isNotBlank() && calleeId.isNotBlank()) {
                    logArgs = listOf(callerId, calleeId, callerName, calleeName)
                }
                tx.update(
                    callRef,
                    mapOf(
                        "status" to "ended",
                        "durationSeconds" to durationSeconds.coerceIn(0L, 86400L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            logArgs?.let { args ->
                postCallLogMessageForSession(args[0], args[1], args[2], args[3], "ended", durationSeconds)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, callRef.path)
            Result.failure(e)
        }
    }

    suspend fun startDirectFriendCall(
        caller: UserProfile,
        friendId: String,
        friendName: String,
        conferenceName: String? = null,
        skipBlockCheck: Boolean = false
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (uid == friendId || friendId.isBlank()) {
            return Result.failure(IllegalArgumentException("Select a valid friend to call."))
        }
        val callRef = db.collection("call_sessions").document()
        val callId = callRef.id
        val confName = conferenceName?.trim()?.takeIf { it.isNotBlank() }
            ?: "vdaa-call-${UUID.randomUUID().toString().take(8)}"
        val callerDisplay = caller.publicPersonaName.ifBlank { "Vdaa_User" }.take(50)
        val friendDisplay = friendName.ifBlank { "Vdaa_Friend" }.take(50)
        return try {
            if (!skipBlockCheck) {
                val blocked = db.collection("users").document(uid).collection("blocks").document(friendId).get().await()
                if (blocked.exists()) {
                    return Result.failure(IllegalStateException("Unblock ${friendDisplay} before calling."))
                }
            }
            val calleeProfile = runCatching {
                db.collection("profiles").document(friendId).get().await()
            }.getOrNull()
            if (calleeProfile?.getBoolean("directCallDnd") == true) {
                return Result.failure(
                    IllegalStateException("$friendDisplay has Do Not Disturb enabled for direct calls right now.")
                )
            }

            // Write the new call session IMMEDIATELY so the callee receives the ring and starts
            // WebRTC silent pre-connect 500-1200ms earlier without waiting on stale-session cleanup.
            callRef.set(
                mapOf(
                    "callType" to "group",
                    "conferenceName" to confName,
                    "participantIds" to listOf(uid, friendId),
                    "callerId" to uid,
                    "calleeId" to friendId,
                    "callerName" to callerDisplay,
                    "calleeName" to friendDisplay,
                    "callerAccepted" to true,
                    "calleeAccepted" to false,
                    "status" to "pending",
                    "durationSeconds" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            // Non-blocking cleanup of any older caller-initiated pending sessions (excluding the new callId)
            db.collection("call_sessions")
                .whereArrayContains("participantIds", uid)
                .get()
                .addOnSuccessListener { existingSnap ->
                    val stalePending = existingSnap.documents.filter {
                        it.id != callId &&
                            it.getString("status") == "pending" &&
                            it.getString("callerId") == uid
                    }
                    if (stalePending.isNotEmpty()) {
                        val cleanupBatch = db.batch()
                        stalePending.forEach { doc ->
                            cleanupBatch.update(
                                doc.reference,
                                mapOf(
                                    "status" to "ended",
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        }
                        cleanupBatch.commit()
                    }
                }

            // Fire-and-forget in-app direct call alert notification so caller setup never waits on extra RTT
            runCatching {
                db.collection("users").document(friendId).collection("notifications").document()
                    .set(
                        mapOf(
                            "userId" to friendId,
                            "type" to "direct_call",
                            "title" to "Incoming 1-to-1 Voice Call".take(80),
                            "body" to "$callerDisplay is calling you now. Tap to answer!".take(240),
                            "actorId" to uid,
                            "actorName" to callerDisplay,
                            "read" to false,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
            }

            Result.success(callId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, callRef.path)
            Result.failure(e)
        }
    }

    // --- FRIENDS & REQUESTS ---
    fun observeFriendRequests(uid: String): Flow<List<FriendRequest>> = flow {
        val path = "friend_requests"
        emitAll(
            db.collection("friend_requests")
                .whereArrayContains("participantIds", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(FriendRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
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

    fun observeFriendships(uid: String): Flow<List<Friendship>> = flow {
        val path = "friendships"
        emitAll(
            db.collection("friendships")
                .whereArrayContains("userIds", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Friendship::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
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

    suspend fun sendFriendRequest(
        sender: UserProfile,
        receiverId: String,
        receiverName: String,
        source: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (receiverId.isBlank()) return Result.failure(IllegalArgumentException("Invalid recipient."))
        if (uid == receiverId) return Result.failure(IllegalArgumentException("You cannot add yourself."))
        val cleanSenderName = sender.publicPersonaName.ifBlank { "Vdaa_User" }.take(50)
        val cleanReceiverName = receiverName.ifBlank { "Vdaa_User" }.take(50)
        val pairId = listOf(uid, receiverId).sorted().joinToString("_")
        val reqRef = db.collection("friend_requests").document(pairId)
        val friendshipRef = db.collection("friendships").document(pairId)
        return try {
            val existingFriendship = friendshipRef.get().await()
            if (existingFriendship.exists()) {
                val existingUnfollowed = (existingFriendship.get("unfollowedByUids") as? List<*>)
                    ?.filterIsInstance<String>()
                    .orEmpty()
                return if (uid in existingUnfollowed) {
                    reFollowFriend(pairId)
                } else {
                    Result.failure(IllegalStateException("You are already following $cleanReceiverName."))
                }
            }
            val receiverProfileSnap = db.collection("profiles").document(receiverId).get().await()
            val allowsRequests = receiverProfileSnap.getBoolean("allowFriendRequests") ?: true
            if (!allowsRequests) {
                return Result.failure(
                    IllegalStateException("$cleanReceiverName has disabled incoming follow/friend requests.")
                )
            }
            val existing = reqRef.get().await()
            if (existing.exists()) {
                if (existing.getString("status") == "pending") {
                    if (existing.getString("receiverId") == uid) {
                        val incomingReq = FriendRequest(
                            id = existing.id,
                            senderId = existing.getString("senderId").orEmpty(),
                            senderName = existing.getString("senderName").orEmpty(),
                            receiverId = uid,
                            receiverName = cleanSenderName,
                            source = existing.getString("source").orEmpty(),
                            status = "pending",
                            participantIds = listOf(existing.getString("senderId").orEmpty(), uid)
                        )
                        return respondFriendRequest(incomingReq, accept = true)
                    } else {
                        return Result.failure(IllegalStateException("Already following $cleanReceiverName · waiting for follow back."))
                    }
                }
                // Clear prior accepted/rejected request so fresh creation passes Firestore create rules cleanly
                reqRef.delete().await()
            }
            val batch = db.batch()
            batch.set(
                reqRef,
                mapOf(
                    "senderId" to uid,
                    "senderName" to cleanSenderName,
                    "receiverId" to receiverId,
                    "receiverName" to cleanReceiverName,
                    "source" to source.ifBlank { "direct" }.take(40),
                    "status" to "pending",
                    "participantIds" to listOf(uid, receiverId),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val notifRef = db.collection("users").document(receiverId).collection("notifications").document()
            batch.set(
                notifRef,
                mapOf(
                    "userId" to receiverId,
                    "type" to "friend_request",
                    "title" to "New Follower · Friend Request",
                    "body" to "${cleanSenderName.take(40)} followed you. Accept / Follow back to become friends!".take(240),
                    "actorId" to uid,
                    "actorName" to cleanSenderName,
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, reqRef.path)
            Result.failure(e)
        }
    }

    suspend fun respondFriendRequest(request: FriendRequest, accept: Boolean): Result<Unit> {
        val uid = requireUserId()
        val reqRef = db.collection("friend_requests").document(request.id)
        val sortedIds = listOf(request.senderId, request.receiverId).sorted()
        val friendshipId = sortedIds.joinToString("_")
        val friendRef = db.collection("friendships").document(friendshipId)
        return try {
            val batch = db.batch()
            batch.update(
                reqRef,
                mapOf(
                    "status" to if (accept) "accepted" else "rejected",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (accept) {
                batch.set(
                    friendRef,
                    mapOf(
                        "userIds" to sortedIds,
                        "user1Id" to request.senderId,
                        "user1Name" to request.senderName.ifBlank { "Vdaa_User" }.take(50),
                        "user2Id" to request.receiverId,
                        "user2Name" to request.receiverName.ifBlank { "Vdaa_User" }.take(50),
                        "unfollowedByUids" to emptyList<String>(),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                val notifRef = db.collection("users").document(request.senderId).collection("notifications").document()
                batch.set(
                    notifRef,
                    mapOf(
                        "userId" to request.senderId,
                        "type" to "friend_accepted",
                        "title" to "Friend Request Accepted",
                        "body" to "${request.receiverName.ifBlank { "Friend" }.take(40)} accepted your request!".take(240),
                        "actorId" to uid,
                        "actorName" to request.receiverName.ifBlank { "Friend" }.take(50),
                        "read" to false,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            if (accept) {
                try {
                    val convRef = db.collection("conversations").document(friendshipId)
                    if (convRef.get().await().exists()) {
                        convRef.update(
                            mapOf(
                                "unfollowedByUids" to emptyList<String>(),
                                "postUnfollowMsgCounts" to emptyMap<String, Long>(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                } catch (_: Exception) {
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, reqRef.path)
            Result.failure(e)
        }
    }

    /**
     * One-sided unfollow: marks only the caller's UID in [Friendship.unfollowedByUids]
     * so the other user remains following on their side. After unfollow, each side
     * can send at most [Conversation.MAX_MESSAGES_AFTER_UNFOLLOW] (3) messages.
     */
    suspend fun removeFriend(friendshipId: String): Result<Unit> {
        val uid = requireUserId()
        val friendRef = db.collection("friendships").document(friendshipId)
        val convRef = db.collection("conversations").document(friendshipId)
        return try {
            val snap = friendRef.get().await()
            if (!snap.exists()) {
                return Result.failure(IllegalStateException("Could not find follow record to unfollow."))
            }
            val existingUnfollowed = (snap.get("unfollowedByUids") as? List<*>)
                ?.filterIsInstance<String>()
                .orEmpty()
            val updatedUnfollowed = (existingUnfollowed + uid).distinct().take(2)
            if (existingUnfollowed.contains(uid)) {
                // Already unfollowed by caller; ensure conversation stays synced
            } else {
                friendRef.update("unfollowedByUids", updatedUnfollowed).await()
            }

            try {
                val convSnap = convRef.get().await()
                if (convSnap.exists()) {
                    val existingConvUnfollowed = (convSnap.get("unfollowedByUids") as? List<*>)
                        ?.filterIsInstance<String>()
                        .orEmpty()
                    val existingCounts = readPostUnfollowCounts(convSnap)
                    convRef.update(
                        mapOf(
                            "unfollowedByUids" to (existingConvUnfollowed + uid).distinct().take(2),
                            "postUnfollowMsgCounts" to existingCounts,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            } catch (_: Exception) {
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, friendRef.path)
            Result.failure(e)
        }
    }

    /**
     * Re-follows a previously one-sided unfollowed friend. Clears the caller's UID
     * from `unfollowedByUids` and resets `postUnfollowMsgCounts` once both follow.
     */
    suspend fun reFollowFriend(friendshipId: String): Result<Unit> {
        val uid = requireUserId()
        val friendRef = db.collection("friendships").document(friendshipId)
        val convRef = db.collection("conversations").document(friendshipId)
        return try {
            val snap = friendRef.get().await()
            if (snap.exists()) {
                val existingUnfollowed = (snap.get("unfollowedByUids") as? List<*>)
                    ?.filterIsInstance<String>()
                    .orEmpty()
                val updatedUnfollowed = existingUnfollowed.filter { it != uid }
                friendRef.update("unfollowedByUids", updatedUnfollowed).await()

                try {
                    val convSnap = convRef.get().await()
                    if (convSnap.exists()) {
                        val existingConvUnfollowed = (convSnap.get("unfollowedByUids") as? List<*>)
                            ?.filterIsInstance<String>()
                            .orEmpty()
                        val nextConvUnfollowed = existingConvUnfollowed.filter { it != uid }
                        val nextCounts = if (nextConvUnfollowed.isEmpty()) {
                            emptyMap()
                        } else {
                            readPostUnfollowCounts(convSnap)
                        }
                        convRef.update(
                            mapOf(
                                "unfollowedByUids" to nextConvUnfollowed,
                                "postUnfollowMsgCounts" to nextCounts,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                } catch (_: Exception) {
                }
            } else {
                // Fallback if caller is toggling from a conversation whose friendship doc was removed
                val convSnap = convRef.get().await()
                if (convSnap.exists()) {
                    val existingConvUnfollowed = (convSnap.get("unfollowedByUids") as? List<*>)
                        ?.filterIsInstance<String>()
                        .orEmpty()
                    val nextConvUnfollowed = existingConvUnfollowed.filter { it != uid }
                    val nextCounts = if (nextConvUnfollowed.isEmpty()) {
                        emptyMap()
                    } else {
                        readPostUnfollowCounts(convSnap)
                    }
                    convRef.update(
                        mapOf(
                            "unfollowedByUids" to nextConvUnfollowed,
                            "postUnfollowMsgCounts" to nextCounts,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, friendRef.path)
            Result.failure(e)
        }
    }

    private fun readPostUnfollowCounts(snap: DocumentSnapshot): Map<String, Long> {
        val raw = snap.get("postUnfollowMsgCounts") as? Map<*, *> ?: return emptyMap()
        val result = mutableMapOf<String, Long>()
        raw.forEach { (k, v) ->
            val key = k as? String
            val count = (v as? Number)?.toLong()
            if (!key.isNullOrBlank() && count != null && count >= 0L) {
                result[key] = count
            }
        }
        return result
    }

    private fun resolvePostUnfollowStep(
        freshSnap: DocumentSnapshot,
        uid: String
    ): Result<Map<String, Long>?> {
        val unfollowed = (freshSnap.get("unfollowedByUids") as? List<*>)
            ?.filterIsInstance<String>()
            .orEmpty()
        if (unfollowed.isEmpty()) return Result.success(null)
        val counts = readPostUnfollowCounts(freshSnap).toMutableMap()
        val mine = (counts[uid] ?: 0L).coerceAtLeast(0L)
        if (mine >= Conversation.MAX_MESSAGES_AFTER_UNFOLLOW.toLong()) {
            return Result.failure(
                IllegalStateException(
                    "Message limit reached (${Conversation.MAX_MESSAGES_AFTER_UNFOLLOW}/${Conversation.MAX_MESSAGES_AFTER_UNFOLLOW}) after unfollow. Follow again to keep chatting."
                )
            )
        }
        counts[uid] = mine + 1L
        return Result.success(counts)
    }

    /**
     * Enforces mutual-follow inbox messaging rules:
     * - First time (no mutual friendship document exists yet): blocked until both users follow each other.
     * - After either side unfollows an existing friendship: max [Conversation.MAX_MESSAGES_AFTER_UNFOLLOW] (3) messages per sender.
     * - Mutual follow (friendship exists with empty unfollowedByUids): unlimited messaging.
     */
    private suspend fun verifyFollowAndUnfollowStep(
        conversationId: String,
        freshSnap: DocumentSnapshot,
        uid: String
    ): Result<Map<String, Long>?> {
        val convUnfollowed = (freshSnap.get("unfollowedByUids") as? List<*>)
            ?.filterIsInstance<String>()
            .orEmpty()
        if (convUnfollowed.isNotEmpty()) {
            return resolvePostUnfollowStep(freshSnap, uid)
        }
        val friendSnap = try {
            db.collection("friendships").document(conversationId).get().await()
        } catch (_: Exception) {
            null
        }
        if (friendSnap == null || !friendSnap.exists()) {
            return Result.failure(
                IllegalStateException(
                    "Both users must follow each other before sending a message for the first time."
                )
            )
        }
        val friendUnfollowed = (friendSnap.get("unfollowedByUids") as? List<*>)
            ?.filterIsInstance<String>()
            .orEmpty()
        if (friendUnfollowed.isNotEmpty()) {
            val counts = readPostUnfollowCounts(freshSnap).toMutableMap()
            val mine = (counts[uid] ?: 0L).coerceAtLeast(0L)
            if (mine >= Conversation.MAX_MESSAGES_AFTER_UNFOLLOW.toLong()) {
                return Result.failure(
                    IllegalStateException(
                        "Message limit reached (${Conversation.MAX_MESSAGES_AFTER_UNFOLLOW}/${Conversation.MAX_MESSAGES_AFTER_UNFOLLOW}) after unfollow. Follow again to keep chatting."
                    )
                )
            }
            counts[uid] = mine + 1L
            return Result.success(counts)
        }
        return Result.success(null)
    }

    // --- PRIVATE INBOX ---
    fun observeConversations(uid: String): Flow<List<Conversation>> = flow {
        val path = "conversations"
        emitAll(
            db.collection("conversations")
                .whereArrayContains("participantIds", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Conversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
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

    fun observePrivateMessages(conversationId: String, uid: String): Flow<List<PrivateMessage>> = flow {
        val path = "conversations/$conversationId/messages"
        emitAll(
            db.collection("conversations").document(conversationId).collection("messages")
                .whereArrayContains("participantIds", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(PrivateMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt ?: Timestamp(0, 0) }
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

    suspend fun openOrCreateConversation(
        myProfile: UserProfile,
        otherUserId: String,
        otherUserName: String
    ): Result<Conversation> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val sorted = listOf(uid, otherUserId).sorted()
        val convId = sorted.joinToString("_")
        val convRef = db.collection("conversations").document(convId)
        val isFirst = sorted[0] == uid
        val myName = myProfile.publicPersonaName.ifBlank { "Vdaa_User" }.take(50)
        val peerName = otherUserName.ifBlank { "Vdaa_Friend" }.take(50)
        val user1 = if (isFirst) myName else peerName
        val user2 = if (isFirst) peerName else myName
        return try {
            val snap = convRef.get().await()
            val friendshipUnfollowed = try {
                val fSnap = db.collection("friendships").document(convId).get().await()
                if (fSnap.exists()) {
                    (fSnap.get("unfollowedByUids") as? List<*>)?.filterIsInstance<String>().orEmpty()
                } else emptyList()
            } catch (_: Exception) {
                emptyList()
            }
            val conversation = if (!snap.exists()) {
                convRef.set(
                    mapOf(
                        "participantIds" to sorted,
                        "user1Name" to user1,
                        "user2Name" to user2,
                        "lastMessage" to "Started a conversation",
                        "lastSenderId" to "",
                        "unreadByUids" to emptyList<String>(),
                        "blockedByUid" to "",
                        "blockedByName" to "",
                        "lastChanceUsed" to false,
                        "unfollowedByUids" to friendshipUnfollowed,
                        "postUnfollowMsgCounts" to emptyMap<String, Long>(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Conversation(
                    id = convId,
                    participantIds = sorted,
                    user1Name = user1,
                    user2Name = user2,
                    lastMessage = "Started a conversation",
                    lastSenderId = "",
                    unreadByUids = emptyList(),
                    unfollowedByUids = friendshipUnfollowed
                )
            } else {
                snap.toObject(Conversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: Conversation(
                        id = convId,
                        participantIds = sorted,
                        user1Name = user1,
                        user2Name = user2,
                        unfollowedByUids = friendshipUnfollowed
                    )
            }
            Result.success(conversation)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, convRef.path)
            Result.failure(e)
        }
    }

    suspend fun sendPrivateMessage(
        conversation: Conversation,
        sender: UserProfile,
        content: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val clean = content.trim().take(500)
        if (clean.isEmpty()) return Result.failure(IllegalArgumentException("Message cannot be empty."))
        val moderationCheck = HindiProfanityFilter.checkChatMessage(clean)
        if (moderationCheck.isBlocked) {
            return Result.failure(IllegalArgumentException(moderationCheck.message))
        }
        val convRef = db.collection("conversations").document(conversation.id)
        val msgRef = convRef.collection("messages").document()
        val unreadRecipients = conversation.participantIds.filter { it != uid }
        return try {
            val freshSnap = convRef.get().await()
            val freshBlockedBy = freshSnap.getString("blockedByUid").orEmpty()
            val freshBlockedByName = freshSnap.getString("blockedByName").orEmpty()
            val freshLastChanceUsed = freshSnap.getBoolean("lastChanceUsed") == true
            if (freshBlockedBy == uid) {
                return Result.failure(IllegalStateException("You blocked this user. Unblock to send messages."))
            }
            val isLastChanceMessage = freshBlockedBy.isNotBlank() && freshBlockedBy != uid
            if (isLastChanceMessage && freshLastChanceUsed) {
                return Result.failure(
                    IllegalStateException("You already used your last message because ${freshBlockedByName.ifBlank { "this user" }} blocked you.")
                )
            }
            val nextUnfollowCounts = verifyFollowAndUnfollowStep(conversation.id, freshSnap, uid)
                .getOrElse { return Result.failure(it) }
            val batch = db.batch()
            batch.set(
                msgRef,
                mapOf(
                    "conversationId" to conversation.id,
                    "participantIds" to conversation.participantIds,
                    "senderId" to uid,
                    "senderName" to sender.publicPersonaName.ifBlank { "Vdaa_User" }.take(50),
                    "content" to clean,
                    "messageType" to "text",
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            val convUpdates = mutableMapOf<String, Any>(
                "lastMessage" to clean.take(300),
                "lastSenderId" to uid,
                "unreadByUids" to unreadRecipients,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (isLastChanceMessage) {
                convUpdates["lastChanceUsed"] = true
            }
            if (nextUnfollowCounts != null) {
                convUpdates["postUnfollowMsgCounts"] = nextUnfollowCounts
            }
            batch.update(convRef, convUpdates)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, msgRef.path)
            Result.failure(e)
        }
    }

    suspend fun sendPrivateImageMessage(
        conversation: Conversation,
        sender: UserProfile,
        imageDataBase64: String,
        caption: String = ""
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (imageDataBase64.isBlank() || imageDataBase64.length > 250_000) {
            return Result.failure(IllegalArgumentException("Image could not be compressed under size limit."))
        }
        val cleanCaption = caption.trim().take(200)
        if (cleanCaption.isNotEmpty()) {
            val check = HindiProfanityFilter.checkChatMessage(cleanCaption)
            if (check.isBlocked) return Result.failure(IllegalArgumentException(check.message))
        }
        val convRef = db.collection("conversations").document(conversation.id)
        val msgRef = convRef.collection("messages").document()
        val unreadRecipients = conversation.participantIds.filter { it != uid }
        return try {
            val freshSnap = convRef.get().await()
            val freshBlockedBy = freshSnap.getString("blockedByUid").orEmpty()
            val freshBlockedByName = freshSnap.getString("blockedByName").orEmpty()
            val freshLastChanceUsed = freshSnap.getBoolean("lastChanceUsed") == true
            if (freshBlockedBy == uid) {
                return Result.failure(IllegalStateException("You blocked this user. Unblock to send images."))
            }
            val isLastChanceMessage = freshBlockedBy.isNotBlank() && freshBlockedBy != uid
            if (isLastChanceMessage && freshLastChanceUsed) {
                return Result.failure(
                    IllegalStateException("You already used your last message because ${freshBlockedByName.ifBlank { "this user" }} blocked you.")
                )
            }
            val nextUnfollowCounts = verifyFollowAndUnfollowStep(conversation.id, freshSnap, uid)
                .getOrElse { return Result.failure(it) }
            val batch = db.batch()
            batch.set(
                msgRef,
                mapOf(
                    "conversationId" to conversation.id,
                    "participantIds" to conversation.participantIds,
                    "senderId" to uid,
                    "senderName" to sender.publicPersonaName.ifBlank { "Vdaa_User" }.take(50),
                    "content" to cleanCaption.ifBlank { "Photo" },
                    "messageType" to "image",
                    "imageDataBase64" to imageDataBase64,
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            val convUpdates = mutableMapOf<String, Any>(
                "lastMessage" to (if (cleanCaption.isNotBlank()) "📷 $cleanCaption" else "📷 Photo").take(300),
                "lastSenderId" to uid,
                "unreadByUids" to unreadRecipients,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (isLastChanceMessage) {
                convUpdates["lastChanceUsed"] = true
            }
            if (nextUnfollowCounts != null) {
                convUpdates["postUnfollowMsgCounts"] = nextUnfollowCounts
            }
            batch.update(convRef, convUpdates)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, msgRef.path)
            Result.failure(e)
        }
    }

    suspend fun sendPrivateVoiceMessage(
        conversation: Conversation,
        sender: UserProfile,
        audioDataBase64: String,
        audioDurationMs: Long,
        audioMimeType: String = "audio/mp4"
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val cleanAudio = audioDataBase64.trim()
        val safeDurationMs = audioDurationMs.coerceIn(0L, 65_000L)
        if (cleanAudio.isBlank() || cleanAudio.length > 340_000) {
            return Result.failure(IllegalArgumentException("Voice message is too long (max 60s)."))
        }
        if (safeDurationMs < 500L) {
            return Result.failure(IllegalArgumentException("Hold the mic button longer to record a voice message."))
        }
        val cleanMime = audioMimeType.trim().ifBlank { "audio/mp4" }.take(40)
        val totalSec = safeDurationMs / 1000L
        val durationLabel = "%d:%02d".format(totalSec / 60L, totalSec % 60L)
        val convRef = db.collection("conversations").document(conversation.id)
        val msgRef = convRef.collection("messages").document()
        val unreadRecipients = conversation.participantIds.filter { it != uid }
        return try {
            val freshSnap = convRef.get().await()
            val freshBlockedBy = freshSnap.getString("blockedByUid").orEmpty()
            val freshBlockedByName = freshSnap.getString("blockedByName").orEmpty()
            val freshLastChanceUsed = freshSnap.getBoolean("lastChanceUsed") == true
            if (freshBlockedBy == uid) {
                return Result.failure(IllegalStateException("You blocked this user. Unblock to send voice messages."))
            }
            val isLastChanceMessage = freshBlockedBy.isNotBlank() && freshBlockedBy != uid
            if (isLastChanceMessage && freshLastChanceUsed) {
                return Result.failure(
                    IllegalStateException("You already used your last message because ${freshBlockedByName.ifBlank { "this user" }} blocked you.")
                )
            }
            val nextUnfollowCounts = verifyFollowAndUnfollowStep(conversation.id, freshSnap, uid)
                .getOrElse { return Result.failure(it) }
            val batch = db.batch()
            batch.set(
                msgRef,
                mapOf(
                    "conversationId" to conversation.id,
                    "participantIds" to conversation.participantIds,
                    "senderId" to uid,
                    "senderName" to sender.publicPersonaName.ifBlank { "Vdaa_User" }.take(50),
                    "content" to "Voice message ($durationLabel)",
                    "messageType" to "voice",
                    "audioDataBase64" to cleanAudio,
                    "audioDurationMs" to safeDurationMs,
                    "audioMimeType" to cleanMime,
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            val convUpdates = mutableMapOf<String, Any>(
                "lastMessage" to "🎤 Voice message ($durationLabel)".take(300),
                "lastSenderId" to uid,
                "unreadByUids" to unreadRecipients,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (isLastChanceMessage) {
                convUpdates["lastChanceUsed"] = true
            }
            if (nextUnfollowCounts != null) {
                convUpdates["postUnfollowMsgCounts"] = nextUnfollowCounts
            }
            batch.update(convRef, convUpdates)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, msgRef.path)
            Result.failure(e)
        }
    }

    suspend fun sendPrivateGifMessage(
        conversation: Conversation,
        sender: UserProfile,
        gifUrl: String = "",
        gifDataBase64: String = "",
        caption: String = ""
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val cleanUrl = gifUrl.trim()
        val cleanBase64 = gifDataBase64.trim()
        if (cleanUrl.isBlank() && cleanBase64.isBlank()) {
            return Result.failure(IllegalArgumentException("No GIF selected."))
        }
        if (cleanUrl.length > 600) {
            return Result.failure(IllegalArgumentException("GIF link is too long."))
        }
        if (cleanBase64.length > 250_000) {
            return Result.failure(IllegalArgumentException("GIF file is too large (max ~185 KB for device GIFs)."))
        }
        val cleanCaption = caption.trim().take(200)
        if (cleanCaption.isNotEmpty()) {
            val check = HindiProfanityFilter.checkChatMessage(cleanCaption)
            if (check.isBlocked) return Result.failure(IllegalArgumentException(check.message))
        }
        val convRef = db.collection("conversations").document(conversation.id)
        val msgRef = convRef.collection("messages").document()
        val unreadRecipients = conversation.participantIds.filter { it != uid }
        return try {
            val freshSnap = convRef.get().await()
            val freshBlockedBy = freshSnap.getString("blockedByUid").orEmpty()
            val freshBlockedByName = freshSnap.getString("blockedByName").orEmpty()
            val freshLastChanceUsed = freshSnap.getBoolean("lastChanceUsed") == true
            val gifStatus = freshSnap.getString("gifApprovalStatus").orEmpty().ifBlank { "off" }
            val gifRequesterId = freshSnap.getString("gifRequesterId").orEmpty()
            val gifApprovedById = freshSnap.getString("gifApprovedById").orEmpty()
            val gifMutuallyApproved = gifStatus == "accepted" &&
                gifRequesterId.isNotBlank() &&
                gifApprovedById.isNotBlank() &&
                gifRequesterId != gifApprovedById
            if (!gifMutuallyApproved) {
                return Result.failure(
                    IllegalStateException("GIFs require mutual approval. Request GIF access and wait for your friend to approve.")
                )
            }
            if (freshBlockedBy == uid) {
                return Result.failure(IllegalStateException("You blocked this user. Unblock to send GIFs."))
            }
            val isLastChanceMessage = freshBlockedBy.isNotBlank() && freshBlockedBy != uid
            if (isLastChanceMessage && freshLastChanceUsed) {
                return Result.failure(
                    IllegalStateException("You already used your last message because ${freshBlockedByName.ifBlank { "this user" }} blocked you.")
                )
            }
            val nextUnfollowCounts = verifyFollowAndUnfollowStep(conversation.id, freshSnap, uid)
                .getOrElse { return Result.failure(it) }
            val payload = mutableMapOf<String, Any>(
                "conversationId" to conversation.id,
                "participantIds" to conversation.participantIds,
                "senderId" to uid,
                "senderName" to sender.publicPersonaName.ifBlank { "Vdaa_User" }.take(50),
                "content" to cleanCaption.ifBlank { "GIF" },
                "messageType" to "gif",
                "read" to false,
                "createdAt" to FieldValue.serverTimestamp()
            )
            if (cleanUrl.isNotBlank()) {
                payload["gifUrl"] = cleanUrl
            }
            if (cleanBase64.isNotBlank()) {
                payload["imageDataBase64"] = cleanBase64
            }
            val batch = db.batch()
            batch.set(msgRef, payload)
            val convUpdates = mutableMapOf<String, Any>(
                "lastMessage" to (if (cleanCaption.isNotBlank()) "🎞️ $cleanCaption" else "🎞️ GIF").take(300),
                "lastSenderId" to uid,
                "unreadByUids" to unreadRecipients,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (isLastChanceMessage) {
                convUpdates["lastChanceUsed"] = true
            }
            if (nextUnfollowCounts != null) {
                convUpdates["postUnfollowMsgCounts"] = nextUnfollowCounts
            }
            batch.update(convRef, convUpdates)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, msgRef.path)
            Result.failure(e)
        }
    }

    suspend fun sendScreenshotAlert(
        conversation: Conversation,
        taker: UserProfile
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val takerName = taker.publicPersonaName.ifBlank { "User" }.take(50)
        val alertText = "Screenshot taken by $takerName"
        val convRef = db.collection("conversations").document(conversation.id)
        val msgRef = convRef.collection("messages").document()
        val peerId = conversation.participantIds.firstOrNull { it != uid }.orEmpty()
        return try {
            val batch = db.batch()
            batch.set(
                msgRef,
                mapOf(
                    "conversationId" to conversation.id,
                    "participantIds" to conversation.participantIds,
                    "senderId" to uid,
                    "senderName" to takerName,
                    "content" to alertText,
                    "messageType" to "screenshot_alert",
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            // Notify BOTH participants in-app
            val targets = listOf(uid, peerId).filter { it.isNotBlank() }.distinct()
            targets.forEach { targetUid ->
                val notifRef = db.collection("users").document(targetUid).collection("notifications").document()
                batch.set(
                    notifRef,
                    mapOf(
                        "userId" to targetUid,
                        "type" to "screenshot_alert",
                        "title" to "Chat Screenshot Alert",
                        "body" to alertText.take(240),
                        "actorId" to uid,
                        "actorName" to takerName,
                        "read" to false,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, msgRef.path)
            Result.failure(e)
        }
    }

    // --- CONVERSATION TYPING INDICATORS ---
    suspend fun setConversationTyping(conversationId: String, displayName: String, typing: Boolean) {
        val uid = auth.currentUser?.uid ?: return
        if (conversationId.isBlank()) return
        val typingRef = db.collection("conversations").document(conversationId)
            .collection("typing").document(uid)
        try {
            if (!typing) {
                typingRef.delete().await()
            } else {
                typingRef.set(
                    mapOf(
                        "userId" to uid,
                        "displayName" to displayName.trim().ifBlank { "Friend" }.take(50),
                        "typing" to true,
                        "updatedAtEpochMs" to System.currentTimeMillis(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        } catch (_: Exception) {
        }
    }

    fun observeConversationTyping(conversationId: String): Flow<List<TypingStatus>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("conversations").document(conversationId)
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

    suspend fun sendRoomInviteMessage(
        conversation: Conversation,
        sender: UserProfile,
        room: VoiceRoom,
        note: String = ""
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val cleanTitle = room.title.ifBlank { "Vdaa Voice Room" }.take(80)
        val cleanNote = note.trim().take(200)
        if (cleanNote.isNotEmpty()) {
            val check = HindiProfanityFilter.checkChatMessage(cleanNote)
            if (check.isBlocked) {
                return Result.failure(IllegalArgumentException(check.message))
            }
        }
        val contentText = if (cleanNote.isNotBlank()) {
            cleanNote
        } else {
            "Join me live in \"$cleanTitle\"!"
        }.take(500)
        val convRef = db.collection("conversations").document(conversation.id)
        val msgRef = convRef.collection("messages").document()
        val unreadRecipients = conversation.participantIds.filter { it != uid }
        return try {
            val freshSnap = convRef.get().await()
            val freshBlockedBy = freshSnap.getString("blockedByUid").orEmpty()
            val freshBlockedByName = freshSnap.getString("blockedByName").orEmpty()
            val freshLastChanceUsed = freshSnap.getBoolean("lastChanceUsed") == true
            if (freshBlockedBy == uid) {
                return Result.failure(IllegalStateException("You blocked this user. Unblock to send room invites."))
            }
            val isLastChanceMessage = freshBlockedBy.isNotBlank() && freshBlockedBy != uid
            if (isLastChanceMessage && freshLastChanceUsed) {
                return Result.failure(
                    IllegalStateException("You already used your last message because ${freshBlockedByName.ifBlank { "this user" }} blocked you.")
                )
            }
            val nextUnfollowCounts = verifyFollowAndUnfollowStep(conversation.id, freshSnap, uid)
                .getOrElse { return Result.failure(it) }
            val batch = db.batch()
            batch.set(
                msgRef,
                mapOf(
                    "conversationId" to conversation.id,
                    "participantIds" to conversation.participantIds,
                    "senderId" to uid,
                    "senderName" to sender.publicPersonaName.ifBlank { "Vdaa_User" }.take(50),
                    "content" to contentText,
                    "messageType" to "room_invite",
                    "roomId" to room.id.take(128),
                    "roomTitle" to cleanTitle,
                    "roomCode" to room.roomCode.take(16),
                    "roomThemeId" to room.backgroundThemeId.ifBlank { "midnight_obsidian" }.take(40),
                    "roomCategory" to room.category.ifBlank { "Chill" }.take(30),
                    "roomMemberCount" to room.memberCount.coerceIn(0L, 50L),
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            val convUpdates = mutableMapOf<String, Any>(
                "lastMessage" to "🎙️ Room Invite: $cleanTitle".take(300),
                "lastSenderId" to uid,
                "unreadByUids" to unreadRecipients,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (isLastChanceMessage) {
                convUpdates["lastChanceUsed"] = true
            }
            if (nextUnfollowCounts != null) {
                convUpdates["postUnfollowMsgCounts"] = nextUnfollowCounts
            }
            batch.update(convRef, convUpdates)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, msgRef.path)
            Result.failure(e)
        }
    }

    suspend fun markConversationRead(conversationId: String, uid: String): Result<Unit> {
        val convRef = db.collection("conversations").document(conversationId)
        return try {
            db.runTransaction { tx ->
                val snap = tx.get(convRef)
                if (!snap.exists()) return@runTransaction
                val rawUnread = snap.get("unreadByUids") as? List<*> ?: emptyList<Any>()
                val currentUnread = rawUnread.filterIsInstance<String>()
                if (uid in currentUnread) {
                    tx.update(convRef, "unreadByUids", currentUnread.filter { it != uid })
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, convRef.path)
            Result.failure(e)
        }
    }

    /**
     * Marks specific incoming messages (sent by the other participant) as read in Firestore,
     * setting `read = true` and `readAt = serverTimestamp()` so the sender sees accurate blue ticks.
     */
    suspend fun markMessagesRead(
        conversationId: String,
        uid: String,
        messageIds: List<String>
    ): Result<Unit> {
        if (messageIds.isEmpty()) return Result.success(Unit)
        val convRef = db.collection("conversations").document(conversationId)
        return try {
            messageIds.distinct().chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { msgId ->
                    val msgRef = convRef.collection("messages").document(msgId)
                    batch.update(
                        msgRef,
                        mapOf(
                            "read" to true,
                            "readAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.commit().await()
            }
            markConversationRead(conversationId, uid)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "${convRef.path}/messages")
            Result.failure(e)
        }
    }

    // --- SHARED INBOX TV CO-BROWSE (PEER ACCEPTANCE REQUIRED) ---
    suspend fun startCoBrowseRequest(
        conversation: Conversation,
        initiator: UserProfile,
        rawUrlOrQuery: String = com.example.ui.components.PrivateBrowserUrlResolver.DEFAULT_HOME_URL
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (conversation.blockedByUid.isNotBlank()) {
            return Result.failure(IllegalStateException("Shared TV Browser is unavailable in a blocked conversation."))
        }
        val safeUrl = com.example.ui.components.PrivateBrowserUrlResolver.resolveSafeUrl(
            rawUrlOrQuery.ifBlank { com.example.ui.components.PrivateBrowserUrlResolver.DEFAULT_HOME_URL }
        )?.take(1000) ?: return Result.failure(
            IllegalArgumentException("Enter a valid public website URL or search phrase.")
        )
        val myName = initiator.publicPersonaName.trim().ifBlank { "Friend" }.take(50)
        val convRef = db.collection("conversations").document(conversation.id)
        return try {
            convRef.update(
                mapOf(
                    "coBrowseStatus" to "pending",
                    "coBrowseInitiatorId" to uid,
                    "coBrowseInitiatorName" to myName,
                    "coBrowseAcceptedBy" to "",
                    "coBrowseUrl" to safeUrl,
                    "coBrowseUpdatedBy" to uid,
                    "coBrowseUpdatedByName" to myName,
                    "coBrowseNonce" to System.currentTimeMillis(),
                    "coBrowsePlaying" to false,
                    "coBrowsePositionSec" to 0L,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(safeUrl)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, convRef.path)
            Result.failure(e)
        }
    }

    suspend fun acceptCoBrowseRequest(
        conversation: Conversation,
        acceptor: UserProfile
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (!conversation.isCoBrowseIncomingInviteFor(uid)) {
            return Result.failure(IllegalStateException("No incoming Shared TV request to accept."))
        }
        val myName = acceptor.publicPersonaName.trim().ifBlank { "Friend" }.take(50)
        val convRef = db.collection("conversations").document(conversation.id)
        return try {
            convRef.update(
                mapOf(
                    "coBrowseStatus" to "accepted",
                    "coBrowseAcceptedBy" to uid,
                    "coBrowseUpdatedBy" to uid,
                    "coBrowseUpdatedByName" to myName,
                    "coBrowseNonce" to System.currentTimeMillis(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, convRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateCoBrowseUrl(
        conversation: Conversation,
        actor: UserProfile,
        rawUrlOrQuery: String
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (conversation.coBrowseInitiatorId.isNotBlank() && conversation.coBrowseInitiatorId != uid) {
            val hostLabel = conversation.coBrowseInitiatorName.ifBlank { "the TV host" }
            return Result.failure(IllegalStateException("Viewer mode: only $hostLabel can search or control this TV."))
        }
        val safeUrl = com.example.ui.components.PrivateBrowserUrlResolver.resolveSafeUrl(rawUrlOrQuery)?.take(1000)
            ?: return Result.failure(IllegalArgumentException("Blocked unsafe or local URL. Enter a public website or search term."))
        val myName = actor.publicPersonaName.trim().ifBlank { "Friend" }.take(50)
        val convRef = db.collection("conversations").document(conversation.id)
        return try {
            convRef.update(
                mapOf(
                    "coBrowseUrl" to safeUrl,
                    "coBrowseUpdatedBy" to uid,
                    "coBrowseUpdatedByName" to myName,
                    "coBrowseNonce" to System.currentTimeMillis(),
                    "coBrowsePlaying" to false,
                    "coBrowsePositionSec" to 0L,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(safeUrl)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, convRef.path)
            Result.failure(e)
        }
    }

    suspend fun syncCoBrowsePlayback(
        conversation: Conversation,
        actor: UserProfile,
        playing: Boolean,
        positionSec: Long
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (!conversation.isCoBrowseAcceptedForBoth()) {
            return Result.failure(IllegalStateException("Shared TV session is not active yet."))
        }
        if (conversation.coBrowseInitiatorId != uid) {
            return Result.failure(IllegalStateException("Viewer mode: only the TV host can control playback."))
        }
        val myName = actor.publicPersonaName.trim().ifBlank { "Friend" }.take(50)
        val convRef = db.collection("conversations").document(conversation.id)
        return try {
            convRef.update(
                mapOf(
                    "coBrowsePlaying" to playing,
                    "coBrowsePositionSec" to positionSec.coerceIn(0L, 86400L),
                    "coBrowseUpdatedBy" to uid,
                    "coBrowseUpdatedByName" to myName,
                    "coBrowseNonce" to System.currentTimeMillis(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, convRef.path)
            Result.failure(e)
        }
    }

    suspend fun closeCoBrowseSession(
        conversation: Conversation,
        actor: UserProfile
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val myName = actor.publicPersonaName.trim().ifBlank { "Friend" }.take(50)
        val convRef = db.collection("conversations").document(conversation.id)
        return try {
            convRef.update(
                mapOf(
                    "coBrowseStatus" to "off",
                    "coBrowseInitiatorId" to "",
                    "coBrowseInitiatorName" to "",
                    "coBrowseAcceptedBy" to "",
                    "coBrowseUrl" to "",
                    "coBrowseUpdatedBy" to uid,
                    "coBrowseUpdatedByName" to myName,
                    "coBrowseNonce" to System.currentTimeMillis(),
                    "coBrowsePlaying" to false,
                    "coBrowsePositionSec" to 0L,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, convRef.path)
            Result.failure(e)
        }
    }

    // --- MUTUAL INBOX GIF APPROVAL (FRIEND A REQUESTS -> FRIEND B APPROVES -> BOTH CAN SEND) ---
    suspend fun requestGifApproval(
        conversation: Conversation,
        requester: UserProfile
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (conversation.blockedByUid.isNotBlank()) {
            return Result.failure(IllegalStateException("GIF requests are unavailable in a blocked conversation."))
        }
        val myName = requester.publicPersonaName.trim().ifBlank { "Friend" }.take(50)
        val convRef = db.collection("conversations").document(conversation.id)
        return try {
            convRef.update(
                mapOf(
                    "gifApprovalStatus" to "pending",
                    "gifRequesterId" to uid,
                    "gifRequesterName" to myName,
                    "gifApprovedById" to "",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, convRef.path)
            Result.failure(e)
        }
    }

    suspend fun respondGifApproval(
        conversation: Conversation,
        accept: Boolean
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (accept && !conversation.isGifIncomingRequestFor(uid)) {
            return Result.failure(IllegalStateException("No incoming GIF approval request from your friend."))
        }
        val convRef = db.collection("conversations").document(conversation.id)
        return try {
            val updates = if (accept) {
                mapOf(
                    "gifApprovalStatus" to "accepted",
                    "gifApprovedById" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            } else {
                mapOf(
                    "gifApprovalStatus" to "off",
                    "gifRequesterId" to "",
                    "gifRequesterName" to "",
                    "gifApprovedById" to "",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            }
            convRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, convRef.path)
            Result.failure(e)
        }
    }

    suspend fun disableGifApproval(conversation: Conversation): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (uid !in conversation.participantIds) {
            return Result.failure(IllegalStateException("Not a participant of this chat."))
        }
        val convRef = db.collection("conversations").document(conversation.id)
        return try {
            convRef.update(
                mapOf(
                    "gifApprovalStatus" to "off",
                    "gifRequesterId" to "",
                    "gifRequesterName" to "",
                    "gifApprovedById" to "",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, convRef.path)
            Result.failure(e)
        }
    }

    // --- 5-MINUTE MESSAGE EDIT & DELETE FOR EVERYONE (WHATSAPP STYLE) ---
    suspend fun editPrivateMessage(
        conversation: Conversation,
        message: PrivateMessage,
        newContent: String,
        isLatestMessage: Boolean
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (message.senderId != uid) {
            return Result.failure(IllegalStateException("You can only edit your own messages."))
        }
        if (message.deletedForEveryone) {
            return Result.failure(IllegalStateException("Deleted messages cannot be edited."))
        }
        if (message.messageType != "text") {
            return Result.failure(IllegalStateException("Only text messages can be edited."))
        }
        if (!message.isWithinFiveMinutes()) {
            return Result.failure(IllegalStateException("Messages can only be edited within 5 minutes of sending."))
        }
        val clean = newContent.trim().take(500)
        if (clean.isEmpty()) {
            return Result.failure(IllegalArgumentException("Edited message cannot be empty."))
        }
        val moderationCheck = HindiProfanityFilter.checkChatMessage(clean)
        if (moderationCheck.isBlocked) {
            return Result.failure(IllegalArgumentException(moderationCheck.message))
        }
        val convRef = db.collection("conversations").document(conversation.id)
        val msgRef = convRef.collection("messages").document(message.id)
        return try {
            val batch = db.batch()
            batch.update(
                msgRef,
                mapOf(
                    "content" to clean,
                    "edited" to true,
                    "editedAt" to FieldValue.serverTimestamp()
                )
            )
            if (isLatestMessage) {
                batch.update(
                    convRef,
                    mapOf(
                        "lastMessage" to clean.take(300),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, msgRef.path)
            Result.failure(e)
        }
    }

    suspend fun deletePrivateMessageForEveryone(
        conversation: Conversation,
        message: PrivateMessage,
        isLatestMessage: Boolean
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (message.senderId != uid) {
            return Result.failure(IllegalStateException("You can only delete your own messages."))
        }
        if (message.deletedForEveryone) {
            return Result.failure(IllegalStateException("Message is already deleted."))
        }
        if (message.messageType == "screenshot_alert") {
            return Result.failure(IllegalStateException("System security alerts cannot be deleted."))
        }
        if (!message.isWithinFiveMinutes()) {
            return Result.failure(IllegalStateException("Messages can only be deleted for everyone within 5 minutes of sending."))
        }
        val convRef = db.collection("conversations").document(conversation.id)
        val msgRef = convRef.collection("messages").document(message.id)
        return try {
            val batch = db.batch()
            batch.update(
                msgRef,
                mapOf(
                    "content" to "This message was deleted",
                    "messageType" to "text",
                    "imageDataBase64" to "",
                    "gifUrl" to "",
                    "audioDataBase64" to "",
                    "audioDurationMs" to 0L,
                    "roomId" to "",
                    "roomTitle" to "",
                    "roomCode" to "",
                    "deletedForEveryone" to true,
                    "deletedAt" to FieldValue.serverTimestamp()
                )
            )
            if (isLatestMessage) {
                batch.update(
                    convRef,
                    mapOf(
                        "lastMessage" to "🚫 This message was deleted",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, msgRef.path)
            Result.failure(e)
        }
    }

    // --- BLOCKING & REPORTS ---
    fun observeBlocks(uid: String): Flow<List<UserBlock>> = flow {
        val path = "users/$uid/blocks"
        emitAll(
            db.collection("users").document(uid).collection("blocks")
                .snapshots()
                .map { snap -> snap.toObjects(UserBlock::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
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

    suspend fun blockUser(
        targetUid: String,
        targetUsername: String,
        myDisplayName: String = ""
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (targetUid.isBlank()) return Result.failure(IllegalArgumentException("Invalid user."))
        val blockRef = db.collection("users").document(uid).collection("blocks").document(targetUid)
        val sorted = listOf(uid, targetUid).sorted()
        val convId = sorted.joinToString("_")
        val convRef = db.collection("conversations").document(convId)
        val cleanMyName = myDisplayName.trim().ifBlank { "User" }.take(50)
        val cleanTargetName = targetUsername.trim().ifBlank { "Vdaa_User" }.take(50)
        return try {
            if (!blockRef.get().await().exists()) {
                blockRef.set(
                    mapOf(
                        "userId" to uid,
                        "blockedUserId" to targetUid,
                        "blockedUsername" to cleanTargetName,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            // Blocking ALWAYS unfollows & removes the friendship from BOTH ends
            try {
                val friendRef = db.collection("friendships").document(convId)
                if (friendRef.get().await().exists()) {
                    friendRef.delete().await()
                }
            } catch (_: Exception) {
            }
            try {
                val reqRef = db.collection("friend_requests").document(convId)
                if (reqRef.get().await().exists()) {
                    reqRef.delete().await()
                }
            } catch (_: Exception) {
            }
            // Mark the shared conversation so the blocked friend gets 1 last-chance message
            try {
                val convSnap = convRef.get().await()
                if (convSnap.exists()) {
                    convRef.update(
                        mapOf(
                            "blockedByUid" to uid,
                            "blockedByName" to cleanMyName,
                            "lastChanceUsed" to false,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } else {
                    val isFirst = sorted[0] == uid
                    convRef.set(
                        mapOf(
                            "participantIds" to sorted,
                            "user1Name" to if (isFirst) cleanMyName else cleanTargetName,
                            "user2Name" to if (isFirst) cleanTargetName else cleanMyName,
                            "lastMessage" to "Blocked",
                            "lastSenderId" to "",
                            "unreadByUids" to emptyList<String>(),
                            "blockedByUid" to uid,
                            "blockedByName" to cleanMyName,
                            "lastChanceUsed" to false,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            } catch (_: Exception) {
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, blockRef.path)
            Result.failure(e)
        }
    }

    suspend fun unblockUser(targetUid: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val blockRef = db.collection("users").document(uid).collection("blocks").document(targetUid)
        val convId = listOf(uid, targetUid).sorted().joinToString("_")
        val convRef = db.collection("conversations").document(convId)
        return try {
            blockRef.delete().await()
            try {
                val convSnap = convRef.get().await()
                if (convSnap.exists() && convSnap.getString("blockedByUid") == uid) {
                    convRef.update(
                        mapOf(
                            "blockedByUid" to "",
                            "blockedByName" to "",
                            "lastChanceUsed" to false,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            } catch (_: Exception) {
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, blockRef.path)
            Result.failure(e)
        }
    }

    suspend fun submitReport(targetId: String, roomId: String, reason: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val clean = reason.trim().take(300)
        if (clean.length < 3) return Result.failure(IllegalArgumentException("Please describe the issue."))
        val repRef = db.collection("reports").document()
        return try {
            repRef.set(
                mapOf(
                    "reporterId" to uid,
                    "targetId" to targetId,
                    "roomId" to roomId,
                    "reason" to clean,
                    "status" to "open",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, repRef.path)
            Result.failure(e)
        }
    }

    fun observeReportsForAdmin(): Flow<List<ModerationReport>> = flow {
        val uid = requireUserId()
        val path = "reports"
        emitAll(
            db.collection("reports")
                .snapshots()
                .map { snap ->
                    snap.toObjects(ModerationReport::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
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

    suspend fun resolveReport(reportId: String): Result<Unit> {
        requireUserId()
        val repRef = db.collection("reports").document(reportId)
        return try {
            repRef.update(
                mapOf(
                    "status" to "resolved",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, repRef.path)
            Result.failure(e)
        }
    }

    // --- 1-TO-1 VOICE CALL VIRTUAL GIFTING ---
    fun observeCallGifts(callId: String, uid: String): Flow<List<CallGiftEvent>> = flow {
        val currentUid = requireUserId()
        val path = "call_sessions/$callId/gifts"
        emitAll(
            db.collection("call_sessions").document(callId).collection("gifts")
                .whereArrayContains("participantIds", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(CallGiftEvent::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt ?: Timestamp(0, 0) }
                        .takeLast(40)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == currentUid) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun sendGiftInCall(
        session: CallSession,
        sender: UserProfile,
        receiverId: String,
        receiverName: String,
        gift: GiftItem,
        isSafetyAdminBypass: Boolean = false
    ): Result<CallGiftEvent> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (session.id.isBlank() || receiverId.isBlank() || receiverId == uid) {
            return Result.failure(IllegalArgumentException("Invalid call gift recipient."))
        }
        val participantIds = listOf(uid, receiverId).sorted()
        val walletRef = db.collection("users").document(uid).collection("private").document("wallet")
        val txRef = db.collection("users").document(uid).collection("wallet_transactions").document()
        val profileRef = db.collection("profiles").document(uid)
        val giftRef = db.collection("call_sessions").document(session.id).collection("gifts").document()
        val giftCost = if (isSafetyAdminBypass) 0L else gift.coins.coerceIn(0L, 10_000L)
        val senderNameSafe = sender.publicPersonaName.trim().ifBlank { "Vdaa_Caller" }.take(50)
        val receiverNameSafe = receiverName.trim().ifBlank { "Partner" }.take(50)
        val giftNameSafe = gift.name.trim().ifBlank { "Gift" }.take(50)
        val xpBonusSafe = gift.xpBonus.coerceIn(0L, 25L)

        return try {
            db.runTransaction { tx ->
                val walletSnap = if (giftCost > 0L) tx.get(walletRef) else null
                val profSnap = tx.get(profileRef)

                if (giftCost > 0L && walletSnap != null) {
                    val balance = (walletSnap.getLong("coinBalance") ?: 0L).coerceAtLeast(0L)
                    val spent = (walletSnap.getLong("totalSpentCoins") ?: 0L).coerceAtLeast(0L)
                    if (!walletSnap.exists() || balance < giftCost) {
                        throw IllegalStateException("Insufficient coins ($balance available, $giftCost needed). Claim daily check-in coins or top up!")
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
                            "description" to "Call gift ${gift.emoji} $giftNameSafe to $receiverNameSafe".take(120),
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
                    giftRef,
                    mapOf(
                        "callId" to session.id,
                        "participantIds" to participantIds,
                        "senderId" to uid,
                        "senderName" to senderNameSafe,
                        "receiverId" to receiverId,
                        "receiverName" to receiverNameSafe,
                        "giftId" to gift.id.ifBlank { "gift_custom" }.take(40),
                        "giftName" to giftNameSafe,
                        "giftEmoji" to gift.emoji.ifBlank { "🎁" }.take(16),
                        "giftCoins" to giftCost,
                        "xpBonus" to xpBonusSafe,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()

            // Notify call partner
            try {
                val costLabel = if (giftCost > 0L) "($giftCost coins)" else "(Free Gift)"
                db.collection("users").document(receiverId).collection("notifications").document()
                    .set(
                        mapOf(
                            "userId" to receiverId,
                            "type" to "gift_received",
                            "title" to "${gift.emoji} Voice Call Gift!".take(80),
                            "body" to "$senderNameSafe sent you ${gift.name} during your call $costLabel".take(240),
                            "actorId" to uid,
                            "actorName" to senderNameSafe,
                            "read" to false,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
            } catch (_: Exception) {
            }

            Result.success(
                CallGiftEvent(
                    id = giftRef.id,
                    callId = session.id,
                    participantIds = participantIds,
                    senderId = uid,
                    senderName = senderNameSafe,
                    receiverId = receiverId,
                    receiverName = receiverNameSafe,
                    giftId = gift.id,
                    giftName = gift.name,
                    giftEmoji = gift.emoji,
                    giftCoins = giftCost,
                    xpBonus = xpBonusSafe
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, giftRef.path)
            Result.failure(e)
        }
    }

    fun observeReconnectRequests(uid: String): Flow<List<CallReconnectRequest>> = flow {
        emitAll(
            db.collection("call_reconnects")
                .whereArrayContains("participantIds", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(CallReconnectRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, "call_reconnects")
                    }
                    emit(emptyList())
                }
        )
    }

    /**
     * Mutual "Reconnect Last Caller" handshake:
     * - Writes the current user's reconnect intent to `call_reconnects/{pairId}` (2-minute window).
     * - If the other user is ALREADY actively trying to reconnect within the active window,
     *   atomically creates an immediately active random CallSession for both users!
     */
    suspend fun requestReconnectLastCaller(
        myProfile: UserProfile,
        partnerId: String,
        partnerName: String
    ): Result<String?> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (partnerId.isBlank() || partnerId == uid) {
            return Result.failure(IllegalStateException("No previous random caller available to reconnect."))
        }
        val sortedPair = listOf(uid, partnerId).sorted()
        val pairId = sortedPair.joinToString("_")
        val reconnectRef = db.collection("call_reconnects").document(pairId)
        val myCleanName = myProfile.publicPersonaName.ifBlank { "Vdaa_User" }.take(50)
        val partnerCleanName = partnerName.ifBlank { "Last Caller" }.take(50)
        val user1Id = sortedPair[0]
        val user2Id = sortedPair[1]
        val user1Name = if (user1Id == uid) myCleanName else partnerCleanName
        val user2Name = if (user2Id == uid) myCleanName else partnerCleanName
        val nowMs = System.currentTimeMillis()
        val expiresAtMs = nowMs + CallReconnectRequest.RECONNECT_WINDOW_MS

        return try {
            val matchedCallId = db.runTransaction { tx ->
                val snap = tx.get(reconnectRef)
                val existing = if (snap.exists()) {
                    snap.toObject(CallReconnectRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } else {
                    null
                }
                val activeRequesters = if (existing != null && existing.isActiveWindow(nowMs)) {
                    existing.requesterUids.filter { it.isNotBlank() }.distinct()
                } else {
                    emptyList()
                }
                val partnerAlreadyWaiting = partnerId in activeRequesters &&
                    existing?.callSessionId.isNullOrBlank()

                if (partnerAlreadyWaiting) {
                    val callRef = db.collection("call_sessions").document()
                    val callId = callRef.id
                    val confName = "vdaa-reconnect-${callId.take(10).lowercase()}"
                    tx.set(
                        callRef,
                        mapOf(
                            "callType" to "random",
                            "conferenceName" to confName,
                            "participantIds" to listOf(partnerId, uid),
                            "callerId" to partnerId,
                            "calleeId" to uid,
                            "callerName" to partnerCleanName,
                            "calleeName" to myCleanName,
                            "callerAccepted" to true,
                            "calleeAccepted" to true,
                            "status" to "active",
                            "durationSeconds" to 0L,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    tx.update(
                        reconnectRef,
                        mapOf(
                            "requesterUids" to listOf(partnerId, uid),
                            "user1Name" to user1Name,
                            "user2Name" to user2Name,
                            "callSessionId" to callId,
                            "expiresAtEpochMs" to expiresAtMs,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    callId
                } else {
                    if (snap.exists()) {
                        tx.update(
                            reconnectRef,
                            mapOf(
                                "requesterUids" to listOf(uid),
                                "user1Name" to user1Name,
                                "user2Name" to user2Name,
                                "callSessionId" to "",
                                "expiresAtEpochMs" to expiresAtMs,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    } else {
                        tx.set(
                            reconnectRef,
                            mapOf(
                                "participantIds" to sortedPair,
                                "requesterUids" to listOf(uid),
                                "user1Id" to user1Id,
                                "user1Name" to user1Name,
                                "user2Id" to user2Id,
                                "user2Name" to user2Name,
                                "callSessionId" to "",
                                "expiresAtEpochMs" to expiresAtMs,
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                    null
                }
            }.await()
            Result.success(matchedCallId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, reconnectRef.path)
            Result.failure(e)
        }
    }

    suspend fun cancelReconnectLastCaller(partnerId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (partnerId.isBlank()) return Result.success(Unit)
        val pairId = listOf(uid, partnerId).sorted().joinToString("_")
        val reconnectRef = db.collection("call_reconnects").document(pairId)
        return try {
            db.runTransaction { tx ->
                val snap = tx.get(reconnectRef)
                if (!snap.exists()) return@runTransaction
                val existing = snap.toObject(CallReconnectRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                val remaining = existing?.requesterUids?.filter { it != uid }.orEmpty()
                if (remaining.isEmpty()) {
                    tx.delete(reconnectRef)
                } else {
                    tx.update(
                        reconnectRef,
                        mapOf(
                            "requesterUids" to remaining,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, reconnectRef.path)
            Result.failure(e)
        }
    }

    // --- ONE-BOND PARTNER TRUST & 24-HOUR UNLINK SYSTEM ---
    fun observeMyPartnerBonds(uid: String): Flow<List<PartnerBond>> = flow {
        val path = "partner_bonds"
        emitAll(
            db.collection("partner_bonds")
                .whereArrayContains("participantIds", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(PartnerBond::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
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

    suspend fun sendBondRequest(
        myProfile: UserProfile,
        partnerId: String,
        partnerName: String
    ): Result<PartnerBond> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (partnerId.isBlank() || partnerId == uid) {
            return Result.failure(IllegalArgumentException("Select another member to bond with."))
        }
        val myCleanName = myProfile.publicPersonaName.ifBlank { "Voktalk User" }.take(50)
        val partnerCleanName = partnerName.ifBlank { "Partner" }.take(50)
        return try {
            // Check One-Bond Rule across my existing partner_bonds
            val myBondsSnap = db.collection("partner_bonds")
                .whereArrayContains("participantIds", uid)
                .get()
                .await()
            val myBonds = myBondsSnap.toObjects(PartnerBond::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            val existingLive = myBonds.firstOrNull {
                it.status == PartnerBond.STATUS_ACTIVE ||
                    it.status == PartnerBond.STATUS_COOLING_OFF ||
                    it.status == PartnerBond.STATUS_PENDING
            }
            if (existingLive != null) {
                val existingOtherId = existingLive.otherPartnerId(uid)
                if (existingOtherId == partnerId) {
                    return Result.failure(IllegalStateException("A bond or pending request already exists with $partnerCleanName."))
                }
                // Rule 13: Immediately alert existing bonded partner if user attempts to form another bond
                if (existingOtherId.isNotBlank()) {
                    sendTrustNotification(
                        targetUid = existingOtherId,
                        type = "bond_request",
                        title = "Bond Request / Status Change Alert",
                        body = "$myCleanName attempted to send a new Loyal Bond request to another user.",
                        actorName = myCleanName
                    )
                }
                return Result.failure(
                    IllegalStateException("One-Bond Rule: Only 1 partner bond allowed at a time. Your current partner has been notified.")
                )
            }

            // Verify target profile is not already bonded
            val targetSnap = db.collection("profiles").document(partnerId).get().await()
            val targetStatus = targetSnap.getString("relationshipStatus").orEmpty()
            val targetPartner = targetSnap.getString("bondedPartnerId").orEmpty()
            if (targetStatus in setOf(UserProfile.REL_BONDED, UserProfile.REL_COOLING_OFF_UNLINK) &&
                targetPartner.isNotBlank() &&
                targetPartner != uid
            ) {
                return Result.failure(
                    IllegalStateException("$partnerCleanName is already in an active bond with someone else.")
                )
            }

            val sortedPair = listOf(uid, partnerId).sorted()
            val bondId = sortedPair.joinToString("_")
            val bondRef = db.collection("partner_bonds").document(bondId)
            val existingDoc = bondRef.get().await()
            val payload = mapOf(
                "participantIds" to sortedPair,
                "requesterId" to uid,
                "requesterName" to myCleanName,
                "partnerId" to partnerId,
                "partnerName" to partnerCleanName,
                "status" to PartnerBond.STATUS_PENDING,
                "sanctuaryRoomId" to "",
                "unlinkRequestedBy" to "",
                "unlinkRequestedAtEpochMs" to 0L,
                "unlinkEffectiveAtEpochMs" to 0L,
                "shieldOffByUid" to "",
                "shieldOffAtEpochMs" to 0L,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (existingDoc.exists()) {
                bondRef.update(payload).await()
            } else {
                bondRef.set(payload + ("createdAt" to FieldValue.serverTimestamp())).await()
            }

            sendTrustNotification(
                targetUid = partnerId,
                type = "bond_request",
                title = "💞 Loyal Bond Request",
                body = "$myCleanName wants to form an exclusive Loyal Bond & Couple Sanctuary with you.",
                actorName = myCleanName
            )

            Result.success(
                PartnerBond(
                    id = bondId,
                    participantIds = sortedPair,
                    requesterId = uid,
                    requesterName = myCleanName,
                    partnerId = partnerId,
                    partnerName = partnerCleanName,
                    status = PartnerBond.STATUS_PENDING
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "partner_bonds")
            Result.failure(e)
        }
    }

    suspend fun respondToBondRequest(
        bond: PartnerBond,
        myProfile: UserProfile,
        accept: Boolean
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val myCleanName = myProfile.publicPersonaName.ifBlank { "Partner" }.take(50)
        val bondRef = db.collection("partner_bonds").document(bond.id)
        return try {
            if (accept) {
                // Enforce One-Bond Rule before accepting
                val myBonds = db.collection("partner_bonds")
                    .whereArrayContains("participantIds", uid)
                    .get()
                    .await()
                    .toObjects(PartnerBond::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                val otherLive = myBonds.firstOrNull {
                    it.id != bond.id && (it.status == PartnerBond.STATUS_ACTIVE || it.status == PartnerBond.STATUS_COOLING_OFF)
                }
                if (otherLive != null) {
                    val existingPartner = otherLive.otherPartnerId(uid)
                    if (existingPartner.isNotBlank()) {
                        sendTrustNotification(
                            targetUid = existingPartner,
                            type = "bond_request",
                            title = "Bond Request / Status Change Alert",
                            body = "$myCleanName received/tried to accept another bond request.",
                            actorName = myCleanName
                        )
                    }
                    return Result.failure(IllegalStateException("One-Bond Rule: End your current bond before accepting another."))
                }
            }

            val nextStatus = if (accept) PartnerBond.STATUS_ACTIVE else PartnerBond.STATUS_REJECTED
            bondRef.update(
                mapOf(
                    "status" to nextStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val otherId = bond.otherPartnerId(uid)
            val otherName = bond.otherPartnerName(uid)
            if (accept) {
                val nowMs = System.currentTimeMillis()
                updateOwnProfileBondCache(
                    uid = uid,
                    updates = mapOf(
                        "relationshipStatus" to UserProfile.REL_BONDED,
                        "bondId" to bond.id,
                        "bondedPartnerId" to otherId,
                        "bondedPartnerName" to otherName.take(50),
                        "bondStartedEpochMs" to nowMs,
                        "unlinkRequestedAtEpochMs" to 0L,
                        "unlinkEffectiveAtEpochMs" to 0L,
                        "recentlyUnlinkedUntilEpochMs" to 0L,
                        "bondShieldOff" to false,
                        "loyalStreakDays" to 1L,
                        "sanctuaryRoomId" to bond.sanctuaryRoomId
                    )
                )
                sendTrustNotification(
                    targetUid = bond.requesterId,
                    type = "bond_accepted",
                    title = "💖 Loyal Bond Accepted!",
                    body = "$myCleanName accepted your Loyal Bond. Your Couple Sanctuary Room is ready!",
                    actorName = myCleanName
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, bondRef.path)
            Result.failure(e)
        }
    }

    suspend fun initiateBondUnlink(
        bond: PartnerBond,
        myProfile: UserProfile
    ): Result<Long> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val myCleanName = myProfile.publicPersonaName.ifBlank { "Partner" }.take(50)
        val nowMs = System.currentTimeMillis()
        val effectiveAtMs = nowMs + PartnerBond.UNLINK_COOLING_OFF_MS
        val bondRef = db.collection("partner_bonds").document(bond.id)
        return try {
            bondRef.update(
                mapOf(
                    "status" to PartnerBond.STATUS_COOLING_OFF,
                    "unlinkRequestedBy" to uid,
                    "unlinkRequestedAtEpochMs" to nowMs,
                    "unlinkEffectiveAtEpochMs" to effectiveAtMs,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            updateOwnProfileBondCache(
                uid = uid,
                updates = mapOf(
                    "relationshipStatus" to UserProfile.REL_COOLING_OFF_UNLINK,
                    "bondId" to bond.id,
                    "bondedPartnerId" to bond.otherPartnerId(uid),
                    "bondedPartnerName" to bond.otherPartnerName(uid).take(50),
                    "unlinkRequestedAtEpochMs" to nowMs,
                    "unlinkEffectiveAtEpochMs" to effectiveAtMs
                )
            )

            val partnerId = bond.otherPartnerId(uid)
            if (partnerId.isNotBlank()) {
                sendTrustNotification(
                    targetUid = partnerId,
                    type = "bond_unlink_alert",
                    title = "⏳ 24h Unlink Grace Period Started",
                    body = "$myCleanName requested to unlink your Loyal Bond. 24-hour cooling-off timer active (or confirm mutually).",
                    actorName = myCleanName
                )
            }
            Result.success(effectiveAtMs)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, bondRef.path)
            Result.failure(e)
        }
    }

    suspend fun cancelBondUnlink(
        bond: PartnerBond,
        myProfile: UserProfile
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val myCleanName = myProfile.publicPersonaName.ifBlank { "Partner" }.take(50)
        val bondRef = db.collection("partner_bonds").document(bond.id)
        return try {
            bondRef.update(
                mapOf(
                    "status" to PartnerBond.STATUS_ACTIVE,
                    "unlinkRequestedBy" to "",
                    "unlinkRequestedAtEpochMs" to 0L,
                    "unlinkEffectiveAtEpochMs" to 0L,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            updateOwnProfileBondCache(
                uid = uid,
                updates = mapOf(
                    "relationshipStatus" to UserProfile.REL_BONDED,
                    "unlinkRequestedAtEpochMs" to 0L,
                    "unlinkEffectiveAtEpochMs" to 0L
                )
            )

            val partnerId = bond.otherPartnerId(uid)
            if (partnerId.isNotBlank()) {
                sendTrustNotification(
                    targetUid = partnerId,
                    type = "bond_accepted",
                    title = "💞 Unlink Cancelled",
                    body = "$myCleanName cancelled the unlink request. Your Loyal Bond continues!",
                    actorName = myCleanName
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, bondRef.path)
            Result.failure(e)
        }
    }

    suspend fun finalizeBondUnlink(
        bond: PartnerBond,
        myProfile: UserProfile
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val myCleanName = myProfile.publicPersonaName.ifBlank { "Partner" }.take(50)
        val nowMs = System.currentTimeMillis()
        val isPartnerMutualConfirm = bond.unlinkRequestedBy.isNotBlank() && bond.unlinkRequestedBy != uid
        if (!isPartnerMutualConfirm && nowMs < bond.unlinkEffectiveAtEpochMs) {
            val remainingMs = (bond.unlinkEffectiveAtEpochMs - nowMs).coerceAtLeast(1L)
            val hours = remainingMs / 3_600_000L
            val mins = (remainingMs % 3_600_000L) / 60_000L
            return Result.failure(
                IllegalStateException("24h cooling-off period active (${hours}h ${mins}m left unless partner mutually confirms).")
            )
        }
        val bondRef = db.collection("partner_bonds").document(bond.id)
        return try {
            bondRef.update(
                mapOf(
                    "status" to PartnerBond.STATUS_ENDED,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            updateOwnProfileBondCache(
                uid = uid,
                updates = mapOf(
                    "relationshipStatus" to UserProfile.REL_SINGLE,
                    "bondId" to "",
                    "bondedPartnerId" to "",
                    "bondedPartnerName" to "",
                    "bondStartedEpochMs" to 0L,
                    "unlinkRequestedAtEpochMs" to 0L,
                    "unlinkEffectiveAtEpochMs" to 0L,
                    "recentlyUnlinkedUntilEpochMs" to (nowMs + PartnerBond.EX_BOND_TAG_DURATION_MS),
                    "bondShieldOff" to false,
                    "sanctuaryRoomId" to ""
                )
            )

            val partnerId = bond.otherPartnerId(uid)
            if (partnerId.isNotBlank()) {
                sendTrustNotification(
                    targetUid = partnerId,
                    type = "bond_unlink_alert",
                    title = "🔓 Loyal Bond Ended",
                    body = if (isPartnerMutualConfirm) {
                        "$myCleanName mutually confirmed ending your Loyal Bond."
                    } else {
                        "24h grace period completed — your Loyal Bond with $myCleanName has ended."
                    },
                    actorName = myCleanName
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, bondRef.path)
            Result.failure(e)
        }
    }

    suspend fun recordBondShieldOff(
        bond: PartnerBond?,
        myProfile: UserProfile,
        roomId: String = "",
        modeLabel: String = "Spicy Lounge Mode"
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val myCleanName = myProfile.publicPersonaName.ifBlank { "Partner" }.take(50)
        val nowMs = System.currentTimeMillis()
        return try {
            if (bond != null && (bond.status == PartnerBond.STATUS_ACTIVE || bond.status == PartnerBond.STATUS_COOLING_OFF)) {
                db.collection("partner_bonds").document(bond.id)
                    .update(
                        mapOf(
                            "shieldOffByUid" to uid,
                            "shieldOffAtEpochMs" to nowMs,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                val partnerId = bond.otherPartnerId(uid)
                if (partnerId.isNotBlank()) {
                    sendTrustNotification(
                        targetUid = partnerId,
                        type = "bond_shield_off",
                        title = "🛡️ Shield Off Alert",
                        body = "$myCleanName force-enabled $modeLabel while bonded. Shield Off badge is visible.",
                        actorName = myCleanName,
                        roomId = roomId
                    )
                }
            }
            updateOwnProfileBondCache(
                uid = uid,
                updates = mapOf("bondShieldOff" to true)
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun linkSanctuaryRoomToBond(
        bond: PartnerBond,
        sanctuaryRoomId: String,
        myProfile: UserProfile
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (sanctuaryRoomId.isBlank()) return Result.success(Unit)
        val myCleanName = myProfile.publicPersonaName.ifBlank { "Partner" }.take(50)
        return try {
            db.collection("partner_bonds").document(bond.id)
                .update(
                    mapOf(
                        "sanctuaryRoomId" to sanctuaryRoomId.take(128),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            updateOwnProfileBondCache(
                uid = uid,
                updates = mapOf("sanctuaryRoomId" to sanctuaryRoomId.take(128))
            )
            val partnerId = bond.otherPartnerId(uid)
            if (partnerId.isNotBlank()) {
                sendTrustNotification(
                    targetUid = partnerId,
                    type = "bond_sanctuary_invite",
                    title = "🛋️ Couple Sanctuary Ready",
                    body = "$myCleanName opened your Private 2-Seat Couple Sanctuary Room.",
                    actorName = myCleanName,
                    roomId = sanctuaryRoomId
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun syncMyProfileWithBond(
        activeOrCoolingBond: PartnerBond?,
        latestEndedBond: PartnerBond?,
        currentProfile: UserProfile?
    ) {
        val uid = auth.currentUser?.uid ?: return
        val prof = currentProfile ?: return
        val nowMs = System.currentTimeMillis()
        if (activeOrCoolingBond != null) {
            // Auto-finalize if 24h cooling-off window elapsed
            if (activeOrCoolingBond.status == PartnerBond.STATUS_COOLING_OFF &&
                activeOrCoolingBond.unlinkEffectiveAtEpochMs > 0L &&
                nowMs >= activeOrCoolingBond.unlinkEffectiveAtEpochMs
            ) {
                finalizeBondUnlink(activeOrCoolingBond, prof)
                return
            }
            val expectedStatus = if (activeOrCoolingBond.status == PartnerBond.STATUS_COOLING_OFF) {
                UserProfile.REL_COOLING_OFF_UNLINK
            } else {
                UserProfile.REL_BONDED
            }
            val expectedPartnerId = activeOrCoolingBond.otherPartnerId(uid)
            val expectedPartnerName = activeOrCoolingBond.otherPartnerName(uid).take(50)
            val expectedShieldOff = activeOrCoolingBond.shieldOffByUid.isNotBlank()
            val expectedSanctuary = activeOrCoolingBond.sanctuaryRoomId.take(128)
            val startMs = prof.bondStartedEpochMs.takeIf { it > 0L }
                ?: activeOrCoolingBond.createdAt?.toDate()?.time
                ?: nowMs
            val streakDays = (((nowMs - startMs).coerceAtLeast(0L) / 86_400_000L) + 1L).coerceIn(1L, 3650L)
            val needsSync = prof.relationshipStatus != expectedStatus ||
                prof.bondId != activeOrCoolingBond.id ||
                prof.bondedPartnerId != expectedPartnerId ||
                prof.bondedPartnerName != expectedPartnerName ||
                prof.unlinkRequestedAtEpochMs != activeOrCoolingBond.unlinkRequestedAtEpochMs ||
                prof.unlinkEffectiveAtEpochMs != activeOrCoolingBond.unlinkEffectiveAtEpochMs ||
                prof.bondShieldOff != expectedShieldOff ||
                prof.sanctuaryRoomId != expectedSanctuary ||
                prof.loyalStreakDays != streakDays
            if (needsSync) {
                updateOwnProfileBondCache(
                    uid = uid,
                    updates = mapOf(
                        "relationshipStatus" to expectedStatus,
                        "bondId" to activeOrCoolingBond.id,
                        "bondedPartnerId" to expectedPartnerId,
                        "bondedPartnerName" to expectedPartnerName,
                        "bondStartedEpochMs" to startMs,
                        "unlinkRequestedAtEpochMs" to activeOrCoolingBond.unlinkRequestedAtEpochMs,
                        "unlinkEffectiveAtEpochMs" to activeOrCoolingBond.unlinkEffectiveAtEpochMs,
                        "recentlyUnlinkedUntilEpochMs" to 0L,
                        "bondShieldOff" to expectedShieldOff,
                        "loyalStreakDays" to streakDays,
                        "sanctuaryRoomId" to expectedSanctuary
                    )
                )
            }
        } else if (prof.relationshipStatus != UserProfile.REL_SINGLE || prof.bondId.isNotBlank()) {
            val endedAtMs = latestEndedBond?.updatedAt?.toDate()?.time ?: nowMs
            val exUntil = maxOf(prof.recentlyUnlinkedUntilEpochMs, endedAtMs + PartnerBond.EX_BOND_TAG_DURATION_MS)
            updateOwnProfileBondCache(
                uid = uid,
                updates = mapOf(
                    "relationshipStatus" to UserProfile.REL_SINGLE,
                    "bondId" to "",
                    "bondedPartnerId" to "",
                    "bondedPartnerName" to "",
                    "bondStartedEpochMs" to 0L,
                    "unlinkRequestedAtEpochMs" to 0L,
                    "unlinkEffectiveAtEpochMs" to 0L,
                    "recentlyUnlinkedUntilEpochMs" to exUntil,
                    "bondShieldOff" to false,
                    "sanctuaryRoomId" to ""
                )
            )
        }
    }

    private suspend fun updateOwnProfileBondCache(uid: String, updates: Map<String, Any>) {
        runCatching {
            db.collection("profiles").document(uid)
                .update(updates + ("updatedAt" to FieldValue.serverTimestamp()))
                .await()
        }
    }

    private suspend fun sendTrustNotification(
        targetUid: String,
        type: String,
        title: String,
        body: String,
        actorName: String,
        roomId: String = ""
    ) {
        val uid = auth.currentUser?.uid ?: return
        if (targetUid.isBlank() || targetUid == uid) return
        val payload = mutableMapOf<String, Any>(
            "userId" to targetUid,
            "type" to type,
            "title" to title.trim().take(80),
            "body" to body.trim().take(240),
            "actorId" to uid,
            "actorName" to actorName.trim().ifBlank { "Partner" }.take(50),
            "read" to false,
            "createdAt" to FieldValue.serverTimestamp()
        )
        if (roomId.isNotBlank()) {
            payload["roomId"] = roomId.trim().take(128)
        }
        runCatching {
            db.collection("users").document(targetUid).collection("notifications").document()
                .set(payload).await()
        }
    }
}
