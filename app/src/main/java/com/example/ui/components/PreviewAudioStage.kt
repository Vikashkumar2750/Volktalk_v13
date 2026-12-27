package com.example.ui.components

import com.example.data.jitsi.JitsiSessionPhase

/** How long the preview waits for audio before it offers a retry. */
const val PREVIEW_AUDIO_SLOW_AFTER_MS = 10_000L

/** What the room preview screen tells the user about their audio connection. */
enum class PreviewAudioStage {
    /** The user may not enter this room, so no audio is connected. */
    LOCKED,
    CONNECTING,
    READY,
    /** Still trying, but long enough that the user should get a choice. */
    SLOW,
    FAILED
}

fun resolvePreviewAudioStage(
    canEnter: Boolean,
    phase: JitsiSessionPhase,
    isSlow: Boolean
): PreviewAudioStage = when {
    !canEnter -> PreviewAudioStage.LOCKED
    phase == JitsiSessionPhase.CONNECTED -> PreviewAudioStage.READY
    phase == JitsiSessionPhase.ERROR || phase == JitsiSessionPhase.TERMINATED -> PreviewAudioStage.FAILED
    isSlow -> PreviewAudioStage.SLOW
    else -> PreviewAudioStage.CONNECTING
}

/** Fill of the ring around the user's avatar, following real connection steps rather than a timer. */
fun previewAudioProgress(phase: JitsiSessionPhase, handshakeStarted: Boolean): Float = when {
    phase == JitsiSessionPhase.CONNECTED -> 1f
    phase == JitsiSessionPhase.CONNECTING && handshakeStarted -> 0.75f
    phase == JitsiSessionPhase.CONNECTING -> 0.4f
    else -> 0.12f
}
