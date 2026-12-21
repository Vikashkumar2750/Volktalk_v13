package com.example.data.games

import com.example.data.model.PartnerBond
import com.example.data.model.RoomSeat
import com.example.data.model.SpicyCardState
import com.example.data.model.UserProfile
import com.example.data.model.VoiceRoom
import java.util.Calendar
import java.util.Locale

data class VelvetSofaColorPreset(
    val id: String,
    val name: String,
    val subtitle: String,
    val primaryHex: Long,
    val accentHex: Long
) {
    val label: String get() = name
}

data class RoomMoodLightingPreset(
    val id: String,
    val name: String,
    val tagline: String,
    val glowPrimaryHex: Long,
    val glowSecondaryHex: Long,
    val isAfterHoursExclusive: Boolean = false
) {
    val label: String get() = name
}

data class SpicyCardPrompt(
    val id: String,
    val type: String, // "truth", "dare", "confession"
    val promptText: String,
    val isMidnightExclusive: Boolean = false
)

data class RoleplayScenarioPrompt(
    val id: String,
    val characterA: String,
    val characterB: String,
    val setting: String,
    val hookLine: String
) {
    val duoTitle: String
        get() = "$characterA × $characterB"

    val scenario: String
        get() = "$setting — $hookLine"

    val formattedPrompt: String
        get() = "$characterA × $characterB — $setting: $hookLine"
}

data class VibeMeterSummary(
    val score: Int, // 0 = Explorer / Lounge Regular ... 100 = Loyal Partner
    val badgeTitle: String,
    val badgeTier: String, // "loyal_bond", "loyal_partner", "chill_talker", "lounge_regular", "explorer"
    val transparencyTags: List<String>,
    val loyalStreakLabel: String,
    val loyalStreakDays: Int = 0
) {
    val badgeLabel: String get() = badgeTitle
    val loyaltyScore: Int get() = score
}

data class MidnightMysteryStatus(
    val isOpen: Boolean,
    val windowLabel: String,
    val countdownLabel: String,
    val millisRemainingInWindow: Long,
    val millisUntilNextOpen: Long
) {
    val isLiveNow: Boolean get() = isOpen
    val countdownText: String get() = countdownLabel
}

object VelvetLoungeEngine {
    const val UNLINK_COOLDOWN_MS = 24L * 60L * 60L * 1000L // 24 hours
    const val RECENTLY_UNLINKED_BADGE_MS = 7L * 24L * 60L * 60L * 1000L // 7 days
    const val VIP_SOFA_DURATION_MS = 5L * 60L * 1000L // 5 minutes private VIP sofa
    const val DEFAULT_VELVET_LOUNGE_TITLE = "ValTalk — Velvet Sofa Lounge"

    const val MOOD_ROSE_GLOW = "rose_glow"
    const val MOOD_MIDNIGHT_VELVET = "midnight_velvet"
    const val MOOD_SUNSET = "sunset"
    const val MOOD_AFTER_HOURS = "after_hours"

    val sofaColors: List<VelvetSofaColorPreset> = listOf(
        VelvetSofaColorPreset("velvet_crimson", "Velvet Crimson", "Deep Velvet", 0xFF9F1239, 0xFFFB7185),
        VelvetSofaColorPreset("royal_plum", "Royal Plum", "Velour Silk", 0xFF6B21A8, 0xFFC084FC),
        VelvetSofaColorPreset("midnight_navy", "Midnight Navy", "Indigo Suede", 0xFF1E3A8A, 0xFF60A5FA),
        VelvetSofaColorPreset("champagne_gold", "Champagne Gold", "VIP Satin", 0xFF92400E, 0xFFF5B942),
        VelvetSofaColorPreset("emerald_silk", "Emerald Silk", "Jade Plush", 0xFF065F46, 0xFF34D399)
    )

    val SOFA_COLOR_PRESETS: List<VelvetSofaColorPreset>
        get() = sofaColors

    val moodLightings: List<RoomMoodLightingPreset> = listOf(
        RoomMoodLightingPreset(MOOD_ROSE_GLOW, "Rose Glow", "Soft romantic amber-rose", 0xFFF43F5E, 0xFFFB7185),
        RoomMoodLightingPreset(MOOD_MIDNIGHT_VELVET, "Midnight Velvet", "Deep plum studio glow", 0xFF7C3AED, 0xFF2DD4BF),
        RoomMoodLightingPreset(MOOD_SUNSET, "Sunset", "Warm golden-hour haze", 0xFFF97316, 0xFFF5B942),
        RoomMoodLightingPreset(MOOD_AFTER_HOURS, "After-Hours Crimson", "11 PM Midnight Mystery", 0xFFDC2626, 0xFF1A060B, isAfterHoursExclusive = true)
    )

