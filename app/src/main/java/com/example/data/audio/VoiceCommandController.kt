package com.example.data.audio

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.speech.RecognitionListener
import android.speech.RecognitionSupport
import android.speech.RecognitionSupportCallback
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import java.io.IOException
import java.util.Locale
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

enum class VoiceCommandAction {
    MUTE_SELF,
    UNMUTE_SELF
}

/**
 * Silent, zero-beep hands-free wake-word listener for:
 *   - "Voktalk mute me"   -> MUTE_SELF
 *   - "Voktalk unmute me" -> UNMUTE_SELF
 *
 * CRITICAL AUDIO-QUALITY GUARANTEE:
 * - NEVER uses Google's cloud/system `SpeechRecognizer.createSpeechRecognizer(...)`, because that
 *   plays an audible start/stop beep and steals Android AudioFocus & mic capture from Jitsi WebRTC.
 * - Runs ONLY on Android 13+ (API 33+) via `SpeechRecognizer.createOnDeviceSpeechRecognizer(...)`
 *   fed exclusively through our same-UID `VoiceAudioEngine` PCM pipe (`EXTRA_AUDIO_SOURCE` +
 *   `EXTRA_SEGMENTED_SESSION`), and ONLY after `checkRecognitionSupport(...)` confirms an on-device
 *   language pack is actually installed.
 * - If the device lacks an installed on-device pack (or is below Android 13), it triggers a single
 *   silent background model download if supported and exits cleanly with zero audio interruption.
 * - Strictly requires the "voktalk" wake word so normal conversation NEVER triggers mute/unmute.
 */
