package com.example

import com.example.data.model.CallSession
import com.example.data.model.VoiceRoom
import com.example.data.model.filterEligibleCallHistory
import com.example.data.security.DeviceIntegrityGuard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VoktalkPolicyAndVotingTest {

    @Test
    fun `anti-clone guard allows standard primary user install`() {
        val result = DeviceIntegrityGuard.evaluateSignals(
            actualPackageName = "com.aistudio.vdaa.voice",
            expectedPackageName = "com.aistudio.vdaa.voice",
            androidUserId = 0,
            filesDirPath = "/data/user/0/com.aistudio.vdaa.voice/files",
            packageCodePath = "/data/app/com.aistudio.vdaa.voice/base.apk",
            procMapsSample = "/system/lib64/libc.so\n/data/app/com.aistudio.vdaa.voice/base.apk",
            deviceIdHash = "abc1234567890"
        )
        assertFalse(result.isCloned)
        assertEquals("", result.reason)
    }

    @Test
    fun `anti-clone guard blocks dual-app work profile user 999`() {
        val result = DeviceIntegrityGuard.evaluateSignals(
            actualPackageName = "com.aistudio.vdaa.voice",
            expectedPackageName = "com.aistudio.vdaa.voice",
            androidUserId = 999,
            filesDirPath = "/data/user/999/com.aistudio.vdaa.voice/files",
            packageCodePath = "/data/app/com.aistudio.vdaa.voice/base.apk",
            procMapsSample = "",
            deviceIdHash = "abc1234567890"
        )
        assertTrue(result.isCloned)
        assertTrue(result.reason.isNotBlank())
    }

    @Test
    fun `anti-clone guard blocks Parallel Space virtual container path`() {
        val result = DeviceIntegrityGuard.evaluateSignals(
            actualPackageName = "com.aistudio.vdaa.voice",
            expectedPackageName = "com.aistudio.vdaa.voice",
            androidUserId = 0,
            filesDirPath = "/data/user/0/com.lbe.parallel.intl/parallel/0/com.aistudio.vdaa.voice/files",
            packageCodePath = "/data/app/com.lbe.parallel.intl/base.apk",
            procMapsSample = "",
            deviceIdHash = "abc1234567890"
        )
        assertTrue(result.isCloned)
    }

    @Test
    fun `anti-clone guard blocks virtual engine native hook library`() {
        val result = DeviceIntegrityGuard.evaluateSignals(
            actualPackageName = "com.aistudio.vdaa.voice",
            expectedPackageName = "com.aistudio.vdaa.voice",
            androidUserId = 0,
            filesDirPath = "/data/user/0/com.aistudio.vdaa.voice/files",
            packageCodePath = "/data/app/com.aistudio.vdaa.voice/base.apk",
            procMapsSample = "/data/local/libva++.so\n/system/lib64/libc.so",
            deviceIdHash = "abc1234567890"
        )
        assertTrue(result.isCloned)
    }

    @Test
    fun `vote-to-admin grants 30 min temp admin and enforces 1 hour post-expiry cooldown`() {
        val baseNow = 1_700_000_000_000L
        val tempExpiry = baseNow + VoiceRoom.VOTE_ADMIN_DURATION_MS
        val cooldownExpiry = tempExpiry + VoiceRoom.VOTE_ADMIN_COOLDOWN_MS

        assertEquals(7, VoiceRoom.VOTE_ADMIN_THRESHOLD)
        assertEquals(30L * 60L * 1000L, VoiceRoom.VOTE_ADMIN_DURATION_MS)
        assertEquals(60L * 60L * 1000L, VoiceRoom.VOTE_ADMIN_COOLDOWN_MS)

        val room = VoiceRoom(
            id = "room_1",
            ownerId = "owner_1",
            adminUids = listOf("perm_admin_1"),
            tempAdmins = mapOf("user_a" to tempExpiry),
            tempAdminCooldowns = mapOf("user_a" to cooldownExpiry),
            adminVoteMap = mapOf("user_b" to listOf("v1", "v2", "v3"))
        )

        // Active during the 30-minute window
        assertTrue(room.isActiveTempAdmin("user_a", baseNow + 10 * 60_000L))
        assertTrue(room.isEffectiveRoomAdmin("user_a", baseNow + 10 * 60_000L))
        assertTrue(room.isEffectiveRoomAdmin("perm_admin_1", baseNow + 10 * 60_000L))

        // After 30 minutes expire: no longer temp admin, but in 1-hour cooldown
        val after35Min = baseNow + 35 * 60_000L
        assertFalse(room.isActiveTempAdmin("user_a", after35Min))
        assertFalse(room.isEffectiveRoomAdmin("user_a", after35Min))
        assertTrue(room.isInTempAdminCooldown("user_a", after35Min))

        // After 30m + 60m = 90m: cooldown expired, eligible to be voted again
        val after95Min = baseNow + 95 * 60_000L
        assertFalse(room.isInTempAdminCooldown("user_a", after95Min))

        // Vote counter helpers
        assertEquals(3, room.adminVoteCountFor("user_b"))
        assertTrue(room.hasVotedForAdmin("user_b", "v2"))
        assertFalse(room.hasVotedForAdmin("user_b", "v9"))
    }

    @Test
    fun `random call limit is 60 minutes and history shows random calls only for friends`() {
        assertEquals(3600L, CallSession.MAX_RANDOM_CALL_SECONDS)

        val sessions = listOf(
            CallSession(
                id = "random_stranger",
                callType = "random",
                callerId = "me",
                calleeId = "stranger_1",
                status = "ended"
            ),
            CallSession(
                id = "random_friend",
                callType = "random",
                callerId = "friend_1",
                calleeId = "me",
                status = "ended"
            ),
            CallSession(
                id = "direct_friend",
                callType = "group",
                callerId = "me",
                calleeId = "friend_2",
                status = "ended"
            ),
            CallSession(
                id = "active_random",
                callType = "random",
                callerId = "me",
                calleeId = "friend_1",
                status = "active"
            )
        )

        val filtered = filterEligibleCallHistory(
            sessions = sessions,
            currentUserId = "me",
            friendIds = setOf("friend_1")
        )
        val ids = filtered.map { it.id }
        assertFalse("Non-friend random call must not appear in call history", "random_stranger" in ids)
        assertTrue("Friend random call must appear in call history", "random_friend" in ids)
        assertTrue("Direct call must appear in call history", "direct_friend" in ids)
        assertFalse("Active call must not appear in ended history", "active_random" in ids)
    }
}
