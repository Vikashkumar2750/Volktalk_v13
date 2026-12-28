package com.example.data.audio

import android.util.Log
import android.util.SparseArray
import com.oney.WebRTCModule.WebRTCModule
import org.webrtc.AudioTrack
import org.webrtc.MediaStreamTrack
import org.webrtc.PeerConnection

/**
 * Turns one person's voice up, down or off on this phone only.
 *
 * Jitsi's Android SDK has no public call for this, so the mixer reaches the incoming WebRTC audio
 * tracks directly. Nothing is sent to the other person, who keeps talking to everyone else.
 */
object RemoteVoiceMixer {
    private const val TAG = "RemoteVoiceMixer"

    /**
     * Applies [volumeByParticipantId] (Jitsi participant id to 0f..1f) to the tracks that exist now.
     * Tracks that arrive later start at full volume, so callers repeat this while someone is muted.
     */
    fun apply(volumeByParticipantId: Map<String, Float>) {
        if (volumeByParticipantId.isEmpty()) return
        runCatching {
            // The peer connections may only be touched on the WebRTC module's own thread.
            runOnWebRtcThread { applyOnWebRtcThread(volumeByParticipantId) }
        }.onFailure { err -> Log.w(TAG, "Could not reach WebRTC: ${err.message}") }
    }

    /**
     * Maps each incoming audio track id to the Jitsi participant id that sent it. Jitsi names every
     * stream `<participantId>-audio-<index>...` in the session description.
     */
    internal fun audioTrackOwners(remoteDescription: String): Map<String, String> {
        val owners = mutableMapOf<String, String>()
        var inAudioSection = false
        remoteDescription.lineSequence().forEach { rawLine ->
            val line = rawLine.trim()
            if (line.startsWith("m=")) inAudioSection = line.startsWith("m=audio")
            if (!inAudioSection) return@forEach
            val match = AUDIO_MSID.find(line) ?: return@forEach
            owners[match.groupValues[2]] = match.groupValues[1]
        }
        return owners
    }

    private val AUDIO_MSID = Regex("""^a=(?:ssrc:\d+ )?msid:([^\s-]+)-audio-\S* (\S+)""")

    private fun applyOnWebRtcThread(volumeByParticipantId: Map<String, Float>) {
        runCatching {
            val module = findWebRtcModule() ?: return
            val observers = PEER_CONNECTIONS.get(module) as SparseArray<*>
            for (index in 0 until observers.size()) {
                val observer = observers.valueAt(index) ?: continue
                val connection = GET_PEER_CONNECTION.invoke(observer) as? PeerConnection ?: continue
                val owners = audioTrackOwners(connection.remoteDescription?.description.orEmpty())
                @Suppress("UNCHECKED_CAST")
                val tracks = REMOTE_TRACKS.get(observer) as Map<String, MediaStreamTrack>
                owners.forEach { (trackId, participantId) ->
                    val volume = volumeByParticipantId[participantId] ?: return@forEach
                    (tracks[trackId] as? AudioTrack)?.setVolume(volume.coerceIn(0f, 1f).toDouble())
                }
            }
        }.onFailure { err -> Log.w(TAG, "Could not change a participant's volume: ${err.message}") }
    }

    private fun findWebRtcModule(): WebRTCModule? =
        GET_NATIVE_MODULE.invoke(null, WebRTCModule::class.java) as? WebRTCModule

    private fun runOnWebRtcThread(action: Runnable) {
        RUN_ON_EXECUTOR.invoke(null, action)
    }

    // These members are not public in the SDK. RemoteVoiceMixerTest fails if an SDK update moves them.
    private val GET_NATIVE_MODULE by lazy {
        Class.forName("org.jitsi.meet.sdk.ReactInstanceManagerHolder")
            .getDeclaredMethod("getNativeModule", Class::class.java)
            .apply { isAccessible = true }
    }
    private val RUN_ON_EXECUTOR by lazy {
        Class.forName("com.oney.WebRTCModule.ThreadUtils")
            .getDeclaredMethod("runOnExecutor", Runnable::class.java)
            .apply { isAccessible = true }
    }
    private val PEER_CONNECTIONS by lazy {
        WebRTCModule::class.java.getDeclaredField("mPeerConnectionObservers").apply { isAccessible = true }
    }
    private val OBSERVER_CLASS by lazy { Class.forName("com.oney.WebRTCModule.PeerConnectionObserver") }
    private val GET_PEER_CONNECTION by lazy {
        OBSERVER_CLASS.getDeclaredMethod("getPeerConnection").apply { isAccessible = true }
    }
    private val REMOTE_TRACKS by lazy {
        OBSERVER_CLASS.getDeclaredField("remoteTracks").apply { isAccessible = true }
    }

    /** Throws if the bundled SDK no longer has the members the mixer needs. */
    internal fun checkSdkSupport() {
        GET_NATIVE_MODULE
        RUN_ON_EXECUTOR
        PEER_CONNECTIONS
        GET_PEER_CONNECTION
        REMOTE_TRACKS
    }
}
