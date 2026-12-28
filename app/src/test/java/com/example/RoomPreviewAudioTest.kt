package com.example

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.data.audio.VdaaWebRtcAudioManager
import com.example.data.jitsi.AudioConnectTiming
import com.example.data.jitsi.JitsiConferenceBridge
import com.example.data.jitsi.JitsiRoomPreconnector
import com.example.data.jitsi.JitsiServerConfig
import com.example.data.jitsi.JitsiSessionPhase
import com.example.data.model.VoiceRoom
import com.example.ui.components.PREVIEW_AUDIO_SLOW_AFTER_MS
import com.example.ui.components.PreviewAudioStage
import com.example.ui.components.RoomLobbyComponent
import com.example.ui.components.previewAudioProgress
import com.example.ui.components.resolvePreviewAudioStage
import com.example.ui.theme.VdaaTalkTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class RoomPreviewAudioTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val room = VoiceRoom(id = "r1", roomCode = "VD100200", title = "Late night songs", ownerId = "host", status = "active")

    @Test
    fun audioAccess_followsTheSameRulesAsJoiningTheRoom() {
        assertTrue(room.canUserConnectAudio("guest"))
        assertFalse(room.canUserConnectAudio(""))
        assertFalse(room.copy(status = "closed").canUserConnectAudio("host"))
        assertFalse(room.copy(bannedUids = listOf("guest")).canUserConnectAudio("guest"))

        val membersOnly = room.copy(roomLockMode = VoiceRoom.LOCK_MODE_ADMINS_MEMBERS, approvedMemberUids = listOf("friend"))
        assertFalse(membersOnly.canUserConnectAudio("guest"))
        assertTrue(membersOnly.canUserConnectAudio("friend"))
        assertTrue(membersOnly.canUserConnectAudio("host"))
        assertTrue(membersOnly.canUserConnectAudio("staff", isSafetyAdmin = true))

        val fullLock = room.copy(roomLockMode = VoiceRoom.LOCK_MODE_FULL, memberUids = listOf("inside"))
        assertFalse(fullLock.canUserConnectAudio("inside"))

        val packed = room.copy(memberUids = (1..50).map { "u$it" })
        assertFalse(packed.canUserConnectAudio("guest"))
        assertTrue(packed.canUserConnectAudio("u7"))
    }

    @Test
    fun lockedRoom_isNeverConnectedOnTap() {
        val bridge = JitsiConferenceBridge(ApplicationProvider.getApplicationContext())
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val preconnector = JitsiRoomPreconnector(scope, bridge, currentUserId = "guest", isSafetyAdmin = false)

        preconnector.prefetchAndConnectRoom(
            room.copy(roomLockMode = VoiceRoom.LOCK_MODE_ADMINS_MEMBERS),
            profile = null,
            config = JitsiServerConfig(),
            canConnectBridgeNow = true
        )
        assertEquals(JitsiSessionPhase.IDLE, bridge.state.value.phase)

        preconnector.dispose()
        bridge.dispose()
        scope.cancel()
    }

    @Test
    fun roomSound_isSilencedUntilTheUserEnters() {
        val bridge = JitsiConferenceBridge(ApplicationProvider.getApplicationContext())
        bridge.joinAudioConference(
            serverUrl = "https://voice.example.com",
            roomName = "vdaa-room-vd100200",
            displayName = "Guest",
            startMuted = true,
            silentPreconnect = true
        )
        assertTrue(VdaaWebRtcAudioManager.isPlayoutMuted())

        bridge.promoteSilentPreconnect("vdaa-room-vd100200", muted = true)
        assertFalse(VdaaWebRtcAudioManager.isPlayoutMuted())
        bridge.dispose()
    }

    @Test
    fun connectTiming_splitsTheWaitIntoStages() {
        val timing = AudioConnectTiming()
        assertNull(timing.finish(10))

        timing.start("room", 1_000)
        timing.start("room", 1_200) // a second tap keeps the first
        timing.markJoinSent("room", 1_400)
        timing.markHandshake(2_900)
        val report = timing.finish(4_000)!!
        assertEquals(400, report.prepareMs)
        assertEquals(1_500, report.serverMs)
        assertEquals(1_100, report.handshakeMs)
        assertEquals(3_000, report.totalMs)
        assertNull(timing.finish(5_000))
    }

    @Test
    fun previewStage_reflectsTheRealConnection() {
        val connecting = JitsiSessionPhase.CONNECTING
        assertEquals(PreviewAudioStage.LOCKED, resolvePreviewAudioStage(false, JitsiSessionPhase.CONNECTED, false))
        assertEquals(PreviewAudioStage.CONNECTING, resolvePreviewAudioStage(true, connecting, false))
        assertEquals(PreviewAudioStage.SLOW, resolvePreviewAudioStage(true, connecting, true))
        assertEquals(PreviewAudioStage.READY, resolvePreviewAudioStage(true, JitsiSessionPhase.CONNECTED, true))
        assertEquals(PreviewAudioStage.FAILED, resolvePreviewAudioStage(true, JitsiSessionPhase.ERROR, false))
        assertTrue(previewAudioProgress(connecting, false) < previewAudioProgress(connecting, true))
        assertEquals(1f, previewAudioProgress(JitsiSessionPhase.CONNECTED, true))
    }

    @Test
    fun preview_movesFromConnectingToReady_andOffersRetryWhenSlow() {
        var phase by mutableStateOf(JitsiSessionPhase.CONNECTING)
        var canEnter by mutableStateOf(true)
        var entered = 0
        var retried = 0
        var enteredWithoutAudio = 0
        composeTestRule.setContent {
            VdaaTalkTheme {
                RoomLobbyComponent(
                    room = room,
                    seats = emptyList(),
                    memberProfiles = emptyList(),
                    currentUserId = "guest",
                    activeParticipantsCount = 0,
                    joinMuted = false,
                    onToggleJoinMuted = {},
                    onJoinCall = { entered++ },
                    onBack = {},
                    canEnter = canEnter,
                    jitsiPhase = phase,
                    onRetryAudio = { retried++ },
                    onEnterWithoutAudio = { enteredWithoutAudio++ }
                )
            }
        }
        composeTestRule.onNodeWithText("Enter when ready").assertIsDisplayed()

        composeTestRule.mainClock.advanceTimeBy(PREVIEW_AUDIO_SLOW_AFTER_MS + 100)
        composeTestRule.onNodeWithText("Try again").performClick()
        assertEquals(1, retried)
        composeTestRule.onNodeWithText("Enter when ready").assertIsDisplayed()

        phase = JitsiSessionPhase.ERROR
        composeTestRule.onNodeWithTag("room_lobby_enter_without_audio").performClick()
        assertEquals(1, enteredWithoutAudio)

        phase = JitsiSessionPhase.CONNECTED
        composeTestRule.onNodeWithText("Audio is ready").assertExists()
        composeTestRule.onNodeWithText("Enter room").performClick()
        assertEquals(1, entered)

        canEnter = false
        composeTestRule.onNodeWithTag("room_lobby_join_button").assertIsNotEnabled()
    }
}
