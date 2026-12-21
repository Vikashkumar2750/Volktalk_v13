package com.example

import com.example.data.jitsi.JitsiServerConfig
import com.example.data.model.CallSession
import com.example.data.model.MicPrecedence
import com.example.data.model.RoomSeat
import com.example.data.model.UserProfile
import com.example.data.model.VdaaCatalog
import com.example.data.model.VdaaProgression
import com.example.data.model.VoiceRoom
import com.example.data.model.findIncomingPendingCall
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun progression_enforcesLevel30AndAdminSlots() {
        assertEquals(30L, VdaaProgression.ROOM_CREATION_MIN_LEVEL)
        assertEquals(50, VdaaProgression.MAX_ROOM_MEMBERS)
        assertEquals(10, VdaaProgression.MAX_ROOM_SPEAKERS)
        assertEquals(2, VdaaProgression.maxAdminSlotsForOwnerLevel(30L))
        assertEquals(3, VdaaProgression.maxAdminSlotsForOwnerLevel(40L))
        assertEquals(4, VdaaProgression.maxAdminSlotsForOwnerLevel(50L))
        assertEquals(6, VdaaProgression.maxAdminSlotsForOwnerLevel(60L))
        assertEquals(8, VdaaProgression.maxAdminSlotsForOwnerLevel(70L))

        val level30Xp = VdaaProgression.cumulativeXpForLevel(30L)
        assertEquals(2500L, level30Xp)
        assertEquals(30L, VdaaProgression.computeLevelFromTotalXp(level30Xp))
        assertEquals(29L, VdaaProgression.computeLevelFromTotalXp(level30Xp - 1L))
    }

    @Test
    fun dailyLoginExp_strictlyTwoToFive_andReachesLevel30Slowly() {
        var cumulative = 0L
        for (day in 1L..30L) {
            val reward = VdaaProgression.calculateDailyLoginReward(day)
            assertTrue("Day $day XP (${reward.totalXp}) must be in 2..5", reward.totalXp in 2L..5L)
            cumulative += reward.totalXp
            assertTrue("Daily login alone must not hit Level 30 early (day $day)", VdaaProgression.computeLevelFromTotalXp(cumulative) < 30L)
        }
        assertEquals(108L, cumulative)
        assertEquals(108L, VdaaProgression.total30DayXpSummary())
        assertTrue(VdaaProgression.cumulativeXpForLevel(30L) >= 2500L)
    }

    @Test
    fun micPrecedence_restrictsUnmuteUnderModeration() {
        assertTrue(MicPrecedence.canUserSelfUnmute("allowed"))
        assertTrue(MicPrecedence.canUserSelfUnmute("self_muted"))
        assertFalse(MicPrecedence.canUserSelfUnmute("owner_muted"))
        assertFalse(MicPrecedence.canUserSelfUnmute("admin_muted"))
        assertFalse(MicPrecedence.canUserSelfUnmute("announcement_locked"))
        assertFalse(MicPrecedence.canUserSelfUnmute("platform_muted"))

        assertEquals("Muted by Safety Admin", MicPrecedence.labelForPermission("platform_muted"))
        assertEquals("Locked for Announcement", MicPrecedence.labelForPermission("announcement_locked"))
        assertEquals("Muted by Owner", MicPrecedence.labelForPermission("owner_muted"))
        assertEquals("Muted by Room Admin", MicPrecedence.labelForPermission("admin_muted"))

        val liveSeat = RoomSeat(seatNumber = 1L, occupantId = "u1", micPermission = "allowed")
        val platformMutedSeat = liveSeat.copy(micPermission = "platform_muted")
        val emptySeat = RoomSeat(seatNumber = 2L, occupantId = "")
        assertTrue(liveSeat.occupied)
        assertTrue(liveSeat.canSpeak)
        assertFalse(platformMutedSeat.canSpeak)
        assertFalse(emptySeat.occupied)
        assertFalse(emptySeat.canSpeak)
    }

    @Test
    fun jitsiServerConfig_andVoiceRoomUri_workAsExpected() {
        val defaultPhase1 = JitsiServerConfig()
        assertTrue(defaultPhase1.isCommunityLive)
        assertFalse(defaultPhase1.isJitsiOrg)
        assertFalse(defaultPhase1.isSelfHosted)
        assertFalse(defaultPhase1.isSelfHostedVps)

        // Unauthenticated meet.jit.si heals to meet.ffmuc.net so users never hit a moderator login wall
        assertEquals(
            JitsiServerConfig.DEFAULT_COMMUNITY_URL,
            com.example.data.config.RemoteConfigManager.resolveSafeJitsiServerUrl("https://meet.jit.si", hasAuthCredentials = false)
        )
        assertEquals(
            JitsiServerConfig.DEFAULT_COMMUNITY_URL,
            com.example.data.config.RemoteConfigManager.resolveSafeJitsiServerUrl("", hasAuthCredentials = false)
        )
        // Explicit JWT credentials or custom self-hosted VPS URLs pass through untouched
        assertEquals(
            "https://meet.jit.si",
            com.example.data.config.RemoteConfigManager.resolveSafeJitsiServerUrl("https://meet.jit.si", hasAuthCredentials = true)
        )
        assertEquals(
            "https://meet.vdaatalk.com",
            com.example.data.config.RemoteConfigManager.resolveSafeJitsiServerUrl("https://meet.vdaatalk.com/", hasAuthCredentials = false)
        )

        val vps = JitsiServerConfig(serverUrl = "https://meet.vdaatalk.com/", jwtToken = "jwt", isSelfHosted = true)
        assertTrue(vps.isSelfHosted)
        assertTrue(vps.isSelfHostedVps)

        val room = VoiceRoom(id = "r1", roomCode = "VD883921")
        assertEquals("https://meet.vdaatalk.com/vdaa-room-vd883921", room.jitsiConferenceUri)
    }

    @Test
    fun userProfile_personaNameRespectsAnonymousMode_andCatalogNonEmpty() {
        val anon = UserProfile(username = "Vdaa_9001", displayName = "Arjun", anonymousMode = true)
        val public = anon.copy(anonymousMode = false)
        assertEquals("Vdaa_9001", anon.publicPersonaName)
        assertEquals("Arjun", public.publicPersonaName)
        assertTrue(VdaaCatalog.gifts.isNotEmpty())
        assertTrue(VdaaCatalog.quickEmojis.isNotEmpty())
    }

    @Test
    fun incomingPendingCall_detectsOnlyCallsWaitingOnCurrentUser() {
        val outgoingRinging = CallSession(
            id = "c_out",
            callerId = "u1",
            calleeId = "u2",
            callerAccepted = true,
            calleeAccepted = false,
            status = "pending"
        )
        val alreadyActive = outgoingRinging.copy(id = "c_act", calleeAccepted = true, status = "active")
        val incomingForMe = CallSession(
            id = "c_in",
            callerId = "u3",
            calleeId = "u1",
            callerAccepted = true,
            calleeAccepted = false,
            status = "pending"
        )

        assertFalse(outgoingRinging.hasPendingActionFor("u1"))
        assertTrue(outgoingRinging.hasPendingActionFor("u2"))
        assertFalse(alreadyActive.hasPendingActionFor("u1"))
        assertNull(findIncomingPendingCall(listOf(outgoingRinging, alreadyActive), "u1"))
        assertEquals("c_in", findIncomingPendingCall(listOf(outgoingRinging, alreadyActive, incomingForMe), "u1")?.id)
        val declinedForMe = incomingForMe.copy(id = "c_dec", status = "ended")
        assertFalse(declinedForMe.hasPendingActionFor("u1"))
        assertNull(findIncomingPendingCall(listOf(outgoingRinging, declinedForMe), "u1"))
    }

    @Test
    fun dailyLoginReward_awardsVirtualCoinsEveryDayAndMilestoneChests() {
        val d1 = VdaaProgression.calculateDailyLoginReward(1L)
        assertEquals(10L, d1.dailyCoins)
        assertEquals(0L, d1.milestoneCoins)
        assertEquals(10L, d1.totalCoins)

        val d7 = VdaaProgression.calculateDailyLoginReward(7L)
        assertEquals(10L, d7.dailyCoins)
        assertEquals(100L, d7.milestoneCoins)
        assertEquals(110L, d7.totalCoins)

        val d14 = VdaaProgression.calculateDailyLoginReward(14L)
        assertEquals(15L, d14.dailyCoins)
        assertEquals(200L, d14.milestoneCoins)
        assertEquals(215L, d14.totalCoins)

        val d21 = VdaaProgression.calculateDailyLoginReward(21L)
        assertEquals(20L, d21.dailyCoins)
        assertEquals(300L, d21.milestoneCoins)
        assertEquals(320L, d21.totalCoins)

        val d30 = VdaaProgression.calculateDailyLoginReward(30L)
        assertEquals(25L, d30.dailyCoins)
        assertEquals(500L, d30.milestoneCoins)
        assertEquals(525L, d30.totalCoins)

        for (day in 1L..30L) {
            val r = VdaaProgression.calculateDailyLoginReward(day)
            assertTrue("Day $day must award daily virtual coins", r.dailyCoins >= 10L)
            assertEquals(r.dailyCoins + r.milestoneCoins, r.totalCoins)
        }
    }

    @Test
    fun hardwareVolumeStep_lowersSmoothlyDownToTwoPercentAndRecovers() {
        var vol = 0.50f
        repeat(25) {
            vol = com.example.data.audio.VoiceAudioEngine.stepHardwareVolume(vol, raise = false)
        }
        assertEquals(com.example.data.audio.VoiceAudioEngine.MIN_HARDWARE_VOLUME, vol, 0.0005f)
        assertEquals(0.02f, vol, 0.0005f)

        // Pressing volume down again stays at 2% floor
        val atFloor = com.example.data.audio.VoiceAudioEngine.stepHardwareVolume(vol, raise = false)
        assertEquals(0.02f, atFloor, 0.0005f)

        // Stepping back up uses fine 2% increments in low range
        val up1 = com.example.data.audio.VoiceAudioEngine.stepHardwareVolume(atFloor, raise = true)
        val up2 = com.example.data.audio.VoiceAudioEngine.stepHardwareVolume(up1, raise = true)
        assertEquals(0.04f, up1, 0.0005f)
        assertEquals(0.06f, up2, 0.0005f)
    }

    @Test
    fun mentionHelper_extractsQueryAndInsertsTokenCleanly() {
        assertNull(com.example.ui.screens.extractActiveMentionQuery("Hello room"))
        assertEquals("", com.example.ui.screens.extractActiveMentionQuery("Hi @"))
        assertEquals("roh", com.example.ui.screens.extractActiveMentionQuery("Hey @roh"))
        assertEquals(
            "Hey @Rohan_Live ",
            com.example.ui.screens.insertMentionToken("Hey @roh", "Rohan Live")
        )
    }

    @Test
    fun normalFeatureTesterEmail_unlocksAllNormalUserFeaturesWithoutSafetyAdmin() {
        assertEquals("smuser3@gmail.com", VdaaProgression.NORMAL_USER_FULL_ACCESS_EMAIL)
        assertTrue(VdaaProgression.isNormalFeatureTesterEmail("smuser3@gmail.com"))
        assertTrue(VdaaProgression.isNormalFeatureTesterEmail("  SMUSER3@GMAIL.COM  "))
        assertFalse(VdaaProgression.isNormalFeatureTesterEmail("smuserd1@gmail.com"))
        assertFalse(VdaaProgression.isNormalFeatureTesterEmail("regular@gmail.com"))
        assertFalse(VdaaProgression.isNormalFeatureTesterEmail(null))
        assertFalse(VdaaProgression.isNormalFeatureTesterEmail(""))

        // Level 1 tester can create rooms as a normal user (isSafetyAdmin = false)
        assertTrue(
            VdaaProgression.canCreateVoiceRoom(
                userLevel = 1L,
                minLevelRequired = 30L,
                isSafetyAdmin = false,
                hasAllNormalUserFeatures = true
            )
        )
        // Standard Level 1 user remains gated until Level 30
        assertFalse(
            VdaaProgression.canCreateVoiceRoom(
                userLevel = 1L,
                minLevelRequired = 30L,
                isSafetyAdmin = false,
                hasAllNormalUserFeatures = false
            )
        )
        // Level 30 standard user can create rooms
        assertTrue(
            VdaaProgression.canCreateVoiceRoom(
                userLevel = 30L,
                minLevelRequired = 30L,
                isSafetyAdmin = false,
                hasAllNormalUserFeatures = false
            )
        )
        // Admin slots unlocked to max normal tier (8) for tester, standard base 2 at Level 1 otherwise
        assertEquals(8, VdaaProgression.maxAdminSlotsForOwnerLevel(1L, hasAllNormalUserFeatures = true))
        assertEquals(2, VdaaProgression.maxAdminSlotsForOwnerLevel(1L, hasAllNormalUserFeatures = false))
    }

    @Test
    fun filterSessionMessages_hidesPreExistingMessagesAndVanishesOnExit() {
        val entryMs = 1_700_000_000_000L
        val oldChat = com.example.data.model.RoomMessage(
            id = "m_old_chat",
            messageType = "text",
            content = "Old message before entry",
            createdAt = com.google.firebase.Timestamp(java.util.Date(entryMs - 60_000L))
        )
        val oldGift = com.example.data.model.RoomMessage(
            id = "m_old_gift",
            messageType = "gift",
            content = "Old gift before entry",
            createdAt = com.google.firebase.Timestamp(java.util.Date(entryMs - 30_000L))
        )
        val preExistingSameSecond = com.example.data.model.RoomMessage(
            id = "m_pre_same_sec",
            messageType = "system",
            content = "Joined right before me",
            createdAt = com.google.firebase.Timestamp(java.util.Date(entryMs - 2_000L))
        )
        val liveChat = com.example.data.model.RoomMessage(
            id = "m_live_chat",
            messageType = "text",
            content = "Live chat during session",
            createdAt = com.google.firebase.Timestamp(java.util.Date(entryMs + 1_500L))
        )
        val liveGift = com.example.data.model.RoomMessage(
            id = "m_live_gift",
            messageType = "gift",
            content = "Live gift during session",
            createdAt = com.google.firebase.Timestamp(java.util.Date(entryMs + 3_000L))
        )
        val pendingServerTimestamp = com.example.data.model.RoomMessage(
            id = "m_pending_local",
            messageType = "text",
            content = "Optimistic local send",
            createdAt = null
        )

        val all = listOf(oldChat, oldGift, preExistingSameSecond, liveChat, liveGift, pendingServerTimestamp)
        val preExistingIds = setOf("m_old_chat", "m_old_gift", "m_pre_same_sec")

        val visibleDuringSession = com.example.ui.viewmodel.VoiceRoomViewModel.filterSessionMessages(
            allMessages = all,
            preExistingMessageIds = preExistingIds,
            sessionActive = true,
            sessionEntryEpochMs = entryMs
        )
        assertEquals(
            listOf("m_live_chat", "m_live_gift", "m_pending_local"),
            visibleDuringSession.map { it.id }
        )

        // Upon exiting room (sessionActive = false), all room chat/gift/system activity vanishes
        val afterExit = com.example.ui.viewmodel.VoiceRoomViewModel.filterSessionMessages(
            allMessages = all,
            preExistingMessageIds = preExistingIds,
            sessionActive = false,
            sessionEntryEpochMs = entryMs
        )
        assertTrue(afterExit.isEmpty())
    }

    @Test
    fun voiceAudioEngine_residualAttenuationAndVoiceActivityThreshold() {
        // 2% target when hardware stream minimum step is 14% (~1/7) requires real negative dB attenuation
        val twoPercentDb = com.example.data.audio.VoiceAudioEngine.computeResidualAttenuationDb(
            desiredNormalized = 0.02f,
            hardwareNormalized = 0.143f
        )
        assertTrue("Expected strong negative dB attenuation at 2% (got $twoPercentDb)", twoPercentDb < -15f)

        // 100% target matches hardware 100% -> 0 dB bypass
        val fullDb = com.example.data.audio.VoiceAudioEngine.computeResidualAttenuationDb(
            desiredNormalized = 1.0f,
            hardwareNormalized = 1.0f
        )
        assertEquals(0f, fullDb, 0.001f)

        // Speaking threshold: silence/background noise is NOT active, actual speech IS active
        assertFalse(com.example.data.audio.VoiceAudioEngine.isVoiceActive(0f))
        assertFalse(com.example.data.audio.VoiceAudioEngine.isVoiceActive(0.05f))
        assertFalse(com.example.data.audio.VoiceAudioEngine.isVoiceActive(0.13f))
        assertTrue(com.example.data.audio.VoiceAudioEngine.isVoiceActive(0.14f))
        assertTrue(com.example.data.audio.VoiceAudioEngine.isVoiceActive(0.55f))
    }

    @Test
    fun voiceAudioEngine_continuousVadStaysActiveUntilSpeechStops() {
        val vad = com.example.data.audio.VoiceAudioEngine.ContinuousVoiceActivityDetector()
        var t = 1000L

        // 1. Quiet/moderate ambient room noise (including calibration) must NOT falsely trigger speaking
        repeat(25) {
            val lvl = vad.processFrame(rms = 180.0, peakAbs = 420, nowMs = t)
            assertFalse("Ambient noise should stay inactive at t=$t", com.example.data.audio.VoiceAudioEngine.isVoiceActive(lvl))
            t += 20L
        }

        // 2. Speech onset (3 consecutive frames = 60ms above onset threshold) activates speaking
        repeat(2) {
            vad.processFrame(rms = 1250.0, peakAbs = 3400, nowMs = t)
            t += 20L
        }
        val onsetLvl = vad.processFrame(rms = 1150.0, peakAbs = 3100, nowMs = t)
        assertTrue("Speech onset should activate speaking", com.example.data.audio.VoiceAudioEngine.isVoiceActive(onsetLvl))
        t += 20L

        // 3. Sustained modulated speech with natural 140ms inter-word gaps stays active continuously
        repeat(100) { idx ->
            val isWordGap = (idx % 25) in 18..24 // 7 * 20ms = 140ms natural gap
            val lvl = if (isWordGap) {
                vad.processFrame(rms = 140.0, peakAbs = 280, nowMs = t)
            } else {
                val modRms = if (idx % 5 == 0) 920.0 else 440.0
                vad.processFrame(rms = modRms, peakAbs = (modRms * 2.6).toInt(), nowMs = t)
            }
            assertTrue(
                "Continuous speaking must NOT cut out during sustained speech (frame=$idx, t=$t, lvl=$lvl)",
                com.example.data.audio.VoiceAudioEngine.isVoiceActive(lvl)
            )
            t += 20L
        }

        // 4. Mid-sentence pause (~460ms of silence) stops the speaking indicator promptly
        var afterPause = 1f
        repeat(23) { // 460ms pause
            afterPause = vad.processFrame(rms = 130.0, peakAbs = 260, nowMs = t)
            t += 20L
        }
        assertFalse("Speaking should stop promptly when user pauses mid-sentence", com.example.data.audio.VoiceAudioEngine.isVoiceActive(afterPause))
    }

    @Test
    fun voiceAudioEngine_continuousVadRejectsLoudSteadyFanNoiseAndUnlocks() {
        // Case A: Loud steady fan/AC noise (~480 RMS) present from mic startup stays strictly silent
        val fanVad = com.example.data.audio.VoiceAudioEngine.ContinuousVoiceActivityDetector()
        var t = 2000L
        repeat(120) {
            val lvl = fanVad.processFrame(rms = 480.0, peakAbs = 980, nowMs = t)
            assertFalse("Steady fan noise from startup must never trigger green (t=$t, lvl=$lvl)", com.example.data.audio.VoiceAudioEngine.isVoiceActive(lvl))
            t += 20L
        }

        // Real speech rising over the fan activates cleanly
        repeat(2) {
            fanVad.processFrame(rms = 1600.0, peakAbs = 4200, nowMs = t)
            t += 20L
        }
        val speechOverFan = fanVad.processFrame(rms = 1550.0, peakAbs = 4000, nowMs = t)
        assertTrue("Speech over fan noise should activate cleanly", com.example.data.audio.VoiceAudioEngine.isVoiceActive(speechOverFan))
        t += 20L

        // Stopping speech back to fan level turns off cleanly within ~460ms
        var afterStop = 1f
        repeat(25) {
            afterStop = fanVad.processFrame(rms = 480.0, peakAbs = 980, nowMs = t)
            t += 20L
        }
        assertFalse("Returning to fan noise must stop speaking indicator promptly", com.example.data.audio.VoiceAudioEngine.isVoiceActive(afterStop))

        // Case B: Quiet room, then sudden loud steady AC turns on (jumps 50 -> 550 RMS flat).
        // Anti-stuck tracker must automatically adapt and unlock back to silent (0f).
        val suddenFanVad = com.example.data.audio.VoiceAudioEngine.ContinuousVoiceActivityDetector()
        var t2 = 8000L
        repeat(25) {
            suddenFanVad.processFrame(rms = 50.0, peakAbs = 120, nowMs = t2)
            t2 += 20L
        }
        var settledLvl = 1f
        repeat(100) { // 2.0s of flat steady noise at 550 RMS
            settledLvl = suddenFanVad.processFrame(rms = 550.0, peakAbs = 1100, nowMs = t2)
            t2 += 20L
        }
        assertFalse("Sudden steady background noise must unlock to silent instead of latching green", com.example.data.audio.VoiceAudioEngine.isVoiceActive(settledLvl))
    }

    @Test
    fun voiceAudioEngine_continuousVadDetectsSoftConversationalSpeechContinuously() {
        val vad = com.example.data.audio.VoiceAudioEngine.ContinuousVoiceActivityDetector()
        var t = 5000L

        // Quiet room calibrates & stays silent
        repeat(25) {
            val lvl = vad.processFrame(rms = 45.0, peakAbs = 120, nowMs = t)
            assertFalse("Quiet room should not trigger speaking", com.example.data.audio.VoiceAudioEngine.isVoiceActive(lvl))
            t += 20L
        }

        // Normal conversational speech (RMS ~520, peak ~1550) activates in 3 frames (60ms)
        repeat(2) {
            vad.processFrame(rms = 520.0, peakAbs = 1550, nowMs = t)
            t += 20L
        }
        val onset = vad.processFrame(rms = 500.0, peakAbs = 1480, nowMs = t)
        assertTrue("Conversational speech should activate immediately (onset=$onset)", com.example.data.audio.VoiceAudioEngine.isVoiceActive(onset))
        t += 20L

        // Sustained modulated conversational voice stays continuously active for the whole utterance
        repeat(80) { idx ->
            val modRms = if (idx % 6 == 0) 680.0 else if (idx % 6 == 5) 260.0 else 360.0
            val lvl = vad.processFrame(rms = modRms, peakAbs = (modRms * 2.8).toInt(), nowMs = t)
            assertTrue(
                "Soft sustained speech must stay continuously active at frame=$idx (lvl=$lvl)",
                com.example.data.audio.VoiceAudioEngine.isVoiceActive(lvl)
            )
            t += 20L
        }

        // Stopping speech turns off promptly after hold window (~460ms)
        var afterSilence = 1f
        repeat(24) {
            afterSilence = vad.processFrame(rms = 45.0, peakAbs = 110, nowMs = t)
            t += 20L
        }
        assertFalse("Indicator must stop promptly when user finishes speaking", com.example.data.audio.VoiceAudioEngine.isVoiceActive(afterSilence))
    }

    @Test
    fun resolveCallToneMode_handlesSearchingRingbackIncomingActiveAndDisabledSettings() {
        val outgoingCall = CallSession(
            id = "c_out_1",
            callerId = "u_me",
            calleeId = "u_friend",
            callerAccepted = true,
            calleeAccepted = false,
            status = "pending"
        )
        val incomingCall = CallSession(
            id = "c_in_1",
            callerId = "u_friend",
            calleeId = "u_me",
            callerAccepted = true,
            calleeAccepted = false,
            status = "pending"
        )
        val connectedCall = incomingCall.copy(calleeAccepted = true, status = "active")

        // 1. Random call searching plays ambient searching sound when callingSoundEnabled = true
        assertEquals(
            com.example.data.audio.CallToneMode.RANDOM_SEARCHING,
            com.example.data.audio.VoiceAudioEngine.resolveCallToneMode(
                isSearchingRandom = true,
                pendingCall = null,
                activeCall = null,
                currentUserId = "u_me",
                callingSoundEnabled = true,
                receivingToneEnabled = true
            )
        )
        // 2. Disabling calling sound mutes random searching sound
        assertEquals(
            com.example.data.audio.CallToneMode.NONE,
            com.example.data.audio.VoiceAudioEngine.resolveCallToneMode(
                isSearchingRandom = true,
                pendingCall = null,
                activeCall = null,
                currentUserId = "u_me",
                callingSoundEnabled = false,
                receivingToneEnabled = true
            )
        )
        // 3. Outgoing 1-to-1 friend call plays ringback tone when callingSoundEnabled = true
        assertEquals(
            com.example.data.audio.CallToneMode.OUTGOING_RINGBACK,
            com.example.data.audio.VoiceAudioEngine.resolveCallToneMode(
                isSearchingRandom = false,
                pendingCall = outgoingCall,
                activeCall = null,
                currentUserId = "u_me",
                callingSoundEnabled = true,
                receivingToneEnabled = true
            )
        )
        // 4. Disabling calling sound mutes outgoing 1-to-1 ringback
        assertEquals(
            com.example.data.audio.CallToneMode.NONE,
            com.example.data.audio.VoiceAudioEngine.resolveCallToneMode(
                isSearchingRandom = false,
                pendingCall = outgoingCall,
                activeCall = null,
                currentUserId = "u_me",
                callingSoundEnabled = false,
                receivingToneEnabled = true
            )
        )
        // 5. Incoming 1-to-1 friend call plays receiving ringtone when receivingToneEnabled = true
        assertEquals(
            com.example.data.audio.CallToneMode.INCOMING_RINGTONE,
            com.example.data.audio.VoiceAudioEngine.resolveCallToneMode(
                isSearchingRandom = false,
                pendingCall = incomingCall,
                activeCall = null,
                currentUserId = "u_me",
                callingSoundEnabled = true,
                receivingToneEnabled = true
            )
        )
        // 6. Disabling receiving tone mutes incoming call ringtone
        assertEquals(
            com.example.data.audio.CallToneMode.NONE,
            com.example.data.audio.VoiceAudioEngine.resolveCallToneMode(
                isSearchingRandom = false,
                pendingCall = incomingCall,
                activeCall = null,
                currentUserId = "u_me",
                callingSoundEnabled = true,
                receivingToneEnabled = false
            )
        )
        // 7. Once call connects (activeCall != null), all ring/search tones stop immediately
        assertEquals(
            com.example.data.audio.CallToneMode.NONE,
            com.example.data.audio.VoiceAudioEngine.resolveCallToneMode(
                isSearchingRandom = true,
                pendingCall = incomingCall,
                activeCall = connectedCall,
                currentUserId = "u_me",
                callingSoundEnabled = true,
                receivingToneEnabled = true
            )
        )
    }

    @Test
    fun adManager_interstitialFrequencyCapAndDurationGuard_enforced() {
        val now = 1_000_000L
        assertFalse(
            com.example.data.ads.AdManager.canShowInterstitial(
                sessionDurationSeconds = 120L,
                adsEnabled = false,
                nowMs = now,
                lastShownMs = 0L
            )
        )
        assertFalse(
            com.example.data.ads.AdManager.canShowInterstitial(
                sessionDurationSeconds = 14L,
                adsEnabled = true,
                nowMs = now,
                lastShownMs = 0L
            )
        )
        assertTrue(
            com.example.data.ads.AdManager.canShowInterstitial(
                sessionDurationSeconds = 15L,
                adsEnabled = true,
                nowMs = now,
                lastShownMs = 0L
            )
        )
        assertFalse(
            com.example.data.ads.AdManager.canShowInterstitial(
                sessionDurationSeconds = 95L,
                adsEnabled = true,
                nowMs = now,
                lastShownMs = now - 119_000L
            )
        )
        assertTrue(
            com.example.data.ads.AdManager.canShowInterstitial(
                sessionDurationSeconds = 95L,
                adsEnabled = true,
                nowMs = now,
                lastShownMs = now - 120_000L
            )
        )
    }

    @Test
    fun roomPresence_filterLiveSeats_clearsOfflineGhostSeatsAndPreservesLiveAndGraceSeats() {
        val now = 2_000_000L
        val mySeat = RoomSeat(
            seatNumber = 1L,
            occupantId = "u_me",
            occupantName = "Me",
            seatedAtEpochMs = now - 60_000L
        )
        val liveRemoteSeat = RoomSeat(
            seatNumber = 2L,
            occupantId = "u_live",
            occupantName = "Live Friend",
            seatedAtEpochMs = now - 90_000L
        )
        val justSeatedRemote = RoomSeat(
            seatNumber = 3L,
            occupantId = "u_new",
            occupantName = "Just Sat Down",
            seatedAtEpochMs = now - 5_000L
        )
        val ghostRemoteSeat = RoomSeat(
            seatNumber = 4L,
            occupantId = "u_ghost",
            occupantName = "Swiped Away",
            seatLocked = true,
            occupantLocked = true,
            micPermission = "self_muted",
            seatedAtEpochMs = now - 45_000L,
            voteUids = listOf("u_live")
        )
        val raw = listOf(mySeat, liveRemoteSeat, justSeatedRemote, ghostRemoteSeat)

        // Before initial presence snapshot arrives, never flicker seats empty
        val beforePresence = com.example.data.model.RoomPresence.filterLiveSeats(
            seats = raw,
            onlineUids = emptySet(),
            currentUserId = "u_me",
            presenceLoaded = false,
            nowMs = now
        )
        assertEquals(listOf("u_me", "u_live", "u_new", "u_ghost"), beforePresence.map { it.occupantId })

        // After presence loads, ghost remote occupant is cleared while preserving seatLocked,
        // current user's seat, online remote user, and newly seated remote user within grace period
        val filtered = com.example.data.model.RoomPresence.filterLiveSeats(
            seats = raw,
            onlineUids = setOf("u_live"),
            currentUserId = "u_me",
            presenceLoaded = true,
            nowMs = now
        )
        assertEquals("u_me", filtered[0].occupantId)
        assertEquals("u_live", filtered[1].occupantId)
        assertEquals("u_new", filtered[2].occupantId)
        assertFalse(filtered[3].occupied)
        assertEquals("", filtered[3].occupantId)
        assertEquals("", filtered[3].occupantName)
        assertTrue(filtered[3].seatLocked)
        assertFalse(filtered[3].occupantLocked)
        assertEquals("allowed", filtered[3].micPermission)
        assertTrue(filtered[3].voteUids.isEmpty())
    }

    @Test
    fun voiceCommandParser_requiresVoktalkWakeWordAndNeverTriggersAccidentally() {
        val parse = com.example.data.audio.VoiceCommandController::parseVoiceCommand
        // Valid wake-word + unmute commands (English, phonetic ASR variants, Devanagari)
        assertEquals(
            com.example.data.audio.VoiceCommandAction.UNMUTE_SELF,
            parse(listOf("voktalk unmute me"))
        )
        assertEquals(
            com.example.data.audio.VoiceCommandAction.UNMUTE_SELF,
            parse(listOf("walk talk un mute me"))
        )
        assertEquals(
            com.example.data.audio.VoiceCommandAction.UNMUTE_SELF,
            parse(listOf("vok talk on mute me"))
        )
        assertEquals(
            com.example.data.audio.VoiceCommandAction.UNMUTE_SELF,
            parse(listOf("voctalk unmute my mic"))
        )
        assertEquals(
            com.example.data.audio.VoiceCommandAction.UNMUTE_SELF,
            parse(listOf("वॉक टॉक अनम्यूट मी"))
        )

        // Valid wake-word + mute commands
        assertEquals(
            com.example.data.audio.VoiceCommandAction.MUTE_SELF,
            parse(listOf("voktalk mute me"))
        )
        assertEquals(
            com.example.data.audio.VoiceCommandAction.MUTE_SELF,
            parse(listOf("walk talk mute"))
        )
        assertEquals(
            com.example.data.audio.VoiceCommandAction.MUTE_SELF,
            parse(listOf("vok talk mute my mic"))
        )
        assertEquals(
            com.example.data.audio.VoiceCommandAction.MUTE_SELF,
            parse(listOf("वॉक टॉक म्यूट मी"))
        )

        // Continuous segmented transcript: the latest spoken wake-word command must win
        assertEquals(
            com.example.data.audio.VoiceCommandAction.MUTE_SELF,
            parse(listOf("voktalk unmute me okay now voktalk mute me"))
        )
        assertEquals(
            com.example.data.audio.VoiceCommandAction.UNMUTE_SELF,
            parse(listOf("voktalk mute me actually voktalk unmute me"))
        )

        // Bare words / normal conversation WITHOUT "voktalk" wake word must NEVER trigger
        assertNull(parse(listOf("mute me")))
        assertNull(parse(listOf("unmute me")))
        assertNull(parse(listOf("mute")))
        assertNull(parse(listOf("unmute")))
        assertNull(parse(listOf("please mute my mic now")))
        assertNull(parse(listOf("Hey app, please unmute my mic!")))
        assertNull(parse(listOf("please don't mute him")))
        assertNull(parse(listOf("hello everyone how are you doing")))
        assertNull(parse(emptyList()))
    }

    @Test
    fun inboxGifCatalog_searchAndUrlValidation_workAsExpected() {
        val laughGifs = com.example.ui.components.InboxGifCatalog.search("lol", "Trending")
        assertTrue(laughGifs.isNotEmpty())
        assertTrue(laughGifs.any { it.id == "laugh_hard" })

        val partyGifs = com.example.ui.components.InboxGifCatalog.search("", "Party")
        assertTrue(partyGifs.isNotEmpty())
        assertTrue(partyGifs.all { it.category == "Party" })

        assertTrue(
            com.example.ui.components.InboxGifCatalog.isValidGifUrl(
                "https://media.giphy.com/media/ASd0Ukj0y3qMM/giphy.gif"
            )
        )
        assertFalse(
            com.example.ui.components.InboxGifCatalog.isValidGifUrl("http://insecure.example.com/a.gif")
        )
        assertFalse(
            com.example.ui.components.InboxGifCatalog.isValidGifUrl("not a url")
        )
    }

    @Test
    fun voiceAudioEngine_passiveCoexistNeverPreemptsWebRtc() {
        val sources = com.example.data.audio.VoiceAudioEngine.passiveCoexistAudioSources()
        assertEquals(listOf(android.media.MediaRecorder.AudioSource.MIC), sources)
        assertFalse(android.media.MediaRecorder.AudioSource.VOICE_COMMUNICATION in sources)
        assertFalse(android.media.MediaRecorder.AudioSource.VOICE_RECOGNITION in sources)
    }

    @Test
    fun friendPresenceTransitions_detectsImmediateOnlineAndOfflineEvents() {
        val snapshot = mutableMapOf<String, Boolean>()

        // Initial seed emits zero notifications (no startup spam)
        val initial = com.example.data.model.detectFriendPresenceTransitions(
            previousOnlineByUid = snapshot,
            currentFriends = mapOf(
                "f1" to ("Aarav" to true),
                "f2" to ("Diya" to false)
            ),
            initialized = false
        )
        assertTrue(initial.isEmpty())
        assertEquals(true, snapshot["f1"])
        assertEquals(false, snapshot["f2"])

        // f1 goes offline immediately while f2 comes online immediately
        val flipped = com.example.data.model.detectFriendPresenceTransitions(
            previousOnlineByUid = snapshot,
            currentFriends = mapOf(
                "f1" to ("Aarav" to false),
                "f2" to ("Diya" to true)
            ),
            initialized = true
        )
        assertEquals(2, flipped.size)
        assertTrue(
            flipped.any {
                it.friendId == "f1" &&
                    it.friendName == "Aarav" &&
                    it.transition == com.example.data.model.FriendPresenceTransition.WENT_OFFLINE
            }
        )
        assertTrue(
            flipped.any {
                it.friendId == "f2" &&
                    it.friendName == "Diya" &&
                    it.transition == com.example.data.model.FriendPresenceTransition.CAME_ONLINE
            }
        )

        // Unchanged snapshot emits nothing
        val unchanged = com.example.data.model.detectFriendPresenceTransitions(
            previousOnlineByUid = snapshot,
            currentFriends = mapOf(
                "f1" to ("Aarav" to false),
                "f2" to ("Diya" to true)
            ),
            initialized = true
        )
        assertTrue(unchanged.isEmpty())

        // UserProfile stale timeout check
        val nowMs = 1_750_000_000_000L
        val activeUser = com.example.data.model.UserProfile(
            id = "f1",
            online = true,
            lastSeenEpochMs = nowMs - 20_000L
        )
        val explicitOfflineUser = activeUser.copy(online = false, lastSeenEpochMs = nowMs)
        val staleUser = activeUser.copy(lastSeenEpochMs = nowMs - com.example.data.model.UserProfile.ONLINE_STALE_TIMEOUT_MS - 1_000L)
        assertTrue(activeUser.isCurrentlyOnline(nowMs))
        assertFalse(explicitOfflineUser.isCurrentlyOnline(nowMs))
        assertFalse(staleUser.isCurrentlyOnline(nowMs))
    }

    @Test
    fun randomMatchCandidateSelection_matchesRecentPartnersAndSupportsLanguageFallback() {
        val nowMs = 1_750_000_000_000L
        val freshTs = com.google.firebase.Timestamp(java.util.Date(nowMs - 5_000L))
        val staleTs = com.google.firebase.Timestamp(java.util.Date(nowMs - 15L * 60L * 1000L))

        val recentPartner = com.example.data.model.MatchQueueEntry(
            id = "u_recent",
            userId = "u_recent",
            username = "TaStY PiZzA",
            language = "en",
            interests = listOf("Music", "Tech"),
            status = "waiting",
            updatedAt = freshTs
        )
        val freshStranger = com.example.data.model.MatchQueueEntry(
            id = "u_stranger",
            userId = "u_stranger",
            username = "NewCaller",
            language = "en",
            interests = listOf("Music"),
            status = "waiting",
            updatedAt = freshTs
        )
        val hindiUser = com.example.data.model.MatchQueueEntry(
            id = "u_hindi",
            userId = "u_hindi",
            username = "HindiCaller",
            language = "hi",
            interests = listOf("Tech"),
            status = "waiting",
            updatedAt = freshTs
        )
        val blockedUser = com.example.data.model.MatchQueueEntry(
            id = "u_blocked",
            userId = "u_blocked",
            username = "Blocked",
            language = "en",
            status = "waiting",
            updatedAt = freshTs
        )
        val staleUser = com.example.data.model.MatchQueueEntry(
            id = "u_stale",
            userId = "u_stale",
            username = "OldGhost",
            language = "en",
            status = "waiting",
            updatedAt = staleTs
        )

        // 1. Only a recent partner is waiting -> MUST STILL MATCH (not stranded forever!)
        val onlyRecent = com.example.data.repository.SocialMatchRepository.selectRandomMatchCandidates(
            entries = listOf(recentPartner, blockedUser, staleUser),
            currentUserId = "u_me",
            preferredLanguage = "en",
            preferredInterests = listOf("Music", "Tech"),
            blockedIds = setOf("u_blocked"),
            recentPartnerIds = setOf("u_recent"),
            nowMs = nowMs
        )
        assertEquals(listOf("u_recent"), onlyRecent.map { it.userId })

        // 2. Both a fresh stranger and recent partner are waiting -> fresh stranger ranked FIRST
        val ranked = com.example.data.repository.SocialMatchRepository.selectRandomMatchCandidates(
            entries = listOf(recentPartner, freshStranger),
            currentUserId = "u_me",
            preferredLanguage = "en",
            preferredInterests = listOf("Music", "Tech"),
            blockedIds = emptySet(),
            recentPartnerIds = setOf("u_recent"),
            nowMs = nowMs
        )
        assertEquals(listOf("u_stranger", "u_recent"), ranked.map { it.userId })

        // 3. Different language waiting user -> skipped initially, matched cleanly once fallback widens
        val strictLang = com.example.data.repository.SocialMatchRepository.selectRandomMatchCandidates(
            entries = listOf(hindiUser),
            currentUserId = "u_me",
            preferredLanguage = "en",
            preferredInterests = listOf("Tech"),
            blockedIds = emptySet(),
            recentPartnerIds = emptySet(),
            nowMs = nowMs,
            allowAnyLanguageFallback = false
        )
        assertTrue(strictLang.isEmpty())

        val widenedLang = com.example.data.repository.SocialMatchRepository.selectRandomMatchCandidates(
            entries = listOf(hindiUser),
            currentUserId = "u_me",
            preferredLanguage = "en",
            preferredInterests = listOf("Tech"),
            blockedIds = emptySet(),
            recentPartnerIds = emptySet(),
            nowMs = nowMs,
            allowAnyLanguageFallback = true
        )
        assertEquals(listOf("u_hindi"), widenedLang.map { it.userId })
    }

    @Test
    fun keyboardMediaResolver_validatesLinksExtractsGifAndDetectsFormats() {
        val resolver = com.example.ui.components.KeyboardMediaResolver

        // Direct HTTPS GIF / CDN URLs
        assertTrue(resolver.isDirectMediaUrl("https://media1.tenor.com/m/abc123/happy-dance.gif"))
        assertTrue(resolver.isDirectMediaUrl("https://media.giphy.com/media/xyz/giphy.gif"))
        assertFalse(resolver.isDirectMediaUrl("http://media.tenor.com/m/abc/insecure.gif"))
        assertFalse(resolver.isDirectMediaUrl("https://tenor.com/view/happy-dance-123456"))

        // Tenor/Giphy HTML page URLs should be resolvable instead of treated as direct images
        assertTrue(resolver.isResolvableGifPageUrl("https://tenor.com/view/happy-dance-123456"))
        assertTrue(resolver.isResolvableGifPageUrl("https://giphy.com/gifs/laugh-abc123"))
        assertFalse(resolver.isResolvableGifPageUrl("https://example.com/view/not-tenor"))

        // Extracting og:image direct .gif URL from Tenor HTML
        val tenorHtml = """
            <html><head>
            <meta property="og:image" content="https://media1.tenor.com/m/q7z_abcAAAAC/celebrate.gif" />
            </head></html>
        """.trimIndent()
        assertEquals(
            "https://media1.tenor.com/m/q7z_abcAAAAC/celebrate.gif",
            resolver.extractDirectGifUrlFromHtml(tenorHtml)
        )
        assertNull(resolver.extractDirectGifUrlFromHtml("<html><body>no gif here</body></html>"))

        // Binary magic header checks for GIF, animated WebP, and static PNG
        assertTrue(resolver.isGifBytes("GIF89a\u0001\u0000".toByteArray()))
        assertTrue(resolver.isGifBytes("GIF87a\u0001\u0000".toByteArray()))
        assertFalse(resolver.isGifBytes(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0)))

        val animWebp = ("RIFF1234WEBPVP8X0000000000ANIM123456").toByteArray()
        assertTrue(resolver.isAnimatedWebpBytes(animWebp))
        assertFalse(resolver.isPngOrStaticWebpBytes(animWebp))

        val staticPng = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0)
        assertTrue(resolver.isPngOrStaticWebpBytes(staticPng))

        // Generic keyboard labels stripped cleanly
        assertEquals("", resolver.sanitizeKeyboardCaption("GIF"))
        assertEquals("", resolver.sanitizeKeyboardCaption("funny.gif"))
        assertEquals("Happy Dance", resolver.sanitizeKeyboardCaption("Happy Dance"))
    }

    @Test
    fun googleShareAndImgresGifResolution_handlesShareGoogleAndRejectsUnsafeUrls() {
        val resolver = com.example.ui.components.KeyboardMediaResolver

        // Google share short link from Android Google Search / Google Images
        assertTrue(com.example.ui.components.InboxGifCatalog.isValidGifUrl("https://share.google/l9fgIxjhO5CKRB6P7"))
        assertTrue(resolver.isResolvableGifPageUrl("https://share.google/l9fgIxjhO5CKRB6P7"))
        assertTrue(resolver.isAutoExpandableGifOrShareUrl("https://share.google/l9fgIxjhO5CKRB6P7"))

        // Google Images imgres redirect URL -> instant imgurl extraction
        val googleImgres =
            "https://www.google.com/imgres?imgurl=https%3A%2F%2Fmedia1.tenor.com%2Fm%2Fabc%2Fhappy.gif&imgrefurl=https%3A%2F%2Ftenor.com%2Fview%2Fhappy-123"
        assertEquals(
            "https://media1.tenor.com/m/abc/happy.gif",
            resolver.extractGoogleImgUrl(googleImgres)
        )
        assertTrue(resolver.isAutoExpandableGifOrShareUrl(googleImgres))

        // Escaped Google Search HTML + reversed meta attribute order
        val googleHtml = """
            <html><head>
            <meta content="https://media.giphy.com/media/xyz123/giphy.gif" property="og:image" />
            </head><body>
            <script>var u = "https:\/\/www.google.com\/imgres?imgurl\u003dhttps%3A%2F%2Fc.tenor.com%2Fdemo%2Fwave.gif\u0026tbnid=1";</script>
            </body></html>
        """.trimIndent()
        assertEquals(
            "https://c.tenor.com/demo/wave.gif",
            resolver.extractDirectGifUrlFromHtml(googleHtml)
        )

        val refreshHtml = """<meta http-equiv="refresh" content="0;url=https://tenor.com/view/test-123">"""
        assertEquals("https://tenor.com/view/test-123", resolver.extractMetaRefreshUrl(refreshHtml))

        // SSRF protection: reject localhost, private IPs, HTTP, credentials, non-443 ports
        assertFalse(resolver.isSafePublicHttpsUrl("http://share.google/abc"))
        assertFalse(resolver.isSafePublicHttpsUrl("https://localhost/a.gif"))
        assertFalse(resolver.isSafePublicHttpsUrl("https://127.0.0.1/a.gif"))
        assertFalse(resolver.isSafePublicHttpsUrl("https://192.168.1.5/a.gif"))
        assertFalse(resolver.isSafePublicHttpsUrl("https://user@tenor.com/a.gif"))
        assertFalse(resolver.isSafePublicHttpsUrl("https://tenor.com:8443/a.gif"))
    }

    @Test
    fun animatedGifCompressor_encodesSpecCompliantMultiFrameGif89a() {
        val width = 48
        val height = 32
        val frame1 = IntArray(width * height) { idx ->
            val x = idx % width
            val y = idx / width
            (0xFF shl 24) or ((x * 5 and 0xFF) shl 16) or ((y * 7 and 0xFF) shl 8) or 0xCC
        }
        val frame2 = IntArray(width * height) { idx ->
            val x = idx % width
            val y = idx / width
            (0xFF shl 24) or (0xEE shl 16) or ((x * 5 and 0xFF) shl 8) or (y * 7 and 0xFF)
        }
        val frame3 = IntArray(width * height) { idx ->
            val x = idx % width
            val y = idx / width
            (0xFF shl 24) or ((y * 8 and 0xFF) shl 16) or (0x33 shl 8) or (x * 5 and 0xFF)
        }

        val gifBytes = com.example.ui.components.AnimatedGifCompressor.encodeAnimatedGif(
            width = width,
            height = height,
            framesArgb = listOf(frame1, frame2, frame3),
            delayCs = 10,
            use64Colors = true
        )

        assertTrue(com.example.ui.components.KeyboardMediaResolver.isGifBytes(gifBytes))
        assertTrue(gifBytes.size < 185_000)
        assertEquals(0x3B.toByte(), gifBytes.last())

        // Verify ImageIO (standard JVM GIF decoder) decodes ALL 3 frames with zero LZW errors!
        val readers = javax.imageio.ImageIO.getImageReadersByFormatName("gif")
        assertTrue(readers.hasNext())
        val reader = readers.next()
        try {
            javax.imageio.ImageIO.createImageInputStream(java.io.ByteArrayInputStream(gifBytes)).use { iis ->
                reader.input = iis
                val frameCount = reader.getNumImages(true)
                assertEquals(3, frameCount)
                for (i in 0 until frameCount) {
                    val img = reader.read(i)
                    assertEquals(width, img.width)
                    assertEquals(height, img.height)
                }
            }
        } finally {
            reader.dispose()
        }
    }

    @Test
    fun friendsOnlyScreenShareEligibility_strictlyEnforcesActiveTwoFriendCalls() {
        val canShare = com.example.ui.viewmodel.RandomCallViewModel::canShareScreenInCall
        val myUid = "u_me"
        val friendUid = "u_friend"
        val strangerUid = "u_stranger"
        val friends = setOf(friendUid)

        // 1. Active 1-to-1 direct call between 2 friends -> ALLOWED
        val activeFriendDirectCall = com.example.data.model.CallSession(
            id = "call_1",
            callerId = myUid,
            calleeId = friendUid,
            participantIds = listOf(myUid, friendUid),
            callType = "group",
            status = "active"
        )
        assertTrue(canShare(activeFriendDirectCall, myUid, friends))

        // 2. Active 1-to-1 random call where partner IS already a friend -> ALLOWED
        val activeFriendRandomCall = activeFriendDirectCall.copy(callType = "random")
        assertTrue(canShare(activeFriendRandomCall, myUid, friends))

        // 3. Active 1-to-1 random call with a STRANGER (not in friendIds) -> BLOCKED
        val activeStrangerCall = com.example.data.model.CallSession(
            id = "call_2",
            callerId = myUid,
            calleeId = strangerUid,
            participantIds = listOf(myUid, strangerUid),
            callType = "random",
            status = "active"
        )
        assertFalse(canShare(activeStrangerCall, myUid, friends))

        // 4. Direct call if unfriended (partner not in friendIds) -> BLOCKED
        assertFalse(canShare(activeFriendDirectCall, myUid, emptySet()))

        // 5. Pending (ringing) or ended call between friends -> BLOCKED
        assertFalse(canShare(activeFriendDirectCall.copy(status = "pending"), myUid, friends))
        assertFalse(canShare(activeFriendDirectCall.copy(status = "ended"), myUid, friends))
        assertFalse(canShare(activeFriendDirectCall.copy(status = "rejected"), myUid, friends))

        // 6. Group / 3+ participant call even if everyone is a friend -> BLOCKED (strictly 2 friends)
        val threeWayCall = activeFriendDirectCall.copy(
            participantIds = listOf(myUid, friendUid, "u_friend2")
        )
        assertFalse(canShare(threeWayCall, myUid, setOf(friendUid, "u_friend2")))

        // 7. Null session or current user not in participants -> BLOCKED
        assertFalse(canShare(null, myUid, friends))
        assertFalse(canShare(activeFriendDirectCall, "u_other", setOf(myUid, friendUid)))
    }

    @Test
    fun youtubeRoomService_extractsValidLinksAndRejectsUnsafeInputs() {
        val yt = com.example.data.youtube.YouTubeRoomService

        // Valid YouTube link variants & raw 11-char ID
        assertEquals("dQw4w9WgXcQ", yt.extractVideoId("dQw4w9WgXcQ"))
        assertEquals("dQw4w9WgXcQ", yt.extractVideoId("https://www.youtube.com/watch?v=dQw4w9WgXcQ"))
        assertEquals("dQw4w9WgXcQ", yt.extractVideoId("https://youtu.be/dQw4w9WgXcQ?t=42"))
        assertEquals("dQw4w9WgXcQ", yt.extractVideoId("https://m.youtube.com/watch?v=dQw4w9WgXcQ&list=PL123"))
        assertEquals("dQw4w9WgXcQ", yt.extractVideoId("https://music.youtube.com/watch?v=dQw4w9WgXcQ"))
        assertEquals("dQw4w9WgXcQ", yt.extractVideoId("https://www.youtube.com/shorts/dQw4w9WgXcQ"))
        assertEquals("dQw4w9WgXcQ", yt.extractVideoId("https://www.youtube.com/live/dQw4w9WgXcQ?feature=share"))
        assertEquals("dQw4w9WgXcQ", yt.extractVideoId("https://www.youtube.com/embed/dQw4w9WgXcQ"))
        assertEquals("dQw4w9WgXcQ", yt.extractVideoId("youtu.be/dQw4w9WgXcQ"))

        // Reject non-YouTube hosts, SSRF / local IPs, XSS schemes, and malformed IDs
        assertNull(yt.extractVideoId("https://evil.com/watch?v=dQw4w9WgXcQ"))
        assertNull(yt.extractVideoId("https://127.0.0.1/watch?v=dQw4w9WgXcQ"))
        assertNull(yt.extractVideoId("javascript:alert(1)"))
        assertNull(yt.extractVideoId("https://youtube.com/watch?v=short"))
        assertNull(yt.extractVideoId("https://youtube.com/watch?v=too_long_video_id_123"))
        assertNull(yt.extractVideoId(""))
    }

    @Test
    fun youtubeRoomService_parsesSearchHtmlAndComputesSyncedPosition() {
        val yt = com.example.data.youtube.YouTubeRoomService

        val sampleHtml = """
            <script>var ytInitialData = {"contents":{"twoColumnSearchResultsRenderer":{"primaryContents":{"sectionListRenderer":{"contents":[{"itemSectionRenderer":{"contents":[
              {"videoRenderer":{"videoId":"jfKfPfyJRdk","title":{"runs":[{"text":"lofi hip hop radio - beats to relax/study to"}]},"longBylineText":{"runs":[{"text":"Lofi Girl"}]},"lengthText":{"simpleText":"LIVE"}}},
              {"videoRenderer":{"videoId":"jfKfPfyJRdk","title":{"runs":[{"text":"Duplicate Should Be Skipped"}]},"longBylineText":{"runs":[{"text":"Lofi Girl"}]}}},
              {"videoRenderer":{"videoId":"5qap5aO4i9A","title":{"runs":[{"text":"Acoustic Chill Sessions \u0026 Rain"}]},"ownerText":{"runs":[{"text":"Chill Vibes"}]},"lengthText":{"simpleText":"12:34"}}}
            ]}}]}}}}};</script>
        """.trimIndent()

        val parsed = yt.parseSearchResultsFromHtml(sampleHtml)
        assertEquals(2, parsed.size)
        assertEquals("jfKfPfyJRdk", parsed[0].videoId)
        assertEquals("lofi hip hop radio - beats to relax/study to", parsed[0].title)
        assertEquals("Lofi Girl", parsed[0].channelTitle)
        assertEquals("LIVE", parsed[0].durationText)
        assertEquals("https://i.ytimg.com/vi/jfKfPfyJRdk/hqdefault.jpg", parsed[0].thumbnailUrl)

        assertEquals("5qap5aO4i9A", parsed[1].videoId)
        assertEquals("Acoustic Chill Sessions & Rain", parsed[1].title)
        assertEquals("Chill Vibes", parsed[1].channelTitle)
        assertEquals("12:34", parsed[1].durationText)

        // Synchronized playback drift math & VoiceRoom helpers
        val now = 1_750_000_050_000L
        assertEquals(
            65L,
            yt.computeSyncedPositionSeconds(
                basePositionSeconds = 15L,
                updatedAtEpochMs = now - 50_000L,
                isPlaying = true,
                nowMs = now
            )
        )
        assertEquals(
            15L,
            yt.computeSyncedPositionSeconds(
                basePositionSeconds = 15L,
                updatedAtEpochMs = now - 50_000L,
                isPlaying = false,
                nowMs = now
            )
        )

        val disabledRoom = VoiceRoom(youtubeEnabled = false, youtubeVideoId = "dQw4w9WgXcQ")
        assertFalse(disabledRoom.hasActiveYouTubeVideo)

        val activeRoom = VoiceRoom(
            youtubeEnabled = true,
            youtubeVideoId = "dQw4w9WgXcQ",
            youtubePlaying = true,
            youtubePositionSeconds = 20L,
            youtubeUpdatedAtEpochMs = now - 10_000L
        )
        assertTrue(activeRoom.hasActiveYouTubeVideo)
        assertEquals(30L, activeRoom.computeCurrentYouTubePositionSeconds(now))

        val html = yt.buildEmbedHtml("dQw4w9WgXcQ", startSeconds = 30L, autoplay = true, muted = false, showControls = true)
        assertTrue(html.contains("dQw4w9WgXcQ"))
        assertTrue(html.contains("youtube.com/embed/dQw4w9WgXcQ"))
    }

    @Test
    fun jitsiBridge_enforcesJvbDirectSfuAndFastRecoveryDefaults() {
        // P2P must remain disabled so mobile CGNAT 1-to-1 calls and 2-person rooms never stall for 2-3 minutes
        assertFalse(com.example.data.jitsi.JitsiConferenceBridge.P2P_ENABLED)
        assertTrue(com.example.data.jitsi.JitsiConferenceBridge.CONNECT_WATCHDOG_TIMEOUT_MS <= 10_000L)
        assertTrue(com.example.data.jitsi.JitsiConferenceBridge.CONNECT_WILL_JOIN_GRACE_MS <= 12_000L)
        assertTrue(com.example.data.jitsi.JitsiConferenceBridge.MAX_AUTO_RETRIES >= 2)
    }

    @Test
    fun connectingToneMode_playsWhileAudioConnectingAndStopsOnceConnected() {
        val activeCall = CallSession(
            id = "c_live_1",
            callerId = "u_friend",
            calleeId = "u_me",
            callerAccepted = true,
            calleeAccepted = true,
            status = "active"
        )

        // 1-to-1 active call still connecting audio -> plays CONNECTING sound
        assertEquals(
            com.example.data.audio.CallToneMode.CONNECTING,
            com.example.data.audio.VoiceAudioEngine.resolveCallToneMode(
                isSearchingRandom = false,
                pendingCall = null,
                activeCall = activeCall,
                currentUserId = "u_me",
                callingSoundEnabled = true,
                receivingToneEnabled = true,
                isAudioConnecting = true
            )
        )

        // 1-to-1 active call once audio connects -> stops immediately
        assertEquals(
            com.example.data.audio.CallToneMode.NONE,
            com.example.data.audio.VoiceAudioEngine.resolveCallToneMode(
                isSearchingRandom = false,
                pendingCall = null,
                activeCall = activeCall,
                currentUserId = "u_me",
                callingSoundEnabled = true,
                receivingToneEnabled = true,
                isAudioConnecting = false
            )
        )

        // 1-to-1 active call connecting with call sounds muted -> silent
        assertEquals(
            com.example.data.audio.CallToneMode.NONE,
            com.example.data.audio.VoiceAudioEngine.resolveCallToneMode(
                isSearchingRandom = false,
                pendingCall = null,
                activeCall = activeCall,
                currentUserId = "u_me",
                callingSoundEnabled = false,
                receivingToneEnabled = true,
                isAudioConnecting = true
            )
        )

        // Live voice room while audio is connecting -> stays silent (no annoying connecting beep)
        assertEquals(
            com.example.data.audio.CallToneMode.NONE,
            com.example.data.audio.VoiceAudioEngine.resolveRoomConnectingToneMode(
                hasJoinedLiveCall = true,
                isAudioConnecting = true,
                soundsEnabled = true
            )
        )

        // Live voice room once connected or before joining -> NONE
        assertEquals(
            com.example.data.audio.CallToneMode.NONE,
            com.example.data.audio.VoiceAudioEngine.resolveRoomConnectingToneMode(
                hasJoinedLiveCall = true,
                isAudioConnecting = false,
                soundsEnabled = true
            )
        )
        assertEquals(
            com.example.data.audio.CallToneMode.NONE,
            com.example.data.audio.VoiceAudioEngine.resolveRoomConnectingToneMode(
                hasJoinedLiveCall = false,
                isAudioConnecting = true,
                soundsEnabled = true
            )
        )
    }

    @Test
    fun screenShareBlackFrameMonitor_detectsFlagSecureBlackoutWithoutFalsePositivesOnDarkMode() {
        val monitor = com.example.ui.components.ScreenShareBlackFrameMonitor

        // 1. Empty or solid black / near-black SurfaceFlinger FLAG_SECURE frame -> visibly black
        assertTrue(monitor.isFrameVisiblyBlack(intArrayOf()))
        val solidBlack = IntArray(256) { 0xFF000000.toInt() }
        assertTrue(monitor.isFrameVisiblyBlack(solidBlack))
        val nearBlack = IntArray(256) { 0xFF060606.toInt() }
        assertTrue(monitor.isFrameVisiblyBlack(nearBlack))

        // 2. Genuine dark-mode UI (90% dark background + 10% light text/icons) -> NOT black
        val darkModeUi = IntArray(256) { idx ->
            if (idx % 10 == 0) 0xFFE0E0E0.toInt() else 0xFF0F172A.toInt()
        }
        assertFalse(monitor.isFrameVisiblyBlack(darkModeUi))

        // 3. Normal bright webpage frame -> NOT black
        val brightPage = IntArray(256) { 0xFFF8FAFC.toInt() }
        assertFalse(monitor.isFrameVisiblyBlack(brightPage))

        // 4. Hysteresis transitions: 1 black sample does not flicker; 2 consecutive activates; 0 clears immediately
        assertFalse(monitor.evaluateBlackScreenTransition(consecutiveBlackSamples = 1, isCurrentlyProtected = false))
        assertTrue(monitor.evaluateBlackScreenTransition(consecutiveBlackSamples = 2, isCurrentlyProtected = false))
        assertTrue(monitor.evaluateBlackScreenTransition(consecutiveBlackSamples = 1, isCurrentlyProtected = true))
        assertFalse(monitor.evaluateBlackScreenTransition(consecutiveBlackSamples = 0, isCurrentlyProtected = true))
    }

    @Test
    fun privateBrowserUrlResolver_normalizesPublicUrlsAndBlocksUnsafeOrPrivateTargets() {
        val resolver = com.example.ui.components.PrivateBrowserUrlResolver

        // Public domains, explicit HTTPS URLs, and plain search queries
        assertEquals("https://wikipedia.org", resolver.resolveSafeUrl("wikipedia.org"))
        assertEquals("https://example.com/path?a=1", resolver.resolveSafeUrl("https://example.com/path?a=1"))
        assertEquals(
            "https://www.google.com/search?q=live+cricket+score",
            resolver.resolveSafeUrl("live cricket score")
        )
        assertNull(resolver.resolveSafeUrl("   "))

        // Dangerous schemes must be rejected in both direct entry and WebView navigation
        val unsafeSchemes = listOf(
            "javascript:alert(1)",
            "file:///etc/passwd",
            "content://media/external/images/1",
            "data:text/html,<script>alert(1)</script>",
            "intent://scan/#Intent;end",
            "blob:https://example.com/uuid",
            "about:blank",
            "chrome://settings"
        )
        unsafeSchemes.forEach { bad ->
            assertNull("Expected resolveSafeUrl to reject $bad", resolver.resolveSafeUrl(bad))
            assertFalse("Expected isAllowedNavigationUrl to reject $bad", resolver.isAllowedNavigationUrl(bad))
        }

        // Loopback, metadata, and RFC-1918 private hosts must be blocked (SSRF protection)
        val privateTargets = listOf(
            "http://localhost:8080",
            "http://127.0.0.1/admin",
            "http://169.254.169.254/latest/meta-data",
            "http://192.168.1.1/router",
            "http://10.0.0.5/internal",
            "http://172.16.0.10/db",
            "http://[::1]:3000"
        )
        privateTargets.forEach { target ->
            assertNull("Expected resolveSafeUrl to block private host $target", resolver.resolveSafeUrl(target))
            assertFalse("Expected isAllowedNavigationUrl to block private host $target", resolver.isAllowedNavigationUrl(target))
        }

        // Standard public HTTPS/HTTP navigation is allowed
        assertTrue(resolver.isAllowedNavigationUrl("https://m.youtube.com/watch?v=dQw4w9WgXcQ"))
        assertTrue(resolver.isAllowedNavigationUrl("https://www.google.com/search?q=weather"))
    }

    @Test
    fun conversationCoBrowse_enforcesExplicitPeerAcceptanceAndBlocksSelfAccept() {
        val base = com.example.data.model.Conversation(
            id = "u1_u2",
            participantIds = listOf("u1", "u2"),
            user1Name = "Falcon",
            user2Name = "Riya"
        )

        // 1. Default "off" state: nobody sees live TV or invites
        assertFalse(base.isCoBrowsePending())
        assertFalse(base.isCoBrowseAcceptedForBoth())
        assertFalse(base.isCoBrowseIncomingInviteFor("u1"))
        assertFalse(base.isCoBrowseIncomingInviteFor("u2"))
        assertFalse(base.isCoBrowseWaitingForPeerFrom("u1"))
        assertFalse(base.isCoBrowseHost("u1"))
        assertFalse(base.isCoBrowseViewer("u1"))
        assertFalse(base.isCoBrowseHost("u2"))
        assertFalse(base.isCoBrowseViewer("u2"))

        // 2. Pending invite initiated by u1 -> u1 waits, u2 gets incoming invite, live TV is NOT open yet
        val pending = base.copy(
            coBrowseStatus = "pending",
            coBrowseInitiatorId = "u1",
            coBrowseInitiatorName = "Falcon",
            coBrowseAcceptedBy = "",
            coBrowseUrl = "https://www.google.com/search?q=lofi+beats"
        )
        assertTrue(pending.isCoBrowsePending())
        assertFalse(pending.isCoBrowseAcceptedForBoth())
        assertTrue(pending.isCoBrowseWaitingForPeerFrom("u1"))
        assertFalse(pending.isCoBrowseWaitingForPeerFrom("u2"))
        assertTrue(pending.isCoBrowseIncomingInviteFor("u2"))
        assertFalse(pending.isCoBrowseIncomingInviteFor("u1"))
        assertTrue(pending.isCoBrowseHost("u1"))
        assertFalse(pending.isCoBrowseHost("u2"))
        assertFalse(pending.isCoBrowseViewer("u2"))

        // 3. Forged self-accept (initiator == acceptor) MUST remain rejected
        val forgedSelfAccept = pending.copy(
            coBrowseStatus = "accepted",
            coBrowseAcceptedBy = "u1"
        )
        assertFalse(forgedSelfAccept.isCoBrowseAcceptedForBoth())
        assertFalse(forgedSelfAccept.isCoBrowseHost("u1"))
        assertFalse(forgedSelfAccept.isCoBrowseViewer("u2"))

        // 4. Genuine peer acceptance (u2 accepts u1's invite) -> u1 is Host, u2 is strictly Viewer
        val accepted = pending.copy(
            coBrowseStatus = "accepted",
            coBrowseAcceptedBy = "u2"
        )
        assertTrue(accepted.isCoBrowseAcceptedForBoth())
        assertFalse(accepted.isCoBrowsePending())
        assertFalse(accepted.isCoBrowseIncomingInviteFor("u1"))
        assertFalse(accepted.isCoBrowseIncomingInviteFor("u2"))
        assertFalse(accepted.isCoBrowseWaitingForPeerFrom("u1"))
        assertTrue(accepted.isCoBrowseHost("u1"))
        assertFalse(accepted.isCoBrowseViewer("u1"))
        assertFalse(accepted.isCoBrowseHost("u2"))
        assertTrue(accepted.isCoBrowseViewer("u2"))
        assertFalse(accepted.isCoBrowseHost("stranger"))
        assertFalse(accepted.isCoBrowseViewer("stranger"))

        // 5. Vice versa (u2 starts TV, u1 accepts) -> u2 is Host, u1 is strictly Viewer
        val reverseAccepted = base.copy(
            coBrowseStatus = "accepted",
            coBrowseInitiatorId = "u2",
            coBrowseInitiatorName = "Riya",
            coBrowseAcceptedBy = "u1",
            coBrowseUrl = "https://m.youtube.com/watch?v=dQw4w9WgXcQ"
        )
        assertTrue(reverseAccepted.isCoBrowseAcceptedForBoth())
        assertTrue(reverseAccepted.isCoBrowseHost("u2"))
        assertFalse(reverseAccepted.isCoBrowseViewer("u2"))
        assertFalse(reverseAccepted.isCoBrowseHost("u1"))
        assertTrue(reverseAccepted.isCoBrowseViewer("u1"))
    }

    @Test
    fun sharedTvBrowserSyncHelper_filtersNoiseAndFormatsSearchPreviews() {
        val helper = com.example.ui.components.SharedTvBrowserSyncHelper

        // Valid new public URLs sync when outside suppression window
        assertTrue(
            helper.shouldSyncVisitedUrl(
                candidateUrl = "https://m.youtube.com/watch?v=abc123",
                lastSyncedUrl = "https://www.google.com/",
                nowMs = 5000L,
                suppressSyncUntilMs = 4000L
            )
        )

        // Suppressed during remote-apply window (prevents ping-pong loops)
        assertFalse(
            helper.shouldSyncVisitedUrl(
                candidateUrl = "https://m.youtube.com/watch?v=abc123",
                lastSyncedUrl = "https://www.google.com/",
                nowMs = 3500L,
                suppressSyncUntilMs = 4000L
            )
        )

        // Identical URL does not re-sync
        assertFalse(
            helper.shouldSyncVisitedUrl(
                candidateUrl = "https://www.google.com/",
                lastSyncedUrl = "https://www.google.com/",
                nowMs = 5000L,
                suppressSyncUntilMs = 0L
            )
        )

        // Unsafe schemes, local/private hosts, and ad/consent redirects are filtered out
        assertFalse(helper.shouldSyncVisitedUrl("javascript:alert(1)", "", 5000L, 0L))
        assertFalse(helper.shouldSyncVisitedUrl("http://127.0.0.1:8080/admin", "", 5000L, 0L))
        assertFalse(helper.shouldSyncVisitedUrl("https://consent.google.com/m?continue=x", "", 5000L, 0L))
        assertFalse(helper.shouldSyncVisitedUrl("https://googleads.g.doubleclick.net/pagead", "", 5000L, 0L))

        // Friendly preview formatting
        assertEquals(
            "Google Search: \"cricket highlights\"",
            helper.formatFriendlyUrlPreview("https://www.google.com/search?q=cricket+highlights&hl=en")
        )
        assertEquals(
            "youtube.com/watch",
            helper.formatFriendlyUrlPreview("https://m.youtube.com/watch?v=xyz")
        )
    }

    @Test
    fun instantCallAudio_fastUnmuteCadenceAndPeerSignalContract() {
        val delays = com.example.data.jitsi.JitsiConferenceBridge.FAST_UNMUTE_VERIFY_DELAYS_MS
        assertTrue("Expected fast unmute verification delays", delays.size >= 4)
        assertTrue("First unmute verification must be <= 100ms for instant voice cut-through", delays.first() <= 100L)
        assertEquals(delays.sorted(), delays)
        assertFalse("P2P must remain disabled so 1-to-1 calls never stall under CGNAT", com.example.data.jitsi.JitsiConferenceBridge.P2P_ENABLED)

        val signal = com.example.data.jitsi.PeerCallAcceptedSignal(
            sessionId = "call_123",
            senderUid = "callee_u2",
            roomName = "vdaa-call-12345678",
            receivedAtMs = 123456789L
        )
        assertEquals("call_123", signal.sessionId)
        assertEquals("callee_u2", signal.senderUid)
        assertEquals("vdaa-call-12345678", signal.roomName)
    }

    @Test
    fun youtubeSafetyFilter_allowsNormalSongsAndBlocksSexualVulnerableHateAndAbuse() {
        val filter = com.example.data.moderation.YouTubeContentSafetyFilter

        // Legitimate Bollywood, Punjabi, English, and classic titles must be allowed (no false positives)
        val safeQueries = listOf(
            "Arijit Singh Kesariya",
            "Satinder Sartaaj Guzarish",
            "Diljit Dosanjh Latest Punjabi Songs",
            "Kill Dil Title Track",
            "I Hate Luv Storys",
            "Red Hot Chili Peppers Californication",
            "Classic Lofi Beats to Study",
            "Hanuman Chalisa"
        )
        for (q in safeQueries) {
            val verdict = filter.checkQuery(q)
            assertTrue("Expected query '$q' to be allowed, got: ${verdict.reason}", verdict.isAllowed)
        }

        // Sexual / adult / NSFW / 18+ queries must be strictly blocked
        val sexualBlocked = listOf(
            "hot sexy video 18+",
            "porn hub music",
            "xxx desi romance",
            "bhabhi hot romance uncut",
            "p.o.r.n video",
            "nude dance clip"
        )
        for (q in sexualBlocked) {
            assertFalse("Expected sexual query '$q' to be blocked", filter.checkQuery(q).isAllowed)
        }

        // Vulnerable / self-harm / exploitation / extreme violence must be strictly blocked
        val vulnerableBlocked = listOf(
            "how to commit suicide",
            "self harm tutorial",
            "gore beheading video",
            "child exploitation clip"
        )
        for (q in vulnerableBlocked) {
            assertFalse("Expected vulnerable/harm query '$q' to be blocked", filter.checkQuery(q).isAllowed)
        }

        // Hate speech / slurs & English + Hindi/Hinglish abusive language must be strictly blocked
        val hateAndAbuseBlocked = listOf(
            "white supremacy anthem",
            "fuck you song remix",
            "madarchod gaali rap",
            "bhenchod comedy clip",
            "गाली गाना भोसड़ीके"
        )
        for (q in hateAndAbuseBlocked) {
            assertFalse("Expected hate/abuse query '$q' to be blocked", filter.checkQuery(q).isAllowed)
        }
    }

    @Test
    fun youtubeRoomService_parsesModernRenderersFiltersUnsafeResultsAndLocksFullscreenEmbed() {
        val yt = com.example.data.youtube.YouTubeRoomService

        // Mixed payload containing:
        // 1) modern lockupViewModel (2025 YouTube format)
        // 2) videoWithContextRenderer with multi-run title
        // 3) unsafe 18+ NSFW result that MUST be dropped automatically
        val modernPayload = """
            <script>var ytInitialData = {
              "items": [
                {"lockupViewModel":{"contentId":"BddP6PYo2gs","metadata":{"lockupMetadataViewModel":{"title":{"content":"Kesariya - Brahmāstra | Arijit Singh"},"metadata":{"contentMetadataViewModel":{"metadataRows":[{"metadataParts":[{"text":{"content":"Sony Music India"}}]}]}}}}}},
                {"videoWithContextRenderer":{"videoId":"kJQP7kiw5Fk","headline":{"runs":[{"text":"Guzarish "},{"text":"- Satinder Sartaaj"}]},"shortBylineText":{"runs":[{"text":"T-Series"}]},"lengthText":{"simpleText":"5:14"}}},
                {"videoRenderer":{"videoId":"dQw4w9WgXcQ","title":{"runs":[{"text":"18+ Hot Sexy Uncut NSFW Video"}]},"ownerText":{"runs":[{"text":"Bad Channel"}]}}}
              ]
            };</script>
        """.trimIndent()

        val parsed = yt.parseSearchResultsFromHtml(modernPayload)
        assertEquals(2, parsed.size)
        val byId = parsed.associateBy { it.videoId }
        assertTrue(byId.containsKey("BddP6PYo2gs"))
        assertTrue(byId["BddP6PYo2gs"]!!.title.contains("Kesariya"))
        assertEquals("Sony Music India", byId["BddP6PYo2gs"]!!.channelTitle)

        assertTrue(byId.containsKey("kJQP7kiw5Fk"))
        assertEquals("Guzarish - Satinder Sartaaj", byId["kJQP7kiw5Fk"]!!.title)
        assertEquals("T-Series", byId["kJQP7kiw5Fk"]!!.channelTitle)
        assertEquals("5:14", byId["kJQP7kiw5Fk"]!!.durationText)
        assertFalse("Unsafe 18+ video must be filtered out", byId.containsKey("dQw4w9WgXcQ"))

        // Fullscreen embed lock: must render a direct 100%x100% /embed/ iframe with app package origin
        // (prevents YouTube Error 152-4), strict-origin-when-cross-origin, controls=0, disablekb=1, fs=0.
        val html = yt.buildEmbedHtml("BddP6PYo2gs", startSeconds = 0L, autoplay = true, muted = false, showControls = true)
        assertTrue(html.contains("https://www.youtube.com/embed/BddP6PYo2gs"))
        assertTrue(html.contains("strict-origin-when-cross-origin"))
        assertTrue(html.contains("com.aistudio.vdaatalk.rxoqhr"))
        assertFalse(html.contains("origin=https%3A%2F%2Fwww.youtube.com"))
        assertTrue(html.contains("controls=0"))
        assertTrue(html.contains("disablekb=1"))
        assertTrue(html.contains("fs=0"))
        assertTrue(html.contains("window.voktalkSeekTo"))
        assertTrue(html.contains("onPlayerProgress"))
        assertFalse(html.contains("pointer-events: none"))

        // Embeddability pre-check parser must distinguish playable vs owner-restricted uploads
        val okPayload = """{"playabilityStatus":{"status":"OK","playableInEmbed":true}}"""
        val restrictedPayload = """{"playabilityStatus":{"status":"UNPLAYABLE","playableInEmbed":false,"reason":"Playback on other websites has been disabled by the video owner"}}"""
        val embedFlagFalsePayload = """{"playabilityStatus":{"status":"OK","playableInEmbed":false}}"""
        val ageRestrictedPayload = """{"playabilityStatus":{"status":"LOGIN_REQUIRED","reason":"Sign in to confirm your age"}}"""
        val botChallengePayload = """{"playabilityStatus":{"status":"LOGIN_REQUIRED","reason":"Sign in to confirm you're not a bot"}}"""
        assertEquals(true, yt.parsePlayableInEmbedStatus(okPayload))
        assertEquals(false, yt.parsePlayableInEmbedStatus(restrictedPayload))
        assertEquals(false, yt.parsePlayableInEmbedStatus(embedFlagFalsePayload))
        assertEquals(false, yt.parsePlayableInEmbedStatus(ageRestrictedPayload))
        assertEquals(null, yt.parsePlayableInEmbedStatus(botChallengePayload))
        assertEquals(null, yt.parsePlayableInEmbedStatus(""))
    }

    @Test
    fun roomYouTubePermissions_requireOwnerOrAdminSeatedOnSeatOneOrSafetyAdmin() {
        val room = VoiceRoom(
            id = "room_yt_perm",
            ownerId = "u_owner",
            adminUids = listOf("u_admin"),
            tempAdmins = mapOf("u_temp_admin" to (System.currentTimeMillis() + 600_000L)),
            youtubeEnabled = true
        )

        // Owner seated on Seat #1 -> allowed
        assertTrue(com.example.data.repository.RoomRepository.canUserControlYouTubePlayback(room, "u_owner", isSeatedOnSeatOne = true, isSafetyAdmin = false))
        // Owner NOT seated on Seat #1 -> denied
        assertFalse(com.example.data.repository.RoomRepository.canUserControlYouTubePlayback(room, "u_owner", isSeatedOnSeatOne = false, isSafetyAdmin = false))
        // Permanent Room Admin seated on Seat #1 -> allowed
        assertTrue(com.example.data.repository.RoomRepository.canUserControlYouTubePlayback(room, "u_admin", isSeatedOnSeatOne = true, isSafetyAdmin = false))
        // Permanent Room Admin NOT seated on Seat #1 -> denied
        assertFalse(com.example.data.repository.RoomRepository.canUserControlYouTubePlayback(room, "u_admin", isSeatedOnSeatOne = false, isSafetyAdmin = false))
        // Active Temp Room Admin seated on Seat #1 -> allowed
        assertTrue(com.example.data.repository.RoomRepository.canUserControlYouTubePlayback(room, "u_temp_admin", isSeatedOnSeatOne = true, isSafetyAdmin = false))
        // Regular Member EVEN on Seat #1 -> denied
        assertFalse(com.example.data.repository.RoomRepository.canUserControlYouTubePlayback(room, "u_member", isSeatedOnSeatOne = true, isSafetyAdmin = false))
        // YouTube disabled in room settings -> Owner on Seat #1 denied
        val disabledRoom = room.copy(youtubeEnabled = false)
        assertFalse(com.example.data.repository.RoomRepository.canUserControlYouTubePlayback(disabledRoom, "u_owner", isSeatedOnSeatOne = true, isSafetyAdmin = false))
        // Even BIG BOSS Safety Admin MUST sit on Seat #1 to play/search/pause songs
        assertFalse(com.example.data.repository.RoomRepository.canUserControlYouTubePlayback(room, "u_bigboss", isSeatedOnSeatOne = false, isSafetyAdmin = true))
        assertTrue(com.example.data.repository.RoomRepository.canUserControlYouTubePlayback(room, "u_bigboss", isSeatedOnSeatOne = true, isSafetyAdmin = true))
    }

    @Test
    fun webrtcFieldTrialsAndPreferences_enableNoiseCancellationAndFarFieldBoostByDefault() {
        val defaults = com.example.data.audio.CallAudioPreferences()
        assertTrue(defaults.noiseCancellationEnabled)
        assertTrue(defaults.farFieldVoiceBoostEnabled)

        val enabledTrials = com.example.data.audio.VdaaWebRtcAudioManager.buildFieldTrials(
            noiseCancellationEnabled = true,
            farFieldVoiceBoostEnabled = true
        )
        assertTrue(enabledTrials.contains("WebRTC-Audio-GainController2/Enabled"))
        assertTrue(enabledTrials.contains("max_gain_db:38"))
        assertTrue(enabledTrials.contains("WebRTC-Audio-OpusSetSignalVoiceWithDtx/Enabled/"))

        val disabledBoostTrials = com.example.data.audio.VdaaWebRtcAudioManager.buildFieldTrials(
            noiseCancellationEnabled = true,
            farFieldVoiceBoostEnabled = false
        )
        assertTrue(disabledBoostTrials.contains("WebRTC-Audio-GainController2/Disabled/"))
        assertFalse(disabledBoostTrials.contains("max_gain_db:38"))
    }

    @Test
    fun continuousVad_farFieldBoostDetectsSoftDistantSpeechWhileRejectingSteadyFanNoise() {
        // 1. Quiet/moderate room (~110 RMS): standard VAD stays silent for 225 RMS far-field speech
        // because minOnsetFloor is 260, while farFieldBoost detects it cleanly.
        val quietFarFieldVad = com.example.data.audio.VoiceAudioEngine.ContinuousVoiceActivityDetector(
            farFieldBoost = true
        )
        val quietStandardVad = com.example.data.audio.VoiceAudioEngine.ContinuousVoiceActivityDetector(
            farFieldBoost = false
        )
        var t = 10_000L
        repeat(40) {
            val ff = quietFarFieldVad.processFrame(rms = 110.0, peakAbs = 240, nowMs = t)
            quietStandardVad.processFrame(rms = 110.0, peakAbs = 240, nowMs = t)
            assertFalse(
                "Ambient hum must stay silent at t=$t (lvl=$ff)",
                com.example.data.audio.VoiceAudioEngine.isVoiceActive(ff)
            )
            t += 20L
        }

        repeat(2) {
            quietFarFieldVad.processFrame(rms = 225.0, peakAbs = 680, nowMs = t)
            quietStandardVad.processFrame(rms = 225.0, peakAbs = 680, nowMs = t)
            t += 20L
        }
        val farFieldLvl = quietFarFieldVad.processFrame(rms = 225.0, peakAbs = 680, nowMs = t)
        val standardLvl = quietStandardVad.processFrame(rms = 225.0, peakAbs = 680, nowMs = t)
        assertTrue(
            "Far-field boost must detect soft distant speech (lvl=$farFieldLvl)",
            com.example.data.audio.VoiceAudioEngine.isVoiceActive(farFieldLvl)
        )
        assertFalse(
            "Standard VAD rejects sub-260 RMS speech without far-field boost",
            com.example.data.audio.VoiceAudioEngine.isVoiceActive(standardLvl)
        )

        // 2. Steady background fan (~260 RMS) stays suppressed, and modulated speech (~520 RMS) triggers cleanly
        val fanVad = com.example.data.audio.VoiceAudioEngine.ContinuousVoiceActivityDetector(
            farFieldBoost = true
        )
        var t2 = 20_000L
        repeat(80) {
            val lvl = fanVad.processFrame(rms = 260.0, peakAbs = 540, nowMs = t2)
            assertFalse(
                "Steady fan noise should stay silent with farFieldBoost=true at t=$t2 (lvl=$lvl)",
                com.example.data.audio.VoiceAudioEngine.isVoiceActive(lvl)
            )
            t2 += 20L
        }
        repeat(2) {
            fanVad.processFrame(rms = 520.0, peakAbs = 1520, nowMs = t2)
            t2 += 20L
        }
        val speechOverFan = fanVad.processFrame(rms = 520.0, peakAbs = 1520, nowMs = t2)
        assertTrue(
            "Distant speech over steady fan noise should activate (lvl=$speechOverFan)",
            com.example.data.audio.VoiceAudioEngine.isVoiceActive(speechOverFan)
        )
    }
}

