package com.example

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.example.data.firebase.UiState
import com.example.data.model.UserProfile
import com.example.data.model.VoiceRoom
import com.example.ui.screens.HomeContent
import com.example.ui.screens.HomeFriendPreview
import com.example.ui.screens.homeRoomFaces
import com.example.ui.theme.VdaaTalkTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = "w390dp-h844dp-xhdpi")
class HomeContentTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val busiest = VoiceRoom(id = "big", title = "Late night Hindi songs", ownerId = "h", ownerUsername = "Rohit", memberCount = 14)
    private val second = VoiceRoom(id = "small", title = "Startup talk", ownerId = "a", ownerUsername = "Amit", memberCount = 8)

    private var rooms by mutableStateOf<UiState<List<VoiceRoom>>>(UiState.Loading)
    private var friends by mutableStateOf<List<HomeFriendPreview>>(emptyList())
    private val events = mutableListOf<String>()

    private fun showHome() = composeTestRule.setContent {
        VdaaTalkTheme {
            HomeContent(
                roomsState = rooms,
                friends = friends,
                profilesByUid = emptyMap(),
                unreadNotifications = 0,
                isBusy = false,
                onOpenSearch = { events += "search" },
                onOpenNotifications = { events += "notifications" },
                onOpenAllRooms = { events += "all" },
                onRoomSelected = { events += "room:${it.id}" },
                onStartRoom = { events += "start" },
                onRetryRooms = { events += "retry" },
                onOpenFriendChat = { events += "chat:${it.userId}" },
                onSeeAllFriends = { events += "friends" },
                onMeetPeople = { events += "meet" },
                onOpenLearnAndGrow = { events += "learn" }
            )
        }
    }

    private fun tap(tag: String) {
        composeTestRule.onNodeWithTag("home_hub_scroll").performScrollToNode(hasTestTag(tag))
        composeTestRule.onNodeWithTag(tag, useUnmergedTree = true).performClick()
    }

    @Test
    fun busiestRoomIsFeaturedAndTheRestAreListed() {
        rooms = UiState.Success(listOf(busiest, second))
        showHome()
        composeTestRule.onNodeWithText("14 live", useUnmergedTree = true).assertIsDisplayed()

        tap("home_featured_join_btn")
        tap("home_room_row_small")
        tap("discover_view_all_rooms_btn")
        tap("home_learn_and_grow_card")
        tap("home_search_btn")
        assertEquals(listOf("room:big", "room:small", "all", "learn", "search"), events)
    }

    @Test
    fun loadingErrorAndEmptyStatesOfferTheNextStep() {
        showHome()
        composeTestRule.onNodeWithTag("home_rooms_loading").assertIsDisplayed()

        rooms = UiState.Error("No connection")
        composeTestRule.waitForIdle()
        tap("home_rooms_retry_btn")

        rooms = UiState.Success(emptyList())
        composeTestRule.waitForIdle()
        tap("home_empty_start_btn")
        assertEquals(listOf("retry", "start"), events)
    }

    @Test
    fun friendsRowShowsOnlineFriendsAndOpensTheirChat() {
        showHome()
        tap("home_meet_people_card")

        friends = listOf(
            HomeFriendPreview("u", "Upasna", isOnline = true, avatarColorSeed = 1, isPremium = false),
            HomeFriendPreview("p", "Pooja", isOnline = false, avatarColorSeed = 2, isPremium = false)
        )
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Friends online").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_friend_p").assertDoesNotExist()
        tap("home_friend_u")
        assertEquals(listOf("meet", "chat:u"), events)
    }

    @Test
    fun roomFacesPutTheHostFirstAndSkipUnknownMembers() {
        val room = busiest.copy(memberUids = listOf("x", "p", "h"))
        val profiles = mapOf("p" to UserProfile(userId = "p", username = "Pooja", displayName = "Pooja", anonymousMode = false))
        assertEquals(listOf("Rohit", "Pooja"), homeRoomFaces(room, profiles).map { it.name })
    }
}
