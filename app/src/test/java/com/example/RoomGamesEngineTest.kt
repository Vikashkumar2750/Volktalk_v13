package com.example

import androidx.test.core.app.ApplicationProvider
import com.example.data.games.RoomGameType
import com.example.data.games.RoomGamesEngine
import com.example.data.model.RoomActiveGame
import com.example.data.model.VoiceRoom
import com.example.data.repository.RoomRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class RoomGamesEngineTest {

    @Test
    fun bundledBank_loadsAtLeast360UniqueValidPromptsAcrossAllThreeGames() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val engine = RoomGamesEngine(context)
        val bank = engine.loadBank()

        assertTrue("Expected >= 120 Rapid Fire prompts, got ${bank.rapidFire.size}", bank.rapidFire.size >= 120)
        assertTrue("Expected >= 120 Truth & Dare prompts, got ${bank.truthDare.size}", bank.truthDare.size >= 120)
        assertTrue("Expected >= 120 Debate prompts, got ${bank.debate.size}", bank.debate.size >= 120)

        val truths = bank.truthDare.filter { it.subMode == "truth" }
        val dares = bank.truthDare.filter { it.subMode == "dare" }
        assertTrue("Expected >= 60 Truths, got ${truths.size}", truths.size >= 60)
        assertTrue("Expected >= 60 Dares, got ${dares.size}", dares.size >= 60)

        val allPrompts = bank.rapidFire + bank.truthDare + bank.debate
        val uniqueIds = allPrompts.map { it.id }.toSet()
        assertEquals("All prompt IDs must be unique", allPrompts.size, uniqueIds.size)

        // Verify Firestore rules length bounds for every prompt
        allPrompts.forEach { p ->
            assertTrue("Prompt ID too long: ${p.id}", p.id.length <= 40)
            assertTrue("Prompt text empty or > 240 chars: ${p.id}", p.promptText.length in 1..240)
            assertTrue("Prompt category > 40 chars: ${p.id}", p.category.length <= 40)
        }
        bank.debate.forEach { d ->
            assertTrue("Debate optionA invalid for ${d.id}", d.optionA.length in 1..40)
            assertTrue("Debate optionB invalid for ${d.id}", d.optionB.length in 1..40)
        }
    }

    @Test
    fun dailyDeck_isDeterministicForSameIstDateAndRotatesNextDay() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val bank = RoomGamesEngine(context).loadBank()

        val day1RunA = RoomGamesEngine.buildDailyDeck(bank, RoomGameType.RAPID_FIRE, "2026-12-11")
        val day1RunB = RoomGamesEngine.buildDailyDeck(bank, RoomGameType.RAPID_FIRE, "2026-12-11")
        val day2 = RoomGamesEngine.buildDailyDeck(bank, RoomGameType.RAPID_FIRE, "2026-12-12")

        assertEquals(day1RunA.map { it.id }, day1RunB.map { it.id })
        assertNotEquals(
            "Next IST date must shuffle into a fresh daily order",
            day1RunA.take(10).map { it.id },
            day2.take(10).map { it.id }
        )
    }

    @Test
    fun antiRepeat14DayHistory_excludesRecentIdsAndExpiresOldEntries() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val bank = RoomGamesEngine(context).loadBank()

        val nowMs = 1_800_000_000_000L
        val fifteenDaysAgo = nowMs - (15L * 24L * 60L * 60L * 1000L)
        val twoDaysAgo = nowMs - (2L * 24L * 60L * 60L * 1000L)

        val serialized = RoomGamesEngine.serializeHistory(
            mapOf(
                "rf_001" to twoDaysAgo,
                "rf_002" to fifteenDaysAgo
            )
        )
        val parsed = RoomGamesEngine.parseRecentHistory(serialized, nowMs)
        assertTrue("2-day-old prompt must stay in anti-repeat window", "rf_001" in parsed)
        assertFalse("15-day-old prompt must expire cleanly", "rf_002" in parsed)

        val dayDeck = RoomGamesEngine.buildDailyDeck(bank, RoomGameType.DEBATE, "2026-12-11")
        val first25 = dayDeck.take(25).map { it.id }.toSet()
        val picked = RoomGamesEngine.selectNextPromptPure(
            bank = bank,
            type = RoomGameType.DEBATE,
            istDateKey = "2026-12-11",
            sessionUsedIds = emptySet(),
            recent14DayIds = first25
        )
        assertNotNull(picked)
        assertFalse("Picked prompt should avoid all 14-day recent IDs", picked!!.id in first25)
    }

    @Test
    fun voiceRoomGameHelpers_computeDebateVotesAndHostPermissionsAccurately() {
        val room = VoiceRoom(
            id = "r_1",
            ownerId = "owner_1",
            adminUids = listOf("admin_1"),
            status = "active",
            activeGame = RoomActiveGame(
                type = "debate",
                promptId = "db_001",
                promptText = "Chai or Coffee?",
                optionA = "Chai",
                optionB = "Coffee"
            ),
            debateVotes = mapOf("u1" to "A", "u2" to "B", "u3" to "A")
        )
        assertTrue(room.hasActiveGame)
        assertEquals(2 to 1, room.debateVoteCounts())
        assertEquals("A", room.myDebateVote("u1"))
        assertEquals("B", room.myDebateVote("u2"))
        assertEquals(null, room.myDebateVote("u9"))

        assertTrue(RoomRepository.canUserManageRoomGames(room, "owner_1", isSeatedOnSeatOne = false, isSafetyAdmin = false))
        assertTrue(RoomRepository.canUserManageRoomGames(room, "admin_1", isSeatedOnSeatOne = false, isSafetyAdmin = false))
        assertTrue(RoomRepository.canUserManageRoomGames(room, "seat1_user", isSeatedOnSeatOne = true, isSafetyAdmin = false))
        assertFalse(RoomRepository.canUserManageRoomGames(room, "listener_1", isSeatedOnSeatOne = false, isSafetyAdmin = false))
    }
}
