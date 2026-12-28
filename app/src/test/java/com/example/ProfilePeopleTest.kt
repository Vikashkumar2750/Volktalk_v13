package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.data.model.Friendship
import com.example.data.model.RoomSeat
import com.example.ui.components.FollowersFollowingDialog
import com.example.ui.components.UserProfileReportDialog
import com.example.ui.screens.SeatActionDialog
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
@Config(sdk = [33], qualifiers = "w390dp-h780dp-xhdpi")
class ProfilePeopleTest {
    @get:Rule
    val compose = createComposeRule()

    private val mutual = Friendship(id = "f1", user1Id = "me", user1Name = "Vikas", user2Id = "pooja", user2Name = "Pooja")
    private val onlyFollowsMe = Friendship(
        id = "f2", user1Id = "amit", user1Name = "Amit", user2Id = "me", user2Name = "Vikas", unfollowedByUids = listOf("me")
    )
    private val onlyIFollow = Friendship(
        id = "f3", user1Id = "me", user1Name = "Vikas", user2Id = "neha", user2Name = "Neha", unfollowedByUids = listOf("neha")
    )

    private var unfollowed = ""
    private var followed = ""
    private var opened = ""

    private fun showPeople(tab: Int) {
        compose.setContent {
            VdaaTalkTheme {
                FollowersFollowingDialog(
                    initialTab = tab,
                    currentUserId = "me",
                    allFriendships = listOf(mutual, onlyFollowsMe, onlyIFollow),
                    onUnfollow = { id, _ -> unfollowed = id },
                    onFollowBack = { id, _ -> followed = id },
                    onDismiss = {},
                    onOpenProfile = { uid, _ -> opened = uid }
                )
            }
        }
        compose.waitForIdle()
    }

    @Test
    fun `each tab lists the right people and says how you are connected`() {
        showPeople(tab = 0)
        compose.onNodeWithTag("followers_tab").assertIsSelected()
        compose.onNodeWithText("Pooja").assertIsDisplayed()
        compose.onNodeWithText("Follows you").assertIsDisplayed()
        compose.onNodeWithText("Neha").assertDoesNotExist()

        compose.onNodeWithTag("following_tab").performClick()
        compose.onNodeWithText("Doesn't follow you back").assertIsDisplayed()
        compose.onNodeWithText("Amit").assertDoesNotExist()
    }

    @Test
    fun `unfollow asks first and follow back does not`() {
        showPeople(tab = 0)
        compose.onNodeWithTag("follow_back_btn_amit").performClick()
        assertEquals("f2", followed)

        compose.onNodeWithTag("unfollow_btn_pooja").performClick()
        assertEquals("", unfollowed)
        compose.onNodeWithTag("confirm_unfollow_btn").performClick()
        assertEquals("f1", unfollowed)
    }

    @Test
    fun `tapping a person opens their profile`() {
        showPeople(tab = 1)
        compose.onNodeWithTag("connection_row_neha").performClick()
        assertEquals("neha", opened)
    }

    @Test
    fun `blocking from a profile asks first`() {
        var blocked = false
        compose.setContent {
            VdaaTalkTheme {
                UserProfileReportDialog(
                    targetUserId = "amit",
                    displayName = "Amit",
                    onBlockUser = { blocked = true },
                    onSubmitReport = {},
                    onDismiss = {}
                )
            }
        }
        compose.onNodeWithTag("profile_dialog_block_btn").performClick()
        assertFalse(blocked)
        compose.onNodeWithTag("confirm_block_btn").performClick()
        assertTrue(blocked)
    }

    @Test
    fun `report from a seat sends the picked reason`() {
        var report = ""
        compose.setContent {
            VdaaTalkTheme {
                SeatActionDialog(
                    seat = RoomSeat(seatNumber = 2L, occupantId = "amit", occupantName = "Amit"),
                    currentUserId = "me",
                    isRoomOwner = false,
                    isOwnerOrRoomAdmin = false,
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
                    onReport = { report = it }
                )
            }
        }
        compose.onNodeWithTag("seat_report_user_btn").performClick()
        compose.onNodeWithText("Spam or scam").performScrollTo().performClick()
        compose.onNodeWithTag("seat_report_submit_btn").performScrollTo().performClick()
        assertEquals("Spam or scam", report)
    }
}
