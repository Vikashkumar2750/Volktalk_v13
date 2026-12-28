package com.example

import androidx.test.core.app.ApplicationProvider
import com.example.data.audio.RemoteVoiceMixer
import com.example.data.jitsi.JitsiConferenceBridge
import org.jitsi.meet.sdk.BroadcastEvent
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MuteForMeTest {

    private val bridge = JitsiConferenceBridge(ApplicationProvider.getApplicationContext())

    @After
    fun tearDown() = bridge.dispose()

    private fun joined(participantId: String, name: String) = bridge.handleBroadcastEvent(
        BroadcastEvent.Type.PARTICIPANT_JOINED,
        mapOf("participantId" to participantId, "name" to name, "isLocal" to "false")
    )

    private fun message(senderId: String, json: String) = bridge.handleBroadcastEvent(
        BroadcastEvent.Type.ENDPOINT_TEXT_MESSAGE_RECEIVED,
        mapOf("senderId" to senderId, "message" to json)
    )

    @Test
    fun jitsiSdk_stillHasTheMembersTheMixerNeeds() = RemoteVoiceMixer.checkSdkSupport()

    @Test
    fun audioTracks_areMatchedToThePersonWhoSentThem() {
        val description = """
            v=0
            m=audio 9 UDP/TLS/RTP/SAVPF 111
            a=msid:- track-shared
            m=audio 9 UDP/TLS/RTP/SAVPF 111
            a=ssrc:111 cname:abc
            a=ssrc:111 msid:1a2b3c4d-audio-0-1 track-ravi-1
            m=audio 9 UDP/TLS/RTP/SAVPF 111
            a=msid:9f8e7d6c-audio-0-2 track-neha-2
            m=video 9 UDP/TLS/RTP/SAVPF 96
            a=ssrc:222 msid:1a2b3c4d-video-0-1 track-video-1
        """.trimIndent()

        assertEquals(
            mapOf("track-ravi-1" to "1a2b3c4d", "track-neha-2" to "9f8e7d6c"),
            RemoteVoiceMixer.audioTrackOwners(description)
        )
    }

    @Test
    fun onlyTheMutedPersonIsSilenced_evenWhenTwoShareAName() {
        joined("1a2b3c4d", "Ravi")
        joined("9f8e7d6c", "Ravi")
        bridge.setParticipantVolume("uid_ravi_1", "Ravi", 0f)
        // Two people are called Ravi, so nobody is muted until we know which one it is.
        assertEquals(emptyMap<String, Float>(), bridge.resolveParticipantVolumes())

        message("9f8e7d6c", """{"type":"vdaa_identity","uid":"uid_ravi_1"}""")
        assertEquals(mapOf("9f8e7d6c" to 0f), bridge.resolveParticipantVolumes())
    }

    @Test
    fun nameIsEnough_whenOnlyOnePersonHasIt_andSimilarNamesAreLeftAlone() {
        joined("1a2b3c4d", "Ram")
        joined("9f8e7d6c", "Ramesh")
        bridge.setParticipantVolume("uid_ram", "Ram", 0f)
        assertEquals(mapOf("1a2b3c4d" to 0f), bridge.resolveParticipantVolumes())
    }

    @Test
    fun muteSurvivesARejoin() {
        joined("1a2b3c4d", "Ravi")
        message("1a2b3c4d", """{"type":"vdaa_speaking","uid":"uid_ravi","speaking":true}""")
        bridge.setParticipantVolume("uid_ravi", "Ravi", 0f)
        bridge.handleBroadcastEvent(
            BroadcastEvent.Type.PARTICIPANT_LEFT,
            mapOf("participantId" to "1a2b3c4d", "isLocal" to "false")
        )
        joined("5e5e5e5e", "Ravi")
        assertEquals(mapOf("5e5e5e5e" to 0f), bridge.resolveParticipantVolumes())
    }
}
