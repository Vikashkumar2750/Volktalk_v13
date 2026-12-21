package com.example

import com.example.data.ads.AdManager
import com.example.data.audio.InboxVoiceNoteHelper
import com.example.data.model.PrivateMessage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InboxVoiceNoteAndAdPolicyTest {

    @Test
    fun voiceNoteDurationFormatting_handlesSecondsAndMinutes() {
        assertEquals("0:00", InboxVoiceNoteHelper.formatDurationMs(0L))
        assertEquals("0:08", InboxVoiceNoteHelper.formatDurationMs(8_400L))
        assertEquals("0:59", InboxVoiceNoteHelper.formatDurationMs(59_999L))
        assertEquals("1:00", InboxVoiceNoteHelper.formatDurationMs(60_000L))
    }

    @Test
    fun voiceNotePayloadValidation_enforcesMinMaxDurationAndBase64Cap() {
        val sampleBase64 = "AAAAHGZ0eXBNNEI="
        assertTrue(InboxVoiceNoteHelper.isValidVoicePayload(sampleBase64, 1_500L))
        assertFalse(InboxVoiceNoteHelper.isValidVoicePayload("", 2_000L))
        assertFalse(InboxVoiceNoteHelper.isValidVoicePayload(sampleBase64, 300L))
        assertFalse(InboxVoiceNoteHelper.isValidVoicePayload(sampleBase64, 65_000L))
        assertFalse(
            InboxVoiceNoteHelper.isValidVoicePayload(
                "A".repeat(InboxVoiceNoteHelper.MAX_BASE64_CHARS + 1),
                5_000L
            )
        )
    }

    @Test
    fun privateMessageIsVoiceMessage_requiresVoiceTypeAndAudioPayload() {
        val validVoice = PrivateMessage(
            id = "m1",
            messageType = "voice",
            audioDataBase64 = "AAAA",
            audioDurationMs = 4_200L
        )
        val emptyAudio = PrivateMessage(
            id = "m2",
            messageType = "voice",
            audioDataBase64 = ""
        )
        val textMsg = PrivateMessage(
            id = "m3",
            messageType = "text",
            audioDataBase64 = "AAAA"
        )
        assertTrue(validVoice.isVoiceMessage)
        assertFalse(emptyAudio.isVoiceMessage)
        assertFalse(textMsg.isVoiceMessage)
    }

    @Test
    fun adManagerInterstitialFrequencyCaps_respectCooldownMinDurationAndHourlyCap() {
        val now = 10_000_000L
        // Disabled remotely -> blocked
        assertFalse(
            AdManager.canShowInterstitial(
                sessionDurationSeconds = 90L,
                adsEnabled = false,
                nowMs = now,
                lastShownMs = 0L,
                recentShownTimestampsMs = emptyList()
            )
        )
        // Call shorter than 15s -> blocked
        assertFalse(
            AdManager.canShowInterstitial(
                sessionDurationSeconds = 10L,
                adsEnabled = true,
                nowMs = now,
                lastShownMs = 0L,
                recentShownTimestampsMs = emptyList()
            )
        )
        // Within 120s cooldown -> blocked
        assertFalse(
            AdManager.canShowInterstitial(
                sessionDurationSeconds = 90L,
                adsEnabled = true,
                nowMs = now,
                lastShownMs = now - 60_000L,
                recentShownTimestampsMs = listOf(now - 60_000L)
            )
        )
        // After 120s cooldown & >= 15s session -> allowed
        assertTrue(
            AdManager.canShowInterstitial(
                sessionDurationSeconds = 30L,
                adsEnabled = true,
                nowMs = now,
                lastShownMs = now - 130_000L,
                recentShownTimestampsMs = listOf(now - 130_000L)
            )
        )
        // Browser close requires >= 60s browsing session
        assertFalse(
            AdManager.canShowInterstitial(
                sessionDurationSeconds = 45L,
                adsEnabled = true,
                nowMs = now,
                lastShownMs = 0L,
                minDurationSeconds = AdManager.MIN_BROWSER_SESSION_SECONDS,
                recentShownTimestampsMs = emptyList()
            )
        )
        assertTrue(
            AdManager.canShowInterstitial(
                sessionDurationSeconds = 75L,
                adsEnabled = true,
                nowMs = now,
                lastShownMs = 0L,
                minDurationSeconds = AdManager.MIN_BROWSER_SESSION_SECONDS,
                recentShownTimestampsMs = emptyList()
            )
        )
        // Hourly soft cap of 6 reached -> blocked
        val sixRecent = (1..AdManager.MAX_INTERSTITIALS_PER_HOUR).map { i -> now - (i * 300_000L) }
        assertFalse(
            AdManager.canShowInterstitial(
                sessionDurationSeconds = 120L,
                adsEnabled = true,
                nowMs = now,
                lastShownMs = now - 300_000L,
                recentShownTimestampsMs = sixRecent
            )
        )
    }
}
