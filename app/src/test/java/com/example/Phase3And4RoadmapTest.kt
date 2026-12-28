package com.example

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import com.example.data.jitsi.JitsiBridgeState
import com.example.data.jitsi.JitsiConferenceBridge
import com.example.data.jitsi.JitsiConfigStore
import com.example.data.jitsi.JitsiSessionPhase
import com.example.data.model.CallSession
import com.example.data.model.RoomHandRaise
import com.example.data.model.RoomMessage
import com.example.data.model.RoomSeat
import com.example.data.model.RoomYouTubeQueueItem
import com.example.data.notifications.RoomReminderScheduler
import com.example.data.notifications.ScheduledRoomReminder
import com.example.data.voice.CascadingVoiceFailoverController
import com.example.data.voice.VoiceFailoverConfig
import com.example.data.voice.VoiceProviderType
import com.example.ui.components.RoomAudioMixerDialog
import com.example.ui.components.VdaaEmptyStateCard
import com.example.ui.components.VdaaFeedSkeletonList
import com.example.ui.components.VdaaWindowLayout
import com.example.ui.components.classifyVdaaWindowLayout
import com.example.ui.screens.ActiveCallStageCard
import com.example.ui.screens.CallSoundSettingsDialog
import com.example.ui.screens.FriendRowCard
import com.example.ui.screens.PrivateCallStage
import com.example.ui.screens.PrivateFriendCallScreen
import com.example.ui.screens.SearchingRadarCard
import com.example.ui.screens.TenSpeakerStage
import com.example.ui.theme.VdaaTalkTheme
import com.example.ui.viewmodel.RandomCallViewModel
import com.example.ui.viewmodel.VoiceRoomViewModel
import com.google.firebase.Timestamp
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.util.Date

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class Phase3And4RoadmapTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun youtubeQueueSortingPrioritizesApprovedThenUpvotesThenOldestAndExcludesPlayed() {
        val items = listOf(
            RoomYouTubeQueueItem(
                id = "q_played",
                videoId = "11111111111",
                title = "Already Played",
                status = RoomYouTubeQueueItem.STATUS_PLAYED,
                upvoteUids = listOf("u1", "u2", "u3", "u4"),
                createdAtEpochMs = 100L
            ),
            RoomYouTubeQueueItem(
                id = "q_pending_low",
                videoId = "22222222222",
                title = "Pending Low",
                status = RoomYouTubeQueueItem.STATUS_PENDING,
                upvoteUids = listOf("u1"),
                createdAtEpochMs = 200L
            ),
            RoomYouTubeQueueItem(
                id = "q_pending_high_newer",
                videoId = "33333333333",
                title = "Pending High Newer",
                status = RoomYouTubeQueueItem.STATUS_PENDING,
                upvoteUids = listOf("u1", "u2", "u3"),
                createdAtEpochMs = 400L
            ),
            RoomYouTubeQueueItem(
                id = "q_pending_high_older",
                videoId = "44444444444",
                title = "Pending High Older",
                status = RoomYouTubeQueueItem.STATUS_PENDING,
                upvoteUids = listOf("u1", "u2", "u3"),
                createdAtEpochMs = 300L
            ),
            RoomYouTubeQueueItem(
                id = "q_approved_one",
                videoId = "55555555555",
                title = "Host Approved",
                status = RoomYouTubeQueueItem.STATUS_APPROVED,
                upvoteUids = listOf("u1"),
                createdAtEpochMs = 500L
            )
        )

        val sorted = RoomYouTubeQueueItem.sortQueue(items)
        assertEquals(
            listOf("q_approved_one", "q_pending_high_older", "q_pending_high_newer", "q_pending_low"),
            sorted.map { it.id }
        )
    }

    @Test
    fun handRaiseWaitlistSortsStrictFifo() {
        val raises = listOf(
            RoomHandRaise(userId = "u3", displayName = "Third", createdAtEpochMs = 3000L),
            RoomHandRaise(userId = "u1", displayName = "First", createdAtEpochMs = 1000L),
            RoomHandRaise(userId = "u2", displayName = "Second", createdAtEpochMs = 2000L)
        )
        val sorted = RoomHandRaise.sortWaitlist(raises)
        assertEquals(listOf("u1", "u2", "u3"), sorted.map { it.userId })
    }

    @Test
    fun autoWipeChatWindowHidesExpiredMessagesWhileKeepingRecentOnes() {
        val nowMs = 1_750_000_000_000L
        val sessionEntryMs = nowMs - 20 * 60_000L // Entered 20 min ago

        val msgOld = RoomMessage(
            id = "m_old",
            content = "7 minutes old",
            createdAt = Timestamp(Date(nowMs - 7 * 60_000L))
        )
        val msgRecent = RoomMessage(
            id = "m_recent",
            content = "2 minutes old",
            createdAt = Timestamp(Date(nowMs - 2 * 60_000L))
        )

        // Auto-wipe = 5 minutes: hides 7m-old message, keeps 2m-old message
        val filtered5m = VoiceRoomViewModel.filterSessionMessages(
            allMessages = listOf(msgOld, msgRecent),
            preExistingMessageIds = emptySet(),
            sessionActive = true,
            sessionEntryEpochMs = sessionEntryMs,
            autoWipeChatMinutes = 5L,
            nowMs = nowMs
        )
        assertEquals(listOf("m_recent"), filtered5m.map { it.id })

        // Auto-wipe = Off (0m): keeps both session messages
        val filteredOff = VoiceRoomViewModel.filterSessionMessages(
            allMessages = listOf(msgOld, msgRecent),
            preExistingMessageIds = emptySet(),
            sessionActive = true,
            sessionEntryEpochMs = sessionEntryMs,
            autoWipeChatMinutes = 0L,
            nowMs = nowMs
        )
        assertEquals(listOf("m_old", "m_recent"), filteredOff.map { it.id })
    }

    @Test
    fun cascadingVoiceFailoverHonorsDefaultChainKillSwitchesForceOverrideAndRoomLock() {
        val controller = CascadingVoiceFailoverController(connectTimeoutMs = 4_500L)

        // Without a voice router endpoint configured, falls directly to Jitsi
        val noRouterCfg = VoiceFailoverConfig(
            enableLiveKit = true,
            enableAgora = true,
            forceVoiceProvider = "",
            voiceTokenEndpoint = ""
        )
        assertEquals(
            VoiceProviderType.JITSI,
            controller.resolveTargetProvider(noRouterCfg, roomLockedProvider = null, roomEpoch = 0L)
        )

        // With voice router endpoint configured, defaults to LiveKit -> Agora -> Jitsi
        val fullCfg = VoiceFailoverConfig(
            enableLiveKit = true,
            enableAgora = true,
            forceVoiceProvider = "",
            voiceTokenEndpoint = "https://voktalk-token.up.railway.app/api/voice-token"
        )
        assertEquals(
            VoiceProviderType.LIVEKIT,
            controller.resolveTargetProvider(fullCfg, roomLockedProvider = null, roomEpoch = 0L)
        )

        // Reactive failover cascade: LIVEKIT -> AGORA -> JITSI
        val nextAfterLiveKit = controller.recordFailureAndAdvance(
            failedProvider = VoiceProviderType.LIVEKIT,
            config = fullCfg,
            reason = "HTTP 429 quota exceeded"
        )
        assertEquals(VoiceProviderType.AGORA, nextAfterLiveKit)

        val nextAfterAgora = controller.recordFailureAndAdvance(
            failedProvider = VoiceProviderType.AGORA,
            config = fullCfg,
            reason = "Agora connect timeout"
        )
        assertEquals(VoiceProviderType.JITSI, nextAfterAgora)

        // Reset session & test Remote Config kill-switch disabling LiveKit -> picks Agora
        controller.resetSession()
        val liveKitDisabledCfg = fullCfg.copy(enableLiveKit = false)
        assertEquals(
            VoiceProviderType.AGORA,
            controller.resolveTargetProvider(liveKitDisabledCfg, roomLockedProvider = null, roomEpoch = 0L)
        )

        // Room locked on AGORA at epoch 2 keeps peers synchronized on AGORA even when LiveKit is enabled
        assertEquals(
            VoiceProviderType.AGORA,
            controller.resolveTargetProvider(fullCfg, roomLockedProvider = VoiceProviderType.AGORA, roomEpoch = 2L)
        )

        // Emergency Remote Config force override wins immediately over room lock
        val forcedJitsiCfg = fullCfg.copy(forceVoiceProvider = "JITSI")
        assertEquals(
            VoiceProviderType.JITSI,
            controller.resolveTargetProvider(forcedJitsiCfg, roomLockedProvider = VoiceProviderType.LIVEKIT, roomEpoch = 5L)
        )
    }

    @Test
    fun roomReminderSerializationRoundTripPreservesFields() {
        val reminders = listOf(
            ScheduledRoomReminder(
                roomId = "room_midnight_01",
                roomTitle = "Late Night Acoustic",
                roomCode = "AC8821",
                triggerAtEpochMs = 1_900_000_000_000L
            ),
            ScheduledRoomReminder(
                roomId = "room_debate_02",
                roomTitle = "Chai vs Coffee Debate",
                roomCode = "CH4422",
                triggerAtEpochMs = 1_900_003_600_000L
            )
        )

        val encoded = RoomReminderScheduler.serializeReminders(reminders)
        val decoded = RoomReminderScheduler.parseReminders(encoded)
        assertEquals(reminders, decoded)
        assertTrue(RoomReminderScheduler.parseReminders("not-valid-json").isEmpty())
    }

    @Test
    fun youtubeQueueAutoNextSkipsCurrentlyPlayingTrackAndPicksTopQueued() {
        val queue = listOf(
            RoomYouTubeQueueItem(
                id = "q_current",
                videoId = "aaaaaaaaaaa",
                title = "Now Playing",
                status = RoomYouTubeQueueItem.STATUS_APPROVED,
                upvoteUids = listOf("u1", "u2"),
                createdAtEpochMs = 100L
            ),
            RoomYouTubeQueueItem(
                id = "q_next",
                videoId = "bbbbbbbbbbb",
                title = "Up Next Lo-Fi",
                status = RoomYouTubeQueueItem.STATUS_PENDING,
                upvoteUids = listOf("u1", "u2", "u3"),
                createdAtEpochMs = 200L
            ),
            RoomYouTubeQueueItem(
                id = "q_later",
                videoId = "ccccccccccc",
                title = "Later Track",
                status = RoomYouTubeQueueItem.STATUS_PENDING,
                upvoteUids = listOf("u1"),
                createdAtEpochMs = 300L
            )
        )

        val picked = VoiceRoomViewModel.selectNextYouTubeQueueItem(queue, currentVideoId = "aaaaaaaaaaa")
        assertEquals("q_next", picked?.id)
        assertEquals(null, VoiceRoomViewModel.selectNextYouTubeQueueItem(emptyList(), currentVideoId = "aaaaaaaaaaa"))
    }

    @Test
    fun roomReminderCountdownFormatsMinutesAndHoursCleanly() {
        val now = 1_800_000_000_000L
        assertEquals("Starting soon", RoomReminderScheduler.formatReminderCountdown(now + 20_000L, now))
        assertEquals("in 14m", RoomReminderScheduler.formatReminderCountdown(now + 14 * 60_000L, now))
        assertEquals("in 2h", RoomReminderScheduler.formatReminderCountdown(now + 120 * 60_000L, now))
        assertEquals("in 1h 25m", RoomReminderScheduler.formatReminderCountdown(now + 85 * 60_000L, now))
    }

    @Test
    fun jitsiConfigStoreCachesLatestResolvedConfigForInstantViewModelStartup() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val store = JitsiConfigStore(context)
        val resolved = store.configFlow.first()
        assertEquals(resolved, JitsiConfigStore.latestResolvedConfig)
        assertTrue(JitsiConfigStore.latestResolvedConfig.serverUrl.startsWith("https://"))
    }

    @Test
    fun jitsiConferenceBridgeWarmUpEngineIsSafeWhenNoViewAttached() {
        val context = RuntimeEnvironment.getApplication()
        val bridge = JitsiConferenceBridge(context)
        assertFalse(bridge.isEngineWarmedUp())
        assertFalse(bridge.warmUpEngine())
        assertFalse(bridge.isEngineWarmedUp())
        bridge.dispose()
    }

    @Test
    fun randomCallIsBlockedWhileStayingInRoomButDirectFriendCallAllowed() {
        assertTrue(RandomCallViewModel.isRandomCallBlockedByRoom(isInActiveRoom = true))
        assertTrue(RandomCallViewModel.isRandomCallBlockedByRoom(isInActiveRoom = true, callType = "random"))
        assertFalse(RandomCallViewModel.isRandomCallBlockedByRoom(isInActiveRoom = true, callType = "group"))
        assertFalse(RandomCallViewModel.isRandomCallBlockedByRoom(isInActiveRoom = false, callType = "random"))
        assertFalse(RandomCallViewModel.isRandomCallBlockedByRoom(isInActiveRoom = false, callType = "group"))
    }

    @Test
    fun adaptiveWindowLayoutBreakpointsClassifyCompactMediumExpanded() {
        assertEquals(VdaaWindowLayout.COMPACT, classifyVdaaWindowLayout(360.dp))
        assertEquals(VdaaWindowLayout.COMPACT, classifyVdaaWindowLayout(599.dp))
        assertFalse(classifyVdaaWindowLayout(360.dp).isMultiPane)

        assertEquals(VdaaWindowLayout.MEDIUM, classifyVdaaWindowLayout(600.dp))
        assertEquals(VdaaWindowLayout.MEDIUM, classifyVdaaWindowLayout(839.dp))
        assertTrue(classifyVdaaWindowLayout(720.dp).isMultiPane)

        assertEquals(VdaaWindowLayout.EXPANDED, classifyVdaaWindowLayout(840.dp))
        assertEquals(VdaaWindowLayout.EXPANDED, classifyVdaaWindowLayout(1200.dp))
        assertTrue(classifyVdaaWindowLayout(1040.dp).isMultiPane)
    }

    @Test
    fun tenSpeakerStageCollapseToggleHidesAndRestoresSpeakerSeats() {
        var collapsed by mutableStateOf(false)
        val seats = listOf(
            RoomSeat(seatNumber = 1L, occupantId = "host_1", occupantName = "Aarav", micPermission = "allowed")
        )
        composeTestRule.setContent {
            VdaaTalkTheme {
                TenSpeakerStage(
                    seats = seats,
                    currentUserId = "listener_1",
                    myMicLevel = 0f,
                    onSeatClick = {},
                    isCollapsed = collapsed,
                    onToggleCollapsed = { collapsed = !collapsed }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("speaker_seat_1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("speaker_seat_10").assertIsDisplayed()

        composeTestRule.onNodeWithTag("room_stage_collapse_btn").performClick()
        composeTestRule.waitForIdle()
        assertTrue(collapsed)
        composeTestRule.onNodeWithTag("speaker_seat_1").assertDoesNotExist()

        composeTestRule.onNodeWithTag("room_stage_collapse_btn").performClick()
        composeTestRule.waitForIdle()
        assertFalse(collapsed)
        composeTestRule.onNodeWithTag("speaker_seat_1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("speaker_seat_10").assertIsDisplayed()
    }

    @Test
    fun friendRowCardTwoRowStudioLayoutTriggersAllActionsCleanly() {
        var chatClicked = false
        var callClicked = false
        var safetyClicked = false
        var unfriendClicked = false

        composeTestRule.setContent {
            VdaaTalkTheme(darkTheme = false) {
                FriendRowCard(
                    otherId = "u2",
                    otherName = "Kavya",
                    isOnline = true,
                    presenceText = "Active now",
                    onInspectProfile = { safetyClicked = true },
                    onCall = { callClicked = true },
                    onMessage = { chatClicked = true },
                    onRequestUnfriend = { unfriendClicked = true }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("message_friend_u2").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("call_friend_u2").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("friend_more_u2").performClick()
        composeTestRule.onNodeWithTag("friend_profile_info_u2").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("friend_more_u2").performClick()
        composeTestRule.onNodeWithTag("unfriend_btn_u2").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        assertTrue(chatClicked)
        assertTrue(callClicked)
        assertTrue(safetyClicked)
        assertTrue(unfriendClicked)
    }

    @Test
    fun studioSkeletonEmptyStateAndSearchingRadarRenderAndRespond() {
        var actionTapped = false
        var cancelTapped = false

        composeTestRule.setContent {
            VdaaTalkTheme {
                androidx.compose.foundation.layout.Column(
                    modifier = Modifier.verticalScroll(rememberScrollState())
                ) {
                    VdaaFeedSkeletonList(count = 2, testTag = "test_skeleton")
                    VdaaEmptyStateCard(
                        icon = Icons.Rounded.Groups,
                        title = "Nothing here",
                        subtitle = "Try another filter",
                        actionLabel = "Retry",
                        onAction = { actionTapped = true },
                        actionTestTag = "test_empty_cta"
                    )
                    SearchingRadarCard(
                        language = "en",
                        onCancel = { cancelTapped = true }
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("test_skeleton").assertIsDisplayed()
        composeTestRule.onNodeWithTag("test_empty_cta").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("cancel_random_match_btn").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        assertTrue(actionTapped)
        assertTrue(cancelTapped)
    }

    @Test
    fun roomAudioMixerDialog_exposesNoiseCancellationAndFarFieldBoostSwitches() {
        var ncEnabled by mutableStateOf(true)
        var boostEnabled by mutableStateOf(true)

        composeTestRule.setContent {
            VdaaTalkTheme {
                RoomAudioMixerDialog(
                    speakerphoneOn = true,
                    audioOutputLabel = "Loudspeaker",
                    masterVolume = 0.85f,
                    seats = emptyList(),
                    myUserId = "u1",
                    participantVolumes = emptyMap(),
                    antiFanClarityEnabled = ncEnabled,
                    farFieldVoiceBoostEnabled = boostEnabled,
                    onToggleAntiFanClarity = { ncEnabled = it },
                    onToggleFarFieldVoiceBoost = { boostEnabled = it },
                    onSelectSpeakerphone = {},
                    onSetMasterVolume = {},
                    onSetUserVolume = { _, _, _ -> },
                    onDismiss = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("audio_mixer_dialog")
            .performScrollToNode(hasTestTag("anti_fan_clarity_switch"))
        composeTestRule.onNodeWithTag("anti_fan_clarity_switch").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("audio_mixer_dialog")
            .performScrollToNode(hasTestTag("far_field_voice_boost_switch"))
        composeTestRule.onNodeWithTag("far_field_voice_boost_switch").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        assertFalse(ncEnabled)
        assertFalse(boostEnabled)
    }

    @Test
    fun callSoundSettingsDialog_togglesNoiseCancellationAndVoiceBoost() {
        var dialogNc by mutableStateOf(true)
        var dialogBoost by mutableStateOf(true)

        composeTestRule.setContent {
            VdaaTalkTheme {
                CallSoundSettingsDialog(
                    callingSoundEnabled = true,
                    receivingToneEnabled = true,
                    noiseCancellationEnabled = dialogNc,
                    farFieldVoiceBoostEnabled = dialogBoost,
                    onToggleCallingSound = {},
                    onToggleReceivingTone = {},
                    onToggleNoiseCancellation = { dialogNc = it },
                    onToggleFarFieldVoiceBoost = { dialogBoost = it },
                    onDismiss = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("toggle_call_noise_cancellation_switch").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("toggle_call_voice_boost_switch").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        assertFalse(dialogNc)
        assertFalse(dialogBoost)
    }

    @Test
    fun activeCallStageCard_togglesNoiseCancellationAndVoiceBoost() {
        var cardNc by mutableStateOf(true)
        var cardBoost by mutableStateOf(true)
        val dummySession = CallSession(
            id = "call_1",
            callerId = "u1",
            callerName = "Aarav",
            calleeId = "u2",
            calleeName = "Meera",
            callType = "random",
            status = "active"
        )
        composeTestRule.setContent {
            VdaaTalkTheme {
                androidx.compose.foundation.layout.Column(
                    modifier = Modifier.verticalScroll(rememberScrollState())
                ) {
                    ActiveCallStageCard(
                        session = dummySession,
                        currentUserId = "u1",
                        timerSeconds = 25L,
                        isMicMuted = false,
                        micLevel = 0.3f,
                        speakerOn = false,
                        audioOutputLabel = "Earphones",
                        jitsiState = JitsiBridgeState(phase = JitsiSessionPhase.CONNECTED),
                        noiseCancellationEnabled = cardNc,
                        farFieldVoiceBoostEnabled = cardBoost,
                        onToggleNoiseCancellation = { cardNc = it },
                        onToggleFarFieldVoiceBoost = { cardBoost = it },
                        onToggleMic = {},
                        onToggleSpeaker = {},
                        onAddFriend = {},
                        onBlock = {},
                        onEndCall = {},
                        adsEnabled = false
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("call_noise_cancellation_toggle").performScrollTo().assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("call_voice_boost_toggle").performScrollTo().assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        assertFalse(cardNc)
        assertFalse(cardBoost)
    }

    @Test
    fun privateFriendCallScreen_togglesNoiseCancellationAndVoiceBoost() {
        var privateNc by mutableStateOf(true)
        var privateBoost by mutableStateOf(true)

        composeTestRule.setContent {
            VdaaTalkTheme {
                PrivateFriendCallScreen(
                    partnerId = "u2",
                    partnerName = "Riya",
                    stage = PrivateCallStage.CONNECTED,
                    activeSession = CallSession(
                        id = "direct_1",
                        callerId = "u1",
                        callerName = "Aarav",
                        calleeId = "u2",
                        calleeName = "Riya",
                        callType = "group",
                        status = "active"
                    ),
                    pendingSecondsLeft = 0,
                    callTimerSeconds = 42L,
                    isMicMuted = false,
                    micLevel = 0.25f,
                    speakerphoneOn = false,
                    audioOutputLabel = "Earphones",
                    masterVolume = 0.9f,
                    jitsiState = JitsiBridgeState(phase = JitsiSessionPhase.CONNECTED),
                    coinBalance = 100L,
                    isSafetyAdmin = false,
                    activeGiftEffect = null,
                    noiseCancellationEnabled = privateNc,
                    farFieldVoiceBoostEnabled = privateBoost,
                    onToggleNoiseCancellation = { privateNc = it },
                    onToggleFarFieldVoiceBoost = { privateBoost = it },
                    onToggleMic = {},
                    onSelectSpeaker = {},
                    onSetMasterVolume = {},
                    onAcceptIncoming = {},
                    onDeclineOrCancel = {},
                    onEndCall = {},
                    onReconnectAudio = {},
                    onSendGift = {},
                    onDismissGiftEffect = {},
                    adsEnabled = false
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("private_call_noise_cancellation_toggle").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("private_call_voice_boost_toggle").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        assertFalse(privateNc)
        assertFalse(privateBoost)
    }
}

