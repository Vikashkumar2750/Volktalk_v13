package com.example

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.example.data.model.RoomMentions
import com.example.data.model.RoomRole
import com.example.data.model.RoomSeat
import com.example.data.model.UserProfile
import com.example.data.model.VoiceRoom
import com.example.ui.components.PresentUsersDialog
import com.example.ui.screens.RoomControlDock
import com.example.ui.screens.RoomHeaderBar
import com.example.ui.screens.extractActiveMentionQuery
import com.example.ui.screens.insertMentionToken
import com.example.ui.theme.VdaaTalkTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w390dp-h844dp-xhdpi")
class RoomPeopleAndMentionsTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    private val events = mutableListOf<String>()
    private val room = VoiceRoom(id = "r1", title = "Late night songs", roomCode = "VD100200", ownerId = "host")

    private fun tap(tag: String) {
        composeTestRule.onNodeWithTag(tag).performClick()
        composeTestRule.waitForIdle()
    }

    private fun showPeople(myRole: RoomRole) {
        composeTestRule.setContent {
            VdaaTalkTheme {
                PresentUsersDialog(
                    room = room,
                    seats = listOf(
                        RoomSeat(seatNumber = 2, occupantId = "ravi", occupantName = "Ravi", micPermission = "allowed")
                    ),
                    allProfiles = listOf(UserProfile(userId = "neha", username = "Neha", displayName = "Neha")),
                    myUserId = "me",
                    myRole = myRole,
                    onlineUserIds = setOf("me", "ravi", "neha"),
                    participantVolumes = emptyMap(),
                    onMention = { events += "mention $it" },
                    onToggleGhostMute = { uid, _ -> events += "mute $uid" },
                    onSetUserVolume = { _, _, _ -> },
                    onToggleOccupantLock = {},
                    onMuteOrUnmuteSeat = { events += "mic ${it.occupantId}" },
                    onKickFromSeat = {},
                    onRemoveFromRoom = { _, _ -> },
                    onSendFriendRequest = { uid, _ -> events += "friend $uid" },
                    onDismiss = {}
                )
            }
        }
        composeTestRule.waitForIdle()
    }

    @Test
    fun `eye button shows the count and opens the list`() {
        composeTestRule.setContent {
            VdaaTalkTheme {
                RoomHeaderBar(
                    room = room,
                    presentUsersCount = 14,
                    onShowPresentUsers = { events += "people" },
                    onShowInfo = {},
                    onLeave = {}
                )
            }
        }
        composeTestRule.onNodeWithTag("room_eye_users_btn").assertIsDisplayed()
        tap("room_eye_users_btn")
        assertEquals(listOf("people"), events)
    }

    @Test
    fun `a listener can tag mute and befriend anyone but not manage them`() {
        showPeople(RoomRole.MEMBER)
        tap("present_person_row_neha")
        tap("present_mention_neha")
        tap("present_ghost_mute_neha")
        tap("present_add_friend_neha")
        composeTestRule.onNodeWithTag("present_offer_seat_neha").assertDoesNotExist()
        assertEquals(listOf("mention Neha", "mute neha", "friend neha"), events)
    }

    @Test
    fun `an admin can also manage a speaker`() {
        showPeople(RoomRole.ROOM_ADMIN)
        tap("present_person_row_ravi")
        tap("present_seat_mic_ravi")
        tap("present_ghost_mute_ravi")
        assertEquals(listOf("mic ravi", "mute ravi"), events)
    }

    @Test
    fun `tags work with spaces Hindi names and similar names`() {
        assertEquals("hello @Neha_Sharma ", insertMentionToken("hello", "Neha Sharma"))
        assertEquals("नेह", extractActiveMentionQuery("सुनो @नेह"))
        assertEquals("सुनो @नेहा ", insertMentionToken("सुनो @नेह", "नेहा"))
        assertTrue(RoomMentions.mentions("hi @Neha_Sharma, aao", "Neha Sharma"))
        assertTrue(RoomMentions.mentions("hi @ram.", "Ram"))
        assertFalse(RoomMentions.mentions("hi @Ramesh", "Ram"))
        assertFalse(RoomMentions.mentions("mail me at x@ram", "Ram"))
    }

    @Test
    fun `writing continues after a tag is picked`() {
        var draft by mutableStateOf("Hi @ro")
        composeTestRule.setContent {
            VdaaTalkTheme {
                RoomControlDock(
                    mySeat = null,
                    chatDraft = draft,
                    onChatDraftChange = { draft = it },
                    onSendChat = {},
                    onToggleMic = {},
                    onOpenGifts = {}
                )
            }
        }
        composeTestRule.onNodeWithTag("room_chat_input").performClick()
        draft = insertMentionToken(draft, "Rohan")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("room_chat_input").performTextInput("kaise ho")
        composeTestRule.waitForIdle()
        assertEquals("Hi @Rohan kaise ho", draft)
    }
}
