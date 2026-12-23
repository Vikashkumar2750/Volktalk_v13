package com.example

import com.example.data.model.Conversation
import com.example.data.model.Friendship
import com.example.data.model.RoomSeat
import com.example.ui.screens.orderSeatsActiveFirst
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UnfollowBlockAndRoomLayoutTest {

    @Test
    fun friendshipUnfollow_isOneSidedPerParticipant() {
        val mutual = Friendship(
            id = "alice_bob",
            userIds = listOf("alice", "bob"),
            user1Id = "alice",
            user2Id = "bob",
            unfollowedByUids = emptyList()
        )
        assertTrue(mutual.isFollowingFor("alice"))
        assertTrue(mutual.isFollowingFor("bob"))
        assertTrue(mutual.isMutualFollow())
        assertFalse(mutual.isUnfollowedBy("alice"))
        assertFalse(mutual.isUnfollowedBy("bob"))

        val aliceUnfollowed = mutual.copy(unfollowedByUids = listOf("alice"))
        assertFalse(aliceUnfollowed.isFollowingFor("alice"))
        assertTrue(aliceUnfollowed.isUnfollowedBy("alice"))
        assertFalse(aliceUnfollowed.isMutualFollow())
        // Bob still follows Alice, so Alice keeps Bob in her Followers list
        assertTrue(aliceUnfollowed.isFollowingFor("bob"))
        assertFalse(aliceUnfollowed.isUnfollowedBy("bob"))
    }

    @Test
    fun conversationPostUnfollowLimit_capsAtThreeMessagesPerSender() {
        val activeConv = Conversation(
            id = "alice_bob",
            participantIds = listOf("alice", "bob"),
            unfollowedByUids = emptyList(),
            postUnfollowMsgCounts = emptyMap()
        )
        assertFalse(activeConv.isUnfollowActive())
        assertEquals(Conversation.MAX_MESSAGES_AFTER_UNFOLLOW, activeConv.remainingMessagesAfterUnfollow("alice"))
        assertFalse(activeConv.isPostUnfollowLimitReached("alice"))

        val afterOne = activeConv.copy(
            unfollowedByUids = listOf("alice"),
            postUnfollowMsgCounts = mapOf("alice" to 1L)
        )
        assertTrue(afterOne.isUnfollowActive())
        assertTrue(afterOne.isUnfollowedBy("alice"))
        assertFalse(afterOne.isUnfollowedByPeer("alice"))
        assertTrue(afterOne.isUnfollowedByPeer("bob"))
        assertEquals(2, afterOne.remainingMessagesAfterUnfollow("alice"))
        assertEquals(3, afterOne.remainingMessagesAfterUnfollow("bob"))
        assertFalse(afterOne.isPostUnfollowLimitReached("alice"))

        val atLimit = afterOne.copy(
            postUnfollowMsgCounts = mapOf("alice" to 3L, "bob" to 2L)
        )
        assertEquals(0, atLimit.remainingMessagesAfterUnfollow("alice"))
        assertTrue(atLimit.isPostUnfollowLimitReached("alice"))
        assertEquals(1, atLimit.remainingMessagesAfterUnfollow("bob"))
        assertFalse(atLimit.isPostUnfollowLimitReached("bob"))
    }

    @Test
    fun orderSeatsActiveFirst_placesOccupiedSeatsBeforeEmptyInAscendingOrder() {
        val seats = listOf(
            RoomSeat(seatNumber = 1, occupantId = ""),
            RoomSeat(seatNumber = 5, occupantId = "u5"),
            RoomSeat(seatNumber = 2, occupantId = ""),
            RoomSeat(seatNumber = 3, occupantId = "u3"),
            RoomSeat(seatNumber = 4, occupantId = ""),
            RoomSeat(seatNumber = 8, occupantId = "u8")
        )
        val ordered = orderSeatsActiveFirst(seats)
        assertEquals(listOf(3L, 5L, 8L, 1L, 2L, 4L, 6L, 7L, 9L, 10L), ordered.map { it.seatNumber })
    }

    @Test
    fun globalRoom_alwaysSortsFirstRegardlessOfMemberCount() {
        val busyRoom = com.example.data.model.VoiceRoom(
            id = "busy_1",
            title = "Late Night Chill",
            category = "Chill",
            memberCount = 42
        )
        val globalRoom = com.example.data.model.VoiceRoom(
            id = "global_room",
            title = "Global Room",
            category = "Global",
            memberCount = 1
        )
        val sorted = listOf(busyRoom, globalRoom)
            .sortedWith(compareByDescending<com.example.data.model.VoiceRoom> { it.isGlobalRoom }.thenByDescending { it.memberCount })
        assertTrue(globalRoom.isGlobalRoom)
        assertFalse(busyRoom.isGlobalRoom)
        assertEquals(listOf("global_room", "busy_1"), sorted.map { it.id })
    }
}