class VoiceCommandController(
    context: Context,
    private val onCommand: (VoiceCommandAction) -> Unit,
    private val onUnavailable: (String) -> Unit = {},
    private val onPipeActiveChanged: (Boolean) -> Unit = {}
) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())

    private var recognizer: SpeechRecognizer? = null
    private var installedLanguage: String? = null
    private var isRunning = false
    private var isListeningNow = false
    private var pipeActive = false
    private var hardErrorCount = 0

    private var lastCommandAction: VoiceCommandAction? = null
    private var lastCommandElapsedMs: Long = 0L
    private var lastProcessedTranscript: String = ""

    // Non-blocking PCM queue fed by VoiceAudioEngine (16 kHz, mono, 16-bit LE, 20ms frames)
    private val pcmQueue = ArrayBlockingQueue<ByteArray>(PCM_QUEUE_CAPACITY)
    private val writerActive = AtomicBoolean(false)

    @Volatile
    private var pipeWritePfd: ParcelFileDescriptor? = null
    private var pipeWriterThread: Thread? = null

    private val restartRunnable = Runnable {
        if (isRunning && installedLanguage != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                beginOnDevicePipeListening()
            }
        }
    }

    /**
     * Receives 16 kHz mono 16-bit PCM frames from VoiceAudioEngine's AudioRecord thread.
     * Strictly non-blocking so WebRTC / VAD capture is never delayed.
     */
    fun offerPcmFrame(samples: ShortArray, count: Int) {
        if (!isRunning || !pipeActive || count <= 0) return
        val bytes = ByteArray(count * 2)
        for (i in 0 until count) {
            val s = samples[i].toInt()
            bytes[i * 2] = (s and 0xFF).toByte()
            bytes[i * 2 + 1] = ((s ushr 8) and 0xFF).toByte()
        }
        if (!pcmQueue.offer(bytes)) {
            pcmQueue.poll()
            pcmQueue.offer(bytes)
        }
    }

    fun start(): Boolean {
        val hasPerm = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasPerm) {
            notifyPipeActive(false)
            onUnavailable("Microphone permission is required for voice commands.")
            return false
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            // Below Android 13, EXTRA_AUDIO_SOURCE pipe is unavailable; never use cloud SpeechRecognizer
            // because it beeps and interrupts Jitsi WebRTC call audio.
            notifyPipeActive(false)
            return false
        }
        if (!SpeechRecognizer.isOnDeviceRecognitionAvailable(appContext)) {
            notifyPipeActive(false)
            return false
        }
        mainHandler.post {
            if (isRunning) return@post
            isRunning = true
            hardErrorCount = 0
            lastProcessedTranscript = ""
            verifyOnDevicePackAndStart()
        }
        return true
    }

    fun stop() {
        mainHandler.post {
            stopInternal()
        }
    }

    fun destroy() {
        mainHandler.post {
            stopInternal()
        }
    }

    private fun notifyPipeActive(active: Boolean) {
        if (pipeActive != active) {
            pipeActive = active
            onPipeActiveChanged(active)
        }
    }

    private fun stopInternal() {
        isRunning = false
        isListeningNow = false
        installedLanguage = null
        mainHandler.removeCallbacks(restartRunnable)
        stopAudioPipe()
        destroyRecognizer()
        notifyPipeActive(false)
    }

    private fun destroyRecognizer() {
        try {
            recognizer?.cancel()
        } catch (_: Throwable) {
        }
        try {
            recognizer?.destroy()
        } catch (_: Throwable) {
        }
        recognizer = null
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private fun verifyOnDevicePackAndStart() {
        if (!isRunning) return
        val sr = try {
            SpeechRecognizer.createOnDeviceSpeechRecognizer(appContext)
        } catch (t: Throwable) {
            Log.w(TAG, "createOnDeviceSpeechRecognizer failed: ${t.message}")
            stopInternal()
            return
        }
        recognizer = sr
        sr.setRecognitionListener(listener)

        val probeIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
        }
        try {
            sr.checkRecognitionSupport(
                probeIntent,
                appContext.mainExecutor,
                object : RecognitionSupportCallback {
                    override fun onSupportResult(recognitionSupport: RecognitionSupport) {
                        if (!isRunning || recognizer !== sr) return
                        val installed = recognitionSupport.installedOnDeviceLanguages
                        val pickedInstalled = pickBestEnglishLocale(installed)
                        if (pickedInstalled != null) {
                            installedLanguage = pickedInstalled
                            notifyPipeActive(true)
                            beginOnDevicePipeListening()
                            return
                        }

                        // No English pack installed yet — request a single silent background download
                        // if supported, then stop cleanly so Jitsi audio is NEVER interrupted.
                        val downloadable = pickBestEnglishLocale(
                            recognitionSupport.supportedOnDeviceLanguages
                        ) ?: pickBestEnglishLocale(
                            recognitionSupport.pendingOnDeviceLanguages
                        )
                        if (downloadable != null && modelDownloadRequested.compareAndSet(false, true)) {
                            try {
                                val dlIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, downloadable)
                                }
                                sr.triggerModelDownload(dlIntent)
                                Log.d(TAG, "Triggered silent on-device speech pack download for $downloadable")
                            } catch (t: Throwable) {
                                Log.w(TAG, "triggerModelDownload failed: ${t.message}")
                            }
                        }
                        stopInternal()
                    }

                    override fun onError(error: Int) {
                        Log.w(TAG, "checkRecognitionSupport failed with error=$error")
                        stopInternal()
                    }
                }
            )
        } catch (t: Throwable) {
            Log.w(TAG, "checkRecognitionSupport threw: ${t.message}")
            stopInternal()
        }
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private fun beginOnDevicePipeListening() {
        if (!isRunning || isListeningNow) return
        val lang = installedLanguage ?: run {
            stopInternal()
            return
        }
        val sr = recognizer ?: run {
            stopInternal()
            return
        }

        val readPfd = startAudioPipe()
        if (readPfd == null) {
            stopInternal()
            return
        }

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            putExtra(RecognizerIntent.EXTRA_SEGMENTED_SESSION, RecognizerIntent.EXTRA_AUDIO_SOURCE)
            putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE, readPfd)
            putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_CHANNEL_COUNT, 1)
            putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_ENCODING, AudioFormat.ENCODING_PCM_16BIT)
            putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_SAMPLING_RATE, PCM_SAMPLE_RATE)
        }

        try {
            isListeningNow = true
            sr.startListening(intent)
        } catch (t: Throwable) {
            Log.w(TAG, "startListening(on-device pipe) failed: ${t.message}")
            isListeningNow = false
            stopAudioPipe()
            try {
                readPfd.close()
            } catch (_: Throwable) {
            }
            stopInternal()
        }
    }

    private fun startAudioPipe(): ParcelFileDescriptor? {
        stopAudioPipe()
        return try {
            val pair = ParcelFileDescriptor.createPipe()
            val readPfd = pair[0]
            val writePfd = pair[1]
            pipeWritePfd = writePfd
            pcmQueue.clear()
            writerActive.set(true)

            val thread = Thread({
                try {
                    ParcelFileDescriptor.AutoCloseOutputStream(writePfd).use { out ->
                        while (writerActive.get()) {
                            val chunk = pcmQueue.poll(120, TimeUnit.MILLISECONDS) ?: continue
                            out.write(chunk)
                        }
                    }
                } catch (_: IOException) {
                    // Expected when SpeechRecognizer closes its read end on session end/cancel.
                } catch (_: InterruptedException) {
                } finally {
                    writerActive.set(false)
                }
            }, "VoktalkSpeechPipeWriter").apply {
                isDaemon = true
                start()
            }
            pipeWriterThread = thread
            readPfd
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to create audio pipe: ${t.message}")
            null
        }
    }

    private fun stopAudioPipe() {
        writerActive.set(false)
        pcmQueue.clear()
        val t = pipeWriterThread
        pipeWriterThread = null
        t?.interrupt()
        val w = pipeWritePfd
        pipeWritePfd = null
        try {
            w?.close()
        } catch (_: Throwable) {
        }
    }

    private fun scheduleQuietRestart(delayMs: Long) {
        if (!isRunning || installedLanguage == null) return
        mainHandler.removeCallbacks(restartRunnable)
        mainHandler.postDelayed(restartRunnable, delayMs)
    }

    private fun handleTranscriptCandidates(candidates: List<String>, isFinal: Boolean) {
        if (candidates.isEmpty()) return
        val topNormalized = normalizeTranscript(candidates.first())
        if (topNormalized.isBlank()) return

        // Avoid re-triggering on identical partial transcripts emitted back-to-back in a segmented session
        if (!isFinal && topNormalized == lastProcessedTranscript) return

        val action = parseVoiceCommand(candidates) ?: return
        val now = SystemClock.elapsedRealtime()
        val elapsed = now - lastCommandElapsedMs
        val isDuplicateSameAction = lastCommandAction == action && elapsed < COMMAND_DEBOUNCE_MS
        val isTooSoonAnyAction = elapsed < ANY_COMMAND_COOLDOWN_MS
        if (isDuplicateSameAction || isTooSoonAnyAction) return

        lastCommandAction = action
        lastCommandElapsedMs = now
        lastProcessedTranscript = topNormalized
        onCommand(action)
    }

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            hardErrorCount = 0
        }

        override fun onBeginningOfSpeech() = Unit
        override fun onRmsChanged(rmsdB: Float) = Unit
        override fun onBufferReceived(buffer: ByteArray?) = Unit
        override fun onEndOfSpeech() = Unit

        override fun onError(error: Int) {
            isListeningNow = false
            stopAudioPipe()
            if (!isRunning) return

            val isTransientSilence = error == SpeechRecognizer.ERROR_NO_MATCH ||
                error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT

            if (isTransientSilence) {
                scheduleQuietRestart(SILENCE_RESTART_DELAY_MS)
                return
            }

            hardErrorCount += 1
            Log.w(TAG, "On-device voice command error=$error (hardCount=$hardErrorCount)")
            if (hardErrorCount >= MAX_HARD_ERRORS_BEFORE_STOP || isFatalError(error)) {
                // Stop cleanly without ever falling back to cloud SpeechRecognizer (no beeps / no mic steal).
                stopInternal()
            } else {
                scheduleQuietRestart(HARD_ERROR_RETRY_DELAY_MS)
            }
        }

        override fun onResults(results: Bundle?) {
            isListeningNow = false
            hardErrorCount = 0
            stopAudioPipe()
            val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
            handleTranscriptCandidates(matches, isFinal = true)
            lastProcessedTranscript = ""
            scheduleQuietRestart(POST_RESULT_RESTART_DELAY_MS)
        }

        override fun onSegmentResults(segmentResults: Bundle) {
            hardErrorCount = 0
            val matches = segmentResults.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
            handleTranscriptCandidates(matches, isFinal = true)
            lastProcessedTranscript = ""
        }

        override fun onEndOfSegmentedSession() {
            isListeningNow = false
            stopAudioPipe()
            lastProcessedTranscript = ""
            scheduleQuietRestart(POST_RESULT_RESTART_DELAY_MS)
        }

        override fun onPartialResults(partialResults: Bundle?) {
            val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
            handleTranscriptCandidates(matches, isFinal = false)
        }

        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }

    private fun isFatalError(error: Int): Boolean {
        return error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ||
            error == SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED ||
            error == SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ||
            error == SpeechRecognizer.ERROR_AUDIO ||
            error == SpeechRecognizer.ERROR_CANNOT_CHECK_SUPPORT ||
            error == SpeechRecognizer.ERROR_TOO_MANY_REQUESTS
    }

    companion object {
        private const val TAG = "VoktalkVoiceCmd"
        private const val PCM_SAMPLE_RATE = 16_000
        private const val PCM_QUEUE_CAPACITY = 64
        private const val COMMAND_DEBOUNCE_MS = 1_800L
        private const val ANY_COMMAND_COOLDOWN_MS = 900L
        private const val SILENCE_RESTART_DELAY_MS = 650L
        private const val POST_RESULT_RESTART_DELAY_MS = 350L
        private const val HARD_ERROR_RETRY_DELAY_MS = 1_500L
        private const val MAX_HARD_ERRORS_BEFORE_STOP = 2

        private val modelDownloadRequested = AtomicBoolean(false)

        private val PREFERRED_ENGLISH_LOCALES = listOf("en-IN", "en-US", "en-GB", "en")

        internal fun pickBestEnglishLocale(available: List<String>): String? {
            if (available.isEmpty()) return null
            for (pref in PREFERRED_ENGLISH_LOCALES) {
                val exact = available.firstOrNull { it.equals(pref, ignoreCase = true) }
                if (exact != null) return exact
            }
            return available.firstOrNull {
                it.lowercase(Locale.ROOT).startsWith("en")
            }
        }

        // Strict "voktalk" wake-word prefixes (including close phonetic ASR transcriptions & Devanagari)
        private val WAKE_PREFIXES = listOf(
            "voktalk",
            "vok talk",
            "voctalk",
            "voc talk",
            "walktalk",
            "walk talk",
            "vocktalk",
            "vock talk",
            "waktalk",
            "wak talk",
            "voketalk",
            "voke talk",
            "voktok",
            "vok tok",
            "vock tok",
            "worktalk",
            "work talk",
            "वॉकटॉक",
            "वॉक टॉक",
            "वोक्टॉक",
            "वोक टॉक"
        )

        private val FILLER_TOKENS = setOf("please", "plz", "hey", "now", "app", "जरा", "प्लीज")

        private val UNMUTE_SUFFIXES = listOf(
            "unmute my mic",
            "un mute my mic",
            "on mute my mic",
            "unmute me",
            "un mute me",
            "on mute me",
            "unmute mic",
            "un mute mic",
            "unmute",
            "un mute",
            "mic on",
            "अनम्यूट मी",
            "अनम्यूट माइक",
            "अनम्यूट",
            "माइक ऑन"
        )

        private val MUTE_SUFFIXES = listOf(
            "mute my mic",
            "mute me",
            "mute mic",
            "mute",
            "mic off",
            "mic band",
            "म्यूट मी",
            "म्यूट माइक",
            "म्यूट",
            "माइक बंद"
        )

        internal fun normalizeTranscript(raw: String): String {
            return raw
                .lowercase(Locale.ROOT)
                .replace(Regex("[^\\p{L}\\p{M}\\p{N}\\s]"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
        }

        /**
         * Parses speech transcripts for explicit wake-word commands ONLY:
         *   "voktalk unmute me" -> UNMUTE_SELF
         *   "voktalk mute me"   -> MUTE_SELF
         *
         * Bare phrases like "mute", "mute me", "unmute me" without the "voktalk" wake word
         * return null so normal room/call conversation NEVER toggles the microphone accidentally.
         *
         * In continuous segmented transcripts containing multiple commands, the latest spoken
         * command wins.
         */
        fun parseVoiceCommand(candidates: List<String>): VoiceCommandAction? {
            if (candidates.isEmpty()) return null
            for (raw in candidates) {
                val action = parseSingleTranscript(raw)
                if (action != null) return action
            }
            return null
        }

        private fun parseSingleTranscript(raw: String): VoiceCommandAction? {
            val normalized = normalizeTranscript(raw)
            if (normalized.isBlank()) return null

            var bestEndIndex = -1
            var bestAction: VoiceCommandAction? = null

            // Scan every occurrence of a wake-word prefix in the transcript
            for (wake in WAKE_PREFIXES) {
                var searchFrom = 0
                while (true) {
                    val idx = indexOfWholePhrase(normalized, wake, searchFrom)
                    if (idx < 0) break
                    val afterWakeStart = idx + wake.length
                    searchFrom = afterWakeStart

                    val tail = normalized.substring(afterWakeStart).trimStart()
                    if (tail.isEmpty()) continue

                    // Allow at most 1 short polite filler word between wake word and action
                    val candidateTails = mutableListOf(tail)
                    val firstSpace = tail.indexOf(' ')
                    if (firstSpace > 0) {
                        val firstWord = tail.substring(0, firstSpace)
                        if (firstWord in FILLER_TOKENS) {
                            val stripped = tail.substring(firstSpace + 1).trimStart()
                            if (stripped.isNotEmpty()) {
                                candidateTails.add(stripped)
                            }
                        }
                    }

                    var matchedAction: VoiceCommandAction? = null
                    var matchedLength = 0

                    // Check UNMUTE suffixes first so "unmute" is never misread as "mute"
                    outer@ for (t in candidateTails) {
                        for (suffix in UNMUTE_SUFFIXES) {
                            if (startsWithWholePhrase(t, suffix)) {
                                matchedAction = VoiceCommandAction.UNMUTE_SELF
                                matchedLength = suffix.length
                                break@outer
                            }
                        }
                        for (suffix in MUTE_SUFFIXES) {
                            if (startsWithWholePhrase(t, suffix)) {
                                matchedAction = VoiceCommandAction.MUTE_SELF
                                matchedLength = suffix.length
                                break@outer
                            }
                        }
                    }

                    if (matchedAction != null) {
                        val endPos = afterWakeStart + matchedLength
                        if (endPos > bestEndIndex || (endPos == bestEndIndex && matchedAction == VoiceCommandAction.UNMUTE_SELF)) {
                            bestEndIndex = endPos
                            bestAction = matchedAction
                        }
                    }
                }
            }

            return bestAction
        }

        private fun indexOfWholePhrase(text: String, phrase: String, startIndex: Int): Int {
            var pos = startIndex
            while (pos <= text.length - phrase.length) {
                val found = text.indexOf(phrase, pos)
                if (found < 0) return -1
                val leftOk = found == 0 || text[found - 1] == ' '
                val rightEnd = found + phrase.length
                val rightOk = rightEnd == text.length || text[rightEnd] == ' '
                if (leftOk && rightOk) return found
                pos = found + 1
            }
            return -1
        }

        private fun startsWithWholePhrase(text: String, phrase: String): Boolean {
            if (!text.startsWith(phrase)) return false
            return text.length == phrase.length || text[phrase.length] == ' '
        }
    }
}
