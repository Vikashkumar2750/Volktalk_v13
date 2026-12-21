package com.example.data.repository

import android.util.Log
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.DailyCheckInOutcome
import com.example.data.model.DailyMissionCatalog
import com.example.data.model.DailyMissionClaimOutcome
import com.example.data.model.DailyMissionProgress
import com.example.data.model.DevicePolicyResult
import com.example.data.model.DeviceRegistryEntry
import com.example.data.model.PlatformAd
import com.example.data.model.PlatformSettings
import com.example.data.model.UserProfile
import com.example.data.model.VdaaNotification
import com.example.data.model.VdaaProgression
import com.example.data.model.WalletAccount
import com.example.data.model.WalletTransaction
import com.example.data.security.DeviceIntegrityGuard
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
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.math.abs

class ProfileWalletRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    companion object {
        private const val TAG = "ProfileWalletRepo"
        const val BOOTSTRAP_ADMIN_EMAIL = "smuserd3@gmail.com"
        val BOOTSTRAP_ADMIN_EMAILS: Set<String> = setOf(
            "smuserd3@gmail.com",
            "smuserd31@gmail.com"
        )
        const val NORMAL_USER_FULL_ACCESS_EMAIL = VdaaProgression.NORMAL_USER_FULL_ACCESS_EMAIL
    }

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Voktalk.")
    }

    fun isCurrentUserSafetyAdmin(): Boolean {
        val user = auth.currentUser ?: return false
        val normalizedEmail = user.email?.trim()?.lowercase().orEmpty()
        return user.isEmailVerified && normalizedEmail in BOOTSTRAP_ADMIN_EMAILS
    }

    /**
     * Unlocks all level-gated normal-user features (room creation, custom themes, room owner
     * analytics, max normal admin slots, etc.) for designated QA tester accounts
     * while strictly keeping BIG BOSS Safety Admin UI hidden so the normal-user UX is preserved.
     */
    fun isCurrentUserNormalFeatureTester(): Boolean {
        val user = auth.currentUser ?: return false
        return VdaaProgression.isNormalFeatureTesterEmail(user.email)
    }

    // Exclusively verified Super Admin accounts have platform admin access.
    suspend fun checkIsPlatformAdmin(uid: String): Boolean {
        return isCurrentUserSafetyAdmin() && auth.currentUser?.uid == uid
    }

    /**
     * Resolves the signed-in user's profile immediately from cache, Firestore bootstrap,
     * or a deterministic Auth fallback so Messaging, Calls, and Rooms never stall on "Profile still loading".
     */
    suspend fun resolveOrFallbackProfile(cached: UserProfile?): UserProfile? {
        if (cached != null && cached.userId.isNotBlank()) return cached
        val user = auth.currentUser ?: return null
        val bootstrapped = ensureUserBootstrapped().getOrNull()
        if (bootstrapped != null && bootstrapped.userId.isNotBlank()) return bootstrapped
        val uid = user.uid
        val numericCode = (abs(uid.hashCode()) % 90000) + 10000
        val alias = "Vdaa_$numericCode"
        val display = user.displayName?.trim()?.take(40)?.ifBlank { alias } ?: alias
        return UserProfile(
            id = uid,
            userId = uid,
            username = alias,
            displayName = display,
            avatarColorIndex = (abs(uid.hashCode()) % 11).toLong(),
            anonymousMode = false,
            level = 1L,
            totalXp = 0L
        )
    }

    suspend fun ensureUserBootstrapped(expectedUid: String? = null): Result<UserProfile> {
        val currentUser = auth.currentUser
            ?: return Result.failure(IllegalStateException("Not signed in"))
        val uid = currentUser.uid
        if (expectedUid != null && uid != expectedUid) {
            return Result.failure(CancellationException("Auth UID switched during profile bootstrap"))
        }
        val profileRef = db.collection("profiles").document(uid)
        val privateAccountRef = db.collection("users").document(uid).collection("private").document("account")
        val walletRef = db.collection("users").document(uid).collection("private").document("wallet")

        return try {
            val existingProfile = runCatching { profileRef.get(Source.SERVER).await() }
                .getOrElse { profileRef.get().await() }
            if (auth.currentUser?.uid != uid) {
                return Result.failure(CancellationException("Auth UID switched before profile write"))
            }
            val profile = if (!existingProfile.exists()) {
                val numericCode = (abs(uid.hashCode()) % 90000) + 10000
                val generatedAlias = "Vdaa_$numericCode"
                val colorIndex = (abs(uid.hashCode()) % 11).toLong()
                val payload = mapOf(
                    "userId" to uid,
                    "username" to generatedAlias,
                    "displayName" to (currentUser.displayName?.take(40)?.ifBlank { generatedAlias } ?: generatedAlias),
                    "bio" to "Vibing on Voktalk social audio.",
                    "avatarColorIndex" to colorIndex,
                    "anonymousMode" to true,
                    "level" to 1L,
                    "totalXp" to 0L,
                    "premiumMember" to false,
                    "accountStatus" to "active",
                    "onboardingCompleted" to false,
                    "dailyStreak" to 0L,
                    "lastCheckInDate" to "",
                    "totalCheckIns" to 0L,
                    "online" to true,
                    "lastSeenEpochMs" to System.currentTimeMillis(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                try {
                    profileRef.set(payload).await()
                    profileRef.get().await().toObject(
                        UserProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ) ?: UserProfile(id = uid, userId = uid, username = generatedAlias, displayName = generatedAlias)
                } catch (writeErr: Exception) {
                    if (writeErr is CancellationException) throw writeErr
                    if (auth.currentUser?.uid != uid) {
                        return Result.failure(CancellationException("Auth UID switched during bootstrap write"))
                    }
                    val recheck = runCatching { profileRef.get().await() }.getOrNull()
                    if (recheck != null && recheck.exists()) {
                        recheck.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            ?: UserProfile(id = uid, userId = uid, username = generatedAlias, displayName = generatedAlias)
                    } else {
                        throw writeErr
                    }
                }
            } else {
                existingProfile.toObject(
                    UserProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: UserProfile(id = uid, userId = uid)
            }

            if (auth.currentUser?.uid != uid) {
                return Result.success(profile)
            }

            val privateSnap = runCatching { privateAccountRef.get(Source.SERVER).await() }
                .getOrElse { privateAccountRef.get().await() }
            if (!privateSnap.exists() && auth.currentUser?.uid == uid) {
                val isGuest = com.example.data.auth.AuthManager.isGuestUser(currentUser)
                val providerId = if (isGuest) "guest" else "google.com"
                val storedEmail = if (isGuest) "" else (currentUser.email ?: "")
                val privatePayload = mapOf(
                    "userId" to uid,
                    "email" to storedEmail,
                    "linkedProvider" to providerId,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it is String && it.isNotEmpty() || it !is String }
                runCatching { privateAccountRef.set(privatePayload).await() }
            }

            if (auth.currentUser?.uid != uid) {
                return Result.success(profile)
            }

            val walletSnap = runCatching { walletRef.get(Source.SERVER).await() }
                .getOrElse { walletRef.get().await() }
            if (!walletSnap.exists() && auth.currentUser?.uid == uid) {
                val initialCoins = if (VdaaProgression.isNormalFeatureTesterEmail(currentUser.email)) 5000L else 500L
                val walletPayload = mapOf(
                    "userId" to uid,
                    "coinBalance" to initialCoins,
                    "totalSpentCoins" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                val createdWallet = runCatching { walletRef.set(walletPayload).await() }.isSuccess
                if (createdWallet && auth.currentUser?.uid == uid) {
                    val txRef = db.collection("users").document(uid).collection("wallet_transactions").document()
                    runCatching {
                        txRef.set(
                            mapOf(
                                "userId" to uid,
                                "txType" to "reward",
                                "amount" to initialCoins,
                                "description" to "Welcome bonus coins",
                                "createdAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                }
            }

            Result.success(profile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (auth.currentUser?.uid == uid) {
                handleFirestoreError(e, OperationType.WRITE, profileRef.path)
            }
            Result.failure(e)
        }
    }

    fun observeMyProfile(uid: String): Flow<UserProfile?> = flow {
        val path = "profiles/$uid"
        emitAll(
            db.collection("profiles").document(uid)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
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

    fun observeActiveProfiles(): Flow<List<UserProfile>> = flow {
        val uid = requireUserId()
        val path = "profiles"
        emitAll(
            db.collection("profiles")
                .whereEqualTo("accountStatus", "active")
                .snapshots()
                .map { snap ->
                    snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.totalXp }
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

    fun observeAllProfilesForAdmin(): Flow<List<UserProfile>> = flow {
        val uid = requireUserId()
        val path = "profiles"
        emitAll(
            db.collection("profiles")
                .snapshots()
                .map { snap ->
                    snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareBy<UserProfile> { it.accountStatus == "active" }
                                .thenByDescending { it.totalXp }
                        )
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

    fun observeWallet(uid: String): Flow<WalletAccount> = flow {
        val path = "users/$uid/private/wallet"
        emitAll(
            db.collection("users").document(uid).collection("private").document("wallet")
                .snapshots()
                .map { snap ->
                    snap.toObject(WalletAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?: WalletAccount(userId = uid)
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

    fun observeWalletTransactions(uid: String): Flow<List<WalletTransaction>> = flow {
        val path = "users/$uid/wallet_transactions"
        emitAll(
            db.collection("users").document(uid).collection("wallet_transactions")
                .snapshots()
                .map { snap ->
                    snap.toObjects(WalletTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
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

    suspend fun updateProfile(
        username: String,
        displayName: String,
        bio: String,
        anonymousMode: Boolean,
        avatarColorIndex: Long
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val cleanUser = username.trim().take(30)
        val cleanDisplay = displayName.trim().take(50)
        val cleanBio = bio.trim().take(250)
        if (cleanUser.length < 3 || cleanDisplay.isEmpty()) {
            return Result.failure(IllegalArgumentException("Username must be at least 3 characters and display name cannot be empty."))
        }
        val docRef = db.collection("profiles").document(uid)
        return try {
            docRef.update(
                mapOf(
                    "username" to cleanUser,
                    "displayName" to cleanDisplay,
                    "bio" to cleanBio,
                    "anonymousMode" to anonymousMode,
                    "avatarColorIndex" to avatarColorIndex.coerceIn(0L, 10L),
                    "onboardingCompleted" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun completeNameOnboarding(
        displayName: String,
        username: String,
        anonymousMode: Boolean,
        avatarColorIndex: Long
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val cleanDisplay = displayName.trim().take(50)
        if (cleanDisplay.length < 2) {
            return Result.failure(IllegalArgumentException("Please enter your name (at least 2 characters)."))
        }
        val numericCode = (abs(uid.hashCode()) % 90000) + 10000
        val sanitizedHandle = username.trim()
            .replace(Regex("[^A-Za-z0-9_\\-]"), "")
            .take(30)
            .let { if (it.length >= 3) it else "${cleanDisplay.replace(Regex("[^A-Za-z0-9]"), "").take(14).ifBlank { "Vdaa" }}_$numericCode" }
        val docRef = db.collection("profiles").document(uid)
        return try {
            docRef.update(
                mapOf(
                    "displayName" to cleanDisplay,
                    "username" to sanitizedHandle,
                    "anonymousMode" to anonymousMode,
                    "avatarColorIndex" to avatarColorIndex.coerceIn(0L, 10L),
                    "onboardingCompleted" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun claimDailyLoginReward(): Result<DailyCheckInOutcome> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (isCurrentUserSafetyAdmin()) {
            return Result.failure(IllegalStateException("Daily login bonus is disabled for Super Admin accounts."))
        }
        val today = VdaaProgression.todayUtcDateString()
        val yesterday = VdaaProgression.yesterdayUtcDateString()
        val profileRef = db.collection("profiles").document(uid)
        val walletRef = db.collection("users").document(uid).collection("private").document("wallet")
        val txRef = db.collection("users").document(uid).collection("wallet_transactions").document()
        return try {
            // Ensure profile document exists before entering the claim transaction
            ensureUserBootstrapped()
            val outcome = db.runTransaction { tx ->
                val profileSnap = tx.get(profileRef)
                if (!profileSnap.exists()) {
                    throw IllegalStateException("Profile not ready yet. Please try again.")
                }
                val lastDate = profileSnap.getString("lastCheckInDate") ?: ""
                if (lastDate == today) {
                    throw IllegalStateException("You already claimed today's Daily Login EXP! Come back tomorrow to grow your streak.")
                }
                val currentStreak = profileSnap.getLong("dailyStreak") ?: 0L
                val totalCheckIns = profileSnap.getLong("totalCheckIns") ?: 0L
                val currentXp = profileSnap.getLong("totalXp") ?: 0L
                val currentLevel = profileSnap.getLong("level") ?: 1L

                val nextStreak = if (lastDate == yesterday) currentStreak + 1L else 1L
                val reward = VdaaProgression.calculateDailyLoginReward(nextStreak)
                val nextXp = currentXp + reward.totalXp
                val computedLevel = maxOf(currentLevel, VdaaProgression.computeLevelFromTotalXp(nextXp))
                // Cap per-claim level delta to <= +3 to stay strictly inside Firestore security rules bounds
                val nextLevel = minOf(computedLevel, (currentLevel + 3L).coerceAtMost(200L))

                // Read wallet before writes so daily virtual coins + milestone chests are credited atomically
                val totalCoinsToCredit = reward.totalCoins
                val walletSnap = if (totalCoinsToCredit > 0L) tx.get(walletRef) else null

                tx.update(
                    profileRef,
                    mapOf(
                        "totalXp" to nextXp,
                        "level" to nextLevel,
                        "dailyStreak" to nextStreak,
                        "lastCheckInDate" to today,
                        "totalCheckIns" to (totalCheckIns + 1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                if (totalCoinsToCredit > 0L && walletSnap != null) {
                    if (walletSnap.exists()) {
                        val balance = walletSnap.getLong("coinBalance") ?: 0L
                        tx.update(
                            walletRef,
                            mapOf(
                                "coinBalance" to (balance + totalCoinsToCredit).coerceAtMost(10_000_000L),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    } else {
                        tx.set(
                            walletRef,
                            mapOf(
                                "userId" to uid,
                                "coinBalance" to totalCoinsToCredit,
                                "totalSpentCoins" to 0L,
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                    val desc = if (reward.milestoneCoins > 0L) {
                        "Day ${reward.dayNumber} Check-in (+${reward.dailyCoins}c) + ${reward.milestoneLabel ?: "Milestone Chest"} (+${reward.milestoneCoins}c)"
                    } else {
                        "Daily Check-in Coins (Day ${reward.dayNumber} Streak)"
                    }
                    tx.set(
                        txRef,
                        mapOf(
                            "userId" to uid,
                            "txType" to "reward",
                            "amount" to totalCoinsToCredit,
                            "description" to desc.take(120),
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                DailyCheckInOutcome(
                    reward = reward,
                    newStreak = nextStreak,
                    newTotalXp = nextXp,
                    newLevel = nextLevel,
                    leveledUp = nextLevel > currentLevel
                )
            }.await()
            Result.success(outcome)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, profileRef.path)
            Result.failure(e)
        }
    }

    suspend fun awardXp(xpGain: Long): Result<Long> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val boundedGain = xpGain.coerceIn(1L, 25L)
        val docRef = db.collection("profiles").document(uid)
        return try {
            val newLevel = db.runTransaction { tx ->
                val snap = tx.get(docRef)
                val currentXp = snap.getLong("totalXp") ?: 0L
                val currentLevel = snap.getLong("level") ?: 1L
                val nextXp = currentXp + boundedGain
                val rawComputed = maxOf(currentLevel, VdaaProgression.computeLevelFromTotalXp(nextXp))
                val computedLevel = minOf(rawComputed, (currentLevel + 10L).coerceAtMost(200L))
                tx.update(
                    docRef,
                    mapOf(
                        "totalXp" to nextXp,
                        "level" to computedLevel,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                computedLevel
            }.await()
            Result.success(newLevel)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun setPremiumMembership(enabled: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docRef = db.collection("profiles").document(uid)
        return try {
            docRef.update(
                mapOf(
                    "premiumMember" to enabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun setAllowFriendRequests(enabled: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docRef = db.collection("profiles").document(uid)
        return try {
            docRef.update(
                mapOf(
                    "allowFriendRequests" to enabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun setDirectCallDnd(enabled: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docRef = db.collection("profiles").document(uid)
        return try {
            docRef.update(
                mapOf(
                    "directCallDnd" to enabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateUserPresence(online: Boolean, expectedUid: String? = null): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (expectedUid != null && uid != expectedUid) {
            return Result.success(Unit)
        }
        val docRef = db.collection("profiles").document(uid)
        return try {
            docRef.update(
                mapOf(
                    "online" to online,
                    "lastSeenEpochMs" to System.currentTimeMillis(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Dispatches an immediate non-cancellable Firestore presence write (safe to call from
     * onStop / onDispose / onDestroy where Compose scopes are cancelled immediately).
     */
    fun updateUserPresenceFireAndForget(online: Boolean, expectedUid: String? = null) {
        val uid = auth.currentUser?.uid ?: return
        if (expectedUid != null && uid != expectedUid) return
        try {
            db.collection("profiles").document(uid).update(
                mapOf(
                    "online" to online,
                    "lastSeenEpochMs" to System.currentTimeMillis(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        } catch (_: Exception) {
        }
    }

    suspend fun topUpCoins(amount: Long, label: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val walletRef = db.collection("users").document(uid).collection("private").document("wallet")
        val txRef = db.collection("users").document(uid).collection("wallet_transactions").document()
        return try {
            db.runTransaction { tx ->
                val snap = tx.get(walletRef)
                val current = snap.getLong("coinBalance") ?: 0L
                tx.update(
                    walletRef,
                    mapOf(
                        "coinBalance" to (current + amount),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(
                    txRef,
                    mapOf(
                        "userId" to uid,
                        "txType" to "topup",
                        "amount" to amount,
                        "description" to label.take(120),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Coin top-up failed", e)
            handleFirestoreError(e, OperationType.WRITE, walletRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateAccountStatus(
        targetUserId: String,
        newStatus: String,
        reason: String = "Safety Admin moderation"
    ): Result<Unit> {
        val actorUid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (!isCurrentUserSafetyAdmin()) {
            return Result.failure(IllegalStateException("Only Safety Admin can change user account status."))
        }
        if (targetUserId == actorUid) {
            return Result.failure(IllegalArgumentException("Safety Admin cannot restrict their own account."))
        }
        if (newStatus !in listOf("active", "restricted", "suspended")) {
            return Result.failure(IllegalArgumentException("Invalid account status: $newStatus"))
        }
        val profileRef = db.collection("profiles").document(targetUserId)
        val logRef = db.collection("audit_logs").document()
        val cleanReason = reason.trim().ifBlank { "Account status set to $newStatus" }.take(200)
        return try {
            val batch = db.batch()
            batch.update(
                profileRef,
                mapOf(
                    "accountStatus" to newStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                logRef,
                mapOf(
                    "actorId" to actorUid,
                    "actorEmail" to (auth.currentUser?.email ?: "safety_admin"),
                    "targetId" to targetUserId,
                    "roomId" to "",
                    "action" to "user_status_$newStatus",
                    "reason" to cleanReason,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            val notifRef = db.collection("users").document(targetUserId).collection("notifications").document()
            batch.set(
                notifRef,
                mapOf(
                    "userId" to targetUserId,
                    "type" to "admin_notice",
                    "title" to "Account Status: ${newStatus.replaceFirstChar { it.uppercase() }}".take(80),
                    "body" to cleanReason.take(240),
                    "actorId" to actorUid,
                    "actorName" to "BIG BOSS ADMIN",
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, profileRef.path)
            Result.failure(e)
        }
    }

    fun observePlatformSettings(): Flow<PlatformSettings> = flow {
        val uid = requireUserId()
        val path = "platform_settings/runtime"
        emitAll(
            db.collection("platform_settings").document("runtime")
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(PlatformSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            ?: PlatformSettings()
                    } else {
                        PlatformSettings()
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(firestoreError ?: error, OperationType.GET, path)
                    }
                    emit(PlatformSettings())
                }
        )
    }

    suspend fun updatePlatformSettings(
        roomCreationMinLevel: Long,
        maxRoomMembers: Long = 50L,
        maxRoomSpeakers: Long = 10L,
        bigBossEntryVoiceEnabled: Boolean? = null,
        bigBossEntryPhrase: String? = null,
        bigBossEntryAudioUrl: String? = null,
        bigBossEntryAudioName: String? = null,
        bigBossStealthDefault: Boolean? = null,
        roomLockEnabledForOwners: Boolean? = null
    ): Result<Unit> {
        val actorUid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (!isCurrentUserSafetyAdmin()) {
            return Result.failure(IllegalStateException("Only BIG BOSS Super Admin can update platform settings."))
        }
        val boundedLevel = roomCreationMinLevel.coerceIn(1L, 100L)
        val boundedMembers = maxRoomMembers.coerceIn(2L, 50L)
        val boundedSpeakers = maxRoomSpeakers.coerceIn(2L, 10L)
        val actorEmail = (auth.currentUser?.email ?: "safety_admin").take(120)
        val settingsRef = db.collection("platform_settings").document("runtime")
        val logRef = db.collection("audit_logs").document()
        return try {
            val existingSnap = settingsRef.get().await()
            val existing = existingSnap.toObject(PlatformSettings::class.java) ?: PlatformSettings()
            val voiceEnabled = bigBossEntryVoiceEnabled ?: existing.bigBossEntryVoiceEnabled
            val entryPhrase = (bigBossEntryPhrase ?: existing.bigBossEntryPhrase)
                .trim()
                .ifBlank { "Attention everyone! Big Boss is coming!" }
                .take(180)
            val entryUrl = (bigBossEntryAudioUrl ?: existing.bigBossEntryAudioUrl).trim().take(500)
            val entryName = (bigBossEntryAudioName ?: existing.bigBossEntryAudioName).trim().take(100)
            val stealthDefault = bigBossStealthDefault ?: existing.bigBossStealthDefault
            val roomLockOwners = roomLockEnabledForOwners ?: existing.roomLockEnabledForOwners

            val batch = db.batch()
            batch.set(
                settingsRef,
                mapOf(
                    "roomCreationMinLevel" to boundedLevel,
                    "maxRoomMembers" to boundedMembers,
                    "maxRoomSpeakers" to boundedSpeakers,
                    "bigBossEntryVoiceEnabled" to voiceEnabled,
                    "bigBossEntryPhrase" to entryPhrase,
                    "bigBossEntryAudioUrl" to entryUrl,
                    "bigBossEntryAudioName" to entryName,
                    "bigBossStealthDefault" to stealthDefault,
                    "roomLockEnabledForOwners" to roomLockOwners,
                    "updatedBy" to actorEmail,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                logRef,
                mapOf(
                    "actorId" to actorUid,
                    "actorEmail" to actorEmail,
                    "targetId" to "",
                    "roomId" to "",
                    "action" to "platform_settings_updated",
                    "reason" to "Settings updated (Min Lv.$boundedLevel, RoomLockOwners=$roomLockOwners, EntryVoice=$voiceEnabled)".take(200),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, settingsRef.path)
            Result.failure(e)
        }
    }

    fun observeActivePlatformAds(): Flow<List<PlatformAd>> = flow {
        val uid = requireUserId()
        val path = "platform_ads"
        emitAll(
            db.collection("platform_ads")
                .whereEqualTo("active", true)
                .snapshots()
                .map { snap ->
                    snap.toObjects(PlatformAd::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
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

    fun observeAllPlatformAdsForAdmin(): Flow<List<PlatformAd>> = flow {
        val uid = requireUserId()
        val path = "platform_ads"
        emitAll(
            db.collection("platform_ads")
                .snapshots()
                .map { snap ->
                    snap.toObjects(PlatformAd::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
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
                    emit(emptyList())
                }
        )
    }

    suspend fun createPlatformAd(
        title: String,
        subtitle: String,
        adType: String,
        placement: String,
        mediaUrl: String,
        ctaLabel: String,
        ctaUrl: String,
        accentHex: String
    ): Result<String> {
        val actorUid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (!isCurrentUserSafetyAdmin()) {
            return Result.failure(IllegalStateException("Only BIG BOSS Super Admin can publish platform ads."))
        }
        val cleanTitle = title.trim().take(100)
        if (cleanTitle.length < 2) {
            return Result.failure(IllegalArgumentException("Ad title must be at least 2 characters."))
        }
        val validType = if (adType in listOf("banner", "video", "in_style")) adType else "banner"
        val validPlacement = if (placement in listOf("home", "room", "all")) placement else "all"
        val cleanAccent = accentHex.trim().takeIf { it.startsWith("#") && it.length in 4..9 } ?: "#F59E0B"
        val actorEmail = (auth.currentUser?.email ?: "safety_admin").take(120)
        val adRef = db.collection("platform_ads").document()
        val logRef = db.collection("audit_logs").document()
        return try {
            val batch = db.batch()
            batch.set(
                adRef,
                mapOf(
                    "title" to cleanTitle,
                    "subtitle" to subtitle.trim().take(240),
                    "adType" to validType,
                    "placement" to validPlacement,
                    "mediaUrl" to mediaUrl.trim().take(500),
                    "ctaLabel" to ctaLabel.trim().ifBlank { "Explore" }.take(40),
                    "ctaUrl" to ctaUrl.trim().take(500),
                    "accentHex" to cleanAccent,
                    "active" to true,
                    "createdBy" to actorEmail,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                logRef,
                mapOf(
                    "actorId" to actorUid,
                    "actorEmail" to actorEmail,
                    "targetId" to adRef.id,
                    "roomId" to "",
                    "action" to "platform_ad_created",
                    "reason" to "Published $validType ad ($validPlacement): $cleanTitle".take(200),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(adRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, adRef.path)
            Result.failure(e)
        }
    }

    suspend fun togglePlatformAdActive(adId: String, active: Boolean): Result<Unit> {
        val actorUid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (!isCurrentUserSafetyAdmin()) {
            return Result.failure(IllegalStateException("Only BIG BOSS Super Admin can update ads."))
        }
        val adRef = db.collection("platform_ads").document(adId)
        val logRef = db.collection("audit_logs").document()
        return try {
            val batch = db.batch()
            batch.update(
                adRef,
                mapOf(
                    "active" to active,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                logRef,
                mapOf(
                    "actorId" to actorUid,
                    "actorEmail" to (auth.currentUser?.email ?: "safety_admin").take(120),
                    "targetId" to adId,
                    "roomId" to "",
                    "action" to if (active) "platform_ad_activated" else "platform_ad_paused",
                    "reason" to "Ad $adId active=$active",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, adRef.path)
            Result.failure(e)
        }
    }

    suspend fun deletePlatformAd(adId: String): Result<Unit> {
        val actorUid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (!isCurrentUserSafetyAdmin()) {
            return Result.failure(IllegalStateException("Only BIG BOSS Super Admin can delete ads."))
        }
        val adRef = db.collection("platform_ads").document(adId)
        val logRef = db.collection("audit_logs").document()
        return try {
            val batch = db.batch()
            batch.delete(adRef)
            batch.set(
                logRef,
                mapOf(
                    "actorId" to actorUid,
                    "actorEmail" to (auth.currentUser?.email ?: "safety_admin").take(120),
                    "targetId" to adId,
                    "roomId" to "",
                    "action" to "platform_ad_deleted",
                    "reason" to "Deleted ad $adId",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, adRef.path)
            Result.failure(e)
        }
    }

    fun observeNotifications(uid: String): Flow<List<VdaaNotification>> = flow {
        val path = "users/$uid/notifications"
        emitAll(
            db.collection("users").document(uid).collection("notifications")
                .snapshots()
                .map { snap ->
                    snap.toObjects(VdaaNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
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

    suspend fun markNotificationRead(uid: String, notifId: String): Result<Unit> {
        val notifRef = db.collection("users").document(uid).collection("notifications").document(notifId)
        return try {
            notifRef.update("read", true).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, notifRef.path)
            Result.failure(e)
        }
    }

    suspend fun markAllNotificationsRead(uid: String): Result<Unit> {
        val colRef = db.collection("users").document(uid).collection("notifications")
        return try {
            val unreadSnap = colRef.whereEqualTo("read", false).get().await()
            if (unreadSnap.isEmpty) return Result.success(Unit)
            val batch = db.batch()
            unreadSnap.documents.take(200).forEach { doc ->
                batch.update(doc.reference, "read", true)
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, colRef.path)
            Result.failure(e)
        }
    }

    // --- DAILY MISSIONS (EXTRA EXP ENGAGEMENT ENGINE) ---

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeTodayDailyMissions(uid: String): Flow<DailyMissionProgress> {
        val utcDateTicker = flow {
            while (true) {
                emit(VdaaProgression.todayUtcDateString())
                delay(60_000L)
            }
        }.distinctUntilChanged()

        return utcDateTicker.flatMapLatest { dateKey ->
            val path = "users/$uid/daily_missions/$dateKey"
            db.collection("users").document(uid)
                .collection("daily_missions").document(dateKey)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(
                            DailyMissionProgress::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ) ?: DailyMissionProgress(id = dateKey, userId = uid, dateKey = dateKey)
                    } else {
                        DailyMissionProgress(id = dateKey, userId = uid, dateKey = dateKey)
                    }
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
        }
    }

    private fun resolveClaimDateKey(dateKeyOverride: String?): String {
        val today = VdaaProgression.todayUtcDateString()
        val yesterday = VdaaProgression.yesterdayUtcDateString()
        val candidate = dateKeyOverride?.trim().orEmpty()
        return if (candidate.length == 10 && (candidate == today || candidate == yesterday)) {
            candidate
        } else {
            today
        }
    }

    suspend fun recordDailyMissionAction(fieldName: String, delta: Long = 1L): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val validFields = setOf("roomsJoined", "roomsShared", "roomMessagesSent", "seatsTaken", "giftsSent")
        if (fieldName !in validFields || delta <= 0L) {
            return Result.failure(IllegalArgumentException("Invalid mission action: $fieldName"))
        }
        val dateKey = VdaaProgression.todayUtcDateString()
        val missionRef = db.collection("users").document(uid)
            .collection("daily_missions").document(dateKey)
        return try {
            db.runTransaction { tx ->
                val snap = tx.get(missionRef)
                if (!snap.exists()) {
                    val payload = mutableMapOf<String, Any>(
                        "userId" to uid,
                        "dateKey" to dateKey,
                        "roomsJoined" to 0L,
                        "roomsShared" to 0L,
                        "roomMessagesSent" to 0L,
                        "seatsTaken" to 0L,
                        "giftsSent" to 0L,
                        "claimedMissionIds" to emptyList<String>(),
                        "bonusClaimed" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    payload[fieldName] = delta.coerceAtMost(500L)
                    tx.set(missionRef, payload)
                } else {
                    val current = snap.getLong(fieldName) ?: 0L
                    val nextValue = (current + delta).coerceAtMost(500L)
                    if (nextValue > current) {
                        tx.update(
                            missionRef,
                            mapOf(
                                fieldName to nextValue,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Failed to record daily mission progress ($fieldName)", e)
            handleFirestoreError(e, OperationType.WRITE, missionRef.path)
            Result.failure(e)
        }
    }

    suspend fun claimDailyMissionReward(
        missionId: String,
        dateKeyOverride: String? = null
    ): Result<DailyMissionClaimOutcome> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val mission = DailyMissionCatalog.findById(missionId)
            ?: return Result.failure(IllegalArgumentException("Unknown daily mission: $missionId"))
        val dateKey = resolveClaimDateKey(dateKeyOverride)
        val missionRef = db.collection("users").document(uid)
            .collection("daily_missions").document(dateKey)
        val profileRef = db.collection("profiles").document(uid)
        return try {
            // Ensure profile document exists before claiming
            ensureUserBootstrapped()
            val outcome = db.runTransaction { tx ->
                val missionSnap = tx.get(missionRef)
                val profileSnap = tx.get(profileRef)
                if (!missionSnap.exists()) {
                    throw IllegalStateException("Complete \"${mission.title}\" first to claim +${mission.xpReward} XP.")
                }
                if (!profileSnap.exists()) {
                    throw IllegalStateException("Profile not ready yet. Please try again.")
                }
                val progressDoc = missionSnap.toObject(
                    DailyMissionProgress::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: throw IllegalStateException("Invalid daily mission progress.")

                if (mission.id in progressDoc.claimedMissionIds) {
                    throw IllegalStateException("You already claimed \"${mission.title}\" today.")
                }
                val currentCount = DailyMissionCatalog.progressFor(mission, progressDoc)
                if (currentCount < mission.targetCount) {
                    throw IllegalStateException("Progress $currentCount/${mission.targetCount} — finish this mission first!")
                }

                val currentXp = (profileSnap.getLong("totalXp") ?: 0L).coerceAtLeast(0L)
                val currentLevel = (profileSnap.getLong("level") ?: 1L).coerceIn(1L, 200L)
                val nextXp = (currentXp + mission.xpReward).coerceAtMost(10_000_000L)
                val rawComputedLevel = maxOf(currentLevel, VdaaProgression.computeLevelFromTotalXp(nextXp))
                // Cap per-claim level jump to <= +10 to stay strictly within Firestore rules bounds
                val nextLevel = minOf(rawComputedLevel, (currentLevel + 10L).coerceAtMost(200L))
                val nextClaimed = (progressDoc.claimedMissionIds + mission.id).distinct()

                tx.update(
                    missionRef,
                    mapOf(
                        "claimedMissionIds" to nextClaimed,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.update(
                    profileRef,
                    mapOf(
                        "totalXp" to nextXp,
                        "level" to nextLevel,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                DailyMissionClaimOutcome(
                    missionId = mission.id,
                    title = mission.title,
                    xpAwarded = mission.xpReward,
                    coinsAwarded = 0L,
                    newTotalXp = nextXp,
                    newLevel = nextLevel,
                    leveledUp = nextLevel > currentLevel,
                    isAllClearBonus = false
                )
            }.await()
            Result.success(outcome)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, missionRef.path)
            Result.failure(e)
        }
    }

    suspend fun claimDailyMissionsAllClearBonus(
        dateKeyOverride: String? = null
    ): Result<DailyMissionClaimOutcome> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val dateKey = resolveClaimDateKey(dateKeyOverride)
        val missionRef = db.collection("users").document(uid)
            .collection("daily_missions").document(dateKey)
        val profileRef = db.collection("profiles").document(uid)
        val walletRef = db.collection("users").document(uid).collection("private").document("wallet")
        val txRef = db.collection("users").document(uid).collection("wallet_transactions").document()
        return try {
            ensureUserBootstrapped()
            val outcome = db.runTransaction { tx ->
                // All reads before any writes
                val missionSnap = tx.get(missionRef)
                val profileSnap = tx.get(profileRef)
                val walletSnap = tx.get(walletRef)

                if (!missionSnap.exists()) {
                    throw IllegalStateException("Complete all 5 Daily Missions to unlock the All-Clear Bonus!")
                }
                if (!profileSnap.exists()) {
                    throw IllegalStateException("Profile not ready yet. Please try again.")
                }
                val progressDoc = missionSnap.toObject(
                    DailyMissionProgress::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: throw IllegalStateException("Invalid daily mission progress.")

                if (progressDoc.bonusClaimed) {
                    throw IllegalStateException("Today's All-Clear Bonus has already been claimed.")
                }
                if (!DailyMissionCatalog.allCompleted(progressDoc)) {
                    val done = DailyMissionCatalog.completedCount(progressDoc)
                    throw IllegalStateException("Complete all 5 Daily Missions first ($done/5 done).")
                }

                val currentXp = (profileSnap.getLong("totalXp") ?: 0L).coerceAtLeast(0L)
                val currentLevel = (profileSnap.getLong("level") ?: 1L).coerceIn(1L, 200L)
                val nextXp = (currentXp + DailyMissionCatalog.ALL_CLEAR_BONUS_XP).coerceAtMost(10_000_000L)
                val rawComputedLevel = maxOf(currentLevel, VdaaProgression.computeLevelFromTotalXp(nextXp))
                // Cap per-claim level jump to <= +10 to stay strictly within Firestore rules bounds
                val nextLevel = minOf(rawComputedLevel, (currentLevel + 10L).coerceAtMost(200L))

                tx.update(
                    missionRef,
                    mapOf(
                        "bonusClaimed" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.update(
                    profileRef,
                    mapOf(
                        "totalXp" to nextXp,
                        "level" to nextLevel,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                if (walletSnap.exists()) {
                    val balance = walletSnap.getLong("coinBalance") ?: 0L
                    tx.update(
                        walletRef,
                        mapOf(
                            "coinBalance" to (balance + DailyMissionCatalog.ALL_CLEAR_BONUS_COINS).coerceAtMost(10_000_000L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    tx.set(
                        walletRef,
                        mapOf(
                            "userId" to uid,
                            "coinBalance" to DailyMissionCatalog.ALL_CLEAR_BONUS_COINS,
                            "totalSpentCoins" to 0L,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                tx.set(
                    txRef,
                    mapOf(
                        "userId" to uid,
                        "txType" to "reward",
                        "amount" to DailyMissionCatalog.ALL_CLEAR_BONUS_COINS,
                        "description" to "Daily Missions All-Clear Bonus ($dateKey)".take(120),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )

                DailyMissionClaimOutcome(
                    missionId = DailyMissionCatalog.ALL_CLEAR_BONUS_ID,
                    title = "Daily Missions All-Clear Mastery",
                    xpAwarded = DailyMissionCatalog.ALL_CLEAR_BONUS_XP,
                    coinsAwarded = DailyMissionCatalog.ALL_CLEAR_BONUS_COINS,
                    newTotalXp = nextXp,
                    newLevel = nextLevel,
                    leveledUp = nextLevel > currentLevel,
                    isAllClearBonus = true
                )
            }.await()
            Result.success(outcome)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, missionRef.path)
            Result.failure(e)
        }
    }

    fun observeBlockedUserIds(uid: String): Flow<Set<String>> = flow {
        val path = "users/$uid/blocks"
        emitAll(
            db.collection("users").document(uid).collection("blocks")
                .snapshots()
                .map { snap -> snap.documents.map { it.id }.toSet() }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                    }
                    emit(emptySet())
                }
        )
    }

    /**
     * Permanently removes the authenticated user's personal Firestore records prior to
     * deleting their Firebase Authentication account (Google Play Account Deletion compliance).
     */
    suspend fun deleteCurrentUserData(): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val profileRef = db.collection("profiles").document(uid)
        return try {
            // 1. Delete private account & wallet documents
            runCatching {
                db.collection("users").document(uid).collection("private").document("account").delete().await()
            }
            runCatching {
                db.collection("users").document(uid).collection("private").document("wallet").delete().await()
            }

            // 2. Delete user's block list entries
            runCatching {
                val blocks = db.collection("users").document(uid).collection("blocks").get().await()
                blocks.documents.chunked(400).forEach { chunk ->
                    val batch = db.batch()
                    chunk.forEach { batch.delete(it.reference) }
                    batch.commit().await()
                }
            }

            // 3. Delete user's notifications
            runCatching {
                val notifs = db.collection("users").document(uid).collection("notifications").get().await()
                notifs.documents.chunked(400).forEach { chunk ->
                    val batch = db.batch()
                    chunk.forEach { batch.delete(it.reference) }
                    batch.commit().await()
                }
            }

            // 4. Delete random match queue ticket if present
            runCatching {
                db.collection("match_queue").document(uid).delete().await()
            }

            // 5. Delete friendships & friend requests involving this user
            runCatching {
                val friendships = db.collection("friendships").whereArrayContains("userIds", uid).get().await()
                friendships.documents.chunked(400).forEach { chunk ->
                    val batch = db.batch()
                    chunk.forEach { batch.delete(it.reference) }
                    batch.commit().await()
                }
            }
            runCatching {
                val requests = db.collection("friend_requests").whereArrayContains("participantIds", uid).get().await()
                requests.documents.chunked(400).forEach { chunk ->
                    val batch = db.batch()
                    chunk.forEach { batch.delete(it.reference) }
                    batch.commit().await()
                }
            }

            // 6. Delete public profile document
            profileRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, profileRef.path)
            Result.failure(e)
        }
    }

    /**
     * Registers the current user on this physical device hash in `device_registry/{deviceHash}`.
     * Enforces the anti-multi-account policy:
     * - Keeps only the 3 oldest accounts registered on the device allowed to create/join rooms.
     * - Automatically bans any 4th+ account from creating or entering rooms (persisted both in
     *   `device_registry/{deviceHash}.bannedUids` and on `profiles/{uid}.roomBanned`).
     */
    suspend fun registerDeviceAndEnforceMultiAccountPolicy(deviceIdHash: String): Result<DevicePolicyResult> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val cleanHash = deviceIdHash.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "").take(64)
        if (DeviceIntegrityGuard.isEmulator() || cleanHash.length < 8) {
            return Result.success(
                DevicePolicyResult(
                    deviceHash = "",
                    roomBanned = false,
                    totalAccountsOnDevice = 1,
                    allowedAccountUids = listOf(uid),
                    newlyBannedUids = emptyList()
                )
            )
        }
        val isSuperAdmin = isCurrentUserSafetyAdmin()
        val regRef = db.collection("device_registry").document(cleanHash)
        val profileRef = db.collection("profiles").document(uid)
        val nowMs = System.currentTimeMillis()
        return try {
            val policy = db.runTransaction { tx ->
                val regSnap = tx.get(regRef)
                val profileSnap = tx.get(profileRef)
                val profileCreatedMs = profileSnap.getTimestamp("createdAt")?.toDate()?.time ?: nowMs

                if (!regSnap.exists()) {
                    tx.set(
                        regRef,
                        mapOf(
                            "deviceHash" to cleanHash,
                            "accountUids" to listOf(uid),
                            "accountFirstSeenMs" to mapOf(uid to profileCreatedMs),
                            "bannedUids" to emptyList<String>(),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    DevicePolicyResult(
                        deviceHash = cleanHash,
                        roomBanned = false,
                        totalAccountsOnDevice = 1,
                        allowedAccountUids = listOf(uid),
                        newlyBannedUids = emptyList()
                    )
                } else {
                    val existingUids = (regSnap.get("accountUids") as? List<*>)
                        ?.mapNotNull { it as? String }
                        ?.filter { it.isNotBlank() }
                        ?.distinct()
                        ?: emptyList()
                    val existingFirstSeen = (regSnap.get("accountFirstSeenMs") as? Map<*, *>)
                        ?.mapNotNull { (k, v) ->
                            val key = k as? String
                            val value = (v as? Number)?.toLong()
                            if (!key.isNullOrBlank() && value != null) key to value else null
                        }
                        ?.toMap()
                        ?.toMutableMap()
                        ?: mutableMapOf()
                    val existingBanned = (regSnap.get("bannedUids") as? List<*>)
                        ?.mapNotNull { it as? String }
                        ?.filter { it.isNotBlank() }
                        ?.distinct()
                        ?: emptyList()

                    val updatedUids = (existingUids + uid).distinct().take(100)
                    if (!existingFirstSeen.containsKey(uid)) {
                        existingFirstSeen[uid] = profileCreatedMs
                    }

                    // Keep the 3 oldest accounts on this device; ban every 4th+ account from rooms
                    val sortedByAge = updatedUids.sortedBy { id ->
                        existingFirstSeen[id] ?: Long.MAX_VALUE
                    }
                    val allowedTop3 = sortedByAge.take(DeviceRegistryEntry.MAX_ALLOWED_ACCOUNTS_PER_DEVICE)
                    val excessUids = sortedByAge.drop(DeviceRegistryEntry.MAX_ALLOWED_ACCOUNTS_PER_DEVICE)
                    val nextBanned = (existingBanned + excessUids).distinct().take(100)
                    val newlyBanned = nextBanned.filter { it !in existingBanned }

                    if (updatedUids != existingUids || nextBanned != existingBanned || !regSnap.contains("accountFirstSeenMs")) {
                        tx.update(
                            regRef,
                            mapOf(
                                "accountUids" to updatedUids,
                                "accountFirstSeenMs" to existingFirstSeen,
                                "bannedUids" to nextBanned,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }

                    val amIBanned = !isSuperAdmin && (uid in nextBanned)
                    val reason = if (amIBanned) {
                        "This device already has 3 registered accounts. Extra accounts are banned from creating or entering voice rooms."
                    } else {
                        ""
                    }
                    DevicePolicyResult(
                        deviceHash = cleanHash,
                        roomBanned = amIBanned,
                        totalAccountsOnDevice = updatedUids.size,
                        allowedAccountUids = allowedTop3,
                        newlyBannedUids = newlyBanned,
                        banReason = reason
                    )
                }
            }.await()

            // Sync device hash and roomBanned flag onto the user's own profile document
            runCatching {
                val profileSnap = profileRef.get().await()
                if (profileSnap.exists()) {
                    val alreadyBanned = profileSnap.getBoolean("roomBanned") == true
                    val nextBanned = if (isSuperAdmin) false else (alreadyBanned || policy.roomBanned)
                    val nextReason = if (nextBanned) {
                        policy.banReason.ifBlank {
                            profileSnap.getString("roomBanReason").orEmpty().ifBlank {
                                "Account restricted from rooms due to device multi-account limit (max 3 accounts per device)."
                            }
                        }
                    } else {
                        ""
                    }
                    profileRef.update(
                        mapOf(
                            "deviceIdHash" to cleanHash,
                            "roomBanned" to nextBanned,
                            "roomBanReason" to nextReason.take(160),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }

            Result.success(policy)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, regRef.path)
            Result.failure(e)
        }
    }

    suspend fun isCurrentUserServerRoomBanned(fallbackDeviceIdHash: String = ""): Boolean {
        val uid = auth.currentUser?.uid ?: return false
        if (isCurrentUserSafetyAdmin()) return false
        val profileRef = db.collection("profiles").document(uid)
        val profileSnap = runCatching { profileRef.get(Source.SERVER).await() }.getOrNull()
            ?: runCatching { profileRef.get().await() }.getOrNull()
            ?: return false
        if (profileSnap.getBoolean("roomBanned") == true) return true
        val regHash = profileSnap.getString("deviceIdHash").orEmpty()
            .ifBlank { fallbackDeviceIdHash }
            .trim()
            .take(64)
        if (regHash.isBlank()) return false
        val regRef = db.collection("device_registry").document(regHash)
        val regSnap = runCatching { regRef.get(Source.SERVER).await() }.getOrNull()
            ?: runCatching { regRef.get().await() }.getOrNull()
            ?: return false
        val bannedUids = regSnap.get("bannedUids") as? List<*> ?: return false
        return bannedUids.any { it == uid }
    }

    suspend fun updateActivityPresence(presence: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val safePresence = when (presence) {
            UserProfile.PRESENCE_ONLINE,
            UserProfile.PRESENCE_COUPLE_ROOM,
            UserProfile.PRESENCE_SOCIAL_LOUNGE,
            UserProfile.PRESENCE_OFFLINE -> presence
            else -> UserProfile.PRESENCE_ONLINE
        }
        val profileRef = db.collection("profiles").document(uid)
        return try {
            profileRef.update(
                mapOf(
                    "online" to (safePresence != UserProfile.PRESENCE_OFFLINE),
                    "lastSeenEpochMs" to System.currentTimeMillis(),
                    "activityPresence" to safePresence,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun recordFlirtOrLoungeActivity(
        incrementFlirt: Boolean = false,
        incrementLounge: Boolean = false
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (!incrementFlirt && !incrementLounge) return Result.success(Unit)
        val profileRef = db.collection("profiles").document(uid)
        val nowMs = System.currentTimeMillis()
        return try {
            db.runTransaction { tx ->
                val snap = tx.get(profileRef)
                if (!snap.exists()) return@runTransaction
                val curFlirt = (snap.getLong("flirtActivityCount") ?: 0L).coerceIn(0L, 1_000_000L)
                val curLounge = (snap.getLong("loungeSessionsCount") ?: 0L).coerceIn(0L, 1_000_000L)
                val curStreak = (snap.getLong("loyalStreakDays") ?: 0L).coerceIn(0L, 3650L)
                val lastFlirtMs = (snap.getLong("lastFlirtActivityEpochMs") ?: 0L).coerceAtLeast(0L)
                val updates = mutableMapOf<String, Any>(
                    "flirtActivityCount" to (if (incrementFlirt) curFlirt + 1L else curFlirt).coerceAtMost(1_000_000L),
                    "loungeSessionsCount" to (if (incrementLounge) curLounge + 1L else curLounge).coerceAtMost(1_000_000L),
                    "lastFlirtActivityEpochMs" to (if (incrementFlirt) nowMs else lastFlirtMs),
                    "loyalStreakDays" to curStreak,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                tx.update(profileRef, updates)
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun sendPartnerNotification(
        targetUid: String,
        type: String,
        title: String,
        body: String,
        roomId: String = ""
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (targetUid.isBlank() || targetUid == uid) return Result.success(Unit)
        val allowedTypes = setOf(
            "bond_request",
            "bond_accepted",
            "bond_unlink_alert",
            "lounge_entry_alert",
            "lounge_whisper_alert",
            "bond_shield_off",
            "bond_sanctuary_invite",
            "admin_notice",
            "system"
        )
        val safeType = if (type in allowedTypes) type else "system"
        return try {
            val mySnap = runCatching { db.collection("profiles").document(uid).get().await() }.getOrNull()
            val myName = mySnap?.getString("displayName")?.takeIf { it.isNotBlank() }
                ?: mySnap?.getString("username")?.takeIf { it.isNotBlank() }
                ?: "Voktalk Partner"
            val notifRef = db.collection("users").document(targetUid).collection("notifications").document()
            val payload = mutableMapOf<String, Any>(
                "userId" to targetUid,
                "type" to safeType,
                "title" to title.trim().ifBlank { "Bond Alert" }.take(80),
                "body" to body.trim().ifBlank { "Update from your partner." }.take(240),
                "actorId" to uid,
                "actorName" to myName.take(50),
                "read" to false,
                "createdAt" to FieldValue.serverTimestamp()
            )
            if (roomId.isNotBlank()) {
                payload["roomId"] = roomId.trim().take(128)
            }
            notifRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
