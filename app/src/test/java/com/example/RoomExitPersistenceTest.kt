package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.audio.VdaaVoiceCallService
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class RoomExitPersistenceTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        VdaaVoiceCallService.clearPersistedActiveRoom(context)
    }

    @After
    fun tearDown() {
        VdaaVoiceCallService.clearPersistedActiveRoom(context)
    }

    @Test
    fun persistedActiveRoom_survivesServiceStopAndOnlyClearsOnMatchingRoom() {
        assertNull(VdaaVoiceCallService.getPersistedActiveRoom(context))
        assertNull(VdaaVoiceCallService.getActiveOrPersistedRoomId(context))

        VdaaVoiceCallService.persistActiveRoom(context, "room_123", "user_abc")
        assertEquals("room_123" to "user_abc", VdaaVoiceCallService.getPersistedActiveRoom(context))
        assertEquals("room_123", VdaaVoiceCallService.getActiveOrPersistedRoomId(context))

        // Stopping foreground service (e.g. startup idle state) must NOT erase persisted orphan room
        VdaaVoiceCallService.stop(context)
        assertEquals("room_123" to "user_abc", VdaaVoiceCallService.getPersistedActiveRoom(context))
        assertEquals("room_123", VdaaVoiceCallService.getActiveOrPersistedRoomId(context))

        // Clearing with a non-matching roomId must NOT erase the newly joined room
        VdaaVoiceCallService.clearPersistedActiveRoom(context, expectedRoomId = "room_old")
        assertEquals("room_123" to "user_abc", VdaaVoiceCallService.getPersistedActiveRoom(context))

        // Clearing with matching roomId removes it cleanly
        VdaaVoiceCallService.clearPersistedActiveRoom(context, expectedRoomId = "room_123")
        assertNull(VdaaVoiceCallService.getPersistedActiveRoom(context))
        assertNull(VdaaVoiceCallService.getActiveOrPersistedRoomId(context))
    }
}
