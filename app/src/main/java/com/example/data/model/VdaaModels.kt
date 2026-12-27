package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val username: String = "",
    val displayName: String = "",
    val bio: String = "",
    val avatarColorIndex: Long = 0L,
    val anonymousMode: Boolean = true,
    val level: Long = 1L,
    val totalXp: Long = 0L,
    val premiumMember: Boolean = false,
    val accountStatus: String = "active",
    val onboardingCompleted: Boolean = false,
    val dailyStreak: Long = 0L,
    val lastCheckInDate: String = "",
    val totalCheckIns: Long = 0L,
    val allowFriendRequests: Boolean = true,
    val directCallDnd: Boolean = false,
    val online: Boolean = false,
    val lastSeenEpochMs: Long = 0L,
    val roomBanned: Boolean = false,
    val roomBanReason: String = "",
    val deviceIdHash: String = "",
    val relationshipStatus: String = "single", // "single", "bonded", "cooling_off_unlink"
    val bondId: String = "",
    val bondedPartnerId: String = "",
    val bondedPartnerName: String = "",
    val bondStartedEpochMs: Long = 0L,
    val unlinkRequestedAtEpochMs: Long = 0L,
    val unlinkEffectiveAtEpochMs: Long = 0L,
    val recentlyUnlinkedUntilEpochMs: Long = 0L,
    val bondShieldOff: Boolean = false,
    val loyalStreakDays: Long = 0L,
    val sanctuaryRoomId: String = "",
    val flirtActivityCount: Long = 0L,
    val loungeSessionsCount: Long = 0L,
    val lastFlirtActivityEpochMs: Long = 0L,
    val activityPresence: String = "online", // "online", "in_couple_room", "in_social_lounge", "offline"
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val publicPersonaName: String
        get() = if (anonymousMode || displayName.isBlank()) username.ifBlank { "Voktalk_User" } else displayName

    val hasActiveBond: Boolean
        get() = relationshipStatus == "bonded" || relationshipStatus == "cooling_off_unlink"

    fun isCommitted(): Boolean = hasActiveBond

    val isCoolingOffUnlink: Boolean
        get() = relationshipStatus == "cooling_off_unlink"

    fun isRecentlyUnlinked(nowMs: Long = System.currentTimeMillis()): Boolean =
        recentlyUnlinkedUntilEpochMs > nowMs

    fun effectiveActivityPresence(nowMs: Long = System.currentTimeMillis()): String {
        if (!isCurrentlyOnline(nowMs)) return "offline"
        return when (activityPresence) {
            "in_couple_room", "in_social_lounge", "online" -> activityPresence
            else -> "online"
        }
    }

    fun activityPresenceLabel(nowMs: Long = System.currentTimeMillis()): String = when (effectiveActivityPresence(nowMs)) {
        "in_couple_room" -> "In Couple Room"
        "in_social_lounge" -> "In Social Lounge"
        "online" -> "Online"
        else -> presenceSubtitle(nowMs)
    }

    fun isCurrentlyOnline(nowMs: Long = System.currentTimeMillis()): Boolean {
        if (!online) return false
        val refMs = lastSeenEpochMs.takeIf { it > 0L } ?: updatedAt?.toDate()?.time ?: 0L
        if (refMs <= 0L) return online
        return (nowMs - refMs) <= ONLINE_STALE_TIMEOUT_MS
    }

    fun presenceSubtitle(nowMs: Long = System.currentTimeMillis()): String {
        if (isCurrentlyOnline(nowMs)) {
            return when (activityPresence) {
                "in_couple_room" -> "In Couple Room"
                "in_social_lounge" -> "In Social Lounge"
                else -> "Online"
            }
        }
        val refMs = lastSeenEpochMs.takeIf { it > 0L } ?: updatedAt?.toDate()?.time ?: 0L
        if (refMs <= 0L) return "Offline"
        val mins = ((nowMs - refMs) / 60_000L).coerceAtLeast(1L)
        return when {
            mins < 60L -> "Last seen ${mins}m ago"
            mins < 1440L -> "Last seen ${mins / 60L}h ago"
            else -> "Offline"
        }
    }

    companion object {
        const val ONLINE_STALE_TIMEOUT_MS = 75_000L
        const val STATUS_SINGLE = "single"
        const val STATUS_BONDED = "bonded"
        const val STATUS_COOLING_OFF_UNLINK = "cooling_off_unlink"
        const val REL_SINGLE = STATUS_SINGLE
        const val REL_BONDED = STATUS_BONDED
        const val REL_COOLING_OFF_UNLINK = STATUS_COOLING_OFF_UNLINK
        const val PRESENCE_ONLINE = "online"
        const val PRESENCE_IN_COUPLE_ROOM = "in_couple_room"
        const val PRESENCE_IN_SOCIAL_LOUNGE = "in_social_lounge"
        const val PRESENCE_COUPLE_ROOM = PRESENCE_IN_COUPLE_ROOM
        const val PRESENCE_SOCIAL_LOUNGE = PRESENCE_IN_SOCIAL_LOUNGE
        const val PRESENCE_OFFLINE = "offline"
    }
}

enum class FriendPresenceTransition {
    CAME_ONLINE,
    WENT_OFFLINE
}

data class FriendPresenceChange(
    val friendId: String,
    val friendName: String,
    val transition: FriendPresenceTransition
)

/**
 * Compares previously observed friend online states against the latest snapshot and returns
 * every friend who just came online or just went offline.
 */
fun detectFriendPresenceTransitions(
    previousOnlineByUid: MutableMap<String, Boolean>,
    currentFriends: Map<String, Pair<String, Boolean>>,
    initialized: Boolean
): List<FriendPresenceChange> {
    if (!initialized) {
        currentFriends.forEach { (peerId, pair) ->
            previousOnlineByUid[peerId] = pair.second
        }
        return emptyList()
    }
    val changes = mutableListOf<FriendPresenceChange>()
    currentFriends.forEach { (peerId, pair) ->
        val wasOnline = previousOnlineByUid[peerId]
        val isNowOnline = pair.second
        previousOnlineByUid[peerId] = isNowOnline
        if (wasOnline == null) {
            if (isNowOnline) {
                changes.add(FriendPresenceChange(peerId, pair.first, FriendPresenceTransition.CAME_ONLINE))
            }
        } else if (!wasOnline && isNowOnline) {
            changes.add(FriendPresenceChange(peerId, pair.first, FriendPresenceTransition.CAME_ONLINE))
        } else if (wasOnline && !isNowOnline) {
            changes.add(FriendPresenceChange(peerId, pair.first, FriendPresenceTransition.WENT_OFFLINE))
        }
    }
    return changes
}