    fun moodLightingOptions(isMidnightLive: Boolean): List<RoomMoodLightingPreset> =
        if (isMidnightLive) moodLightings else moodLightings.filterNot { it.isAfterHoursExclusive }

    fun resolveSofaColor(id: String?): VelvetSofaColorPreset {
        val clean = id?.trim().orEmpty()
        return sofaColors.firstOrNull { it.id == clean } ?: sofaColors.first()
    }

    fun resolveMoodLighting(id: String?, forceAfterHours: Boolean = false): RoomMoodLightingPreset {
        if (forceAfterHours) return moodLightings.last()
        val clean = id?.trim().orEmpty()
        return moodLightings.firstOrNull { it.id == clean } ?: moodLightings[1]
    }

    /**
     * Midnight Mystery Window: daily 1-hour FOMO window from 11:00 PM to 12:00 AM local time.
     */
    fun getMidnightMysteryStatus(nowMs: Long = System.currentTimeMillis()): MidnightMysteryStatus {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        val isOpen = hour == 23

        val nextMidnight = (cal.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, 24)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val todayOpen = (cal.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (nowMs >= todayOpen.timeInMillis && !isOpen) {
            todayOpen.add(Calendar.DAY_OF_MONTH, 1)
        }

        val remainingOpenMs = if (isOpen) (nextMidnight.timeInMillis - nowMs).coerceAtLeast(0L) else 0L
        val untilOpenMs = if (isOpen) 0L else (todayOpen.timeInMillis - nowMs).coerceAtLeast(0L)

        val countdownLabel = if (isOpen) {
            val mins = (remainingOpenMs / 60_000L).coerceAtLeast(0L)
            val secs = ((remainingOpenMs % 60_000L) / 1000L).coerceAtLeast(0L)
            String.format(Locale.US, "LIVE · %02dm %02ds left", mins, secs)
        } else {
            val hours = untilOpenMs / 3_600_000L
            val mins = (untilOpenMs % 3_600_000L) / 60_000L
            String.format(Locale.US, "Opens in %02dh %02dm", hours, mins)
        }

        return MidnightMysteryStatus(
            isOpen = isOpen,
            windowLabel = "11:00 PM – 12:00 AM",
            countdownLabel = countdownLabel,
            millisRemainingInWindow = remainingOpenMs,
            millisUntilNextOpen = untilOpenMs
        )
    }

    val standardSpicyCards: List<SpicyCardPrompt> = listOf(
        SpicyCardPrompt("sp_t1", "truth", "Truth: Aapki sabse bold romantic fantasy ya dream date idea kya hai?"),
        SpicyCardPrompt("sp_t2", "truth", "Truth: Pehli hi aawaz sunke kabhi kisi par instant crush hua hai?"),
        SpicyCardPrompt("sp_t3", "truth", "Truth: Late-night call par sabse zyada kya cheez aapko pighla deti hai?"),
        SpicyCardPrompt("sp_t4", "truth", "Truth: Agar samne wale ki ek habit chura sakte, toh wo kaunsi hoti?"),
        SpicyCardPrompt("sp_d1", "dare", "Dare: 15 sec mein apni pasand ki vibe/mood voice mein share karo."),
        SpicyCardPrompt("sp_d2", "dare", "Dare: Apne sofa partner ko ek filmy romantic dialogue slow-mo aawaz mein sunao."),
        SpicyCardPrompt("sp_d3", "dare", "Dare: Unki aawaz ko 1–10 mein rate karo aur ek genuine compliment do."),
        SpicyCardPrompt("sp_d4", "dare", "Dare: 10 second ke liye sirf whisper mood mein apna favorite song line gungunao.")
    )

    val midnightConfessionCards: List<SpicyCardPrompt> = listOf(
        SpicyCardPrompt("mh_c1", "confession", "Deep Confession: Wo ek secret feeling jo aapne kabhi kisi ko call par nahi batayi?", isMidnightExclusive = true),
        SpicyCardPrompt("mh_c2", "confession", "Deep Confession: Aapko kis type ki loyalty aur emotional closeness sabse zyada chahiye?", isMidnightExclusive = true),
        SpicyCardPrompt("mh_d1", "dare", "Bold Dare: Midnight timer ke andar apni sabse honest late-night wish share karo.", isMidnightExclusive = true),
        SpicyCardPrompt("mh_d2", "dare", "Bold Dare: Sofa partner ke liye ek 15-second heartwarming voice dedication bolo.", isMidnightExclusive = true)
    )

    fun pickSpicyCard(
        preferMidnightExclusive: Boolean,
        excludeIds: List<String> = emptyList()
    ): SpicyCardPrompt {
        val pool = if (preferMidnightExclusive) midnightConfessionCards else standardSpicyCards
        val excludedSet = excludeIds.toSet()
        val candidates = pool.filterNot { it.id in excludedSet }.ifEmpty { pool }
        return candidates.random()
    }

    val roleplayPrompts: List<RoleplayScenarioPrompt> = listOf(
        RoleplayScenarioPrompt("rp_1", "Midnight Radio DJ", "Late-Night Caller", "2 AM Velvet Studio", "Dedicate a secret song without saying your real name."),
        RoleplayScenarioPrompt("rp_2", "Rainy Café Barista", "Lost Traveler", "Candlelit Monsoon Café", "Two strangers share the last warm umbrella and a story."),
        RoleplayScenarioPrompt("rp_3", "Undercover Detective", "Mysterious Informant", "Velvet Rooftop Lounge", "Trade coded clues while keeping your cover intact."),
        RoleplayScenarioPrompt("rp_4", "Royal Poet", "Moonlight Stargazer", "Starlight Terrace", "Describe the night sky using only 3 heartfelt wishes."),
        RoleplayScenarioPrompt("rp_5", "First-Class Co-Passengers", "Window-Seat Dreamer", "Overnight Paris Flight", "Plan a spontaneous 24-hour city adventure together."),
        RoleplayScenarioPrompt("rp_6", "Sanctuary Storyteller", "Cozy Listener", "Couple Sanctuary Sofa", "Create a playful future bucket list in 60 seconds.")
    )

    fun pickRoleplayPrompt(excludeText: String = ""): RoleplayScenarioPrompt {
        val candidates = roleplayPrompts.filterNot { it.formattedPrompt == excludeText }.ifEmpty { roleplayPrompts }
        return candidates.random()
    }

    fun computeNextChemistryScore(
        currentScore: Int,
        increment: Int = 20
    ): Int = (currentScore + increment).coerceIn(0, 100)

    fun advanceChemistry(
        currentScore: Int,
        delta: Int = 20
    ): Int = computeNextChemistryScore(currentScore, delta)

    fun shouldTriggerVipSofaUnlock(previousScore: Int, newScore: Int): Boolean =
        previousScore < 100 && newScore >= 100

    /**
     * Audio isolation filter for the 5-Minute Private VIP Sofa:
     * returns UIDs whose audio must be locally muted for [currentUserId] while VIP Sofa is active.
     */
    fun computeVipIsolatedMuteTargets(
        room: VoiceRoom,
        seats: List<RoomSeat>,
        currentUserId: String,
        nowEpochMs: Long = System.currentTimeMillis()
    ): Set<String> {
        if (!room.isVipSofaActive(nowEpochMs) || currentUserId.isBlank()) return emptySet()
        val vipPair = room.vipSofaPairUids.filter { it.isNotBlank() }.toSet()
        val allOccupied = seats.mapNotNull { it.occupantId.takeIf { uid -> uid.isNotBlank() } }.toSet()
        return if (currentUserId in vipPair) {
            // Inside VIP pair: mute everyone outside the VIP pair
            allOccupied.filterNot { it == currentUserId || it in vipPair }.toSet()
        } else {
            // Bystanders outside the VIP pair cannot listen in on the VIP pair
            vipPair.filterNot { it == currentUserId }.toSet()
        }
    }

    /**
     * Checks whether a committed user is initiating a 1-on-1 private interaction / whisper
     * with someone OTHER than their bonded partner while inside the Velvet Sofa Lounge
     * (Feature #18: Single-Sofa Bond Lock).
     */
    fun shouldSendSingleSofaBondLockAlert(
        myProfile: UserProfile?,
        room: VoiceRoom,
        interactionPartnerUid: String?
    ): Boolean {
        if (myProfile == null || !myProfile.hasActiveBond) return false
        if (myProfile.bondedPartnerId.isBlank()) return false
        if (!room.isVelvetLounge) return false
        val target = interactionPartnerUid?.trim().orEmpty()
        return target.isNotBlank() && target != myProfile.userId && target != myProfile.bondedPartnerId
    }

    /**
     * Feature #11: No-Dual-Chemistry Check.
     * Bonded users have Whisper Mode, Blindfold Flirt, and Spicy Truth/Dare auto-disabled
     * outside their private Couple Sanctuary unless they explicitly accept a Shield-Off override.
     */
    fun areFlirtyLoungeGamesAutoDisabled(profile: UserProfile?): Boolean =
        profile?.hasActiveBond == true

    fun isFlirtyGameBlockedByBond(
        profile: UserProfile?,
        room: VoiceRoom,
        shieldOverrideAccepted: Boolean = false
    ): Boolean {
        if (room.isCoupleSanctuary || shieldOverrideAccepted) return false
        return areFlirtyLoungeGamesAutoDisabled(profile)
    }

    fun activityPresenceLabel(presence: String): String = when (presence) {
        UserProfile.PRESENCE_IN_COUPLE_ROOM -> "In Couple Room"
        UserProfile.PRESENCE_IN_SOCIAL_LOUNGE -> "In Social Lounge"
        UserProfile.PRESENCE_OFFLINE -> "Offline"
        else -> "Online"
    }

    fun computeTransparencyTags(
        profile: UserProfile,
        nowMs: Long = System.currentTimeMillis()
    ): List<String> {
        val flirt = profile.flirtActivityCount.toInt().coerceAtLeast(0)
        val lounge = profile.loungeSessionsCount.toInt().coerceAtLeast(0)
        val tags = mutableListOf<String>()
        if (profile.relationshipStatus == UserProfile.STATUS_BONDED && !profile.bondShieldOff) {
            tags.add("Loyal Bond")
        }
        if (profile.effectiveActivityPresence(nowMs) == UserProfile.PRESENCE_IN_SOCIAL_LOUNGE || lounge > 0) {
            tags.add("Active in Rooms")
        }
        if (flirt > 0 && (nowMs - profile.lastFlirtActivityEpochMs) <= 48L * 3_600_000L) {
            tags.add("Recently Flirted")
        }
        if (profile.isRecentlyUnlinked(nowMs)) {
            tags.add("Recently Unlinked")
        }
        if (profile.bondShieldOff) {
            tags.add("Shield Off")
        }
        return tags
    }

    /**
     * Computes Trust Score / Loyalty vs Flirt Vibe Meter (Features #8, #10, #16, #17).
     */
    fun computeVibeMeter(
        profile: UserProfile,
        nowMs: Long = System.currentTimeMillis()
    ): VibeMeterSummary {
        val flirt = profile.flirtActivityCount.toInt().coerceAtLeast(0)
        val lounge = profile.loungeSessionsCount.toInt().coerceAtLeast(0)
        val streak = profile.loyalStreakDays.toInt().coerceAtLeast(0)
        val recentlyUnlinked = profile.isRecentlyUnlinked(nowMs)

        var score = 55
        if (profile.relationshipStatus == UserProfile.STATUS_BONDED) score += 28
        else if (profile.relationshipStatus == UserProfile.STATUS_COOLING_OFF_UNLINK) score -= 12
        score += (streak * 2).coerceAtMost(20)
        score -= (flirt * 4).coerceAtMost(35)
        score -= (lounge * 2).coerceAtMost(15)
        if (profile.bondShieldOff) score -= 18
        if (recentlyUnlinked) score -= 14
        val clampedScore = score.coerceIn(0, 100)

        val (badgeTitle, badgeTier) = when {
            profile.relationshipStatus == UserProfile.STATUS_BONDED && !profile.bondShieldOff && clampedScore >= 75 ->
                "Loyal Bond" to "loyal_bond"
            clampedScore >= 68 -> "Loyal Partner" to "loyal_partner"
            flirt >= 4 || lounge >= 5 -> "Lounge Regular" to "lounge_regular"
            clampedScore < 42 -> "Explorer / Free Spirit" to "explorer"
            else -> "Chill Talker" to "chill_talker"
        }

        val tags = computeTransparencyTags(profile, nowMs)
        val streakLabel = if (streak > 0) "$streak day Loyal Streak" else "No active bond streak"
        return VibeMeterSummary(
            score = clampedScore,
            badgeTitle = badgeTitle,
            badgeTier = badgeTier,
            transparencyTags = tags,
            loyalStreakLabel = streakLabel,
            loyalStreakDays = streak
        )
    }

    fun formatCountdownCompact(remainingMs: Long): String {
        val safeSec = (remainingMs / 1000L).coerceAtLeast(0L)
        val hrs = safeSec / 3600L
        val mins = (safeSec % 3600L) / 60L
        val secs = safeSec % 60L
        return when {
            hrs > 0L -> String.format(Locale.US, "%dh %02dm", hrs, mins)
            mins > 0L -> String.format(Locale.US, "%dm %02ds", mins, secs)
            else -> String.format(Locale.US, "%ds", secs)
        }
    }

    fun deterministicBondId(uid1: String, uid2: String): String {
        val sorted = listOf(uid1.trim(), uid2.trim()).sorted()
        return "${sorted[0]}_${sorted[1]}"
    }

    fun canRequestNewBondWithoutBreakingOneBondRule(
        existingBonds: List<PartnerBond>,
        myUid: String,
        targetUid: String
    ): Pair<Boolean, PartnerBond?> {
        val activeOrCooling = existingBonds.firstOrNull {
            (it.status == "active" || it.status == "cooling_off" || it.status == "pending") &&
                myUid in it.participantIds &&
                it.otherPartnerId(myUid) != targetUid
        }
        return (activeOrCooling == null) to activeOrCooling
    }
}
