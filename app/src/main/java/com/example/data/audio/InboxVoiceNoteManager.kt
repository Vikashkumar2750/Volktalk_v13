package com.example.data.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.util.Base64
import android.util.Log
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class RecordedVoiceNote(
    val audioBase64: String,
    val durationMs: Long,
    val mimeType: String = "audio/mp4"
)

data class VoiceNotePlaybackState(
    val activeMessageId: String? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L
) {
    val progress: Float
        get() = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
}

/**
 * Pure formatting and validation helpers for Inbox Voice Notes (JVM-testable).
 */
object InboxVoiceNoteHelper {
    const val MIN_DURATION_MS = 600L
    const val MAX_DURATION_MS = 60_000L
    const val MAX_BASE64_CHARS = 320_000

    fun formatDurationMs(durationMs: Long): String {
        val totalSeconds = (durationMs.coerceAtLeast(0L) / 1000L)
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        return "%d:%02d".format(minutes, seconds)
    }

    fun isValidVoicePayload(base64: String, durationMs: Long): Boolean {
        return base64.isNotBlank() &&
            base64.length <= MAX_BASE64_CHARS &&
            durationMs in MIN_DURATION_MS..MAX_DURATION_MS
    }
}

/**
 * Manages hold-to-record compressed AAC (.m4a) voice notes and inline MediaPlayer playback
 * for 1-to-1 Inbox Chat without requiring external storage permissions.
 *
 * Audio encoding profile: MPEG-4 / AAC-LC mono @ 16 kHz, 24 kbps (~3 KB/sec).
 * A 60-second voice message encodes to ~180 KB raw (~240 KB Base64), fitting safely
 * inside Firestore's document limit with instant playback from app cache.
 */