@Keep
@IgnoreExtraProperties
data class PrivateAccount(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val linkedProvider: String = "google.com",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WalletAccount(
    @DocumentId val id: String = "",
    val userId: String = "",
    val coinBalance: Long = 0L,
    val totalSpentCoins: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WalletTransaction(
    @DocumentId val id: String = "",
    val userId: String = "",
    val txType: String = "topup",
    val amount: Long = 0L,
    val description: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserBlock(
    @DocumentId val id: String = "",
    val userId: String = "",
    val blockedUserId: String = "",
    val blockedUsername: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class VoiceRoom(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val ownerUsername: String = "",
    val title: String = "",
    val description: String = "",
    val roomCode: String = "",
    val category: String = "Chill",
    val backgroundThemeId: String = "midnight_obsidian",
    val visibility: String = "public",
    val status: String = "active",
    val roomLockMode: String = "open",
    val maxMembers: Long = 50L,
    val maxSpeakers: Long = 10L,
    val memberCount: Long = 0L,
    val speakerCount: Long = 0L,
    val announcementLocked: Boolean = false,
    val announcementText: String = "",
    val announcementBy: String = "",
    val memberUids: List<String> = emptyList(),
    val approvedMemberUids: List<String> = emptyList(),
    val adminUids: List<String> = emptyList(),
    val bannedUids: List<String> = emptyList(),
    val tempBans: Map<String, Long> = emptyMap(),
    val tempBanNames: Map<String, String> = emptyMap(),
    val adminVoteMap: Map<String, List<String>> = emptyMap(),
    val tempAdmins: Map<String, Long> = emptyMap(),
    val tempAdminCooldowns: Map<String, Long> = emptyMap(),
    val bigBossTakeoverActive: Boolean = false,
    val bigBossBroadcastAudioUrl: String = "",
    val bigBossArrivalNonce: Long = 0L,
    val bigBossArrivalPhrase: String = "",
    val bigBossArrivalAudioUrl: String = "",
    val peakConcurrentListeners: Long = 0L,
    val totalRoomJoins: Long = 0L,
    val totalSeatDurationSeconds: Long = 0L,
    val completedSeatSessions: Long = 0L,
    val totalMessagesSent: Long = 0L,
    val totalGiftsReceived: Long = 0L,
    val totalGiftCoinsReceived: Long = 0L,
    val youtubeEnabled: Boolean = false,
    val youtubeVideoId: String = "",
    val youtubeVideoTitle: String = "",
    val youtubeChannelTitle: String = "",
    val youtubeThumbnailUrl: String = "",
    val youtubePlaying: Boolean = false,
    val youtubePositionSeconds: Long = 0L,
    val youtubeUpdatedAtEpochMs: Long = 0L,
    val youtubeStartedBy: String = "",
    val activeGame: RoomActiveGame? = null,
    val debateVotes: Map<String, String> = emptyMap(),
    val autoWipeChatMinutes: Long = 0L,
    val voiceProvider: String = "JITSI",
    val voiceProviderEpoch: Long = 0L,
    val voiceChannelId: String = "",
    val roomExperienceType: String = "standard", // "standard", "velvet_lounge", "couple_sanctuary"
    val sofaColorId: String = "velvet_crimson",
    val moodLightingId: String = "midnight_velvet",
    val chemistryScore: Long = 0L,
    val chemistryPartnerUids: List<String> = emptyList(),
    val vipSofaUnlockedUntilEpochMs: Long = 0L,
    val vipSofaPairUids: List<String> = emptyList(),
    val spicyCardState: SpicyCardState? = null,
    val roleplayPromptText: String = "",
    val whisperModeEnabled: Boolean = false,
    val blindfoldFlirtEnabled: Boolean = false,
    val whisperPairUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val jitsiConferenceUri: String
        get() = "https://meet.voktalk.com/vdaa-room-${roomCode.lowercase()}"

    val effectivePeakConcurrentListeners: Long
        get() = maxOf(peakConcurrentListeners, memberCount)

    val hasActiveYouTubeVideo: Boolean
        get() = youtubeEnabled && youtubeVideoId.trim().length == 11

    val hasActiveGame: Boolean
        get() = activeGame != null && activeGame.type.trim() in listOf("rapid_fire", "truth_dare", "debate")

    val isVelvetLounge: Boolean
        get() = roomExperienceType == EXPERIENCE_VELVET_LOUNGE

    val isCoupleSanctuary: Boolean
        get() = roomExperienceType == EXPERIENCE_COUPLE_SANCTUARY

    val isLoungeOrSanctuary: Boolean
        get() = isVelvetLounge || isCoupleSanctuary

    val isGlobalRoom: Boolean
        get() = id.equals("global_room", ignoreCase = true) ||
            roomExperienceType.equals("global", ignoreCase = true) ||
            category.equals("Global", ignoreCase = true) ||
            title.trim().equals("Global Room", ignoreCase = true) ||
            title.contains("Global Room", ignoreCase = true)

    fun isVipSofaActive(nowMs: Long = System.currentTimeMillis()): Boolean =
        vipSofaUnlockedUntilEpochMs > nowMs && vipSofaPairUids.size >= 2

    fun vipSofaRemainingSeconds(nowMs: Long = System.currentTimeMillis()): Long =
        if (vipSofaUnlockedUntilEpochMs > nowMs) ((vipSofaUnlockedUntilEpochMs - nowMs) / 1000L).coerceAtLeast(0L) else 0L

    fun debateVoteCounts(): Pair<Int, Int> {
        var countA = 0
        var countB = 0
        debateVotes.values.forEach { side ->
            when (side) {
                "A" -> countA += 1
                "B" -> countB += 1
            }
        }
        return countA to countB
    }

    fun myDebateVote(uid: String): String? {
        if (uid.isBlank()) return null
        val v = debateVotes[uid]
        return if (v == "A" || v == "B") v else null
    }

    fun computeCurrentYouTubePositionSeconds(nowMs: Long = System.currentTimeMillis()): Long {
        val base = youtubePositionSeconds.coerceIn(0L, 86_400L)
        if (!youtubePlaying || youtubeUpdatedAtEpochMs <= 0L) return base
        val elapsed = ((nowMs - youtubeUpdatedAtEpochMs) / 1000L).coerceAtLeast(0L)
        return (base + elapsed).coerceIn(0L, 86_400L)
    }

    /**
     * Resolves the effective lock policy with full backward compatibility for existing room docs:
     * - "open": open for all users
     * - "admins_members_only": only Room Owner, Room Admins, and Approved Room Members may enter
     * - "full_lock": locked for all users, including Room Admins and Approved Room Members (Owner/Safety Admin only)
     */
    val effectiveLockMode: String
        get() = when {
            roomLockMode in listOf(LOCK_MODE_OPEN, LOCK_MODE_ADMINS_MEMBERS, LOCK_MODE_FULL) -> roomLockMode
            status == "locked" -> LOCK_MODE_ADMINS_MEMBERS
            else -> LOCK_MODE_OPEN
        }

    fun activeTempBanExpiresAt(uid: String, nowMs: Long = System.currentTimeMillis()): Long? {
        if (uid.isBlank() || uid == ownerId) return null
        val expiresAt = tempBans[uid] ?: return null
        return if (expiresAt > nowMs) expiresAt else null
    }

    fun isTempBanned(uid: String, nowMs: Long = System.currentTimeMillis()): Boolean =
        activeTempBanExpiresAt(uid, nowMs) != null

    fun activeTempBanEntries(nowMs: Long = System.currentTimeMillis()): List<Triple<String, String, Long>> =
        tempBans.entries
            .filter { (uid, expiresAt) -> uid.isNotBlank() && uid != ownerId && expiresAt > nowMs }
            .sortedBy { it.value }
            .map { (uid, expiresAt) ->
                val name = tempBanNames[uid]?.takeIf { it.isNotBlank() } ?: "User_${uid.take(5)}"
                Triple(uid, name, expiresAt)
            }

    fun activeTempAdminExpiresAt(uid: String, nowMs: Long = System.currentTimeMillis()): Long? {
        if (uid.isBlank() || uid == ownerId) return null
        val expiresAt = tempAdmins[uid] ?: return null
        return if (expiresAt > nowMs) expiresAt else null
    }

    fun isActiveTempAdmin(uid: String, nowMs: Long = System.currentTimeMillis()): Boolean =
        activeTempAdminExpiresAt(uid, nowMs) != null

    fun isEffectiveRoomAdmin(uid: String, nowMs: Long = System.currentTimeMillis()): Boolean {
        if (uid.isBlank()) return false
        return uid in adminUids || isActiveTempAdmin(uid, nowMs)
    }

    fun tempAdminCooldownExpiresAt(uid: String, nowMs: Long = System.currentTimeMillis()): Long? {
        if (uid.isBlank()) return null
        val cooldownUntil = tempAdminCooldowns[uid] ?: return null
        return if (cooldownUntil > nowMs) cooldownUntil else null
    }

    fun isInTempAdminCooldown(uid: String, nowMs: Long = System.currentTimeMillis()): Boolean =
        tempAdminCooldownExpiresAt(uid, nowMs) != null

    fun adminVoteCountFor(targetUid: String): Int =
        adminVoteMap[targetUid]?.filter { it.isNotBlank() }?.distinct()?.size ?: 0

    fun hasVotedForAdmin(targetUid: String, voterUid: String): Boolean =
        voterUid.isNotBlank() && (adminVoteMap[targetUid]?.contains(voterUid) == true)

    fun canUserEnterRoom(uid: String, isSafetyAdmin: Boolean = false, nowMs: Long = System.currentTimeMillis()): Boolean {
        if (uid.isBlank()) return false
        if (isSafetyAdmin || uid == ownerId) return true
        if (status == "closed" || status == "suspended") return false
        if (uid in bannedUids) return false
        if (isTempBanned(uid, nowMs)) return false
        val isRoomAdminNow = isEffectiveRoomAdmin(uid, nowMs)
        return when (effectiveLockMode) {
            LOCK_MODE_FULL -> false
            LOCK_MODE_ADMINS_MEMBERS -> isRoomAdminNow || uid in approvedMemberUids
            else -> status != "locked" || isRoomAdminNow || uid in approvedMemberUids
        }
    }

    /**
     * Whether [uid] may be connected to this room's audio, including the silent connection made
     * behind the preview screen. Mirrors the server-side checks in RoomRepository.joinRoomById so
     * nobody receives a locked or full room's audio before they are allowed in.
     */
    fun canUserConnectAudio(uid: String, isSafetyAdmin: Boolean = false, nowMs: Long = System.currentTimeMillis()): Boolean {
        if (uid.isBlank() || roomCode.isBlank()) return false
        if (status == "closed" || status == "suspended") return false
        if (isSafetyAdmin || uid == ownerId) return true
        if (uid in bannedUids || isTempBanned(uid, nowMs)) return false
        val isMember = uid in memberUids
        if (!isMember && memberUids.size >= VdaaProgression.MAX_ROOM_MEMBERS) return false
        return canUserEnterRoom(uid, nowMs = nowMs) ||
            (isMember && effectiveLockMode != LOCK_MODE_FULL)
    }

    fun computeAverageSeatDurationSeconds(
        activeSeats: List<RoomSeat>,
        nowMs: Long = System.currentTimeMillis()
    ): Long {
        val activeSessions = activeSeats.filter { it.occupied && it.seatedAtEpochMs > 0L }
        val activeElapsedSec = activeSessions.sumOf { it.elapsedSeatSeconds(nowMs) }
        val totalSessions = completedSeatSessions + activeSessions.size.toLong()
        if (totalSessions <= 0L) return 0L
        return (totalSeatDurationSeconds + activeElapsedSec) / totalSessions
    }

    companion object {
        const val LOCK_MODE_OPEN = "open"
        const val LOCK_MODE_ADMINS_MEMBERS = "admins_members_only"
        const val LOCK_MODE_FULL = "full_lock"
        const val VOTE_ADMIN_THRESHOLD = 7
        const val VOTE_ADMIN_DURATION_MS = 30L * 60L * 1000L
        const val VOTE_ADMIN_COOLDOWN_MS = 60L * 60L * 1000L
        const val EXPERIENCE_STANDARD = "standard"
        const val EXPERIENCE_VELVET_LOUNGE = "velvet_lounge"
        const val EXPERIENCE_COUPLE_SANCTUARY = "couple_sanctuary"
        const val DEFAULT_SOFA_COLOR = "velvet_crimson"
        const val DEFAULT_MOOD_LIGHTING = "midnight_velvet"
    }
}

@Keep
@IgnoreExtraProperties
data class SpicyCardState(
    val cardId: String = "",
    val cardType: String = "truth", // "truth", "dare", "confession"
    val promptText: String = "",
    val requestedByUid: String = "",
    val agreedUids: List<String> = emptyList(),
    val active: Boolean = false,
    val isMidnightExclusive: Boolean = false
) {
    val isRevealedForPair: Boolean
        get() = active && agreedUids.distinct().size >= 2

    val isRevealed: Boolean
        get() = isRevealedForPair

    fun toFirestoreMap(): Map<String, Any> = mapOf(
        "cardId" to cardId.trim().take(40),
        "cardType" to cardType.trim().ifBlank { "truth" },
        "promptText" to promptText.trim().take(240),
        "requestedByUid" to requestedByUid.trim().take(128),
        "agreedUids" to agreedUids.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(2),
        "active" to active,
        "isMidnightExclusive" to isMidnightExclusive
    )
}

@Keep
@IgnoreExtraProperties
data class PartnerBond(
    @DocumentId val id: String = "",
    val participantIds: List<String> = emptyList(),
    val requesterId: String = "",
    val requesterName: String = "",
    val partnerId: String = "",
    val partnerName: String = "",
    val status: String = "pending", // "pending", "active", "cooling_off", "ended", "rejected"
    val sanctuaryRoomId: String = "",
    val unlinkRequestedBy: String = "",
    val unlinkRequestedAtEpochMs: Long = 0L,
    val unlinkEffectiveAtEpochMs: Long = 0L,
    val shieldOffByUid: String = "",
    val shieldOffAtEpochMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun otherPartnerId(myUid: String): String =
        if (requesterId == myUid) partnerId else requesterId

    fun otherPartnerName(myUid: String): String =
        if (requesterId == myUid) partnerName else requesterName

    fun isCoolingOffRemaining(nowMs: Long = System.currentTimeMillis()): Long =
        if (status == "cooling_off" && unlinkEffectiveAtEpochMs > nowMs) {
            (unlinkEffectiveAtEpochMs - nowMs).coerceAtLeast(0L)
        } else 0L

    fun remainingCoolingOffMs(nowMs: Long = System.currentTimeMillis()): Long =
        isCoolingOffRemaining(nowMs)

    fun isCoolingOffExpired(nowMs: Long = System.currentTimeMillis()): Boolean =
        status == "cooling_off" && unlinkEffectiveAtEpochMs > 0L && nowMs >= unlinkEffectiveAtEpochMs

    companion object {
        const val STATUS_PENDING = "pending"
        const val STATUS_ACTIVE = "active"
        const val STATUS_COOLING_OFF = "cooling_off"
        const val STATUS_ENDED = "ended"
        const val STATUS_REJECTED = "rejected"
        const val UNLINK_COOLING_OFF_MS = 24L * 60L * 60L * 1000L
        const val EX_BOND_TAG_DURATION_MS = 7L * 24L * 60L * 60L * 1000L
    }
}

@Keep
@IgnoreExtraProperties
data class RoomActiveGame(
    val type: String = "", // "rapid_fire", "truth_dare", "debate"
    val subMode: String = "", // "", "truth", "dare"
    val promptId: String = "",
    val promptCategory: String = "",
    val promptText: String = "",
    val optionA: String = "",
    val optionB: String = "",
    val targetUserId: String = "",
    val targetUserName: String = "",
    val targetSeatNumber: Long = 0L,
    val score: Long = 0L,
    val roundNumber: Long = 1L,
    val timerDurationSec: Long = 30L,
    val timerEndsAtEpochMs: Long = 0L,
    val startedByUid: String = "",
    val startedByName: String = "",
    val usedPromptIds: List<String> = emptyList()
) {
    fun toFirestoreMap(): Map<String, Any> = mapOf(
        "type" to type.trim().take(24),
        "subMode" to subMode.trim().take(16),
        "promptId" to promptId.trim().take(40),
        "promptCategory" to promptCategory.trim().take(40),
        "promptText" to promptText.trim().take(260),
        "optionA" to optionA.trim().take(48),
        "optionB" to optionB.trim().take(48),
        "targetUserId" to targetUserId.trim().take(128),
        "targetUserName" to targetUserName.trim().take(50),
        "targetSeatNumber" to targetSeatNumber.coerceIn(0L, 10L),
        "score" to score.coerceIn(0L, 999L),
        "roundNumber" to roundNumber.coerceIn(1L, 999L),
        "timerDurationSec" to timerDurationSec.coerceIn(0L, 120L),
        "timerEndsAtEpochMs" to timerEndsAtEpochMs.coerceAtLeast(0L),
        "startedByUid" to startedByUid.trim().take(128),
        "startedByName" to startedByName.trim().take(50),
        "usedPromptIds" to usedPromptIds.map { it.trim().take(40) }.filter { it.isNotBlank() }.takeLast(60)
    )
}

data class AdminVoteOutcome(
    val addedVote: Boolean,
    val promotedToTempAdmin: Boolean,
    val blockedByCooldown: Boolean = false,
    val voteCount: Int,
    val targetName: String,
    val message: String
)

@Keep
@IgnoreExtraProperties
data class DeviceRegistryEntry(
    @DocumentId val id: String = "",
    val deviceHash: String = "",
    val accountUids: List<String> = emptyList(),
    val accountFirstSeenMs: Map<String, Long> = emptyMap(),
    val bannedUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    companion object {
        const val MAX_ALLOWED_ACCOUNTS_PER_DEVICE = 3
    }
}

data class DevicePolicyResult(
    val deviceHash: String,
    val roomBanned: Boolean,
    val totalAccountsOnDevice: Int,
    val allowedAccountUids: List<String>,
    val newlyBannedUids: List<String>,
    val banReason: String = ""
)

@Keep
@IgnoreExtraProperties
data class RoomSeatOffer(
    @DocumentId val id: String = "",
    val roomId: String = "",
    val targetUserId: String = "",
    val targetName: String = "",
    val offeredByUid: String = "",
    val offeredByName: String = "",
    val seatNumber: Long = 1L,
    val createdAtEpochMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TypingStatus(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val typing: Boolean = false,
    val updatedAtEpochMs: Long = 0L,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun isActivelyTyping(nowMs: Long = System.currentTimeMillis()): Boolean {
        if (!typing || userId.isBlank()) return false
        val refMs = updatedAtEpochMs.takeIf { it > 0L } ?: updatedAt?.toDate()?.time ?: 0L
        if (refMs <= 0L) return false
        return (nowMs - refMs) <= 8_000L
    }
}

@Keep
@IgnoreExtraProperties
data class RoomPresence(
    @DocumentId val id: String = "",
    val roomId: String = "",
    val userId: String = "",
    val displayName: String = "",
    val lastActiveEpochMs: Long = 0L,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun isOnline(nowMs: Long = System.currentTimeMillis(), maxStaleMs: Long = ONLINE_TTL_MS): Boolean {
        val refMs = updatedAt?.toDate()?.time?.takeIf { it > 0L } ?: lastActiveEpochMs
        if (refMs <= 0L) return false
        return (nowMs - refMs) <= maxStaleMs
    }

    companion object {
        const val ONLINE_TTL_MS = 30_000L
        const val HEARTBEAT_INTERVAL_MS = 10_000L
        const val SEAT_JOIN_PRESENCE_GRACE_MS = 20_000L

        fun computeActiveOnlineUids(
            presences: List<RoomPresence>,
            currentUserId: String,
            includeSelf: Boolean,
            nowMs: Long = System.currentTimeMillis(),
            maxStaleMs: Long = ONLINE_TTL_MS
        ): Set<String> {
            val active = presences
                .filter { it.userId.isNotBlank() && it.isOnline(nowMs = nowMs, maxStaleMs = maxStaleMs) }
                .map { it.userId }
                .toMutableSet()
            if (includeSelf && currentUserId.isNotBlank()) {
                active.add(currentUserId)
            }
            return active
        }

        /**
         * Returns seats with stale remote occupants (e.g. users whose app was force-killed by an
         * Android OEM before exit cleanup could finish) hidden once room presence has loaded and
         * their presence heartbeat has expired beyond [joinGraceMs].
         */
        fun filterLiveSeats(
            seats: List<RoomSeat>,
            onlineUids: Set<String>,
            currentUserId: String,
            presenceLoaded: Boolean,
            nowMs: Long = System.currentTimeMillis(),
            joinGraceMs: Long = SEAT_JOIN_PRESENCE_GRACE_MS
        ): List<RoomSeat> {
            if (!presenceLoaded) return seats
            return seats.map { seat ->
                if (!seat.occupied) {
                    seat
                } else if (seat.occupantId == currentUserId || seat.occupantId in onlineUids) {
                    seat
                } else {
                    val seatedAgeMs = if (seat.seatedAtEpochMs > 0L) nowMs - seat.seatedAtEpochMs else Long.MAX_VALUE
                    if (seatedAgeMs in 0L..joinGraceMs) {
                        seat
                    } else {
                        seat.copy(
                            occupantId = "",
                            occupantName = "",
                            occupantLevel = 0L,
                            occupantPremium = false,
                            occupantLocked = false,
                            micPermission = "allowed",
                            seatedAtEpochMs = 0L,
                            voteUids = emptyList()
                        )
                    }
                }
            }
        }
    }
}

fun formatDurationCompact(seconds: Long): String {
    val safe = seconds.coerceAtLeast(0L)
    val hours = safe / 3600L
    val mins = (safe % 3600L) / 60L
    val secs = safe % 60L
    return when {
        hours > 0L -> String.format(java.util.Locale.US, "%dh %02dm", hours, mins)
        mins > 0L -> String.format(java.util.Locale.US, "%dm %02ds", mins, secs)
        else -> String.format(java.util.Locale.US, "%ds", secs)
    }
}

@Keep
@IgnoreExtraProperties
data class RoomInvite(
    @DocumentId val id: String = "",
    val roomId: String = "",
    val roomCode: String = "",
    val roomTitle: String = "",
    val createdBy: String = "",
    val maxUses: Long = 25L,
    val uses: Long = 0L,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RoomSeat(
    @DocumentId val id: String = "",
    val roomId: String = "",
    val seatNumber: Long = 1L,
    val occupantId: String = "",
    val occupantName: String = "",
    val occupantLevel: Long = 0L,
    val occupantPremium: Boolean = false,
    val seatLocked: Boolean = false,
    val occupantLocked: Boolean = false,
    val micPermission: String = "allowed",
    val seatedAtEpochMs: Long = 0L,
    val voteUids: List<String> = emptyList(),
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val occupied: Boolean get() = occupantId.isNotBlank()
    val canSpeak: Boolean get() = occupied && micPermission == "allowed"
    val voteCount: Int get() = voteUids.size

    fun elapsedSeatSeconds(nowMs: Long = System.currentTimeMillis()): Long {
        if (!occupied || seatedAtEpochMs <= 0L) return 0L
        return ((nowMs - seatedAtEpochMs) / 1000L).coerceIn(0L, 86400L)
    }

    companion object {
        const val AUTO_UNSEAT_VOTE_THRESHOLD = 5
        const val VOTE_TEMP_BAN_DURATION_MS = 10L * 60L * 1000L
    }
}

data class SeatVoteOutcome(
    val addedVote: Boolean,
    val removedFromSeat: Boolean,
    val voteCount: Int,
    val targetName: String,
    val seatNumber: Int
)

@Keep
@IgnoreExtraProperties
data class RoomMessage(
    @DocumentId val id: String = "",
    val roomId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val senderLevel: Long = 1L,
    val senderRole: String = "member",
    val messageType: String = "text",
    val content: String = "",
    val giftName: String? = null,
    val giftCoins: Long? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MatchQueueEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val username: String = "",
    val level: Long = 1L,
    val language: String = "en",
    val interests: List<String> = emptyList(),
    val status: String = "waiting",
    val callSessionId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CallSession(
    @DocumentId val id: String = "",
    val callType: String = "random",
    val conferenceName: String = "",
    val participantIds: List<String> = emptyList(),
    val callerId: String = "",
    val calleeId: String = "",
    val callerName: String = "",
    val calleeName: String = "",
    val callerAccepted: Boolean = false,
    val calleeAccepted: Boolean = false,
    val status: String = "pending",
    val durationSeconds: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun hasPendingActionFor(userId: String): Boolean {
        if (status != "pending" || userId.isBlank()) return false
        return (callerId == userId && !callerAccepted) || (calleeId == userId && !calleeAccepted)
    }

    fun partnerIdFor(currentUserId: String): String =
        if (callerId == currentUserId) calleeId else callerId

    fun partnerNameFor(currentUserId: String): String =
        if (callerId == currentUserId) calleeName else callerName

    companion object {
        const val MAX_RANDOM_CALL_SECONDS = 3600L // 60 minutes hard cap for Random Calls
    }
}

fun findIncomingPendingCall(sessions: List<CallSession>, currentUserId: String): CallSession? =
    sessions.firstOrNull { it.hasPendingActionFor(currentUserId) }

/**
 * Random calls appear in Call History ONLY if the participants became friends
 * (sent & accepted a friend request). Direct friend calls ("group") remain visible.
 */
fun filterEligibleCallHistory(
    sessions: List<CallSession>,
    currentUserId: String,
    friendIds: Set<String>
): List<CallSession> =
    sessions.filter { session ->
        if (session.status != "ended" && session.status != "rejected") return@filter false
        if (session.callType == "random") {
            val partnerId = session.partnerIdFor(currentUserId)
            partnerId.isNotBlank() && partnerId in friendIds
        } else {
            true
        }
    }

@Keep
@IgnoreExtraProperties
data class CallReconnectRequest(
    @DocumentId val id: String = "",
    val participantIds: List<String> = emptyList(),
    val requesterUids: List<String> = emptyList(),
    val user1Id: String = "",
    val user1Name: String = "",
    val user2Id: String = "",
    val user2Name: String = "",
    val callSessionId: String = "",
    val expiresAtEpochMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun isActiveWindow(nowMs: Long = System.currentTimeMillis()): Boolean =
        expiresAtEpochMs > nowMs

    companion object {
        const val RECONNECT_WINDOW_MS = 2L * 60L * 1000L // 2 minutes mutual window
    }
}

@Keep
@IgnoreExtraProperties
data class CallGiftEvent(
    @DocumentId val id: String = "",
    val callId: String = "",
    val participantIds: List<String> = emptyList(),
    val senderId: String = "",
    val senderName: String = "",
    val receiverId: String = "",
    val receiverName: String = "",
    val giftId: String = "",
    val giftName: String = "",
    val giftEmoji: String = "",
    val giftCoins: Long = 0L,
    val xpBonus: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FriendRequest(
    @DocumentId val id: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val receiverId: String = "",
    val receiverName: String = "",
    val source: String = "same_room",
    val status: String = "pending",
    val participantIds: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Friendship(
    @DocumentId val id: String = "",
    val userIds: List<String> = emptyList(),
    val user1Id: String = "",
    val user1Name: String = "",
    val user2Id: String = "",
    val user2Name: String = "",
    val unfollowedByUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun isUnfollowedBy(uid: String): Boolean =
        uid.isNotBlank() && uid in unfollowedByUids

    fun isFollowingFor(uid: String): Boolean =
        uid.isNotBlank() && uid !in unfollowedByUids

    fun isMutualFollow(): Boolean =
        user1Id.isNotBlank() &&
            user2Id.isNotBlank() &&
            isFollowingFor(user1Id) &&
            isFollowingFor(user2Id)
}

@Keep
@IgnoreExtraProperties
data class Conversation(
    @DocumentId val id: String = "",
    val participantIds: List<String> = emptyList(),
    val user1Name: String = "",
    val user2Name: String = "",
    val lastMessage: String = "",
    val lastSenderId: String = "",
    val unreadByUids: List<String> = emptyList(),
    val blockedByUid: String = "",
    val blockedByName: String = "",
    val lastChanceUsed: Boolean = false,
    val unfollowedByUids: List<String> = emptyList(),
    val postUnfollowMsgCounts: Map<String, Long> = emptyMap(),
    val coBrowseStatus: String = "off", // "off", "pending", "accepted"
    val coBrowseInitiatorId: String = "",
    val coBrowseInitiatorName: String = "",
    val coBrowseAcceptedBy: String = "",
    val coBrowseUrl: String = "",
    val coBrowseUpdatedBy: String = "",
    val coBrowseUpdatedByName: String = "",
    val coBrowseNonce: Long = 0L,
    val coBrowsePlaying: Boolean = false,
    val coBrowsePositionSec: Long = 0L,
    val gifApprovalStatus: String = "off", // "off", "pending", "accepted"
    val gifRequesterId: String = "",
    val gifRequesterName: String = "",
    val gifApprovedById: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    companion object {
        const val MAX_MESSAGES_AFTER_UNFOLLOW = 3
    }

    fun isUnfollowActive(): Boolean = unfollowedByUids.isNotEmpty()

    fun isUnfollowedBy(uid: String): Boolean =
        uid.isNotBlank() && uid in unfollowedByUids

    fun isUnfollowedByPeer(uid: String): Boolean =
        uid.isNotBlank() && unfollowedByUids.any { it.isNotBlank() && it != uid }

    fun messagesSentAfterUnfollowBy(uid: String): Int =
        if (uid.isBlank()) 0 else (postUnfollowMsgCounts[uid] ?: 0L).toInt().coerceAtLeast(0)

    fun remainingMessagesAfterUnfollow(uid: String): Int =
        if (!isUnfollowActive()) MAX_MESSAGES_AFTER_UNFOLLOW
        else (MAX_MESSAGES_AFTER_UNFOLLOW - messagesSentAfterUnfollowBy(uid)).coerceAtLeast(0)

    fun isPostUnfollowLimitReached(uid: String): Boolean =
        isUnfollowActive() && messagesSentAfterUnfollowBy(uid) >= MAX_MESSAGES_AFTER_UNFOLLOW

    fun isCoBrowseAcceptedForBoth(): Boolean =
        coBrowseStatus == "accepted" &&
            coBrowseInitiatorId.isNotBlank() &&
            coBrowseAcceptedBy.isNotBlank() &&
            coBrowseInitiatorId != coBrowseAcceptedBy

    fun isCoBrowsePending(): Boolean =
        coBrowseStatus == "pending" && coBrowseInitiatorId.isNotBlank()

    fun isCoBrowseIncomingInviteFor(uid: String): Boolean =
        isCoBrowsePending() && uid.isNotBlank() && coBrowseInitiatorId != uid

    fun isCoBrowseWaitingForPeerFrom(uid: String): Boolean =
        isCoBrowsePending() && uid.isNotBlank() && coBrowseInitiatorId == uid

    fun isCoBrowseHost(uid: String): Boolean =
        uid.isNotBlank() &&
            (participantIds.isEmpty() || uid in participantIds) &&
            coBrowseInitiatorId == uid &&
            (isCoBrowsePending() || isCoBrowseAcceptedForBoth())

    fun isCoBrowseViewer(uid: String): Boolean =
        isCoBrowseAcceptedForBoth() &&
            uid.isNotBlank() &&
            (participantIds.isEmpty() || uid in participantIds) &&
            coBrowseAcceptedBy == uid &&
            coBrowseInitiatorId != uid

    fun isGifApprovedForBoth(): Boolean =
        gifApprovalStatus == "accepted" &&
            gifRequesterId.isNotBlank() &&
            gifApprovedById.isNotBlank() &&
            gifRequesterId != gifApprovedById

    fun isGifPending(): Boolean =
        gifApprovalStatus == "pending" && gifRequesterId.isNotBlank()

    fun isGifIncomingRequestFor(uid: String): Boolean =
        isGifPending() && uid.isNotBlank() && gifRequesterId != uid

    fun isGifWaitingForPeerFrom(uid: String): Boolean =
        isGifPending() && uid.isNotBlank() && gifRequesterId == uid
}

@Keep
@IgnoreExtraProperties
data class VdaaNotification(
    @DocumentId val id: String = "",
    val userId: String = "",
    val type: String = "system",
    val title: String = "",
    val body: String = "",
    val actorId: String = "",
    val actorName: String = "",
    val read: Boolean = false,
    val roomId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PlatformSettings(
    @DocumentId val id: String = "",
    val roomCreationMinLevel: Long = 30L,
    val maxRoomMembers: Long = 50L,
    val maxRoomSpeakers: Long = 10L,
    val bigBossEntryVoiceEnabled: Boolean = true,
    val bigBossEntryPhrase: String = "Attention everyone! Big Boss is coming!",
    val bigBossEntryAudioUrl: String = "",
    val bigBossEntryAudioName: String = "",
    val bigBossStealthDefault: Boolean = true,
    val roomLockEnabledForOwners: Boolean = false,
    val updatedBy: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PlatformAd(
    @DocumentId val id: String = "",
    val adType: String = "banner", // "banner", "video", "in_style"
    val title: String = "",
    val subtitle: String = "",
    val ctaLabel: String = "Explore",
    val ctaUrl: String = "",
    val mediaUrl: String = "",
    val placement: String = "all", // "home", "room", "all"
    val accentHex: String = "#F5B942",
    val active: Boolean = true,
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PrivateMessage(
    @DocumentId val id: String = "",
    val conversationId: String = "",
    val participantIds: List<String> = emptyList(),
    val senderId: String = "",
    val senderName: String = "",
    val content: String = "",
    val messageType: String = "text", // "text", "room_invite", "image", "gif", "voice", "screenshot_alert"
    val imageDataBase64: String = "",
    val gifUrl: String = "",
    val audioDataBase64: String = "",
    val audioDurationMs: Long = 0L,
    val audioMimeType: String = "audio/mp4",
    val roomId: String = "",
    val roomTitle: String = "",
    val roomCode: String = "",
    val roomThemeId: String = "",
    val roomCategory: String = "",
    val roomMemberCount: Long = 0L,
    val read: Boolean = false,
    val readAt: Timestamp? = null,
    val edited: Boolean = false,
    val editedAt: Timestamp? = null,
    val deletedForEveryone: Boolean = false,
    val deletedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    companion object {
        const val EDIT_DELETE_WINDOW_MS = 5L * 60L * 1000L
    }

    val isVoiceMessage: Boolean
        get() = messageType == "voice" && audioDataBase64.isNotBlank() && !deletedForEveryone

    fun isWithinFiveMinutes(nowMs: Long = System.currentTimeMillis()): Boolean {
        val createdMs = createdAt?.toDate()?.time ?: return false
        return nowMs >= createdMs - 15_000L && (nowMs - createdMs) <= EDIT_DELETE_WINDOW_MS
    }

    fun canEditBy(uid: String, nowMs: Long = System.currentTimeMillis()): Boolean =
        uid.isNotBlank() &&
            senderId == uid &&
            !deletedForEveryone &&
            messageType == "text" &&
            isWithinFiveMinutes(nowMs)

    fun canDeleteForEveryoneBy(uid: String, nowMs: Long = System.currentTimeMillis()): Boolean =
        uid.isNotBlank() &&
            senderId == uid &&
            !deletedForEveryone &&
            messageType != "screenshot_alert" &&
            isWithinFiveMinutes(nowMs)
}

@Keep
@IgnoreExtraProperties
data class ModerationReport(
    @DocumentId val id: String = "",
    val reporterId: String = "",
    val targetId: String = "",
    val roomId: String = "",
    val reason: String = "",
    val status: String = "open",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AuditLog(
    @DocumentId val id: String = "",
    val actorId: String = "",
    val actorEmail: String = "",
    val targetId: String = "",
    val roomId: String = "",
    val action: String = "",
    val reason: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

enum class GiftTier { FREE, PREMIUM }

data class GiftItem(
    val id: String,
    val name: String,
    val emoji: String,
    val coins: Long,
    val xpBonus: Long,
    val tier: GiftTier = if (coins <= 0L) GiftTier.FREE else GiftTier.PREMIUM,
    val effectTagline: String = ""
) {
    val isFree: Boolean get() = coins <= 0L || tier == GiftTier.FREE
}

object VdaaCatalog {
    val gifts = listOf(
        // Free gifts (0 coins — full-screen celebratory effects)
        GiftItem("gift_clap", "Thunder Applause", "👏", 0L, 1L, GiftTier.FREE, "Golden Shockwave"),
        GiftItem("gift_fire", "Stage Flame", "🔥", 0L, 1L, GiftTier.FREE, "Blazing Inferno"),
        GiftItem("gift_heart", "Neon Heartbeat", "❤️", 0L, 1L, GiftTier.FREE, "Luminous Hearts"),
        GiftItem("gift_confetti", "Party Confetti", "🎉", 0L, 1L, GiftTier.FREE, "Streamer Shower"),
        // Premium coin gifts
        GiftItem("gift_wave", "Sound Wave", "🎵", 10L, 2L, GiftTier.PREMIUM, "Aurora Equalizer"),
        GiftItem("gift_rose", "Neon Rose", "🌹", 25L, 3L, GiftTier.PREMIUM, "Velvet Petal Rain"),
        GiftItem("gift_mic", "Studio Mic", "🎙️", 50L, 5L, GiftTier.PREMIUM, "Concert Spotlight"),
        GiftItem("gift_crown", "Royal Crown", "👑", 150L, 10L, GiftTier.PREMIUM, "Imperial Gold & Diamonds"),
        GiftItem("gift_galaxy", "Starlight Stage", "✨", 500L, 20L, GiftTier.PREMIUM, "Cosmic Supernova")
    )

    fun resolveGift(giftName: String?, giftCoins: Long? = null): GiftItem {
        val cleanName = giftName?.trim().orEmpty()
        gifts.firstOrNull { it.name.equals(cleanName, ignoreCase = true) || it.id.equals(cleanName, ignoreCase = true) }
            ?.let { return it }
        val fallbackCoins = (giftCoins ?: 0L).coerceAtLeast(0L)
        return GiftItem(
            id = "gift_custom_${cleanName.lowercase().replace(" ", "_")}",
            name = cleanName.ifBlank { "Special Gift" },
            emoji = if (fallbackCoins == 0L) "🎉" else "🎁",
            coins = fallbackCoins,
            xpBonus = if (fallbackCoins == 0L) 1L else (fallbackCoins / 10L).coerceIn(1L, 25L),
            tier = if (fallbackCoins == 0L) GiftTier.FREE else GiftTier.PREMIUM,
            effectTagline = if (fallbackCoins == 0L) "Celebration Burst" else "VIP Stage Burst"
        )
    }

    val roomCategories = listOf("All", "Chill", "Music", "Tech", "Late Night", "Debate", "Gaming")
    val matchLanguages = listOf("en" to "English", "hi" to "Hindi", "es" to "Spanish", "any" to "Global")
    val matchInterests = listOf("Music", "Tech", "Business", "Gaming", "Late Night", "Podcasts")
    val quickEmojis = listOf("👏", "🔥", "❤️", "😂", "🎙️", "🙌", "✨")

    val emojiCategories: List<EmojiCategory> = listOf(
        EmojiCategory(
            id = "smileys",
            icon = "😀",
            label = "Smileys",
            emojis = listOf(
                "😀", "😃", "😄", "😁", "😆", "😅", "🤣", "😂", "🙂", "😉",
                "😊", "😇", "🥰", "😍", "🤩", "😘", "😗", "😚", "😋", "😛",
                "😜", "🤪", "😝", "🤑", "🤗", "🤭", "🤫", "🤔", "🤐", "🤨",
                "😐", "😑", "😶", "😏", "😒", "🙄", "😬", "🤥", "😌", "😔",
                "😪", "🤤", "😴", "😷", "🤒", "🤕", "🤢", "🤮", "🤧", "🥵",
                "🥶", "🥴", "😵", "🤯", "🤠", "🥳", "🥸", "😎", "🤓", "🧐",
                "😕", "😟", "🙁", "😮", "😯", "😲", "😳", "🥺", "😦", "😧",
                "😨", "😰", "😥", "😢", "😭", "😱", "😖", "😣", "😞", "😓",
                "😩", "😫", "🥱", "😤", "😡", "😠", "🤬", "😈", "👿", "💀",
                "🤡", "👻", "👽", "🤖", "💩"
            )
        ),
        EmojiCategory(
            id = "gestures",
            icon = "🙌",
            label = "Gestures",
            emojis = listOf(
                "👋", "🤚", "🖐️", "✋", "🖖", "👌", "🤌", "🤏", "✌️", "🤞",
                "🤟", "🤘", "🤙", "👈", "👉", "👆", "👇", "☝️", "👍", "👎",
                "✊", "👊", "🤛", "🤜", "👏", "🙌", "👐", "🤲", "🤝", "🙏",
                "✍️", "💅", "🤳", "💪", "🦵", "👂", "👀", "🧠", "🫡", "🫶"
            )
        ),
        EmojiCategory(
            id = "hearts",
            icon = "❤️",
            label = "Love",
            emojis = listOf(
                "❤️", "🧡", "💛", "💚", "💙", "💜", "🖤", "🤍", "🤎", "💔",
                "❤️‍🔥", "❤️‍🩹", "❣️", "💕", "💞", "💓", "💗", "💖", "💘", "💝",
                "💟", "💌", "💋", "💍", "💎", "🌹", "🥀", "💐", "🧸", "🫂"
            )
        ),
        EmojiCategory(
            id = "party",
            icon = "🎉",
            label = "Party",
            emojis = listOf(
                "🎉", "🎊", "🎈", "🎁", "🎂", "🍰", "🥂", "🍾", "🎆", "🎇",
                "🧨", "✨", "🎀", "🏆", "🥇", "🥈", "🥉", "🏅", "🎖️", "👑",
                "🎭", "🎪", "🎡", "🎢", "🎯", "🎲", "🎮", "🕹️", "🎰", "🃏"
            )
        ),
        EmojiCategory(
            id = "music",
            icon = "🎙️",
            label = "Audio",
            emojis = listOf(
                "🎙️", "🎤", "🎧", "📻", "🔊", "🔉", "🔇", "📢", "📣", "🔔",
                "🔕", "🎵", "🎶", "🎼", "🎹", "🥁", "🎷", "🎺", "🎸", "🪕",
                "🎻", "🎬", "📺", "📱", "💻", "⌨️", "📡", "🔋", "⚡", "💡"
            )
        ),
        EmojiCategory(
            id = "fire",
            icon = "🔥",
            label = "Hype",
            emojis = listOf(
                "🔥", "💯", "💥", "💢", "💫", "💦", "💨", "⚡", "🌟", "⭐",
                "🌠", "🚀", "🛸", "💎", "💰", "💸", "🪙", "📈", "🎯", "✅",
                "❌", "⚠️", "🚫", "🔒", "🔓", "🛡️", "⚔️", "👑", "🧿", "🔮"
            )
        ),
        EmojiCategory(
            id = "food",
            icon = "🍕",
            label = "Food",
            emojis = listOf(
                "☕", "🍵", "🧋", "🥤", "🧃", "🍺", "🍻", "🥂", "🍷", "🍹",
                "🍕", "🍔", "🍟", "🌭", "🍿", "🌮", "🌯", "🍜", "🍣", "🍩",
                "🍪", "🍫", "🍬", "🍦", "🍰", "🍓", "🍉", "🥭", "🍌", "🍎"
            )
        ),
        EmojiCategory(
            id = "nature",
            icon = "🌙",
            label = "Vibes",
            emojis = listOf(
                "☀️", "🌤️", "⛅", "🌧️", "⛈️", "🌈", "🌙", "🌕", "⭐", "🌌",
                "🌊", "🌸", "🌺", "🌻", "🌼", "🌷", "🍀", "🌿", "🌵", "🌴",
                "🦋", "🐝", "🐶", "🐱", "🦁", "🐼", "🦊", "🐯", "🦄", "🐉"
            )
        )
    )
}

data class EmojiCategory(
    val id: String,
    val icon: String,
    val label: String,
    val emojis: List<String>
)

data class DailyLoginReward(
    val dayNumber: Long,
    val baseXp: Long,
    val streakBonusXp: Long,
    val milestoneXp: Long,
    val milestoneCoins: Long,
    val milestoneLabel: String?,
    val dailyCoins: Long = 0L
) {
    val totalXp: Long get() = baseXp + streakBonusXp + milestoneXp
    val totalCoins: Long get() = dailyCoins + milestoneCoins
}

data class DailyCheckInOutcome(
    val reward: DailyLoginReward,
    val newStreak: Long,
    val newTotalXp: Long,
    val newLevel: Long,
    val leveledUp: Boolean
)

object VdaaProgression {
    const val ROOM_CREATION_MIN_LEVEL = 30L
    const val MAX_ROOM_MEMBERS = 50
    const val MAX_ROOM_SPEAKERS = 10
    const val NORMAL_USER_FULL_ACCESS_EMAIL = "smuser3@gmail.com"

    fun isNormalFeatureTesterEmail(email: String?): Boolean {
        return email?.trim().equals(NORMAL_USER_FULL_ACCESS_EMAIL, ignoreCase = true)
    }

    fun canCreateVoiceRoom(
        userLevel: Long,
        minLevelRequired: Long = ROOM_CREATION_MIN_LEVEL,
        isSafetyAdmin: Boolean = false,
        hasAllNormalUserFeatures: Boolean = false
    ): Boolean {
        return isSafetyAdmin || hasAllNormalUserFeatures || userLevel >= minLevelRequired
    }

    /**
     * Rebalanced Level Curve (Level 30 requires 2,500 XP -> at least ~25 days of active use):
     * - Levels 1..9   (9 level-ups):   40 XP each  ->   360 XP total (Level 10)
     * - Levels 10..19 (10 level-ups):  80 XP each  -> 1,160 XP total (Level 20)
     * - Levels 20..29 (10 level-ups): 134 XP each  -> 2,500 XP total (Level 30!)
     * - Levels 30+:   150 + ((L - 30) / 5) * 25 XP per level
     */
    fun xpToNextLevel(level: Long): Long {
        val l = level.coerceAtLeast(1L)
        return when {
            l < 10L -> 40L
            l < 20L -> 80L
            l < 30L -> 134L
            else -> 150L + ((l - 30L) / 5L) * 25L
        }
    }

    fun cumulativeXpForLevel(targetLevel: Long): Long {
        var total = 0L
        for (l in 1L until targetLevel.coerceAtLeast(1L)) {
            total += xpToNextLevel(l)
        }
        return total
    }

    fun computeLevelFromTotalXp(totalXp: Long): Long {
        var level = 1L
        var remaining = totalXp.coerceAtLeast(0L)
        while (level < 200L) {
            val needed = xpToNextLevel(level)
            if (remaining >= needed) {
                remaining -= needed
                level++
            } else {
                break
            }
        }
        return level
    }

    fun xpIntoCurrentLevel(totalXp: Long): Pair<Long, Long> {
        var level = 1L
        var remaining = totalXp.coerceAtLeast(0L)
        while (level < 200L) {
            val needed = xpToNextLevel(level)
            if (remaining >= needed) {
                remaining -= needed
                level++
            } else {
                return remaining to needed
            }
        }
        return remaining to xpToNextLevel(level)
    }

    fun maxAdminSlotsForOwnerLevel(level: Long, hasAllNormalUserFeatures: Boolean = false): Int {
        if (hasAllNormalUserFeatures) return 8
        var slots = 2
        if (level >= 40) slots += 1
        if (level >= 50) slots += 1
        if (level >= 60) slots += 2
        if (level >= 70) slots += 2
        return slots
    }

    fun badgesForLevel(level: Long, isPremium: Boolean): List<String> {
        val badges = mutableListOf<String>()
        if (level >= 1) badges.add("Voice Pioneer")
        if (level >= 5) badges.add("Verified Listener")
        if (level >= 10) badges.add("Social Catalyst")
        if (level >= 20) badges.add("Stage Regular")
        if (level >= 30) badges.add("Room Founder")
        if (level >= 40) badges.add("Community Lead")
        if (isPremium) badges.add("Premium Protected")
        return badges
    }

    /**
     * 30-Day Continuous Login Progression (Strictly 2 to 5 EXP per day -> Level 30 on Day 30):
     * - Week 1 (Days 1–7):   2 XP/day  (7 x 2 = 14 XP)   | Day 7 Chest:  +100 Coins
     * - Week 2 (Days 8–14):  3 XP/day  (7 x 3 = 21 XP)   | Day 14 Chest: +200 Coins
     * - Week 3 (Days 15–21): 4 XP/day  (7 x 4 = 28 XP)   | Day 21 Chest: +300 Coins
     * - Week 4 (Days 22–30): 5 XP/day  (9 x 5 = 45 XP)   | Day 30 Chest: +500 Coins
     * - 30-Day Total = 14 + 21 + 28 + 45 = 108 XP == Exact Cumulative XP for Level 30!
     * - Every single daily claim awards strictly 2..5 XP (enforced in Firestore rules <= +5 XP/day).
     */
    fun calculateDailyLoginReward(nextStreakDay: Long): DailyLoginReward {
        val clampedDay = ((nextStreakDay.coerceAtLeast(1L) - 1L) % 30L) + 1L
        val baseXp = 2L
        val streakBonusXp = when {
            clampedDay <= 7L -> 0L   // 2 XP/day
            clampedDay <= 14L -> 1L  // 3 XP/day
            clampedDay <= 21L -> 2L  // 4 XP/day
            else -> 3L               // 5 XP/day
        }
        val dailyCoins = when {
            clampedDay <= 7L -> 10L  // 10 Coins/day
            clampedDay <= 14L -> 15L // 15 Coins/day
            clampedDay <= 21L -> 20L // 20 Coins/day
            else -> 25L              // 25 Coins/day
        }
        val (milestoneCoins, milestoneLabel) = when (clampedDay) {
            7L -> 100L to "Week 1 Chest"
            14L -> 200L to "Week 2 Chest"
            21L -> 300L to "Week 3 Chest"
            30L -> 500L to "Day 30 Level 30 Chest"
            else -> 0L to null
        }
        return DailyLoginReward(
            dayNumber = clampedDay,
            baseXp = baseXp,
            streakBonusXp = streakBonusXp,
            milestoneXp = 0L,
            milestoneCoins = milestoneCoins,
            milestoneLabel = milestoneLabel,
            dailyCoins = dailyCoins
        )
    }

    fun total30DayXpSummary(): Long {
        var sum = 0L
        for (day in 1L..30L) {
            sum += calculateDailyLoginReward(day).totalXp
        }
        return sum
    }

    fun todayUtcDateString(nowMs: Long = System.currentTimeMillis()): String {
        val sdf = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
        sdf.timeZone = java.util.TimeZone.getTimeZone("UTC")
        return sdf.format(java.util.Date(nowMs))
    }

    fun yesterdayUtcDateString(nowMs: Long = System.currentTimeMillis()): String {
        return todayUtcDateString(nowMs - 24L * 60L * 60L * 1000L)
    }
}

class PremiumProtectedException(
    message: String = "PREMIUM_PROTECTED: Room owners cannot remove Premium members. Only Safety Admins may intervene for verified safety reasons."
) : Exception(message)

enum class RoomRole {
    SAFETY_ADMIN,
    OWNER,
    ROOM_ADMIN,
    MEMBER
}

object MicPrecedence {
    // Priority 1: Platform mute > 2: Announcement lock > 3: Owner/Admin mute > 4: Self mute > 5: Allowed
    fun labelForPermission(permission: String): String = when (permission) {
        "platform_muted" -> "Muted by Safety Admin"
        "announcement_locked" -> "Locked for Announcement"
        "owner_muted" -> "Muted by Owner"
        "admin_muted" -> "Muted by Room Admin"
        "self_muted" -> "Self Muted"
        "allowed" -> "Mic Live"
        else -> "Muted"
    }

    fun canUserSelfUnmute(permission: String): Boolean =
        permission == "self_muted" || permission == "allowed"
}

@Keep
@IgnoreExtraProperties
data class DailyMissionProgress(
    @DocumentId val id: String = "",
    val userId: String = "",
    val dateKey: String = "",
    val roomsJoined: Long = 0L,
    val roomsShared: Long = 0L,
    val roomMessagesSent: Long = 0L,
    val seatsTaken: Long = 0L,
    val giftsSent: Long = 0L,
    val claimedMissionIds: List<String> = emptyList(),
    val bonusClaimed: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class DailyMissionDefinition(
    val id: String,
    val title: String,
    val description: String,
    val targetCount: Long,
    val xpReward: Long,
    val fieldName: String,
    val categoryTag: String
)

data class DailyMissionClaimOutcome(
    val missionId: String,
    val title: String,
    val xpAwarded: Long,
    val coinsAwarded: Long,
    val newTotalXp: Long,
    val newLevel: Long,
    val leveledUp: Boolean,
    val isAllClearBonus: Boolean = false
)

object DailyMissionCatalog {
    const val MISSION_SHARE_ROOM_3 = "share_room_3"
    const val MISSION_JOIN_ROOMS_5 = "join_rooms_5"
    const val MISSION_ROOM_CHAT_10 = "send_room_chat_10"
    const val MISSION_TAKE_SEAT_2 = "take_seat_2"
    const val MISSION_SEND_GIFTS_2 = "send_gifts_2"

    const val ALL_CLEAR_BONUS_ID = "all_clear_bonus"
    const val ALL_CLEAR_BONUS_XP = 5L
    const val ALL_CLEAR_BONUS_COINS = 50L

    val missions: List<DailyMissionDefinition> = listOf(
        DailyMissionDefinition(
            id = MISSION_SHARE_ROOM_3,
            title = "Share room with 3 friends",
            description = "Invite friends to any live voice room via Inbox.",
            targetCount = 3L,
            xpReward = 4L,
            fieldName = "roomsShared",
            categoryTag = "Social"
        ),
        DailyMissionDefinition(
            id = MISSION_JOIN_ROOMS_5,
            title = "Join 5 voice rooms",
            description = "Explore live lounges and hop into 5 rooms today.",
            targetCount = 5L,
            xpReward = 5L,
            fieldName = "roomsJoined",
            categoryTag = "Discovery"
        ),
        DailyMissionDefinition(
            id = MISSION_ROOM_CHAT_10,
            title = "Send 10 room messages",
            description = "Keep conversations lively in room chat.",
            targetCount = 10L,
            xpReward = 3L,
            fieldName = "roomMessagesSent",
            categoryTag = "Chat"
        ),
        DailyMissionDefinition(
            id = MISSION_TAKE_SEAT_2,
            title = "Take a speaker seat 2 times",
            description = "Step onto the stage and speak with the room.",
            targetCount = 2L,
            xpReward = 4L,
            fieldName = "seatsTaken",
            categoryTag = "Stage"
        ),
        DailyMissionDefinition(
            id = MISSION_SEND_GIFTS_2,
            title = "Send 2 gifts or reactions",
            description = "Celebrate speakers with free or coin stage gifts.",
            targetCount = 2L,
            xpReward = 3L,
            fieldName = "giftsSent",
            categoryTag = "Gifting"
        )
    )

    val maxDailyMissionXp: Long
        get() = missions.sumOf { it.xpReward } + ALL_CLEAR_BONUS_XP

    fun findById(missionId: String): DailyMissionDefinition? =
        missions.firstOrNull { it.id == missionId }

    fun progressFor(mission: DailyMissionDefinition, doc: DailyMissionProgress): Long {
        val raw = when (mission.fieldName) {
            "roomsShared" -> doc.roomsShared
            "roomsJoined" -> doc.roomsJoined
            "roomMessagesSent" -> doc.roomMessagesSent
            "seatsTaken" -> doc.seatsTaken
            "giftsSent" -> doc.giftsSent
            else -> 0L
        }
        return raw.coerceAtLeast(0L)
    }

    fun isCompleted(mission: DailyMissionDefinition, doc: DailyMissionProgress): Boolean =
        progressFor(mission, doc) >= mission.targetCount

    fun isClaimed(mission: DailyMissionDefinition, doc: DailyMissionProgress): Boolean =
        mission.id in doc.claimedMissionIds

    fun isClaimable(mission: DailyMissionDefinition, doc: DailyMissionProgress): Boolean =
        isCompleted(mission, doc) && !isClaimed(mission, doc)

    fun completedCount(doc: DailyMissionProgress): Int =
        missions.count { isCompleted(it, doc) }

    fun claimableCount(doc: DailyMissionProgress): Int =
        missions.count { isClaimable(it, doc) } + if (isAllClearBonusClaimable(doc)) 1 else 0

    fun allCompleted(doc: DailyMissionProgress): Boolean =
        missions.all { isCompleted(it, doc) }

    fun isAllClearBonusClaimable(doc: DailyMissionProgress): Boolean =
        allCompleted(doc) && !doc.bonusClaimed

    fun earnedXpToday(doc: DailyMissionProgress): Long {
        val missionXp = missions.filter { isClaimed(it, doc) }.sumOf { it.xpReward }
        val bonusXp = if (doc.bonusClaimed) ALL_CLEAR_BONUS_XP else 0L
        return missionXp + bonusXp
    }

    fun utcResetCountdownLabel(nowMs: Long = System.currentTimeMillis()): String {
        val cal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = nowMs
            set(java.util.Calendar.HOUR_OF_DAY, 0)
            set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
            add(java.util.Calendar.DAY_OF_MONTH, 1)
        }
        val remainingSec = ((cal.timeInMillis - nowMs) / 1000L).coerceAtLeast(0L)
        val hours = remainingSec / 3600L
        val mins = (remainingSec % 3600L) / 60L
        return String.format(java.util.Locale.US, "%02dh %02dm", hours, mins)
    }
}

@Keep
@IgnoreExtraProperties
data class RoomYouTubeQueueItem(
    @DocumentId val id: String = "",
    val roomId: String = "",
    val videoId: String = "",
    val title: String = "",
    val channelTitle: String = "",
    val thumbnailUrl: String = "",
    val requestedByUid: String = "",
    val requestedByName: String = "",
    val upvoteUids: List<String> = emptyList(),
    val status: String = "pending", // "pending" | "approved" | "played"
    val createdAtEpochMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    val upvoteCount: Int get() = upvoteUids.distinct().size

    companion object {
        const val STATUS_PENDING = "pending"
        const val STATUS_APPROVED = "approved"
        const val STATUS_PLAYED = "played"

        fun sortQueue(items: List<RoomYouTubeQueueItem>): List<RoomYouTubeQueueItem> =
            items.filter { it.status != STATUS_PLAYED }
                .sortedWith(
                    compareByDescending<RoomYouTubeQueueItem> { it.status == STATUS_APPROVED }
                        .thenByDescending { it.upvoteCount }
                        .thenBy { it.createdAtEpochMs.takeIf { ts -> ts > 0L } ?: it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
                )
    }
}

@Keep
@IgnoreExtraProperties
data class RoomHandRaise(
    @DocumentId val id: String = "",
    val roomId: String = "",
    val userId: String = "",
    val displayName: String = "",
    val level: Long = 1L,
    val createdAtEpochMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    companion object {
        fun sortWaitlist(items: List<RoomHandRaise>): List<RoomHandRaise> =
            items.sortedBy { it.createdAtEpochMs.takeIf { ts -> ts > 0L } ?: it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
    }
}


