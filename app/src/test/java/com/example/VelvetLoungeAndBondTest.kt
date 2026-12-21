package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import com.example.data.games.VelvetLoungeEngine
import com.example.data.model.PartnerBond
import com.example.data.model.RoomSeat
import com.example.data.model.SpicyCardState
import com.example.data.model.UserProfile
import com.example.data.model.VoiceRoom
import com.example.ui.components.ChemistryHeartbeatCard
import com.example.ui.components.MidnightMysteryBanner
import com.example.ui.components.OneBondManagerCard
import com.example.ui.components.VelvetLoungeControlsBar
import com.example.ui.theme.VdaaTalkTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class VelvetLoungeAndBondTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun midnightMysteryWindow_opensAt23HoursAndCountsDownAtDaytime() {
        val cal = Calendar.getInstance()
        cal.set(2026, Calendar.DECEMBER, 15, 23, 15, 0)
        val liveStatus = VelvetLoungeEngine.getMidnightMysteryStatus(cal.timeInMillis)
        assertTrue(liveStatus.isOpen)
        assertTrue(liveStatus.isLiveNow)
        assertTrue(liveStatus.countdownText.contains("LIVE"))
        assertEquals(4, VelvetLoungeEngine.moodLightingOptions(isMidnightLive = true).size)

        cal.set(2026, Calendar.DECEMBER, 15, 14, 0, 0)
        val closedStatus = VelvetLoungeEngine.getMidnightMysteryStatus(cal.timeInMillis)
        assertFalse(closedStatus.isOpen)
        assertFalse(closedStatus.isLiveNow)
        assertTrue(closedStatus.countdownText.contains("Opens in"))
        assertEquals(3, VelvetLoungeEngine.moodLightingOptions(isMidnightLive = false).size)
    }

    @Test
    fun chemistryMeterAndVipSofaAudioIsolation_muteNonPairParticipants() {
        val score1 = VelvetLoungeEngine.advanceChemistry(60, 20)
        assertEquals(80, score1)
        val score2 = VelvetLoungeEngine.advanceChemistry(score1, 30)
        assertEquals(100, score2)
        assertTrue(VelvetLoungeEngine.shouldTriggerVipSofaUnlock(80, 100))

        val now = 1_800_000_000_000L
        val room = VoiceRoom(
            id = "lounge_1",
            roomExperienceType = VoiceRoom.EXPERIENCE_VELVET_LOUNGE,
            chemistryScore = 100L,
            vipSofaPairUids = listOf("u_a", "u_b"),
            vipSofaUnlockedUntilEpochMs = now + 180_000L
        )
        val seats = listOf(
            RoomSeat(seatNumber = 1, occupantId = "u_a", occupantName = "A"),
            RoomSeat(seatNumber = 2, occupantId = "u_b", occupantName = "B"),
            RoomSeat(seatNumber = 3, occupantId = "u_c", occupantName = "C")
        )

        val mutedForA = VelvetLoungeEngine.computeVipIsolatedMuteTargets(room, seats, "u_a", now)
        assertEquals(setOf("u_c"), mutedForA)

        val mutedForBystanderC = VelvetLoungeEngine.computeVipIsolatedMuteTargets(room, seats, "u_c", now)
        assertEquals(setOf("u_a", "u_b"), mutedForBystanderC)
    }

    @Test
    fun spicyCardRequiresTwoDistinctUsersAndRoleplayPromptIsNonEmpty() {
        val oneUserCard = SpicyCardState(
            cardId = "c1",
            cardType = "truth",
            promptText = "Truth: ...",
            requestedByUid = "u1",
            agreedUids = listOf("u1"),
            active = true
        )
        assertFalse(oneUserCard.isRevealed)

        val twoUserCard = oneUserCard.copy(agreedUids = listOf("u1", "u2"))
        assertTrue(twoUserCard.isRevealed)

        val rp = VelvetLoungeEngine.pickRoleplayPrompt()
        assertTrue(rp.duoTitle.isNotBlank())
        assertTrue(rp.scenario.isNotBlank())
        assertTrue(rp.formattedPrompt.isNotBlank())
    }

    @Test
    fun partnerBond24HourGracePeriod_andOneBondRuleValidation() {
        assertEquals(86_400_000L, PartnerBond.UNLINK_COOLING_OFF_MS)
        val now = 1_800_000_000_000L
        val coolingBond = PartnerBond(
            id = "u1_u2",
            participantIds = listOf("u1", "u2"),
            requesterId = "u1",
            partnerId = "u2",
            status = PartnerBond.STATUS_COOLING_OFF,
            unlinkRequestedBy = "u1",
            unlinkRequestedAtEpochMs = now,
            unlinkEffectiveAtEpochMs = now + PartnerBond.UNLINK_COOLING_OFF_MS
        )
        assertFalse(coolingBond.isCoolingOffExpired(now + 3_600_000L))
        assertTrue(coolingBond.remainingCoolingOffMs(now + 3_600_000L) > 0L)
        assertTrue(coolingBond.isCoolingOffExpired(now + PartnerBond.UNLINK_COOLING_OFF_MS))

        val (allowedOther, blocker) = VelvetLoungeEngine.canRequestNewBondWithoutBreakingOneBondRule(
            existingBonds = listOf(coolingBond),
            myUid = "u1",
            targetUid = "u3"
        )
        assertFalse(allowedOther)
        assertEquals("u1_u2", blocker?.id)
    }

    @Test
    fun noDualChemistry_singleSofaBondLock_andVibeTransparencyTags() {
        val now = 1_800_000_000_000L
        val bondedProfile = UserProfile(
            userId = "u1",
            relationshipStatus = UserProfile.STATUS_BONDED,
            bondedPartnerId = "u2",
            bondedPartnerName = "Partner",
            loyalStreakDays = 5L,
            flirtActivityCount = 2L,
            lastFlirtActivityEpochMs = now - 60_000L,
            bondShieldOff = true,
            recentlyUnlinkedUntilEpochMs = now + 86_400_000L
        )
        val loungeRoom = VoiceRoom(id = "r1", roomExperienceType = VoiceRoom.EXPERIENCE_VELVET_LOUNGE)
        val sanctuaryRoom = VoiceRoom(id = "r2", roomExperienceType = VoiceRoom.EXPERIENCE_COUPLE_SANCTUARY)

        // Auto-disabled in public Velvet Lounge unless overridden; allowed inside Couple Sanctuary
        assertTrue(VelvetLoungeEngine.isFlirtyGameBlockedByBond(bondedProfile, loungeRoom, shieldOverrideAccepted = false))
        assertFalse(VelvetLoungeEngine.isFlirtyGameBlockedByBond(bondedProfile, loungeRoom, shieldOverrideAccepted = true))
        assertFalse(VelvetLoungeEngine.isFlirtyGameBlockedByBond(bondedProfile, sanctuaryRoom, shieldOverrideAccepted = false))

        // Single-Sofa Bond Lock fires when bonded user whispers with non-partner in Velvet Lounge
        assertTrue(VelvetLoungeEngine.shouldSendSingleSofaBondLockAlert(bondedProfile, loungeRoom, "u_stranger"))
        assertFalse(VelvetLoungeEngine.shouldSendSingleSofaBondLockAlert(bondedProfile, loungeRoom, "u2"))
        assertFalse(VelvetLoungeEngine.shouldSendSingleSofaBondLockAlert(bondedProfile, sanctuaryRoom, "u_stranger"))

        val tags = VelvetLoungeEngine.computeTransparencyTags(bondedProfile, now)
        assertTrue("Shield Off" in tags)
        assertTrue("Recently Flirted" in tags)
        assertTrue("Recently Unlinked" in tags)

        val cleanBonded = bondedProfile.copy(bondShieldOff = false, flirtActivityCount = 0L, recentlyUnlinkedUntilEpochMs = 0L)
        val vibe = VelvetLoungeEngine.computeVibeMeter(cleanBonded, now)
        assertEquals("Loyal Bond", vibe.badgeLabel)
        assertTrue(vibe.loyaltyScore >= 75)
    }

    @Test
    fun velvetLoungeAndBondComponents_renderAndExposeTestTags() {
        val now = System.currentTimeMillis()
        val room = VoiceRoom(
            id = "lounge_test",
            roomExperienceType = VoiceRoom.EXPERIENCE_VELVET_LOUNGE,
            chemistryScore = 60L,
            roleplayPromptText = "Midnight Radio DJ × Late-Night Caller — 2 AM Velvet Studio"
        )
        val profile = UserProfile(
            userId = "u1",
            relationshipStatus = UserProfile.STATUS_BONDED,
            bondedPartnerId = "u2",
            bondedPartnerName = "Aanya",
            loyalStreakDays = 3L
        )
        val bond = PartnerBond(
            id = "u1_u2",
            participantIds = listOf("u1", "u2"),
            requesterId = "u1",
            requesterName = "Me",
            partnerId = "u2",
            partnerName = "Aanya",
            status = PartnerBond.STATUS_ACTIVE
        )

        composeTestRule.setContent {
            VdaaTalkTheme {
                androidx.compose.foundation.layout.Column {
                    MidnightMysteryBanner(status = VelvetLoungeEngine.getMidnightMysteryStatus(now))
                    ChemistryHeartbeatCard(
                        chemistryScore = 60,
                        vipSecondsRemaining = 0L,
                        sofaColorId = "velvet_crimson",
                        isVipParticipant = false,
                        onBoostChemistry = {}
                    )
                    VelvetLoungeControlsBar(
                        room = room,
                        isBondedBlocked = true,
                        onOpenSpicyCard = {},
                        onOpenMoodAndSofa = {},
                        onGenerateRoleplay = {},
                        onToggleWhisper = {},
                        onToggleBlindfold = {}
                    )
                    OneBondManagerCard(
                        currentUserId = "u1",
                        profile = profile,
                        activeBond = bond,
                        incomingPendingBond = null,
                        outgoingPendingBond = null,
                        onAcceptBond = {},
                        onDeclineBond = {},
                        onOpenCoupleSanctuary = {},
                        onInitiateUnlink = {},
                        onCancelUnlink = {},
                        onFinalizeUnlink = {}
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("midnight_mystery_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("chemistry_heartbeat_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("velvet_spicy_card_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("velvet_roleplay_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("one_bond_manager_card").assertIsDisplayed()
        composeTestRule.onNodeWithText("Couple Sanctuary").assertIsDisplayed()
    }
}