class InboxVoiceNoteManager(
    private val appContext: Context
) {
    companion object {
        private const val TAG = "InboxVoiceNoteManager"
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var recorder: MediaRecorder? = null
    private var recordingFile: File? = null
    private var recordingStartedAtMs: Long = 0L
    private var recorderTickerJob: Job? = null

    private var mediaPlayer: MediaPlayer? = null
    private var playbackTickerJob: Job? = null

    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    private val _recordingElapsedMs = MutableStateFlow(0L)
    val recordingElapsedMs: StateFlow<Long> = _recordingElapsedMs.asStateFlow()

    private val _recordingAmplitude = MutableStateFlow(0f)
    val recordingAmplitude: StateFlow<Float> = _recordingAmplitude.asStateFlow()

    private val _playbackState = MutableStateFlow(VoiceNotePlaybackState())
    val playbackState: StateFlow<VoiceNotePlaybackState> = _playbackState.asStateFlow()

    /**
     * Starts recording a voice message. Automatically stops and invokes [onAutoMaxReached]
     * if the user holds the mic past [InboxVoiceNoteHelper.MAX_DURATION_MS].
     */
    fun startRecording(
        onAutoMaxReached: (RecordedVoiceNote) -> Unit = {}
    ): Boolean {
        stopPlayback()
        cancelRecording()

        val outFile = File(appContext.cacheDir, "inbox_voice_rec_${System.currentTimeMillis()}.m4a")
        return try {
            val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(appContext)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            mr.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioChannels(1)
                setAudioSamplingRate(16_000)
                setAudioEncodingBitRate(24_000)
                setMaxDuration(InboxVoiceNoteHelper.MAX_DURATION_MS.toInt())
                setOutputFile(outFile.absolutePath)
                prepare()
                start()
            }
            recorder = mr
            recordingFile = outFile
            recordingStartedAtMs = System.currentTimeMillis()
            _isRecording.value = true
            _recordingElapsedMs.value = 0L
            _recordingAmplitude.value = 0.1f

            recorderTickerJob?.cancel()
            recorderTickerJob = scope.launch {
                while (isActive && _isRecording.value) {
                    val elapsed = (System.currentTimeMillis() - recordingStartedAtMs).coerceAtLeast(0L)
                    _recordingElapsedMs.value = elapsed
                    val amp = runCatching { recorder?.maxAmplitude ?: 0 }.getOrDefault(0)
                    _recordingAmplitude.value = (amp / 18_000f).coerceIn(0.08f, 1f)
                    if (elapsed >= InboxVoiceNoteHelper.MAX_DURATION_MS) {
                        val completed = stopRecordingAndEncode()
                        if (completed != null) {
                            onAutoMaxReached(completed)
                        }
                        break
                    }
                    delay(80L)
                }
            }
            true
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to start voice note recording", t)
            runCatching { outFile.delete() }
            cleanupRecorderInternal()
            false
        }
    }

    /**
     * Stops active recording and returns Base64-encoded AAC audio if valid (>= 600ms and under size cap).
     * Returns null if too short or failed.
     */
    fun stopRecordingAndEncode(): RecordedVoiceNote? {
        if (!_isRecording.value && recorder == null) return null
        val file = recordingFile
        val elapsedMs = (System.currentTimeMillis() - recordingStartedAtMs).coerceAtLeast(0L)
        recorderTickerJob?.cancel()
        recorderTickerJob = null
        _isRecording.value = false
        _recordingAmplitude.value = 0f

        val activeRecorder = recorder
        recorder = null
        recordingFile = null

        var stopSucceeded = false
        try {
            activeRecorder?.stop()
            stopSucceeded = true
        } catch (t: Throwable) {
            Log.w(TAG, "MediaRecorder.stop failed (likely very short tap)", t)
        } finally {
            runCatching { activeRecorder?.reset() }
            runCatching { activeRecorder?.release() }
        }

        if (!stopSucceeded || file == null || !file.exists()) {
            runCatching { file?.delete() }
            _recordingElapsedMs.value = 0L
            return null
        }

        return try {
            val bytes = file.readBytes()
            runCatching { file.delete() }
            _recordingElapsedMs.value = 0L
            if (elapsedMs < InboxVoiceNoteHelper.MIN_DURATION_MS || bytes.isEmpty()) {
                null
            } else {
                val base64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                if (base64.length > InboxVoiceNoteHelper.MAX_BASE64_CHARS) {
                    Log.w(TAG, "Voice note exceeded Base64 size cap: ${base64.length}")
                    null
                } else {
                    RecordedVoiceNote(
                        audioBase64 = base64,
                        durationMs = elapsedMs.coerceIn(
                            InboxVoiceNoteHelper.MIN_DURATION_MS,
                            InboxVoiceNoteHelper.MAX_DURATION_MS
                        ),
                        mimeType = "audio/mp4"
                    )
                }
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to encode recorded voice note", t)
            runCatching { file.delete() }
            _recordingElapsedMs.value = 0L
            null
        }
    }

    fun cancelRecording() {
        recorderTickerJob?.cancel()
        recorderTickerJob = null
        val activeRecorder = recorder
        val file = recordingFile
        recorder = null
        recordingFile = null
        _isRecording.value = false
        _recordingElapsedMs.value = 0L
        _recordingAmplitude.value = 0f
        runCatching { activeRecorder?.stop() }
        runCatching { activeRecorder?.reset() }
        runCatching { activeRecorder?.release() }
        runCatching { file?.delete() }
    }

    private fun cleanupRecorderInternal() {
        recorderTickerJob?.cancel()
        recorderTickerJob = null
        runCatching { recorder?.reset() }
        runCatching { recorder?.release() }
        recorder = null
        recordingFile = null
        _isRecording.value = false
        _recordingElapsedMs.value = 0L
        _recordingAmplitude.value = 0f
    }

    fun togglePlayback(
        messageId: String,
        audioBase64: String,
        fallbackDurationMs: Long
    ) {
        if (audioBase64.isBlank()) return
        val current = _playbackState.value
        val existingPlayer = mediaPlayer

        // Pause or resume the currently loaded message
        if (current.activeMessageId == messageId && existingPlayer != null) {
            if (current.isPlaying) {
                runCatching { existingPlayer.pause() }
                playbackTickerJob?.cancel()
                _playbackState.value = current.copy(isPlaying = false)
            } else {
                runCatching { existingPlayer.start() }
                _playbackState.value = current.copy(isPlaying = true)
                startPlaybackTicker(messageId)
            }
            return
        }

        // Start a new voice message playback
        stopPlayback()
        try {
            val safeId = messageId.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(48)
            val cacheFile = File(appContext.cacheDir, "inbox_voice_play_$safeId.m4a")
            if (!cacheFile.exists() || cacheFile.length() == 0L) {
                val bytes = Base64.decode(audioBase64, Base64.DEFAULT)
                cacheFile.writeBytes(bytes)
            }
            val player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                setDataSource(cacheFile.absolutePath)
                prepare()
                setOnCompletionListener {
                    stopPlayback()
                }
                setOnErrorListener { _, _, _ ->
                    stopPlayback()
                    true
                }
                start()
            }
            mediaPlayer = player
            val realDuration = runCatching { player.duration.toLong() }.getOrDefault(0L)
                .takeIf { it > 0L } ?: fallbackDurationMs.coerceAtLeast(1000L)
            _playbackState.value = VoiceNotePlaybackState(
                activeMessageId = messageId,
                isPlaying = true,
                positionMs = 0L,
                durationMs = realDuration
            )
            startPlaybackTicker(messageId)
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to play voice note $messageId", t)
            stopPlayback()
        }
    }

    private fun startPlaybackTicker(messageId: String) {
        playbackTickerJob?.cancel()
        playbackTickerJob = scope.launch {
            while (isActive) {
                val player = mediaPlayer ?: break
                val playing = runCatching { player.isPlaying }.getOrDefault(false)
                val pos = runCatching { player.currentPosition.toLong() }.getOrDefault(0L)
                val dur = runCatching { player.duration.toLong() }.getOrDefault(_playbackState.value.durationMs)
                    .coerceAtLeast(1L)
                if (_playbackState.value.activeMessageId != messageId) break
                _playbackState.value = VoiceNotePlaybackState(
                    activeMessageId = messageId,
                    isPlaying = playing,
                    positionMs = pos.coerceIn(0L, dur),
                    durationMs = dur
                )
                if (!playing) break
                delay(75L)
            }
        }
    }

    fun stopPlayback() {
        playbackTickerJob?.cancel()
        playbackTickerJob = null
        val player = mediaPlayer
        mediaPlayer = null
        runCatching {
            if (player?.isPlaying == true) player.stop()
        }
        runCatching { player?.reset() }
        runCatching { player?.release() }
        _playbackState.value = VoiceNotePlaybackState()
    }

    fun release() {
        cancelRecording()
        stopPlayback()
        scope.cancel()
    }
}
