package com.example

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.dp
import androidx.localbroadcastmanager.content.LocalBroadcastManager
import androidx.test.core.app.ApplicationProvider
import com.example.data.audio.VoiceAudioEngine
import com.example.data.jitsi.JitsiBridgeState
import com.example.data.jitsi.JitsiConferenceBridge
import com.example.data.jitsi.JitsiConfigStore
import com.example.data.jitsi.JitsiDebugLogEntry
import com.example.data.jitsi.JitsiLogLevel
import com.example.data.jitsi.JitsiMeetViewListener
import com.example.data.jitsi.JitsiServerConfig
import com.example.data.jitsi.JitsiSessionPhase
import com.example.data.model.CallSession
import com.example.data.model.Conversation
import com.example.data.model.PlatformSettings
import com.example.data.model.PrivateMessage
import com.example.data.model.RoomMessage
import com.example.data.model.RoomSeat
import com.example.data.model.UserProfile
import com.example.data.model.VdaaCatalog
import com.example.data.model.VdaaNotification
import com.example.data.model.VoiceRoom
import com.example.ui.components.GiftOverlayComponent
import com.example.ui.components.JitsiEndpointDialog
import com.example.ui.components.NotificationsDialog
import com.example.ui.components.RoomLobbyComponent
import com.example.ui.screens.ActiveCallStageCard
import com.example.ui.screens.EditProfileDialog
import com.example.ui.screens.FriendRowCard
import com.example.ui.screens.GiftStoreDialog
import com.example.ui.screens.JitsiDebugLogsDialog
import com.example.ui.screens.PendingMatchCard
import com.example.ui.screens.PrivateChatThreadView
import com.example.ui.screens.RoomChatBubble
import com.example.ui.screens.RoomControlDock
import com.example.ui.screens.RoomHeaderBar
import com.example.ui.screens.RoomToolsRow
import com.example.ui.screens.RoomInfoDialog
import com.example.ui.screens.RoomSettingsDialog
import com.example.ui.screens.SearchingRadarCard
import com.example.ui.screens.SeatActionDialog
import com.example.ui.screens.StatSummaryPill
import com.example.ui.screens.TenSpeakerStage
import com.example.ui.theme.VdaaGold
import com.example.ui.theme.VdaaTalkTheme
import com.example.ui.theme.VdaaTeal
import com.example.ui.viewmodel.GiftEffectEvent
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.jitsi.meet.sdk.BroadcastEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Voktalk", appName)
    }

    @Test
    fun `jitsi config store normalizes and persists server url`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = JitsiConfigStore(context)
        val initial = store.configFlow.first()
        assertEquals(JitsiServerConfig.DEFAULT_COMMUNITY_URL, initial.serverUrl)

        store.saveConfig("meet.voktalk.com/", " token123 ", "token.voktalk.com/api/jitsi-token/")
        val updated = store.configFlow.first()
        assertEquals("https://meet.voktalk.com", updated.serverUrl)
        assertEquals("token123", updated.jwtToken)
        assertEquals("https://token.voktalk.com/api/jitsi-token", updated.tokenEndpointUrl)
    }

    @Test
    fun `jitsi token fetcher posts firebase bearer token and parses jwt`() {
        val server = com.sun.net.httpserver.HttpServer.create(java.net.InetSocketAddress("127.0.0.1", 0), 0)
        var capturedAuth = ""
        var capturedBody = ""
        server.createContext("/api/jitsi-token") { exchange ->
            capturedAuth = exchange.requestHeaders.getFirst("Authorization").orEmpty()
            capturedBody = exchange.requestBody.bufferedReader().readText()
            val resp = """{"token":"eyJhbGciOiJIUzI1NiJ9.mock.sig"}""".toByteArray()
            exchange.responseHeaders.add("Content-Type", "application/json")
            exchange.sendResponseHeaders(200, resp.size.toLong())
            exchange.responseBody.use { it.write(resp) }
        }
        server.start()
        try {
            val port = server.address.port
            val jwt = com.example.data.jitsi.JitsiTokenFetcher.requestJwtOverHttp(
                endpointUrl = "http://127.0.0.1:$port/api/jitsi-token",
                firebaseIdToken = "fb-id-token-xyz",
                roomName = "vdaa-room-vd123456",
                displayName = "Aria",
                role = "owner"
            )
            assertEquals("eyJhbGciOiJIUzI1NiJ9.mock.sig", jwt)
            assertEquals("Bearer fb-id-token-xyz", capturedAuth)
            assertTrue(capturedBody.contains("vdaa-room-vd123456"))
            assertTrue(capturedBody.contains("owner"))
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun `jitsi conference bridge handles full calling broadcast lifecycle`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val bridge = JitsiConferenceBridge(context)
        val lbm = LocalBroadcastManager.getInstance(context)

        assertEquals(JitsiSessionPhase.IDLE, bridge.state.value.phase)
        assertTrue(bridge.state.value.sdkAudioMuted)

        bridge.joinAudioConference(
            serverUrl = "https://meet.ffmuc.net",
            roomName = "vdaa-room-vd101",
            displayName = "Tester",
            startMuted = false
        )
        assertEquals(JitsiSessionPhase.CONNECTING, bridge.state.value.phase)
        assertFalse(bridge.state.value.sdkAudioMuted)

        lbm.sendBroadcastSync(Intent(BroadcastEvent.Type.CONFERENCE_JOINED.action))
        assertEquals(JitsiSessionPhase.CONNECTED, bridge.state.value.phase)

        lbm.sendBroadcastSync(Intent(BroadcastEvent.Type.PARTICIPANT_JOINED.action))
        assertEquals(2, bridge.state.value.participantCount)

        lbm.sendBroadcastSync(
            Intent(BroadcastEvent.Type.AUDIO_MUTED_CHANGED.action).putExtra("muted", true)
        )
        assertTrue(bridge.state.value.sdkAudioMuted)

        lbm.sendBroadcastSync(Intent(BroadcastEvent.Type.PARTICIPANT_LEFT.action))
        assertEquals(1, bridge.state.value.participantCount)

        lbm.sendBroadcastSync(Intent(BroadcastEvent.Type.CONFERENCE_TERMINATED.action))
        assertEquals(JitsiSessionPhase.TERMINATED, bridge.state.value.phase)

        bridge.leaveConference()
        assertEquals(JitsiSessionPhase.IDLE, bridge.state.value.phase)
        bridge.dispose()
    }

    @Test
    fun `private chat thread renders messages sends text and triggers direct call`() {
        val conversation = Conversation(
            id = "u1_u2",
            participantIds = listOf("u1", "u2"),
            user1Name = "Alice",
            user2Name = "Bob",
            lastMessage = "Hey"
        )
        var sentMessage = ""
        var callTriggered = false
        var blockTriggered = false
        var messages by mutableStateOf<List<PrivateMessage>>(emptyList())

        composeTestRule.setContent {
            VdaaTalkTheme {
                PrivateChatThreadView(
                    conversation = conversation,
                    currentUserId = "u1",
                    messages = messages,
                    onBack = {},
                    onStartCall = { callTriggered = true },
                    onBlock = { blockTriggered = true },
                    onSend = { sentMessage = it }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Start chatting with Bob").assertIsDisplayed()
        composeTestRule.onNodeWithTag("private_message_input").performTextInput("Hello Bob!")
        composeTestRule.onNodeWithTag("private_message_send_btn").performClick()
        composeTestRule.waitForIdle()
        assertEquals("Hello Bob!", sentMessage)

        messages = listOf(
            PrivateMessage(id = "m1", conversationId = "u1_u2", senderId = "u2", senderName = "Bob", content = "Hey Alice!"),
            PrivateMessage(
                id = "m2",
                conversationId = "u1_u2",
                senderId = "u1",
                senderName = "Alice",
                content = "Ready for a long voice call about our favorite acoustic songs?"
            )
        )
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("private_message_bubble_m1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("private_message_bubble_m2").assertIsDisplayed()
        composeTestRule.onNodeWithText("Hey Alice!").assertIsDisplayed()
        composeTestRule.onNodeWithText("Ready for a long voice call about our favorite acoustic songs?").assertIsDisplayed()

        composeTestRule.onNodeWithTag("private_chat_call_btn").performClick()
        composeTestRule.onNodeWithTag("private_chat_block_btn").performClick()
        assertTrue(callTriggered)
        assertTrue(blockTriggered)
    }

    @Test
    fun `voice room 10 seat stage and chat dock controls work and enforce admin lock`() {
        val seats = listOf(
            RoomSeat(seatNumber = 1L, occupantId = "u1", occupantName = "Host", micPermission = "allowed"),
            RoomSeat(seatNumber = 2L, occupantId = "u2", occupantName = "Guest", micPermission = "platform_muted"),
            RoomSeat(seatNumber = 3L, seatLocked = true)
        )
        var micToggled = false
        var speakerToggled = false
        var giftsOpened = false
        var sentChat = ""
        var draft by mutableStateOf("")

        composeTestRule.setContent {
            VdaaTalkTheme {
                androidx.compose.foundation.layout.Column {
                    TenSpeakerStage(
                        seats = seats,
                        currentUserId = "u1",
                        myMicLevel = 0.5f,
                        onSeatClick = {}
                    )
                    RoomToolsRow(
                        hasActiveGame = false,
                        musicEnabled = false,
                        musicQueueCount = 0,
                        waitlistCount = 0,
                        deafened = false,
                        speakerphoneOn = true,
                        masterVolume = 1f,
                        unreadInboxCount = 0,
                        onOpenGames = {},
                        onOpenMusic = {},
                        onOpenWaitlist = {},
                        onToggleDeafen = {},
                        onOpenAudioMixer = {},
                        onToggleSpeaker = { speakerToggled = true },
                        onOpenShare = {},
                        onOpenInbox = null,
                        onOpenClearChat = {}
                    )
                    RoomControlDock(
                        mySeat = seats.first(),
                        chatDraft = draft,
                        onChatDraftChange = { draft = it },
                        onSendChat = { sentChat = draft },
                        onToggleMic = { micToggled = true },
                        onOpenGifts = { giftsOpened = true }
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        (1..10).forEach { num ->
            composeTestRule.onNodeWithTag("speaker_seat_$num").assertIsDisplayed()
        }
        composeTestRule.onNodeWithTag("room_mic_toggle").performClick()
        composeTestRule.onNodeWithTag("room_more_btn").performClick()
        composeTestRule.onNodeWithTag("room_speaker_toggle").performClick()
        composeTestRule.onNodeWithTag("room_gift_button").performClick()
        composeTestRule.onNodeWithTag("room_chat_input").performTextInput("Great room!")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("room_send_chat").performClick()
        composeTestRule.waitForIdle()

        assertTrue(micToggled)
        assertTrue(speakerToggled)
        assertTrue(giftsOpened)
        assertEquals("Great room!", sentChat)
    }

    @Test
    fun `seat action dialog locks unmute when safety admin muted seat`() {
        val platformMutedSeat = RoomSeat(
            seatNumber = 2L,
            occupantId = "u2",
            occupantName = "GuestTwo",
            occupantLevel = 12L,
            micPermission = "platform_muted"
        )
        composeTestRule.setContent {
            VdaaTalkTheme {
                SeatActionDialog(
                    seat = platformMutedSeat,
                    currentUserId = "owner1",
                    isRoomOwner = true,
                    isOwnerOrRoomAdmin = true,
                    isTargetRoomAdmin = false,
                    isSafetyAdmin = false,
                    onDismiss = {},
                    onTakeSeat = {},
                    onLeaveSeat = {},
                    onToggleMyMic = {},
                    onModerateSeat = { _, _, _ -> },
                    onToggleRoomAdmin = {},
                    onRemoveFromRoom = {},
                    onAddFriend = {},
                    onOpenGift = {},
                    onBlockUser = {},
                    onReport = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Mic off by safety team").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Mic off by safety team").assertIsNotEnabled()
    }

    @Test
    fun `calling cards render searching pending direct call and active audio controls`() {
        val pendingDirectCall = CallSession(
            id = "c1",
            callType = "group",
            conferenceName = "vdaa-call-1234",
            participantIds = listOf("u1", "u2"),
            callerId = "u2",
            calleeId = "u1",
            callerName = "Riya",
            calleeName = "Me",
            callerAccepted = true,
            calleeAccepted = false,
            status = "pending"
        )
        var cancelled = false
        var accepted = false
        var ended = false

        composeTestRule.setContent {
            VdaaTalkTheme {
                androidx.compose.foundation.layout.Column(
                    modifier = androidx.compose.ui.Modifier.verticalScroll(
                        androidx.compose.foundation.rememberScrollState()
                    )
                ) {
                    SearchingRadarCard(language = "en", onCancel = { cancelled = true })
                    PendingMatchCard(
                        session = pendingDirectCall,
                        currentUserId = "u1",
                        onAccept = { accepted = true },
                        onReject = {}
                    )
                    ActiveCallStageCard(
                        session = pendingDirectCall.copy(status = "active"),
                        currentUserId = "u1",
                        timerSeconds = 65L,
                        isMicMuted = false,
                        micLevel = 0.6f,
                        speakerOn = true,
                        jitsiState = JitsiBridgeState(
                            phase = JitsiSessionPhase.CONNECTED,
                            serverUrl = "https://meet.ffmuc.net",
                            roomName = "vdaa-call-1234",
                            participantCount = 2,
                            statusDetail = "Voice audio live"
                        ),
                        onToggleMic = {},
                        onToggleSpeaker = {},
                        onAddFriend = {},
                        onBlock = {},
                        onEndCall = { ended = true }
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("cancel_random_match_btn").performScrollTo().performClick()
        composeTestRule.onNodeWithText("Friend call", substring = true).performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Accept").performScrollTo().performClick()
        composeTestRule.onNodeWithText("Connected · 01:05").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Voice audio live").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("end_random_call_button").performScrollTo().performClick()

        assertTrue(cancelled)
        assertTrue(accepted)
        assertTrue(ended)
    }

    @Test
    fun `incoming call banner renders direct call and handles answer and decline`() {
        val incomingDirect = CallSession(
            id = "c_direct",
            callType = "group",
            conferenceName = "vdaa-call-5555",
            participantIds = listOf("u2", "u1"),
            callerId = "u2",
            calleeId = "u1",
            callerName = "Aarav",
            calleeName = "Me",
            callerAccepted = true,
            calleeAccepted = false,
            status = "pending"
        )
        var answered = false
        var declined = false

        composeTestRule.setContent {
            VdaaTalkTheme {
                IncomingCallBanner(
                    session = incomingDirect,
                    currentUserId = "u1",
                    onAccept = { answered = true },
                    onDecline = { declined = true }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("incoming_call_banner").assertIsDisplayed()
        composeTestRule.onNodeWithText("Incoming call · 30s").assertIsDisplayed()
        composeTestRule.onNodeWithText("Aarav").assertIsDisplayed()
        composeTestRule.onNodeWithTag("incoming_call_accept_btn").performClick()
        composeTestRule.onNodeWithTag("incoming_call_decline_btn").performClick()

        assertTrue(answered)
        assertTrue(declined)
    }

    @Test
    fun `pending match card shows cancel call for caller and active card shows reconnect on jitsi error`() {
        val outgoingSession = CallSession(
            id = "c_out",
            callType = "group",
            conferenceName = "vdaa-call-7777",
            participantIds = listOf("u1", "u2"),
            callerId = "u1",
            calleeId = "u2",
            callerName = "Me",
            calleeName = "Meera",
            callerAccepted = true,
            calleeAccepted = false,
            status = "pending"
        )
        var cancelledOutgoing = false
        var reconnected = false

        composeTestRule.setContent {
            VdaaTalkTheme {
                androidx.compose.foundation.layout.Column(
                    modifier = androidx.compose.ui.Modifier.verticalScroll(
                        androidx.compose.foundation.rememberScrollState()
                    )
                ) {
                    PendingMatchCard(
                        session = outgoingSession,
                        currentUserId = "u1",
                        onAccept = {},
                        onReject = { cancelledOutgoing = true }
                    )
                    ActiveCallStageCard(
                        session = outgoingSession.copy(status = "active"),
                        currentUserId = "u1",
                        timerSeconds = 12L,
                        isMicMuted = true,
                        micLevel = 0f,
                        speakerOn = false,
                        jitsiState = JitsiBridgeState(
                            phase = JitsiSessionPhase.ERROR,
                            serverUrl = "https://meet.ffmuc.net",
                            roomName = "vdaa-call-7777",
                            statusDetail = "ICE connection interrupted"
                        ),
                        onToggleMic = {},
                        onToggleSpeaker = {},
                        onAddFriend = {},
                        onBlock = {},
                        onReconnectJitsi = { reconnected = true },
                        onEndCall = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Ringing Meera...").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Cancel call").performScrollTo().performClick()
        composeTestRule.onNodeWithText("ICE connection interrupted").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("reconnect_jitsi_call_btn").performScrollTo().performClick()

        assertTrue(cancelledOutgoing)
        assertTrue(reconnected)
    }

    @Test
    fun `room chat bubbles render level role badges gift and system alerts`() {
        val messages = listOf(
            RoomMessage(
                id = "m1",
                senderName = "HostOne",
                senderLevel = 35L,
                senderRole = "owner",
                messageType = "text",
                content = "Welcome everyone!"
            ),
            RoomMessage(
                id = "m2",
                senderName = "BigBoss",
                senderLevel = 80L,
                senderRole = "safety_admin",
                messageType = "text",
                content = "Keep the stage respectful."
            ),
            RoomMessage(
                id = "m3",
                senderName = "Fan",
                senderLevel = 12L,
                senderRole = "member",
                messageType = "gift",
                content = "Sent Neon Rose to HostOne"
            ),
            RoomMessage(
                id = "m4",
                messageType = "system",
                content = "Seat #1 is now open"
            )
        )

        composeTestRule.setContent {
            VdaaTalkTheme {
                androidx.compose.foundation.layout.Column {
                    messages.forEach { RoomChatBubble(message = it) }
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("L35").assertIsDisplayed()
        composeTestRule.onNodeWithText("Host").assertIsDisplayed()
        composeTestRule.onNodeWithText("HostOne").assertIsDisplayed()
        composeTestRule.onNodeWithText("Welcome everyone!").assertIsDisplayed()
        composeTestRule.onNodeWithText("BIG BOSS").assertIsDisplayed()
        composeTestRule.onNodeWithText("Keep the stage respectful.").assertIsDisplayed()
        composeTestRule.onNodeWithText("Fan: Sent Neon Rose to HostOne").assertIsDisplayed()
        composeTestRule.onNodeWithText("Seat #1 is now open").assertIsDisplayed()
    }

    @Test
    fun `jitsi endpoint dialog switches presets and saves config`() {
        var savedUrl = ""
        var savedJwt = ""
        var savedTokenUrl = ""

        composeTestRule.setContent {
            VdaaTalkTheme {
                JitsiEndpointDialog(
                    config = JitsiServerConfig(),
                    onDismiss = {},
                    onSave = { url, jwt, tokenUrl ->
                        savedUrl = url
                        savedJwt = jwt
                        savedTokenUrl = tokenUrl
                    }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Vdaa VPS").performClick()
        composeTestRule.onNodeWithText("Save").performClick()
        composeTestRule.waitForIdle()

        assertEquals(JitsiServerConfig.SELF_HOSTED_VPS_URL, savedUrl)
        assertEquals("", savedJwt)
        assertEquals("", savedTokenUrl)
    }

    @Test
    fun `voice audio engine manages communication audio routing and mic monitor state`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val engine = VoiceAudioEngine(context)

        assertTrue(engine.speakerphoneOn.value)
        engine.applyAudioRouting(speakerOn = true)
        assertEquals(AudioManager.MODE_IN_COMMUNICATION, audioManager.mode)

        val nextSpeaker = engine.toggleSpeakerphone()
        assertFalse(nextSpeaker)
        assertFalse(engine.speakerphoneOn.value)

        engine.startMicMonitor(this, hasPermission = false)
        assertEquals(0f, engine.micLevel.value)

        engine.stopMicMonitor()
        engine.resetAudioRouting()
        assertEquals(AudioManager.MODE_NORMAL, audioManager.mode)
    }

    @Test
    fun `room info dialog renders participants copies code opens settings and saves room settings`() {
        val room = VoiceRoom(
            id = "r1",
            ownerId = "owner_1",
            ownerUsername = "HostOne",
            title = "Indie Lounge",
            description = "Late night jams",
            roomCode = "VD778899",
            visibility = "public",
            memberCount = 3L,
            speakerCount = 1L,
            memberUids = listOf("owner_1", "listener_2", "visitor_3"),
            approvedMemberUids = listOf("owner_1", "listener_2")
        )
        val profiles = listOf(
            UserProfile(userId = "owner_1", username = "HostOne", displayName = "HostOne", level = 35L),
            UserProfile(userId = "listener_2", username = "ListenerTwo", displayName = "ListenerTwo", level = 8L),
            UserProfile(userId = "visitor_3", username = "TransientVisitor", displayName = "TransientVisitor", level = 3L)
        )
        var copiedCode = ""
        var settingsOpened = false
        var friendRequestedId = ""
        var savedTitle = ""
        var savedVisibility = ""
        var showSettings by mutableStateOf(false)

        composeTestRule.setContent {
            VdaaTalkTheme {
                if (!showSettings) {
                    RoomInfoDialog(
                        room = room,
                        jitsiState = JitsiBridgeState(phase = JitsiSessionPhase.CONNECTED),
                        seats = listOf(RoomSeat(seatNumber = 1L, occupantId = "owner_1", occupantName = "HostOne")),
                        memberProfiles = profiles,
                        currentUserId = "owner_1",
                        isRoomOwner = true,
                        isOwnerOrRoomAdmin = true,
                        onCopyRoomCode = { copiedCode = it },
                        onOpenSettings = {
                            settingsOpened = true
                            showSettings = true
                        },
                        onAddFriend = { uid, _ -> friendRequestedId = uid },
                        onDismiss = {}
                    )
                } else {
                    RoomSettingsDialog(
                        room = room,
                        onDismiss = { showSettings = false },
                        onSave = { title, _, visibility ->
                            savedTitle = title
                            savedVisibility = visibility
                        }
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("room_info_fullscreen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("room_participant_visitor_3").assertDoesNotExist()
        composeTestRule.onNodeWithTag("copy_room_code_btn").performClick()
        composeTestRule.waitForIdle()
        assertEquals("VD778899", copiedCode)

        composeTestRule.onNodeWithTag("room_participant_listener_2").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("participant_add_friend_listener_2").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals("listener_2", friendRequestedId)

        composeTestRule.onNodeWithTag("room_settings_btn").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertTrue(settingsOpened)

        composeTestRule.onNodeWithTag("edit_room_visibility_private").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("edit_room_title_input").performTextReplacement("Indie Lounge 2")
        composeTestRule.onNodeWithTag("save_room_settings_btn").performClick()
        composeTestRule.waitForIdle()
        assertEquals("Indie Lounge 2", savedTitle)
        assertEquals("private", savedVisibility)
    }

    @Test
    fun `friend row card triggers call message and unfriend actions`() {
        var callClicked = false
        var messageClicked = false
        var unfriendClicked = false

        composeTestRule.setContent {
            VdaaTalkTheme {
                FriendRowCard(
                    otherId = "u2",
                    otherName = "Kavya",
                    onCall = { callClicked = true },
                    onMessage = { messageClicked = true },
                    onRequestUnfriend = { unfriendClicked = true }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("call_friend_u2").performClick()
        composeTestRule.onNodeWithTag("message_friend_u2").performClick()
        composeTestRule.onNodeWithTag("friend_more_u2").performClick()
        composeTestRule.onNodeWithTag("unfriend_btn_u2").performClick()
        composeTestRule.waitForIdle()

        assertTrue(callClicked)
        assertTrue(messageClicked)
        assertTrue(unfriendClicked)
    }

    @Test
    fun `edit profile dialog selects avatar color and saves identity`() {
        var savedColorIndex = -1L
        val profile = UserProfile(
            userId = "u1",
            username = "Vdaa_101",
            displayName = "Vdaa One",
            bio = "Audio host",
            avatarColorIndex = 1L,
            anonymousMode = true
        )

        composeTestRule.setContent {
            VdaaTalkTheme {
                EditProfileDialog(
                    profile = profile,
                    onDismiss = {},
                    onSave = { _, _, _, _, colorIdx ->
                        savedColorIndex = colorIdx
                    }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("avatar_color_5").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("save_profile_btn").performClick()
        composeTestRule.waitForIdle()

        assertEquals(5L, savedColorIndex)
    }

    @Test
    fun `notifications dialog renders unread badges and triggers mark read actions`() {
        val notifications = listOf(
            VdaaNotification(
                id = "n1",
                userId = "u1",
                type = "friend_request",
                title = "Friend Request",
                body = "Aria wants to connect",
                actorId = "u2",
                actorName = "Aria",
                read = false
            ),
            VdaaNotification(
                id = "n2",
                userId = "u1",
                type = "gift_received",
                title = "Gift Received",
                body = "Leo sent Neon Rose",
                actorId = "u3",
                actorName = "Leo",
                read = true
            )
        )
        var markedId = ""
        var markedAll = false

        composeTestRule.setContent {
            VdaaTalkTheme {
                NotificationsDialog(
                    notifications = notifications,
                    onMarkRead = { markedId = it },
                    onMarkAllRead = { markedAll = true },
                    onDismiss = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("notifications_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithText("Friend Request").assertIsDisplayed()
        composeTestRule.onNodeWithText("Gift Received").assertIsDisplayed()
        composeTestRule.onNodeWithTag("notification_item_n1").performClick()
        composeTestRule.onNodeWithTag("mark_all_notifications_read_btn").performClick()
        composeTestRule.waitForIdle()

        assertEquals("n1", markedId)
        assertTrue(markedAll)
    }

    @Test
    fun `pending match card displays live countdown and deafen toggle updates audio engine`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val engine = VoiceAudioEngine(context)
        assertFalse(engine.deafened.value)
        assertTrue(engine.toggleDeafen())
        assertTrue(engine.deafened.value)
        assertFalse(engine.toggleDeafen())
        engine.resetAudioRouting()

        var deafenClicked = false
        val session = CallSession(
            id = "c_cnt",
            callType = "random",
            conferenceName = "vdaa-rnd-99",
            participantIds = listOf("u1", "u2"),
            callerId = "u2",
            calleeId = "u1",
            callerName = "Mira",
            calleeName = "Me",
            callerAccepted = true,
            calleeAccepted = false,
            status = "pending"
        )

        composeTestRule.setContent {
            VdaaTalkTheme {
                androidx.compose.foundation.layout.Column(
                    modifier = androidx.compose.ui.Modifier.verticalScroll(
                        androidx.compose.foundation.rememberScrollState()
                    )
                ) {
                    PendingMatchCard(
                        session = session,
                        currentUserId = "u1",
                        secondsLeft = 18,
                        onAccept = {},
                        onReject = {}
                    )
                    RoomToolsRow(
                        hasActiveGame = false,
                        musicEnabled = false,
                        musicQueueCount = 0,
                        waitlistCount = 0,
                        deafened = true,
                        speakerphoneOn = true,
                        masterVolume = 1f,
                        unreadInboxCount = 0,
                        onOpenGames = {},
                        onOpenMusic = {},
                        onOpenWaitlist = {},
                        onToggleDeafen = { deafenClicked = true },
                        onOpenAudioMixer = {},
                        onToggleSpeaker = {},
                        onOpenShare = {},
                        onOpenInbox = null,
                        onOpenClearChat = {}
                    )
                    RoomControlDock(
                        mySeat = RoomSeat(seatNumber = 1L, occupantId = "u1", occupantName = "Me", micPermission = "self_muted"),
                        chatDraft = "",
                        onChatDraftChange = {},
                        onSendChat = {},
                        onToggleMic = {},
                        onOpenGifts = {}
                    )
                    StatSummaryPill(label = "Friends", value = "4", accentColor = VdaaTeal)
                    StatSummaryPill(label = "Calls", value = "9", accentColor = VdaaGold)
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Match found").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("pending_match_countdown").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Expires in 18s").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("room_deafen_toggle").performScrollTo().performClick()
        composeTestRule.onNodeWithText("Friends").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Calls").performScrollTo().assertIsDisplayed()
        composeTestRule.waitForIdle()

        assertTrue(deafenClicked)
    }

    @Test
    fun `room info dialog generates and copies private invite code`() {
        val room = VoiceRoom(
            id = "r_priv",
            ownerId = "owner_1",
            ownerUsername = "HostOne",
            title = "Secret Studio",
            roomCode = "VD112233",
            visibility = "private",
            memberUids = listOf("owner_1")
        )
        var inviteRequested = false

        composeTestRule.setContent {
            VdaaTalkTheme {
                RoomInfoDialog(
                    room = room,
                    jitsiState = JitsiBridgeState(phase = JitsiSessionPhase.CONNECTED),
                    currentUserId = "owner_1",
                    isRoomOwner = true,
                    isOwnerOrRoomAdmin = true,
                    onCreateInvite = { onCreated ->
                        inviteRequested = true
                        onCreated("VDINV9941")
                    },
                    onDismiss = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("create_private_invite_btn").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        assertTrue(inviteRequested)
        composeTestRule.onNodeWithTag("generated_invite_code").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("VDINV9941").assertIsDisplayed()
        composeTestRule.onNodeWithTag("copy_private_invite_btn").performScrollTo().performClick()
    }

    @Test
    fun `jitsi conference bridge deduplicates participants ignores local and handles error`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val bridge = JitsiConferenceBridge(context)
        val lbm = LocalBroadcastManager.getInstance(context)

        bridge.joinAudioConference(
            serverUrl = "https://meet.ffmuc.net",
            roomName = "vdaa-room-vd202",
            displayName = "HostVoice",
            startMuted = true
        )
        assertEquals(JitsiSessionPhase.CONNECTING, bridge.state.value.phase)

        lbm.sendBroadcastSync(Intent(BroadcastEvent.Type.CONFERENCE_WILL_JOIN.action))
        assertEquals(JitsiSessionPhase.CONNECTING, bridge.state.value.phase)

        lbm.sendBroadcastSync(Intent(BroadcastEvent.Type.CONFERENCE_JOINED.action))
        assertEquals(JitsiSessionPhase.CONNECTED, bridge.state.value.phase)
        assertEquals(1, bridge.state.value.participantCount)

        // Local participant join must not increment count
        lbm.sendBroadcastSync(
            Intent(BroadcastEvent.Type.PARTICIPANT_JOINED.action)
                .putExtra("participantId", "local-0")
                .putExtra("isLocal", true)
        )
        assertEquals(1, bridge.state.value.participantCount)

        // Duplicate remote join events with same participantId deduplicate properly
        lbm.sendBroadcastSync(
            Intent(BroadcastEvent.Type.PARTICIPANT_JOINED.action)
                .putExtra("participantId", "peer-1")
                .putExtra("isLocal", false)
        )
        lbm.sendBroadcastSync(
            Intent(BroadcastEvent.Type.PARTICIPANT_JOINED.action)
                .putExtra("participantId", "peer-1")
                .putExtra("isLocal", false)
        )
        assertEquals(2, bridge.state.value.participantCount)

        lbm.sendBroadcastSync(
            Intent(BroadcastEvent.Type.PARTICIPANT_JOINED.action)
                .putExtra("participantId", "peer-2")
                .putExtra("isLocal", false)
        )
        assertEquals(3, bridge.state.value.participantCount)

        lbm.sendBroadcastSync(
            Intent(BroadcastEvent.Type.PARTICIPANT_LEFT.action)
                .putExtra("participantId", "peer-1")
                .putExtra("isLocal", false)
        )
        assertEquals(2, bridge.state.value.participantCount)

        // Error termination resets participantCount and surfaces ERROR phase
        lbm.sendBroadcastSync(
            Intent(BroadcastEvent.Type.CONFERENCE_TERMINATED.action)
                .putExtra("error", "ICE connection failed")
        )
        assertEquals(JitsiSessionPhase.ERROR, bridge.state.value.phase)
        assertEquals(1, bridge.state.value.participantCount)

        bridge.leaveConference()
        assertEquals(JitsiSessionPhase.IDLE, bridge.state.value.phase)
        bridge.dispose()
    }

    @Test
    fun `active call stage card displays reconnect action on jitsi error and ends call cleanly`() {
        val activeSession = CallSession(
            id = "c_err_1",
            callType = "group",
            conferenceName = "vdaa-direct-88",
            participantIds = listOf("u1", "u2"),
            callerId = "u1",
            calleeId = "u2",
            callerName = "Alice",
            calleeName = "Bob",
            callerAccepted = true,
            calleeAccepted = true,
            status = "active"
        )
        var reconnectClicked = false
        var endCallClicked = false

        composeTestRule.setContent {
            VdaaTalkTheme {
                ActiveCallStageCard(
                    session = activeSession,
                    currentUserId = "u1",
                    timerSeconds = 42L,
                    isMicMuted = false,
                    micLevel = 0.6f,
                    speakerOn = true,
                    jitsiState = JitsiBridgeState(
                        phase = JitsiSessionPhase.ERROR,
                        roomName = "vdaa-direct-88",
                        statusDetail = "ICE failed"
                    ),
                    onToggleMic = {},
                    onToggleSpeaker = {},
                    onAddFriend = {},
                    onBlock = {},
                    onReconnectJitsi = { reconnectClicked = true },
                    onEndCall = { endCallClicked = true }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Bob").assertIsDisplayed()
        composeTestRule.onNodeWithText("ICE failed").assertIsDisplayed()
        composeTestRule.onNodeWithTag("reconnect_jitsi_call_btn").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("end_random_call_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        assertTrue(reconnectClicked)
        assertTrue(endCallClicked)
    }

    @Test
    fun `jitsi meet view listener dispatches conference lifecycle events and updates room header ui`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val bridge = JitsiConferenceBridge(context)
        val lbm = LocalBroadcastManager.getInstance(context)
        var statusLabel by mutableStateOf("Standby")
        var willJoinCalled = false
        var joinedCalled = false
        var terminatedError: String? = null
        var conferenceErrorPayload: String? = null
        var readyToCloseCalled = false

        val listener = object : JitsiMeetViewListener {
            override fun onConferenceWillJoin(data: Map<String, Any?>) {
                willJoinCalled = true
                statusLabel = "Connecting audio..."
            }

            override fun onConferenceJoined(data: Map<String, Any?>) {
                joinedCalled = true
                statusLabel = "Audio Live"
            }

            override fun onConferenceTerminated(data: Map<String, Any?>) {
                val err = data["error"]?.toString()
                terminatedError = err
                statusLabel = if (!err.isNullOrBlank()) "Disconnected" else "Audio Ended"
            }

            override fun onConferenceError(data: Map<String, Any?>) {
                conferenceErrorPayload = data["error"]?.toString()
                statusLabel = "Disconnected"
            }

            override fun onReadyToClose() {
                readyToCloseCalled = true
                statusLabel = "Standby"
            }
        }
        bridge.addListener(listener)

        val room = VoiceRoom(
            id = "r_jitsi_listener",
            ownerId = "u1",
            title = "Vdaa Listener Test Room",
            roomCode = "VD998811",
            memberCount = 3L,
            speakerCount = 2L
        )

        composeTestRule.setContent {
            VdaaTalkTheme {
                RoomHeaderBar(
                    room = room,
                    onShowInfo = {},
                    onLeave = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("room_header_room_id_badge", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("ID VD998811", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("jitsi_call_status_text").assertDoesNotExist()
        composeTestRule.onNodeWithText("LIVE").assertDoesNotExist()
        assertEquals("Standby", statusLabel)

        bridge.joinAudioConference(
            serverUrl = "https://meet.ffmuc.net",
            roomName = "vdaa-room-vd998811",
            displayName = "Tester",
            startMuted = true
        )
        lbm.sendBroadcastSync(Intent(BroadcastEvent.Type.CONFERENCE_WILL_JOIN.action))
        composeTestRule.waitForIdle()
        assertTrue(willJoinCalled)
        assertEquals("Connecting audio...", statusLabel)

        lbm.sendBroadcastSync(Intent(BroadcastEvent.Type.CONFERENCE_JOINED.action))
        composeTestRule.waitForIdle()
        assertTrue(joinedCalled)
        assertEquals("Audio Live", statusLabel)

        lbm.sendBroadcastSync(
            Intent(BroadcastEvent.Type.CONFERENCE_TERMINATED.action).putExtra("error", "Network drop")
        )
        composeTestRule.waitForIdle()
        assertEquals("Network drop", terminatedError)
        assertEquals("Network drop", conferenceErrorPayload)
        assertEquals("Disconnected", statusLabel)

        lbm.sendBroadcastSync(Intent(BroadcastEvent.Type.READY_TO_CLOSE.action))
        composeTestRule.waitForIdle()
        assertTrue(readyToCloseCalled)
        assertEquals("Standby", statusLabel)

        bridge.removeListener(listener)
        bridge.dispose()
    }

    @Test
    fun `leaving conference resets jitsi state and ignores late join broadcasts`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val bridge = JitsiConferenceBridge(context)
        val lbm = LocalBroadcastManager.getInstance(context)
        var willJoinCount = 0
        var joinedCount = 0

        val listener = object : JitsiMeetViewListener {
            override fun onConferenceWillJoin(data: Map<String, Any?>) {
                willJoinCount++
            }

            override fun onConferenceJoined(data: Map<String, Any?>) {
                joinedCount++
            }
        }
        bridge.addListener(listener)

        bridge.joinAudioConference(
            serverUrl = "https://meet.ffmuc.net",
            roomName = "vdaa-room-exit-test",
            displayName = "Speaker",
            startMuted = false
        )
        assertEquals(com.example.data.jitsi.JitsiSessionPhase.CONNECTING, bridge.state.value.phase)

        // Simulate user exiting the room immediately before handshake completes
        bridge.leaveConference()
        assertEquals(com.example.data.jitsi.JitsiSessionPhase.IDLE, bridge.state.value.phase)
        assertEquals("", bridge.state.value.roomName)
        assertTrue(bridge.state.value.sdkAudioMuted)

        // Late SDK broadcasts arriving after room exit must not re-enter CONNECTED or notify UI
        lbm.sendBroadcastSync(Intent(BroadcastEvent.Type.CONFERENCE_WILL_JOIN.action))
        lbm.sendBroadcastSync(Intent(BroadcastEvent.Type.CONFERENCE_JOINED.action))

        assertEquals(0, willJoinCount)
        assertEquals(0, joinedCount)
        assertEquals(com.example.data.jitsi.JitsiSessionPhase.IDLE, bridge.state.value.phase)
        assertTrue(bridge.state.value.sdkAudioMuted)

        bridge.removeListener(listener)
        bridge.dispose()
    }

    @Test
    fun `onParticipantsInfoChanged updates visual active participants indicator in room header`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val bridge = JitsiConferenceBridge(context)
        val lbm = LocalBroadcastManager.getInstance(context)
        var activeParticipants by mutableStateOf(1)

        val listener = object : JitsiMeetViewListener {
            override fun onParticipantsInfoChanged(data: Map<String, Any?>) {
                activeParticipants = (data["participantCount"] as? Number)?.toInt() ?: 1
            }
        }
        bridge.addListener(listener)

        val room = VoiceRoom(
            id = "r_participants_ui",
            ownerId = "u1",
            title = "Active Participants Room",
            roomCode = "VD776655",
            memberCount = 4L,
            speakerCount = 2L
        )

        composeTestRule.setContent {
            VdaaTalkTheme {
                RoomHeaderBar(
                    room = room,
                    onShowInfo = {},
                    onLeave = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("room_header_room_id_badge", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("ID VD776655", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("active_participants_indicator").assertDoesNotExist()
        composeTestRule.onNodeWithTag("jitsi_call_status_text").assertDoesNotExist()

        bridge.joinAudioConference("https://meet.ffmuc.net", "vdaa-room-vd776655", "Host")
        lbm.sendBroadcastSync(
            Intent(BroadcastEvent.Type.PARTICIPANTS_INFO_RETRIEVED.action)
                .putExtra("participantsInfo", """[{"participantId":"p1"},{"participantId":"p2"},{"participantId":"p3"},{"participantId":"p4"}]""")
        )
        composeTestRule.waitForIdle()

        assertEquals(4, activeParticipants)

        bridge.removeListener(listener)
        bridge.dispose()
    }

    @Test
    fun `jitsi connection quality and conference error events are logged to logcat and internal diagnostics`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val bridge = JitsiConferenceBridge(context)
        val lbm = LocalBroadcastManager.getInstance(context)
        val loggedEvents = mutableListOf<String>()

        val listener = object : JitsiMeetViewListener {
            override fun onConnectionQualityChanged(data: Map<String, Any?>) {
                val q = data["quality"]?.toString() ?: "Unknown"
                val src = data["source"]?.toString() ?: "SDK"
                val msg = "Quality=$q via $src"
                android.util.Log.d("VdaaVoiceRoom", "onConnectionQualityChanged: $msg")
                loggedEvents.add("QUALITY:$msg")
            }

            override fun onConferenceError(data: Map<String, Any?>) {
                val err = data["error"]?.toString() ?: "Unknown error"
                android.util.Log.e("VdaaVoiceRoom", "onConferenceError: $err")
                loggedEvents.add("ERROR:$err")
            }
        }
        bridge.addListener(listener)

        bridge.joinAudioConference("https://meet.ffmuc.net", "vdaa-room-logs", "Debugger")
        bridge.reportConnectionQuality("Degraded", mapOf("source" to "AudioStats"))
        lbm.sendBroadcastSync(
            Intent(BroadcastEvent.Type.CONFERENCE_TERMINATED.action)
                .putExtra("error", "ICE connection failed")
        )

        assertTrue(loggedEvents.contains("QUALITY:Quality=Degraded via AudioStats"))
        assertTrue(loggedEvents.contains("ERROR:ICE connection failed"))

        val logcatDump = org.robolectric.shadows.ShadowLog.getLogsForTag("VdaaVoiceRoom")
        assertTrue(logcatDump.any { it.msg.contains("Quality=Degraded via AudioStats") })
        assertTrue(logcatDump.any { it.msg.contains("ICE connection failed") })

        bridge.removeListener(listener)
        bridge.dispose()
    }

    @Test
    fun `free and premium gifts send cleanly and trigger distinct full screen effects`() {
        var sentGiftName: String? = null
        var showGiftDialog by mutableStateOf(true)
        var currentEffect by mutableStateOf<GiftEffectEvent?>(null)

        composeTestRule.setContent {
            VdaaTalkTheme {
                androidx.compose.foundation.layout.Box(
                    modifier = Modifier.fillMaxSize()
                ) {
                    if (showGiftDialog) {
                        GiftStoreDialog(
                            coinBalance = 0L,
                            speakers = emptyList(),
                            hostId = "host_1",
                            hostName = "HostOne",
                            onDismiss = { showGiftDialog = false },
                            onSendGift = { _, targetName, gift ->
                                sentGiftName = gift.name
                                showGiftDialog = false
                                currentEffect = GiftEffectEvent(
                                    id = "fx_${gift.id}",
                                    gift = gift,
                                    senderName = "Tester",
                                    recipientName = targetName
                                )
                            }
                        )
                    }
                    GiftOverlayComponent(
                        giftEvent = currentEffect,
                        onFinished = { currentEffect = null }
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        // Pause auto-advance so waitForIdle doesn't fast-forward through the 3.4s auto-dismiss animation
        composeTestRule.mainClock.autoAdvance = false

        // Filter to Free gifts and verify 0-coin user can still send a Free Gift and trigger full-screen effect
        composeTestRule.onNodeWithTag("gift_filter_free").performClick()
        repeat(6) { composeTestRule.mainClock.advanceTimeBy(32L) }
        composeTestRule.onNodeWithTag("gift_item_gift_clap").assertIsDisplayed().performClick()
        repeat(15) { composeTestRule.mainClock.advanceTimeBy(32L) }

        assertEquals("Thunder Applause", sentGiftName)
        composeTestRule.onNodeWithTag("full_screen_gift_effect_overlay").assertIsDisplayed()
        composeTestRule.onNodeWithTag("gift_effect_style_gift_clap").assertIsDisplayed()
        composeTestRule.onNodeWithTag("gift_effect_skip_btn").performClick()
        composeTestRule.mainClock.autoAdvance = true
        composeTestRule.waitForIdle()

        // Verify every single Free and Premium gift in VdaaCatalog renders its own dedicated full-screen effect tag
        VdaaCatalog.gifts.forEach { gift ->
            composeTestRule.mainClock.autoAdvance = false
            currentEffect = GiftEffectEvent(
                id = "all_${gift.id}",
                gift = gift,
                senderName = "Sender",
                recipientName = "HostOne"
            )
            composeTestRule.waitForIdle()
            repeat(15) { composeTestRule.mainClock.advanceTimeBy(32L) }
            composeTestRule.onNodeWithTag("full_screen_gift_effect_overlay").assertIsDisplayed()
            composeTestRule.onNodeWithTag("gift_effect_style_${gift.id}").assertIsDisplayed()
            composeTestRule.onNodeWithText(gift.name).assertIsDisplayed()
            composeTestRule.onNodeWithTag("gift_effect_skip_btn").performClick()
            composeTestRule.mainClock.autoAdvance = true
            composeTestRule.waitForIdle()
        }
    }

    @Test
    fun `room lobby component shows topic active participants preview and joins live call`() {
        val room = VoiceRoom(
            id = "r_lobby",
            ownerId = "host_1",
            ownerUsername = "HostAria",
            title = "Midnight Acoustic Jam",
            description = "Share your favorite late-night tracks live on stage.",
            category = "Music",
            roomCode = "VD505050",
            visibility = "public",
            memberCount = 3L,
            speakerCount = 2L,
            memberUids = listOf("host_1", "speaker_2", "me_3")
        )
        val seats = listOf(
            RoomSeat(
                seatNumber = 1L,
                occupantId = "host_1",
                occupantName = "HostAria",
                occupantLevel = 42L,
                micPermission = "allowed"
            ),
            RoomSeat(
                seatNumber = 2L,
                occupantId = "speaker_2",
                occupantName = "RohanLive",
                occupantLevel = 18L,
                micPermission = "self_muted"
            )
        )
        val profiles = listOf(
            UserProfile(userId = "host_1", username = "HostAria", displayName = "HostAria", level = 42L),
            UserProfile(userId = "speaker_2", username = "RohanLive", displayName = "RohanLive", level = 18L),
            UserProfile(userId = "me_3", username = "MyAlias", displayName = "MyAlias", level = 7L)
        )
        var joinMuted by mutableStateOf(true)
        var joinedCall = false
        var backedOut = false

        composeTestRule.setContent {
            VdaaTalkTheme {
                RoomLobbyComponent(
                    room = room,
                    seats = seats,
                    memberProfiles = profiles,
                    currentUserId = "me_3",
                    activeParticipantsCount = 3,
                    onlineMemberUids = setOf("host_1", "speaker_2", "me_3"),
                    joinMuted = joinMuted,
                    onToggleJoinMuted = { joinMuted = !joinMuted },
                    onJoinCall = { joinedCall = true },
                    onBack = { backedOut = true }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("room_lobby_component").assertIsDisplayed()
        composeTestRule.onNodeWithText("Midnight Acoustic Jam").assertIsDisplayed()
        composeTestRule.onNodeWithText("3 live").assertIsDisplayed()
        composeTestRule.onNodeWithTag("room_lobby_topic_text").assertIsDisplayed()
        composeTestRule.onNodeWithText("Share your favorite late-night tracks live on stage.").assertIsDisplayed()
        composeTestRule.onNodeWithTag("room_lobby_lazy_list")
            .performScrollToNode(hasTestTag("room_lobby_participants_preview"))
        composeTestRule.onNodeWithTag("room_lobby_participants_preview").assertIsDisplayed()
        composeTestRule.onNodeWithTag("room_lobby_lazy_list")
            .performScrollToNode(hasTestTag("lobby_participant_host_1"))
        composeTestRule.onNodeWithTag("lobby_participant_host_1").assertIsDisplayed()
        composeTestRule.onNodeWithText("HostAria").assertIsDisplayed()
        composeTestRule.onNodeWithTag("room_lobby_lazy_list")
            .performScrollToNode(hasTestTag("lobby_participant_speaker_2"))
        composeTestRule.onNodeWithTag("lobby_participant_speaker_2").assertIsDisplayed()
        composeTestRule.onNodeWithTag("room_lobby_lazy_list")
            .performScrollToNode(hasTestTag("lobby_participant_me_3"))
        composeTestRule.onNodeWithText("MyAlias (You)").assertIsDisplayed()

        composeTestRule.onNodeWithTag("room_lobby_mic_toggle").performClick()
        composeTestRule.waitForIdle()
        assertFalse(joinMuted)
        composeTestRule.onNodeWithText("Mic on").assertIsDisplayed()

        composeTestRule.onNodeWithTag("room_lobby_back_btn").performClick()
        assertTrue(backedOut)

        composeTestRule.onNodeWithTag("room_lobby_join_button").performClick()
        assertTrue(joinedCall)
    }

    @Test
    fun `room theme picker selects aesthetic themes and compact 10 seat stage keeps all seats visible while typing`() {
        var selectedThemeId = com.example.ui.components.RoomThemeCatalog.DEFAULT_THEME_ID
        val seats = (1..10).map { idx ->
            if (idx <= 3) {
                RoomSeat(seatNumber = idx.toLong(), occupantId = "u$idx", occupantName = "Speaker$idx", micPermission = "allowed")
            } else {
                RoomSeat(seatNumber = idx.toLong())
            }
        }

        composeTestRule.setContent {
            VdaaTalkTheme {
                androidx.compose.foundation.layout.Column {
                    com.example.ui.components.RoomThemePickerRow(
                        selectedThemeId = selectedThemeId,
                        onSelectTheme = { selectedThemeId = it.id }
                    )
                    TenSpeakerStage(
                        seats = seats,
                        currentUserId = "u1",
                        myMicLevel = 0.7f,
                        compactMode = true,
                        onSeatClick = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("theme_chip_aurora_night").performClick()
        composeTestRule.waitForIdle()
        assertEquals("aurora_night", selectedThemeId)

        // All 10 speaker seats must remain simultaneously visible in compact typing mode
        (1..10).forEach { seatNum ->
            composeTestRule.onNodeWithTag("speaker_seat_$seatNum").assertIsDisplayed()
        }
    }

    @Test
    fun `floating mini room bar and private chat rich room invite card trigger expand share and join room`() {
        val liveRoom = VoiceRoom(
            id = "room_aurora_1",
            ownerId = "u1",
            ownerUsername = "HostAria",
            title = "Aurora Chill Lounge",
            category = "Music",
            roomCode = "VD909090",
            memberCount = 14L,
            speakerCount = 4L,
            backgroundThemeId = "aurora_night"
        )
        val conversation = Conversation(
            id = "u1_u2",
            participantIds = listOf("u1", "u2"),
            user1Name = "HostAria",
            user2Name = "Rohan",
            lastMessage = "Room Invite: Aurora Chill Lounge"
        )
        val inviteMessage = PrivateMessage(
            id = "msg_invite_1",
            conversationId = "u1_u2",
            senderId = "u2",
            senderName = "Rohan",
            content = "Come join us on stage!",
            messageType = "room_invite",
            roomId = "room_aurora_1",
            roomTitle = "Aurora Chill Lounge",
            roomCode = "VD909090",
            roomThemeId = "aurora_night",
            roomCategory = "Music",
            roomMemberCount = 14L
        )
        var expanded = false
        var sharedFromBar = false
        var sharedInChat = false
        var joinedRoomId = ""

        composeTestRule.setContent {
            VdaaTalkTheme {
                androidx.compose.foundation.layout.Column {
                    com.example.ui.components.FloatingMiniRoomBar(
                        room = liveRoom,
                        mySeat = RoomSeat(seatNumber = 1L, occupantId = "u1", occupantName = "HostAria", micPermission = "allowed"),
                        isAudioConnected = true,
                        isDeafened = false,
                        onExpand = { expanded = true },
                        onToggleMic = {},
                        onShareRoom = { sharedFromBar = true },
                        onLeaveRoom = {}
                    )
                    PrivateChatThreadView(
                        conversation = conversation,
                        currentUserId = "u1",
                        messages = listOf(inviteMessage),
                        onBack = {},
                        onStartCall = {},
                        onBlock = {},
                        activeRoomForSharing = liveRoom,
                        onShareActiveRoom = { sharedInChat = true },
                        onJoinSharedRoom = { joinedRoomId = it },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("floating_mini_room_bar").assertIsDisplayed()
        composeTestRule.onNodeWithTag("mini_room_expand_button").performClick()
        composeTestRule.onNodeWithTag("mini_room_share_button").performClick()
        composeTestRule.onNodeWithTag("room_invite_card_msg_invite_1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("join_shared_room_msg_invite_1").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("chat_share_room_now_btn").performClick()
        composeTestRule.waitForIdle()

        assertTrue(expanded)
        assertTrue(sharedFromBar)
        assertTrue(sharedInChat)
        assertEquals("room_aurora_1", joinedRoomId)
    }

    @Test
    fun `hardware volume up and down keys adjust voice call audio stream and engine volume`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val engine = VoiceAudioEngine(context)

        engine.adjustCallVolumeByHardwareKey(AudioManager.ADJUST_LOWER)
        val lowered = engine.masterVolume.value
        engine.adjustCallVolumeByHardwareKey(AudioManager.ADJUST_RAISE)
        val raised = engine.masterVolume.value

        assertTrue(lowered in 0f..1f)
        assertTrue(raised in 0f..1f)
        assertTrue(raised >= lowered)
        engine.resetAudioRouting()
    }

    @Test
    fun `dailyMissionsDashboardRendersTasksAndClaimsReward`() {
        val progress = com.example.data.model.DailyMissionProgress(
            dateKey = "2026-11-20",
            userId = "u1",
            roomsShared = 3L,
            roomsJoined = 2L,
            roomMessagesSent = 10L,
            seatsTaken = 1L,
            giftsSent = 0L,
            claimedMissionIds = listOf("send_room_chat_10"),
            bonusClaimed = false
        )
        var claimedMissionId = ""
        var claimedDateKey = ""

        composeTestRule.setContent {
            VdaaTalkTheme {
                com.example.ui.components.DailyMissionsDashboardDialog(
                    missionsState = com.example.data.firebase.UiState.Success(progress),
                    claimingMissionId = null,
                    onClaimMission = { missionId, dateKey ->
                        claimedMissionId = missionId
                        claimedDateKey = dateKey
                    },
                    onClaimAllClearBonus = { _ -> },
                    onRetry = {},
                    onDismiss = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("daily_missions_dashboard_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithText("Share room with 3 friends").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Join 5 voice rooms").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("mission_claimed_badge_send_room_chat_10").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("claim_mission_share_room_3").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        assertEquals("share_room_3", claimedMissionId)
        assertEquals("2026-11-20", claimedDateKey)
    }

    @Test
    fun `roomOwnerAnalyticsDashboardDisplaysPeakListenersAndAverageSeatTime`() {
        val nowMs = System.currentTimeMillis()
        val room = VoiceRoom(
            id = "room_analytics_1",
            ownerId = "u1",
            ownerUsername = "HostAria",
            title = "Midnight Jazz Lounge",
            roomCode = "VD551122",
            status = "active",
            memberCount = 12L,
            speakerCount = 1L,
            peakConcurrentListeners = 24L,
            totalRoomJoins = 41L,
            totalSeatDurationSeconds = 360L,
            completedSeatSessions = 2L,
            totalMessagesSent = 88L,
            totalGiftsReceived = 7L,
            totalGiftCoinsReceived = 275L
        )
        val seats = listOf(
            RoomSeat(
                seatNumber = 1L,
                occupantId = "u2",
                occupantName = "SpeakerRohan",
                micPermission = "allowed",
                seatedAtEpochMs = nowMs - 60_000L
            )
        )

        composeTestRule.setContent {
            VdaaTalkTheme {
                com.example.ui.components.RoomOwnerAnalyticsDialog(
                    room = room,
                    seats = seats,
                    onDismiss = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("room_owner_analytics_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("kpi_peak_listeners").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Peak Concurrent Listeners").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("24").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("kpi_avg_seat_time").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Avg Time on Seat").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("kpi_total_joins").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("41").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("analytics_live_speakers_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("SpeakerRohan").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `privateChatThreadRendersAccurateReadReceiptTicksAndEmojiPicker`() {
        val conversation = Conversation(
            id = "u1_u2",
            participantIds = listOf("u1", "u2"),
            user1Name = "Alice",
            user2Name = "Bob",
            lastMessage = "Read message"
        )
        val now = com.google.firebase.Timestamp.now()
        val messages = listOf(
            PrivateMessage(
                id = "m_sending",
                conversationId = "u1_u2",
                senderId = "u1",
                senderName = "Alice",
                content = "Sending now",
                read = false,
                createdAt = null
            ),
            PrivateMessage(
                id = "m_delivered",
                conversationId = "u1_u2",
                senderId = "u1",
                senderName = "Alice",
                content = "Delivered msg",
                read = false,
                createdAt = now
            ),
            PrivateMessage(
                id = "m_read",
                conversationId = "u1_u2",
                senderId = "u1",
                senderName = "Alice",
                content = "Read msg",
                read = true,
                readAt = now,
                createdAt = now
            )
        )
        val targetEmoji = VdaaCatalog.emojiCategories.first().emojis[1]
        var sentPayload = ""

        composeTestRule.setContent {
            VdaaTalkTheme {
                PrivateChatThreadView(
                    conversation = conversation,
                    currentUserId = "u1",
                    messages = messages,
                    onBack = {},
                    onStartCall = {},
                    onBlock = {},
                    onSend = { sentPayload = it }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("private_msg_tick_m_sending")
            .assertIsDisplayed()
            .assertContentDescriptionEquals("Sending")
        composeTestRule.onNodeWithTag("private_msg_tick_m_delivered")
            .assertIsDisplayed()
            .assertContentDescriptionEquals("Delivered")
        composeTestRule.onNodeWithTag("private_msg_tick_m_read")
            .assertIsDisplayed()
            .assertContentDescriptionEquals("Read")

        composeTestRule.onNodeWithTag("private_chat_emoji_btn").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("room_emoji_picker").assertIsDisplayed()
        composeTestRule.onNodeWithText(targetEmoji).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("private_message_send_btn").performClick()
        composeTestRule.waitForIdle()

        assertTrue(sentPayload.contains(targetEmoji))
    }

    @Test
    fun `friendRowOpensChatDirectlyAndAlreadyFriendsHidesAddFriendAcrossSurfaces`() {
        var directChatOpened = false
        var activeView by mutableStateOf(0)

        val friendSeat = RoomSeat(
            seatNumber = 1L,
            occupantId = "u2",
            occupantName = "Kavya",
            occupantLevel = 15L,
            micPermission = "allowed"
        )
        val callSession = CallSession(
            id = "c_friend_1",
            callType = "group",
            conferenceName = "vdaa-call-friend",
            participantIds = listOf("u1", "u2"),
            callerId = "u1",
            calleeId = "u2",
            callerName = "Alice",
            calleeName = "Kavya",
            callerAccepted = true,
            calleeAccepted = true,
            status = "active"
        )

        composeTestRule.setContent {
            VdaaTalkTheme {
                when (activeView) {
                    0 -> FriendRowCard(
                        otherId = "u2",
                        otherName = "Kavya",
                        onCall = {},
                        onMessage = { directChatOpened = true },
                        onRequestUnfriend = {}
                    )
                    1 -> SeatActionDialog(
                        seat = friendSeat,
                        currentUserId = "u1",
                        isRoomOwner = false,
                        isOwnerOrRoomAdmin = false,
                        isTargetRoomAdmin = false,
                        isSafetyAdmin = false,
                        isAlreadyFriend = true,
                        onDismiss = {},
                        onTakeSeat = {},
                        onLeaveSeat = {},
                        onToggleMyMic = {},
                        onModerateSeat = { _, _, _ -> },
                        onToggleRoomAdmin = {},
                        onRemoveFromRoom = {},
                        onAddFriend = {},
                        onOpenGift = {},
                        onBlockUser = {},
                        onReport = {}
                    )
                    2 -> com.example.ui.components.UserProfileReportDialog(
                        targetUserId = "u2",
                        displayName = "Kavya",
                        isAlreadyFriend = true,
                        onAddFriend = {},
                        onSubmitReport = {},
                        onDismiss = {}
                    )
                    else -> ActiveCallStageCard(
                        session = callSession,
                        currentUserId = "u1",
                        timerSeconds = 30L,
                        isMicMuted = false,
                        micLevel = 0.4f,
                        speakerOn = true,
                        isAlreadyFriend = true,
                        jitsiState = JitsiBridgeState(
                            phase = JitsiSessionPhase.CONNECTED,
                            roomName = "vdaa-call-friend"
                        ),
                        onToggleMic = {},
                        onToggleSpeaker = {},
                        onAddFriend = {},
                        onBlock = {},
                        onEndCall = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        // 1. Clicking the friend's name/avatar in the row opens chat directly
        composeTestRule.onNodeWithTag("friend_profile_u2").performClick()
        composeTestRule.waitForIdle()
        assertTrue(directChatOpened)

        // 2. SeatActionDialog hides "Add Friend" and shows "Friends ✓" badge
        activeView = 1
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("seat_already_friends_badge").assertIsDisplayed()
        composeTestRule.onNodeWithText("Add friend").assertDoesNotExist()

        // 3. UserProfileReportDialog hides "Add friend" and shows "Friends ✓" badge
        activeView = 2
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("profile_dialog_friends_badge").assertIsDisplayed()
        composeTestRule.onNodeWithText("Add friend").assertDoesNotExist()

        // 4. ActiveCallStageCard hides "Add Friend" and shows "Friends ✓" badge
        activeView = 3
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("active_call_friends_badge").assertIsDisplayed()
        composeTestRule.onNodeWithText("Add Friend").assertDoesNotExist()
    }

    @Test
    fun `themeModeToggleSwitchesBetweenDarkAndLightPalettesAndPersistsPreference`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = com.example.data.theme.ThemePreferencesStore(context)
        assertTrue(store.isDarkModeFlow.first())

        store.setDarkMode(false)
        assertFalse(store.isDarkModeFlow.first())
        store.setDarkMode(true)
        assertTrue(store.isDarkModeFlow.first())

        var isDark by mutableStateOf(true)
        composeTestRule.setContent {
            VdaaTalkTheme(
                darkTheme = isDark,
                onToggleTheme = { isDark = !isDark }
            ) {
                com.example.ui.components.ThemeModeToggleButton()
            }
        }
        composeTestRule.waitForIdle()
        assertEquals(com.example.ui.theme.VdaaDarkPalette.midnight, com.example.ui.theme.VdaaMidnight)
        composeTestRule.onNodeWithTag("theme_mode_toggle_btn").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        assertFalse(isDark)
        assertEquals(com.example.ui.theme.VdaaLightPalette.midnight, com.example.ui.theme.VdaaMidnight)
        assertEquals(com.example.ui.theme.VdaaLightPalette.textPrimary, com.example.ui.theme.VdaaTextPrimary)

        // Toggle back to Dark Mode
        composeTestRule.onNodeWithTag("theme_mode_toggle_btn").performClick()
        composeTestRule.waitForIdle()
        assertTrue(isDark)
        assertEquals(com.example.ui.theme.VdaaDarkPalette.midnight, com.example.ui.theme.VdaaMidnight)
    }

    @Test
    fun `unifiedProfileStreakCardIncludesDailyClaimWithoutDuplicateCards`() {
        val profile = UserProfile(
            userId = "u_streak_1",
            username = "AaravVoice",
            displayName = "Aarav",
            level = 5L,
            totalXp = 12L,
            dailyStreak = 4L,
            lastCheckInDate = "2026-01-01"
        )
        var claimed = false

        composeTestRule.setContent {
            VdaaTalkTheme(darkTheme = false) {
                androidx.compose.foundation.layout.Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                ) {
                    com.example.ui.components.ProfileStreakProgressCard(
                        profile = profile,
                        isSafetyAdmin = false,
                        isClaimingDailyExp = false,
                        onClaimDailyExp = { claimed = true }
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("profile_streak_progress_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("profile_streak_ring").assertIsDisplayed()
        composeTestRule.onNodeWithTag("profile_total_xp_text").assertIsDisplayed()
        composeTestRule.onNodeWithTag("daily_checkin_claim_btn").performScrollTo().assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        assertTrue(claimed)
    }

    @Test
    fun `cleanLaunchScreenAndTwoTierRoomHeaderRenderWithoutClipping`() {
        var isDark by mutableStateOf(true)
        var showHeader by mutableStateOf(false)
        val room = VoiceRoom(
            id = "r_long_header",
            ownerId = "host_1",
            ownerUsername = "HostAria",
            title = "Late Night Acoustic Jam & Open Mic Lounge",
            category = "Music",
            roomCode = "VD884422",
            memberCount = 19L,
            speakerCount = 6L
        )

        composeTestRule.setContent {
            VdaaTalkTheme(darkTheme = isDark, onToggleTheme = { isDark = !isDark }) {
                if (!showHeader) {
                    com.example.ui.screens.AuthScreen(onAuthSuccess = {})
                } else {
                    RoomHeaderBar(
                        room = room,
                        onMinimize = {},
                        onShowPresentUsers = {},
                        onShowInfo = {},
                        onLeave = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        // Minimal, sleek launch screen assertions
        composeTestRule.onNodeWithTag("theme_mode_toggle_btn").assertIsDisplayed()
        composeTestRule.onNodeWithText("Voice Rooms").assertIsDisplayed()
        composeTestRule.onNodeWithText("1-to-1 Calls").assertIsDisplayed()
        composeTestRule.onNodeWithText("Private Alias").assertIsDisplayed()
        composeTestRule.onNodeWithTag("google_sign_in_button").assertIsDisplayed()
        // Old verbose paragraphs must not exist
        composeTestRule.onNodeWithText("10-Seat Social Voice Rooms").assertDoesNotExist()

        // 2-tier RoomHeaderBar assertions (clean Room ID pill; no LIVE, Online, or Audio Connected labels)
        showHeader = true
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("room_eye_users_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("room_header_room_id_badge", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("ID VD884422", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("active_participants_indicator").assertDoesNotExist()
        composeTestRule.onNodeWithTag("jitsi_call_status_text").assertDoesNotExist()
        composeTestRule.onNodeWithTag("room_info_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("room_theme_picker_btn").assertDoesNotExist()
        composeTestRule.onNodeWithTag("room_lock_toggle").assertDoesNotExist()
        composeTestRule.onNodeWithTag("leave_room_button").assertIsDisplayed()
    }

    @Test
    fun `dailyCheckInAndCelebrationDisplayVirtualCoinsForCallGifts`() {
        val profile = UserProfile(
            userId = "u_coins_1",
            username = "CoinTester",
            displayName = "CoinTester",
            level = 1L,
            totalXp = 0L,
            dailyStreak = 0L,
            lastCheckInDate = "2020-01-01"
        )
        var showCelebration by mutableStateOf(false)
        val outcome = com.example.data.model.DailyCheckInOutcome(
            reward = com.example.data.model.VdaaProgression.calculateDailyLoginReward(1L),
            newStreak = 1L,
            newTotalXp = 2L,
            newLevel = 2L,
            leveledUp = true
        )

        composeTestRule.setContent {
            VdaaTalkTheme {
                if (!showCelebration) {
                    com.example.ui.components.DailyCheckInCard(
                        profile = profile,
                        isClaiming = false,
                        onClaimDailyExp = { showCelebration = true }
                    )
                } else {
                    com.example.ui.components.DailyRewardCelebrationOverlay(
                        outcome = outcome,
                        onDismiss = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("daily_checkin_card").assertIsDisplayed()
        composeTestRule.onNodeWithText("Claim Day 1: +2 XP + 10 Coins").assertIsDisplayed()
        composeTestRule.onNodeWithTag("daily_checkin_claim_btn").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("daily_reward_celebration_overlay").assertIsDisplayed()
        composeTestRule.onNodeWithTag("celebration_coins_earned").assertIsDisplayed()
    }

    @Test
    fun `activeCallStageCardShowsCoinBalanceGiftButtonAndTwoPercentVolume`() {
        val callSession = CallSession(
            id = "c_gift_ui_1",
            callType = "random",
            conferenceName = "vdaa-call-gift",
            participantIds = listOf("u1", "u2"),
            callerId = "u1",
            calleeId = "u2",
            callerName = "Alice",
            calleeName = "Kavya",
            callerAccepted = true,
            calleeAccepted = true,
            status = "active"
        )
        var giftOpened = false

        composeTestRule.setContent {
            VdaaTalkTheme {
                ActiveCallStageCard(
                    session = callSession,
                    currentUserId = "u1",
                    timerSeconds = 45L,
                    isMicMuted = false,
                    micLevel = 0.5f,
                    speakerOn = true,
                    masterVolume = 0.02f,
                    isAlreadyFriend = false,
                    coinBalance = 140L,
                    isSafetyAdmin = false,
                    jitsiState = JitsiBridgeState(
                        phase = JitsiSessionPhase.CONNECTED,
                        roomName = "vdaa-call-gift"
                    ),
                    onToggleMic = {},
                    onToggleSpeaker = {},
                    onOpenGiftStore = { giftOpened = true },
                    onAddFriend = {},
                    onBlock = {},
                    onEndCall = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("active_call_coin_pill").assertIsDisplayed()
        composeTestRule.onNodeWithText("140c").assertIsDisplayed()
        composeTestRule.onNodeWithText("2%").assertIsDisplayed()
        composeTestRule.onNodeWithTag("active_call_gift_btn").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        assertTrue(giftOpened)
    }

    @Test
    fun `roomLobbyShowsStrictZeroLiveWhenEmptyAndRevealsOwnerAdminsMembersOnStaffTab`() {
        val emptyRoom = VoiceRoom(
            id = "r_empty_preview",
            ownerId = "owner_1",
            ownerUsername = "OwnerRaj",
            title = "Quiet Midnight Room",
            description = "Open anytime",
            category = "Chill",
            roomCode = "VD112233",
            visibility = "public",
            memberCount = 0L,
            speakerCount = 0L,
            memberUids = emptyList(),
            adminUids = listOf("admin_2"),
            approvedMemberUids = listOf("member_3")
        )
        val profiles = listOf(
            UserProfile(userId = "owner_1", username = "OwnerRaj", displayName = "OwnerRaj", level = 35L),
            UserProfile(userId = "admin_2", username = "AdminMeera", displayName = "AdminMeera", level = 22L),
            UserProfile(userId = "member_3", username = "MemberDev", displayName = "MemberDev", level = 12L)
        )

        composeTestRule.setContent {
            VdaaTalkTheme {
                RoomLobbyComponent(
                    room = emptyRoom,
                    seats = emptyList(),
                    memberProfiles = profiles,
                    currentUserId = "viewer_9",
                    activeParticipantsCount = 0,
                    joinMuted = true,
                    onToggleJoinMuted = {},
                    onJoinCall = {},
                    onBack = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        // Strictly 0 Live when nobody is online; offline owner MUST NOT appear as a live participant
        composeTestRule.onNodeWithText("0 live").assertIsDisplayed()
        composeTestRule.onNodeWithTag("room_lobby_lazy_list")
            .performScrollToNode(hasTestTag("room_lobby_empty_live"))
        composeTestRule.onNodeWithTag("room_lobby_empty_live").assertIsDisplayed()
        composeTestRule.onNodeWithTag("lobby_participant_owner_1").assertDoesNotExist()

        // Switching to Staff & Members tab reveals Owner, Admins, and Approved Members with Offline status
        composeTestRule.onNodeWithTag("room_lobby_lazy_list")
            .performScrollToNode(hasTestTag("room_lobby_tab_roster"))
        composeTestRule.onNodeWithTag("room_lobby_tab_roster").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("room_lobby_lazy_list")
            .performScrollToNode(hasTestTag("lobby_staff_owner_1"))
        composeTestRule.onNodeWithTag("lobby_staff_owner_1").assertIsDisplayed()
        composeTestRule.onNodeWithText("OWNER").assertIsDisplayed()
        composeTestRule.onNodeWithTag("room_lobby_lazy_list")
            .performScrollToNode(hasTestTag("lobby_staff_admin_2"))
        composeTestRule.onNodeWithTag("lobby_staff_admin_2").assertIsDisplayed()
        composeTestRule.onNodeWithText("ADMIN").assertIsDisplayed()
        composeTestRule.onNodeWithTag("room_lobby_lazy_list")
            .performScrollToNode(hasTestTag("lobby_staff_member_3"))
        composeTestRule.onNodeWithTag("lobby_staff_member_3").assertIsDisplayed()
        composeTestRule.onNodeWithText("MEMBER").assertIsDisplayed()
    }

    @Test
    fun `roomMentionBarAndNotificationsDialogHandleMentionsAndRoomDeepLink`() {
        var selectedHandle = ""
        var openedRoomId = ""
        var markedReadId = ""
        var showNotifs by mutableStateOf(false)

        val mentionNotif = com.example.data.model.VdaaNotification(
            id = "notif_m1",
            userId = "u1",
            type = "room_mention",
            title = "Aria mentioned you",
            body = "In Midnight Room: @You come speak!",
            actorId = "u2",
            actorName = "Aria",
            roomId = "room_deep_99",
            read = false
        )

        composeTestRule.setContent {
            VdaaTalkTheme {
                if (!showNotifs) {
                    com.example.ui.screens.RoomMentionSuggestionBar(
                        candidates = listOf("u2" to "Aria", "u3" to "Rohan"),
                        onSelectHandle = { selectedHandle = it }
                    )
                } else {
                    com.example.ui.components.NotificationsDialog(
                        notifications = listOf(mentionNotif),
                        onMarkRead = { markedReadId = it },
                        onMarkAllRead = {},
                        onDismiss = {},
                        onOpenRoom = { openedRoomId = it }
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("room_mention_suggestions").assertIsDisplayed()
        composeTestRule.onNodeWithTag("mention_suggestion_u3").performClick()
        assertEquals("Rohan", selectedHandle)

        showNotifs = true
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Aria mentioned you").assertIsDisplayed()
        composeTestRule.onNodeWithTag("notification_item_notif_m1").performClick()
        assertEquals("notif_m1", markedReadId)
        assertEquals("room_deep_99", openedRoomId)
    }

    @Test
    fun `roomLobbyContentRendersAllFourStatesFiltersOpenSeatsAndJoinsActiveTenSeatRoom`() {
        val openRoom = VoiceRoom(
            id = "room_open_1",
            ownerId = "host_1",
            ownerUsername = "HostAria",
            title = "Chill Beats 10-Seat",
            description = "Open mics for acoustic jams.",
            category = "Music",
            roomCode = "VD101010",
            visibility = "public",
            status = "active",
            memberCount = 12L,
            speakerCount = 4L,
            maxSpeakers = 10L,
            maxMembers = 50L
        )
        val fullRoom = VoiceRoom(
            id = "room_full_2",
            ownerId = "host_2",
            ownerUsername = "HostDev",
            title = "Full Stage Debate",
            description = "All 10 seats currently live.",
            category = "Talk",
            roomCode = "VD202020",
            visibility = "public",
            status = "active",
            memberCount = 30L,
            speakerCount = 10L,
            maxSpeakers = 10L,
            maxMembers = 50L
        )

        var state by mutableStateOf<com.example.data.firebase.UiState<List<VoiceRoom>>>(
            com.example.data.firebase.UiState.Loading
        )
        var filter by mutableStateOf(com.example.ui.screens.RoomLobbyFilter.ALL)
        var selectedRoomId = ""
        var retryClicked = false

        composeTestRule.setContent {
            VdaaTalkTheme {
                com.example.ui.screens.RoomLobbyContent(
                    roomsState = state,
                    currentUserId = "u_tester",
                    searchQuery = "",
                    selectedCategory = "All",
                    lobbyFilter = filter,
                    canCreateRoom = true,
                    userLevel = 1L,
                    minLevelRequired = 30L,
                    isBusy = false,
                    onSearchQueryChange = {},
                    onSelectCategory = {},
                    onSelectLobbyFilter = { filter = it },
                    onResetFilters = { filter = com.example.ui.screens.RoomLobbyFilter.ALL },
                    onRetry = { retryClicked = true },
                    onOpenCreateDialog = {},
                    onOpenJoinByCode = {},
                    onRoomSelected = { selectedRoomId = it.id }
                )
            }
        }
        composeTestRule.waitForIdle()

        // 1. Loading Skeleton State
        composeTestRule.onNodeWithTag("room_lobby_loading_skeleton").assertIsDisplayed()

        // 2. Populated State with 10-seat visual strip & Open Seats filter
        state = com.example.data.firebase.UiState.Success(listOf(openRoom, fullRoom))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("room_lobby_screen_list")
            .performScrollToNode(hasTestTag("lobby_room_card_room_open_1"))
        composeTestRule.onNodeWithTag("lobby_room_card_room_open_1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("lobby_seat_strip_room_open_1", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("4/10 seats · 6 open", useUnmergedTree = true).assertIsDisplayed()

        composeTestRule.onNodeWithTag("room_lobby_screen_list")
            .performScrollToNode(hasTestTag("lobby_filter_open_seats"))
        composeTestRule.onNodeWithTag("lobby_filter_open_seats").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("room_lobby_screen_list")
            .performScrollToNode(hasTestTag("lobby_room_card_room_open_1"))
        composeTestRule.onNodeWithTag("lobby_room_card_room_open_1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("lobby_room_card_room_full_2").assertDoesNotExist()

        composeTestRule.onNodeWithTag("lobby_join_btn_room_open_1", useUnmergedTree = true).performClick()
        composeTestRule.waitForIdle()
        assertEquals("room_open_1", selectedRoomId)

        // 3. Empty State
        filter = com.example.ui.screens.RoomLobbyFilter.ALL
        state = com.example.data.firebase.UiState.Success(emptyList())
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("room_lobby_screen_list")
            .performScrollToNode(hasTestTag("room_lobby_empty_state"))
        composeTestRule.onNodeWithTag("room_lobby_empty_state").assertIsDisplayed()

        // 4. Error State + Retry action
        state = com.example.data.firebase.UiState.Error("Unable to reach room directory")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("room_lobby_screen_list")
            .performScrollToNode(hasTestTag("room_lobby_error_state"))
        composeTestRule.onNodeWithTag("room_lobby_error_state").assertIsDisplayed()
        composeTestRule.onNodeWithText("ERR_ROOM_LOBBY").assertIsDisplayed()
        composeTestRule.onNodeWithTag("room_lobby_retry_btn").performClick()
        composeTestRule.waitForIdle()
        assertTrue(retryClicked)
    }

    @Test
    fun `createRoomDialogUnlocksNormalUserHostFlowForTesterWithoutBigBossBanner`() {
        var createdTitle = ""
        composeTestRule.setContent {
            VdaaTalkTheme(darkTheme = false) {
                com.example.ui.screens.CreateRoomDialog(
                    userLevel = 1L,
                    minLevelRequired = 30L,
                    isSafetyAdmin = false,
                    isNormalFeatureUnlocked = true,
                    isBusy = false,
                    onDismiss = {},
                    onGoToProfile = {},
                    onCreate = { title, _, _, _, _ -> createdTitle = title }
                )
            }
        }
        composeTestRule.waitForIdle()

        // Normal user title (NOT BIG BOSS)
        composeTestRule.onNodeWithText("Create Voice Room").assertIsDisplayed()
        composeTestRule.onNodeWithText("BIG BOSS").assertDoesNotExist()
        composeTestRule.onNodeWithTag("create_room_title_input").performTextInput("Tester Stage")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("confirm_create_room_button").assertIsEnabled().performClick()
        composeTestRule.waitForIdle()
        assertEquals("Tester Stage", createdTitle)
    }

    @Test
    fun `narrow320dpLobbyCardAndSeatDialogRenderCleanlyWithoutClipping`() {
        val room = VoiceRoom(
            id = "r_narrow",
            ownerId = "host_1",
            ownerUsername = "HostLongUsername",
            title = "Compact Phone Compatibility Lounge",
            category = "Music",
            roomCode = "VD320320",
            memberCount = 18L,
            speakerCount = 6L
        )
        val seat = RoomSeat(
            seatNumber = 3L,
            occupantId = "u_other",
            occupantName = "SpeakerRohan",
            occupantLevel = 12L,
            micPermission = "allowed"
        )
        var showDialog by mutableStateOf(false)

        composeTestRule.setContent {
            VdaaTalkTheme(darkTheme = false) {
                androidx.compose.foundation.layout.Box(
                    modifier = Modifier.width(320.dp)
                ) {
                    if (!showDialog) {
                        com.example.ui.screens.TenSeatLobbyRoomCard(
                            room = room,
                            onJoin = {}
                        )
                    } else {
                        SeatActionDialog(
                            seat = seat,
                            currentUserId = "u_me",
                            isRoomOwner = true,
                            isOwnerOrRoomAdmin = true,
                            isTargetRoomAdmin = false,
                            isSafetyAdmin = false,
                            isAlreadyFriend = false,
                            onDismiss = {},
                            onTakeSeat = {},
                            onLeaveSeat = {},
                            onToggleMyMic = {},
                            onModerateSeat = { _, _, _ -> },
                            onToggleRoomAdmin = {},
                            onRemoveFromRoom = {},
                            onAddFriend = {},
                            onOpenGift = {},
                            onBlockUser = {},
                            onReport = {}
                        )
                    }
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("lobby_room_card_r_narrow").assertIsDisplayed()
        composeTestRule.onNodeWithTag("lobby_join_btn_r_narrow").assertIsDisplayed()

        showDialog = true
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("seat_report_user_btn").assertIsDisplayed()
    }

    @Test
    fun `ten speaker stage shows speaking green border and mic vibration only when actively speaking`() {
        val seats = listOf(
            RoomSeat(seatNumber = 1L, occupantId = "u_me", occupantName = "SelfHost", micPermission = "allowed"),
            RoomSeat(seatNumber = 2L, occupantId = "u_peer", occupantName = "PeerVoice", micPermission = "allowed"),
            RoomSeat(seatNumber = 3L, occupantId = "u_muted", occupantName = "MutedUser", micPermission = "self_muted")
        )
        var micLevel by mutableStateOf(0f)
        var remoteSpeaking by mutableStateOf(emptySet<String>())

        composeTestRule.setContent {
            VdaaTalkTheme {
                TenSpeakerStage(
                    seats = seats,
                    currentUserId = "u_me",
                    myMicLevel = micLevel,
                    remoteSpeakingUids = remoteSpeaking,
                    onSeatClick = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        // Silent while unmuted -> NO speaking indicator on any seat
        composeTestRule.onNodeWithTag("speaker_seat_speaking_1", useUnmergedTree = true).assertDoesNotExist()
        composeTestRule.onNodeWithTag("speaker_seat_speaking_2", useUnmergedTree = true).assertDoesNotExist()
        composeTestRule.onNodeWithTag("speaker_seat_speaking_3", useUnmergedTree = true).assertDoesNotExist()

        // Voice activity detected on self + remote peer -> speaking green border + mic vibration active
        micLevel = 0.45f
        remoteSpeaking = setOf("u_peer", "u_muted")
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("speaker_seat_speaking_1", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("speaker_seat_speaking_2", useUnmergedTree = true).assertIsDisplayed()
        // Muted seat never shows speaking indicator even if stale speaking uid exists
        composeTestRule.onNodeWithTag("speaker_seat_speaking_3", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun `present users dialog shows only active users with green dot next to each name`() {
        val room = VoiceRoom(
            id = "r_eye",
            ownerId = "u_owner",
            title = "Live Stage",
            memberUids = listOf("u_owner", "u_active_listener"),
            approvedMemberUids = listOf("u_owner", "u_offline_member")
        )
        val seats = listOf(
            RoomSeat(seatNumber = 1L, occupantId = "u_owner", occupantName = "ActiveHost", micPermission = "allowed")
        )
        val profiles = listOf(
            UserProfile(userId = "u_owner", username = "ActiveHost", displayName = "ActiveHost", level = 35L),
            UserProfile(userId = "u_active_listener", username = "ActiveListener", displayName = "ActiveListener", level = 12L),
            UserProfile(userId = "u_offline_member", username = "OfflineMember", displayName = "OfflineMember", level = 20L)
        )

        composeTestRule.setContent {
            VdaaTalkTheme {
                com.example.ui.components.PresentUsersDialog(
                    room = room,
                    seats = seats,
                    allProfiles = profiles,
                    myUserId = "u_owner",
                    myRole = com.example.data.model.RoomRole.OWNER,
                    speakingUids = setOf("u_owner"),
                    participantVolumes = emptyMap(),
                    onSetUserVolume = { _, _, _ -> },
                    onToggleOccupantLock = {},
                    onMuteOrUnmuteSeat = {},
                    onKickFromSeat = {},
                    onRemoveFromRoom = { _, _ -> },
                    onSendFriendRequest = { _, _ -> },
                    onDismiss = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("active_green_dot_u_owner", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("active_green_dot_u_active_listener", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("active_green_dot_u_offline_member", useUnmergedTree = true).assertDoesNotExist()
        composeTestRule.onNodeWithText("OfflineMember").assertDoesNotExist()
    }

    @Test
    fun `room info full screen shows only owner admins and approved members with back navigation`() {
        val room = VoiceRoom(
            id = "r_info_full",
            ownerId = "u_owner",
            ownerUsername = "RoomOwner",
            title = "Creators Club",
            roomCode = "VD909090",
            adminUids = listOf("u_admin"),
            approvedMemberUids = listOf("u_member"),
            memberUids = listOf("u_owner", "u_admin", "u_member", "u_visitor")
        )
        val profiles = listOf(
            UserProfile(userId = "u_owner", username = "RoomOwner", displayName = "RoomOwner", level = 40L),
            UserProfile(userId = "u_admin", username = "RoomAdmin", displayName = "RoomAdmin", level = 22L),
            UserProfile(userId = "u_member", username = "ApprovedMember", displayName = "ApprovedMember", level = 15L),
            UserProfile(userId = "u_visitor", username = "RandomVisitor", displayName = "RandomVisitor", level = 5L)
        )
        var dismissed = false

        composeTestRule.setContent {
            VdaaTalkTheme {
                RoomInfoDialog(
                    room = room,
                    jitsiState = JitsiBridgeState(phase = JitsiSessionPhase.CONNECTED),
                    memberProfiles = profiles,
                    currentUserId = "u_owner",
                    isRoomOwner = true,
                    isOwnerOrRoomAdmin = true,
                    onDismiss = { dismissed = true }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("room_info_fullscreen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("room_participant_u_owner").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("room_participant_u_admin").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("room_participant_u_member").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("room_participant_u_visitor").assertDoesNotExist()

        composeTestRule.onNodeWithTag("room_info_back_btn").performClick()
        composeTestRule.waitForIdle()
        assertTrue(dismissed)
    }

    @Test
    fun `jitsi conference bridge tracks remote speaking endpoints and clears on leave`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val bridge = JitsiConferenceBridge(context)
        val lbm = LocalBroadcastManager.getInstance(context)

        bridge.joinAudioConference(
            serverUrl = "https://meet.ffmuc.net",
            roomName = "vdaa-room-vad",
            displayName = "Host",
            startMuted = false
        )
        lbm.sendBroadcastSync(Intent(BroadcastEvent.Type.CONFERENCE_JOINED.action))
        assertTrue(bridge.remoteSpeakingUids.value.isEmpty())

        lbm.sendBroadcastSync(
            Intent(BroadcastEvent.Type.ENDPOINT_TEXT_MESSAGE_RECEIVED.action)
                .putExtra("message", """{"type":"vdaa_speaking","uid":"u_remote_1","speaking":true}""")
        )
        assertTrue("u_remote_1" in bridge.remoteSpeakingUids.value)

        lbm.sendBroadcastSync(
            Intent(BroadcastEvent.Type.ENDPOINT_TEXT_MESSAGE_RECEIVED.action)
                .putExtra("message", """{"type":"vdaa_speaking","uid":"u_remote_1","speaking":false}""")
        )
        assertFalse("u_remote_1" in bridge.remoteSpeakingUids.value)

        lbm.sendBroadcastSync(
            Intent(BroadcastEvent.Type.ENDPOINT_TEXT_MESSAGE_RECEIVED.action)
                .putExtra("message", """{"type":"vdaa_speaking","uid":"u_remote_2","speaking":true}""")
        )
        assertTrue("u_remote_2" in bridge.remoteSpeakingUids.value)

        bridge.leaveConference()
        assertTrue(bridge.remoteSpeakingUids.value.isEmpty())
        bridge.dispose()
    }

    @Test
    fun `call preferences store persists calling sound and receiving tone toggles`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = com.example.data.audio.CallPreferencesStore(context)
        val initial = store.preferencesFlow.first()
        assertTrue(initial.callingSoundEnabled)
        assertTrue(initial.receivingToneEnabled)

        store.setCallingSoundEnabled(false)
        store.setReceivingToneEnabled(false)
        val disabled = store.preferencesFlow.first()
        assertFalse(disabled.callingSoundEnabled)
        assertFalse(disabled.receivingToneEnabled)

        store.setCallingSoundEnabled(true)
        store.setReceivingToneEnabled(true)
        val restored = store.preferencesFlow.first()
        assertTrue(restored.callingSoundEnabled)
        assertTrue(restored.receivingToneEnabled)
    }

    @Test
    fun `call sound settings dialog renders cleanly and toggles both switches in light mode`() {
        var callingSound by mutableStateOf(true)
        var receivingTone by mutableStateOf(true)
        var dismissed by mutableStateOf(false)

        composeTestRule.setContent {
            VdaaTalkTheme(darkTheme = false) {
                com.example.ui.screens.CallSoundSettingsDialog(
                    callingSoundEnabled = callingSound,
                    receivingToneEnabled = receivingTone,
                    onToggleCallingSound = { callingSound = it },
                    onToggleReceivingTone = { receivingTone = it },
                    onDismiss = { dismissed = true }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("call_settings_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("toggle_calling_sound_switch").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("toggle_receiving_tone_switch").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        assertFalse(callingSound)
        assertFalse(receivingTone)

        composeTestRule.onNodeWithTag("close_call_settings_btn").performClick()
        composeTestRule.waitForIdle()
        assertTrue(dismissed)
    }

    @Test
    fun `user profile report dialog hides add friend button and shows requests off badge when disabled`() {
        val privateProfile = UserProfile(
            userId = "u_private",
            username = "PrivateVoice",
            displayName = "PrivateVoice",
            level = 18L,
            allowFriendRequests = false
        )

        composeTestRule.setContent {
            VdaaTalkTheme(darkTheme = false) {
                com.example.ui.components.UserProfileReportDialog(
                    targetUserId = "u_private",
                    displayName = "PrivateVoice",
                    profile = privateProfile,
                    isAlreadyFriend = false,
                    onAddFriend = {},
                    onSubmitReport = {},
                    onDismiss = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("profile_dialog_requests_off_badge").assertIsDisplayed()
        composeTestRule.onNodeWithTag("profile_dialog_add_friend_btn").assertDoesNotExist()
    }

    @Test
    fun `three tier room lock policy and direct call ringback tone resolution work accurately`() {
        val openRoom = VoiceRoom(
            id = "r1",
            ownerId = "owner_1",
            adminUids = listOf("admin_1"),
            approvedMemberUids = listOf("member_1"),
            roomLockMode = VoiceRoom.LOCK_MODE_OPEN
        )
        assertTrue(openRoom.canUserEnterRoom("guest_1"))

        val membersOnlyRoom = openRoom.copy(roomLockMode = VoiceRoom.LOCK_MODE_ADMINS_MEMBERS)
        assertTrue(membersOnlyRoom.canUserEnterRoom("owner_1"))
        assertTrue(membersOnlyRoom.canUserEnterRoom("admin_1"))
        assertTrue(membersOnlyRoom.canUserEnterRoom("member_1"))
        assertFalse(membersOnlyRoom.canUserEnterRoom("guest_1"))

        val fullyLockedRoom = openRoom.copy(roomLockMode = VoiceRoom.LOCK_MODE_FULL)
        assertTrue(fullyLockedRoom.canUserEnterRoom("owner_1"))
        assertFalse(fullyLockedRoom.canUserEnterRoom("admin_1"))
        assertFalse(fullyLockedRoom.canUserEnterRoom("member_1"))
        assertFalse(fullyLockedRoom.canUserEnterRoom("guest_1"))

        // Immediate outgoing direct call ringback while dialing
        val dialingTone = com.example.data.audio.VoiceAudioEngine.resolveCallToneMode(
            isSearchingRandom = false,
            pendingCall = null,
            activeCall = null,
            currentUserId = "caller_1",
            callingSoundEnabled = true,
            receivingToneEnabled = true,
            isDialingDirectCall = true
        )
        assertEquals(com.example.data.audio.CallToneMode.OUTGOING_RINGBACK, dialingTone)
    }

    @Test
    fun `private friend call screen exposes mic speaker earpiece and end call controls`() {
        var micMuted by mutableStateOf(false)
        var speakerOn by mutableStateOf(true)
        var ended by mutableStateOf(false)

        composeTestRule.setContent {
            VdaaTalkTheme {
                com.example.ui.screens.PrivateFriendCallScreen(
                    partnerId = "friend_42",
                    partnerName = "Aarav",
                    stage = com.example.ui.screens.PrivateCallStage.CONNECTED,
                    activeSession = CallSession(
                        id = "call_42",
                        callType = "group",
                        callerId = "me_1",
                        calleeId = "friend_42",
                        callerName = "Me",
                        calleeName = "Aarav",
                        status = "active"
                    ),
                    pendingSecondsLeft = 45,
                    callTimerSeconds = 75L,
                    isMicMuted = micMuted,
                    micLevel = 0.35f,
                    speakerphoneOn = speakerOn,
                    audioOutputLabel = if (speakerOn) "Loudspeaker" else "Earpiece",
                    masterVolume = 0.8f,
                    jitsiState = JitsiBridgeState(phase = JitsiSessionPhase.CONNECTED),
                    coinBalance = 200L,
                    isSafetyAdmin = false,
                    activeGiftEffect = null,
                    onToggleMic = { micMuted = !micMuted },
                    onSelectSpeaker = { speakerOn = it },
                    onSetMasterVolume = {},
                    onAcceptIncoming = {},
                    onDeclineOrCancel = {},
                    onEndCall = { ended = true },
                    onReconnectAudio = {},
                    onSendGift = {},
                    onDismissGiftEffect = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("private_friend_call_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("private_call_mic_btn").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("private_call_earpiece_btn").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        assertTrue(micMuted)
        assertFalse(speakerOn)

        composeTestRule.onNodeWithTag("private_call_speaker_btn").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("private_call_end_btn").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        assertTrue(speakerOn)
        assertTrue(ended)
    }

    @Test
    fun `room admin cannot moderate room owner seat and sees sit plus lock on empty seat`() {
        var showEmptySeat by mutableStateOf(false)
        val ownerSeat = RoomSeat(
            id = "1",
            seatNumber = 1L,
            occupantId = "owner_1",
            occupantName = "RoomFounder"
        )
        val emptySeat = RoomSeat(id = "2", seatNumber = 2L, seatLocked = false)

        composeTestRule.setContent {
            VdaaTalkTheme {
                SeatActionDialog(
                    seat = if (showEmptySeat) emptySeat else ownerSeat,
                    currentUserId = "admin_1",
                    isRoomOwner = false,
                    isOwnerOrRoomAdmin = true,
                    isTargetRoomAdmin = false,
                    isTargetRoomOwner = !showEmptySeat,
                    isSafetyAdmin = false,
                    onDismiss = {},
                    onTakeSeat = {},
                    onLeaveSeat = {},
                    onToggleMyMic = {},
                    onModerateSeat = { _, _, _ -> },
                    onToggleRoomAdmin = {},
                    onRemoveFromRoom = {},
                    onAddFriend = {},
                    onOpenGift = {},
                    onBlockUser = {},
                    onReport = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        // Admin inspecting Owner: protected notice shown, moderation buttons hidden
        composeTestRule.onNodeWithTag("owner_protected_notice").assertIsDisplayed()
        composeTestRule.onNodeWithTag("seat_remove_from_seat_btn").assertDoesNotExist()
        composeTestRule.onNodeWithTag("seat_remove_and_close_btn").assertDoesNotExist()
        composeTestRule.onNodeWithTag("remove_member_from_room_btn").assertDoesNotExist()

        // Admin inspecting empty seat: Sit + Lock Seat both visible
        showEmptySeat = true
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("seat_sit_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("seat_lock_toggle_btn").assertIsDisplayed()
    }

    @Test
    fun `platform settings disables room lock for owners by default and seat vote threshold is 5`() {
        val defaults = PlatformSettings()
        assertFalse(defaults.roomLockEnabledForOwners)
        assertEquals(5, RoomSeat.AUTO_UNSEAT_VOTE_THRESHOLD)
        val seat = RoomSeat(
            id = "3",
            seatNumber = 3L,
            occupantId = "speaker_1",
            occupantName = "SpeakerOne",
            voteUids = listOf("u1", "u2", "u3")
        )
        assertEquals(3, seat.voteCount)
    }

    @Test
    fun `room owner can mute and remove from seat only and any user can vote on seated speaker`() {
        var voted = false
        val occupiedSeat = RoomSeat(
            id = "4",
            seatNumber = 4L,
            occupantId = "speaker_4",
            occupantName = "Aarav",
            voteUids = listOf("u1", "u2")
        )

        composeTestRule.setContent {
            VdaaTalkTheme {
                SeatActionDialog(
                    seat = occupiedSeat,
                    currentUserId = "owner_1",
                    isRoomOwner = true,
                    isOwnerOrRoomAdmin = true,
                    isTargetRoomAdmin = false,
                    isTargetRoomOwner = false,
                    isSafetyAdmin = false,
                    hasMyVote = false,
                    onToggleVote = { voted = true },
                    onDismiss = {},
                    onTakeSeat = {},
                    onLeaveSeat = {},
                    onToggleMyMic = {},
                    onModerateSeat = { _, _, _ -> },
                    onToggleRoomAdmin = {},
                    onRemoveFromRoom = {},
                    onAddFriend = {},
                    onOpenGift = {},
                    onBlockUser = {},
                    onReport = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        // Vote button visible and clickable; Remove from Seat & Mute visible; Remove from Room HIDDEN for Owner
        composeTestRule.onNodeWithTag("seat_vote_btn").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("seat_mute_toggle_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("seat_remove_from_seat_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("remove_member_from_room_btn").assertDoesNotExist()
        composeTestRule.waitForIdle()
        assertTrue(voted)
    }

    @Test
    fun `room info hides room lock modes for owners until super admin enables feature`() {
        var featureEnabled by mutableStateOf(false)
        val room = VoiceRoom(
            id = "room_lock_test",
            ownerId = "owner_1",
            ownerUsername = "HostOne",
            title = "Chill Lounge",
            roomCode = "VD123456",
            status = "active",
            roomLockMode = VoiceRoom.LOCK_MODE_OPEN
        )

        composeTestRule.setContent {
            VdaaTalkTheme {
                RoomInfoDialog(
                    room = room,
                    jitsiState = JitsiBridgeState(),
                    currentUserId = "owner_1",
                    isRoomOwner = true,
                    isOwnerOrRoomAdmin = true,
                    isSafetyAdmin = false,
                    roomLockFeatureEnabled = featureEnabled,
                    onSelectLockMode = {},
                    onDismiss = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("room_lock_disabled_notice").assertIsDisplayed()
        composeTestRule.onNodeWithTag("room_lock_mode_${VoiceRoom.LOCK_MODE_FULL}").assertDoesNotExist()

        featureEnabled = true
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("room_lock_disabled_notice").assertDoesNotExist()
        composeTestRule.onNodeWithTag("room_lock_mode_${VoiceRoom.LOCK_MODE_FULL}").assertIsDisplayed()
    }
}

