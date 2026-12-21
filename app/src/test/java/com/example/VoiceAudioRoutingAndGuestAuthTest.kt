package com.example

import android.media.AudioDeviceInfo
import com.example.data.audio.VoiceAudioEngine
import com.example.data.jitsi.JitsiConferenceBridge
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceAudioRoutingAndGuestAuthTest {

    @Test
    fun externalHeadsetDetection_identifiesBluetoothAndWiredProperly() {
        assertTrue(VoiceAudioEngine.isBluetoothHeadsetType(AudioDeviceInfo.TYPE_BLUETOOTH_SCO))
        assertTrue(VoiceAudioEngine.isBluetoothHeadsetType(AudioDeviceInfo.TYPE_BLUETOOTH_A2DP))
        assertTrue(VoiceAudioEngine.isWiredOrUsbHeadsetType(AudioDeviceInfo.TYPE_WIRED_HEADSET))
        assertTrue(VoiceAudioEngine.isWiredOrUsbHeadsetType(AudioDeviceInfo.TYPE_WIRED_HEADPHONES))
        assertTrue(VoiceAudioEngine.isWiredOrUsbHeadsetType(AudioDeviceInfo.TYPE_USB_DEVICE))

        assertTrue(VoiceAudioEngine.isExternalHeadsetType(AudioDeviceInfo.TYPE_BLUETOOTH_SCO))
        assertTrue(VoiceAudioEngine.isExternalHeadsetType(AudioDeviceInfo.TYPE_WIRED_HEADSET))

        assertFalse(VoiceAudioEngine.isExternalHeadsetType(AudioDeviceInfo.TYPE_BUILTIN_SPEAKER))
        assertFalse(VoiceAudioEngine.isExternalHeadsetType(AudioDeviceInfo.TYPE_BUILTIN_EARPIECE))
    }

    @Test
    fun externalHeadsetPriority_prefersBidirectionalVoiceHeadsetsOverA2dp() {
        val sco = VoiceAudioEngine.externalHeadsetPriority(AudioDeviceInfo.TYPE_BLUETOOTH_SCO)
        val wiredHeadset = VoiceAudioEngine.externalHeadsetPriority(AudioDeviceInfo.TYPE_WIRED_HEADSET)
        val wiredHeadphones = VoiceAudioEngine.externalHeadsetPriority(AudioDeviceInfo.TYPE_WIRED_HEADPHONES)
        val a2dp = VoiceAudioEngine.externalHeadsetPriority(AudioDeviceInfo.TYPE_BLUETOOTH_A2DP)

        assertTrue(sco < wiredHeadset)
        assertTrue(wiredHeadset < wiredHeadphones)
        assertTrue(wiredHeadphones < a2dp)
        assertEquals(Int.MAX_VALUE, VoiceAudioEngine.externalHeadsetPriority(AudioDeviceInfo.TYPE_BUILTIN_SPEAKER))
    }

    @Test
    fun resolveAudioOutputLabel_returnsClearUserFacingLabels() {
        assertEquals(
            "Bluetooth",
            VoiceAudioEngine.resolveAudioOutputLabel(AudioDeviceInfo.TYPE_BLUETOOTH_SCO, speakerOn = false)
        )
        assertEquals(
            "Earphones",
            VoiceAudioEngine.resolveAudioOutputLabel(AudioDeviceInfo.TYPE_WIRED_HEADSET, speakerOn = false)
        )
        assertEquals(
            "Loudspeaker",
            VoiceAudioEngine.resolveAudioOutputLabel(null, speakerOn = true)
        )
        assertEquals(
            "Earpiece",
            VoiceAudioEngine.resolveAudioOutputLabel(null, speakerOn = false)
        )
    }

    @Test
    fun fastUnmuteVerifyDelays_startAt30msAndAreStrictlyAscending() {
        val delays = JitsiConferenceBridge.FAST_UNMUTE_VERIFY_DELAYS_MS
        assertTrue(delays.isNotEmpty())
        assertEquals(30L, delays.first())
        assertEquals(delays.sorted(), delays)
    }
}
