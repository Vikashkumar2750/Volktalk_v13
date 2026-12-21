package com.example.data.audio

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.media.Ringtone
import android.media.RingtoneManager
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.NoiseSuppressor
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import com.example.data.model.CallSession
import android.provider.OpenableColumns
import android.speech.tts.TextToSpeech
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import java.util.UUID
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.log10
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Handles live Android audio routing (API 31+ setCommunicationDevice + legacy fallback),
 * non-contending mic level telemetry while WebRTC owns VOICE_COMMUNICATION capture,
 * synthesized announcement chimes via AudioTrack, Big Boss "Big Boss is coming!" voice
 * (TextToSpeech + dramatic fanfare + custom uploaded SAF/URL audio via MediaPlayer).
 */
class VoiceAudioEngine(context: Context) {
    /**
     * Stateful adaptive Voice Activity Detector with:
     * 1. Startup ambient calibration window (~200 ms) so ceiling fans/AC/room hum never trigger green.
     * 2. Speech-over-noise-floor onset (3 frames = 60 ms) + sustain hysteresis.
     * 3. Snappy mid-sentence release (~380 ms) so vibration stops promptly the moment the user stops talking.
     * 4. Minimum-statistics anti-stuck tracker that continuously distinguishes modulated human speech
     *    from flat ambient background noise, preventing permanent green lock-up even if room noise rises.
     */
    class ContinuousVoiceActivityDetector(
        initialNoiseFloorRms: Double = 160.0,
        private val farFieldBoost: Boolean = false
    ) {
        private var noiseFloorRms: Double = initialNoiseFloorRms.coerceIn(40.0, 1800.0)
        private var calibrationFramesRemaining: Int = CALIBRATION_FRAMES
        private var calibrationSumRms: Double = 0.0
        private var calibrationCount: Int = 0
        private var isSpeaking: Boolean = false
        private var consecutiveOnsetFrames: Int = 0
        private var lastVoiceDetectedMs: Long = 0L
        private var smoothedLevel: Float = 0f

        // Sliding-window minimum/maximum RMS statistics while speaking to reject steady ambient noise
        private var speakingWindowStartMs: Long = 0L
        private var speakingWindowMinRms: Double = Double.MAX_VALUE
        private var speakingWindowMaxRms: Double = 0.0

        private fun resetSpeakingStats(nowMs: Long) {
            speakingWindowStartMs = nowMs
            speakingWindowMinRms = Double.MAX_VALUE
            speakingWindowMaxRms = 0.0
        }

        fun processFrame(rms: Double, peakAbs: Int, nowMs: Long): Float {
            // Phase 0: Calibrate actual room ambient floor on the first 10 non-zero frames (~200 ms)
            // so starting capture near a fan or AC never causes an immediate false green trigger.
            if (calibrationFramesRemaining > 0) {
                calibrationFramesRemaining -= 1
                if (rms > 2.0) {
                    calibrationSumRms += rms
                    calibrationCount += 1
                    val avg = calibrationSumRms / calibrationCount
                    noiseFloorRms = avg.coerceIn(40.0, 1800.0)
                }
                smoothedLevel = 0f
                return 0f
            }

            val minOnsetFloor = if (farFieldBoost) 135.0 else 260.0
            val onsetMultiplier = if (farFieldBoost) 1.85 else 2.25
            val minSustainFloor = if (farFieldBoost) 85.0 else 155.0
            val sustainMultiplier = if (farFieldBoost) 1.28 else 1.44
            val normSpan = if (farFieldBoost) 1100.0 else 1800.0

            val energy = maxOf(rms, peakAbs * 0.30)
            val onsetThreshold = maxOf(minOnsetFloor, noiseFloorRms * onsetMultiplier).coerceAtMost(2400.0)
            val sustainThreshold = maxOf(minSustainFloor, noiseFloorRms * sustainMultiplier).coerceAtMost(1300.0)

            // Anti-stuck steady-noise detector: real speech dips between syllables/words, while
            // fans/AC/mic hiss remain flat. If 1.4s of "speaking" has low dynamic range or a raised floor,
            // adapt noiseFloorRms upward and immediately unlock to silent.
            if (isSpeaking) {
                if (speakingWindowStartMs == 0L) {
                    resetSpeakingStats(nowMs)
                }
                if (rms < speakingWindowMinRms) speakingWindowMinRms = rms
                if (rms > speakingWindowMaxRms) speakingWindowMaxRms = rms

                if (nowMs - speakingWindowStartMs >= STEADY_NOISE_WINDOW_MS) {
                    val minRms = if (speakingWindowMinRms == Double.MAX_VALUE) rms else speakingWindowMinRms
                    val modRatio = speakingWindowMaxRms / maxOf(minRms, 1.0)
                    val isSteadyUnmodulatedNoise = modRatio < 1.85 && minRms > noiseFloorRms * 1.12
                    if (isSteadyUnmodulatedNoise) {
                        noiseFloorRms = maxOf(noiseFloorRms, minRms * 1.08).coerceIn(40.0, 1800.0)
                        isSpeaking = false
                        consecutiveOnsetFrames = 0
                        smoothedLevel = 0f
                        resetSpeakingStats(nowMs)
                        return 0f
                    } else if (minRms > noiseFloorRms * 1.40) {
                        // Ambient floor rose while user was talking (e.g., fan turned on); track smoothly
                        noiseFloorRms = (noiseFloorRms * 0.72 + minRms * 0.28).coerceIn(40.0, 1800.0)
                    }
                    resetSpeakingStats(nowMs)
                }
            }

            val updatedOnset = maxOf(minOnsetFloor, noiseFloorRms * onsetMultiplier).coerceAtMost(2400.0)
            val updatedSustain = maxOf(minSustainFloor, noiseFloorRms * sustainMultiplier).coerceAtMost(1300.0)

            val detected = if (isSpeaking) {
                energy >= updatedSustain
            } else {
                if (energy >= updatedOnset) {
                    consecutiveOnsetFrames += 1
                    consecutiveOnsetFrames >= ONSET_CONFIRM_FRAMES
                } else {
                    consecutiveOnsetFrames = 0
                    false
                }
            }

            if (detected) {
                if (!isSpeaking) {
                    isSpeaking = true
                    resetSpeakingStats(nowMs)
                    speakingWindowMinRms = rms
                    speakingWindowMaxRms = rms
                }
                consecutiveOnsetFrames = ONSET_CONFIRM_FRAMES
                lastVoiceDetectedMs = nowMs
                val target = ((energy - noiseFloorRms * 0.90).coerceAtLeast(0.0) / normSpan)
                    .toFloat()
                    .coerceIn(0.24f, 1.0f)
                smoothedLevel = if (smoothedLevel < SPEAKING_THRESHOLD) {
                    target
                } else {
                    (smoothedLevel * 0.58f + target * 0.42f).coerceIn(SPEAKING_THRESHOLD, 1.0f)
                }
                return smoothedLevel
            }

            // Adapt ambient noise floor during silence so rising/falling room noise stays accurately tracked
            val silentLongEnough = !isSpeaking &&
                (lastVoiceDetectedMs == 0L || (nowMs - lastVoiceDetectedMs) >= NOISE_FLOOR_RESUME_MS)
            if (silentLongEnough && rms > 4.0 && energy < onsetThreshold * 0.95) {
                val alpha = if (rms < noiseFloorRms) 0.18 else 0.08
                noiseFloorRms = (noiseFloorRms * (1.0 - alpha) + rms * alpha).coerceIn(40.0, 1800.0)
            }

            return if (isSpeaking && (nowMs - lastVoiceDetectedMs) <= SPEAKING_HOLD_MS) {
                // Brief bridge across natural inter-word gaps; releases swiftly (~380 ms) when user pauses
                smoothedLevel = (smoothedLevel * 0.92f).coerceAtLeast(SPEAKING_THRESHOLD)
                smoothedLevel
            } else {
                if (isSpeaking) {
                    isSpeaking = false
                    consecutiveOnsetFrames = 0
                    resetSpeakingStats(nowMs)
                }
                smoothedLevel = 0f
                0f
            }
        }
    }

    companion object {
        private const val TAG = "VoiceAudioEngine"
        private const val PREFS_NAME = "vdaa_big_boss_audio_prefs"
        private const val KEY_LOCAL_AUDIO_NAME = "local_entry_audio_name"
        private const val KEY_ANTI_FAN_CLARITY = "anti_fan_voice_clarity_enabled"
        private const val KEY_FAR_FIELD_VOICE_BOOST = "far_field_voice_boost_enabled"
        private const val LOCAL_AUDIO_FILENAME = "big_boss_entry_audio.bin"
        private const val MAX_AUDIO_BYTES = 10L * 1024L * 1024L // 10 MB safety cap
        const val MIN_HARDWARE_VOLUME = 0.02f
        const val SPEAKING_THRESHOLD = 0.14f
        private const val CALIBRATION_FRAMES = 10
        private const val ONSET_CONFIRM_FRAMES = 3
        private const val SPEAKING_HOLD_MS = 380L
        private const val STEADY_NOISE_WINDOW_MS = 1400L
        private const val NOISE_FLOOR_RESUME_MS = 600L

        fun isVoiceActive(level: Float): Boolean = level >= SPEAKING_THRESHOLD

        fun isBluetoothHeadsetType(deviceType: Int): Boolean {
            if (deviceType == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                deviceType == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP
            ) {
                return true
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                deviceType == AudioDeviceInfo.TYPE_BLE_HEADSET
            ) {
                return true
            }
            return false
        }

        fun isWiredOrUsbHeadsetType(deviceType: Int): Boolean {
            if (deviceType == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                deviceType == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                deviceType == AudioDeviceInfo.TYPE_USB_DEVICE
            ) {
                return true
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                deviceType == AudioDeviceInfo.TYPE_USB_HEADSET
            ) {
                return true
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
                deviceType == AudioDeviceInfo.TYPE_HEARING_AID
            ) {
                return true
            }
            return false
        }

        fun isExternalHeadsetType(deviceType: Int): Boolean {
            return isBluetoothHeadsetType(deviceType) || isWiredOrUsbHeadsetType(deviceType)
        }

        /**
         * Lower value = higher routing priority when multiple external devices are present.
         * Prefers bidirectional voice headsets (Bluetooth SCO / BLE / USB / Wired) over output-only A2DP.
         */
        fun externalHeadsetPriority(deviceType: Int): Int {
            if (deviceType == AudioDeviceInfo.TYPE_BLUETOOTH_SCO) return 1
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                deviceType == AudioDeviceInfo.TYPE_BLE_HEADSET
            ) return 2
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                deviceType == AudioDeviceInfo.TYPE_USB_HEADSET
            ) return 3
            if (deviceType == AudioDeviceInfo.TYPE_WIRED_HEADSET) return 4
            if (deviceType == AudioDeviceInfo.TYPE_WIRED_HEADPHONES) return 5
            if (deviceType == AudioDeviceInfo.TYPE_USB_DEVICE) return 6
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
                deviceType == AudioDeviceInfo.TYPE_HEARING_AID
            ) return 7
            if (deviceType == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP) return 8
            return Int.MAX_VALUE
        }

        fun resolveAudioOutputLabel(externalDeviceType: Int?, speakerOn: Boolean): String {
            return when {
                externalDeviceType != null && isBluetoothHeadsetType(externalDeviceType) -> "Bluetooth"
                externalDeviceType != null && isWiredOrUsbHeadsetType(externalDeviceType) -> "Earphones"
                speakerOn -> "Loudspeaker"
                else -> "Earpiece"
            }
        }

        /**
         * Audio sources safe for passive same-UID coexistence alongside Jitsi WebRTC's
         * VOICE_COMMUNICATION capture. Strictly excludes VOICE_COMMUNICATION and VOICE_RECOGNITION
         * so Android's AudioPolicyManager can NEVER silence or preempt outbound WebRTC speech.
         */
        fun passiveCoexistAudioSources(): List<Int> = listOf(
            MediaRecorder.AudioSource.MIC
        )

        /**
         * Determines which call tone (if any) should be playing right now given active/pending calls,
         * audio connection state, random matchmaking queue state, and user call sound preferences.
         */
        fun resolveCallToneMode(
            isSearchingRandom: Boolean,
            pendingCall: CallSession?,
            activeCall: CallSession?,
            currentUserId: String,
            callingSoundEnabled: Boolean,
            receivingToneEnabled: Boolean,
            isDialingDirectCall: Boolean = false,
            isAudioConnecting: Boolean = false
        ): CallToneMode {
            // During an active call: play soft connecting tone ONLY while audio is still connecting;
            // once connected (isAudioConnecting == false), stop all tones immediately.
            if (activeCall != null) {
                return if (isAudioConnecting && callingSoundEnabled) CallToneMode.CONNECTING else CallToneMode.NONE
            }
            if (pendingCall != null && pendingCall.status == "pending") {
                val isIncomingForMe = pendingCall.hasPendingActionFor(currentUserId)
                return if (isIncomingForMe) {
                    if (receivingToneEnabled) CallToneMode.INCOMING_RINGTONE else CallToneMode.NONE
                } else {
                    if (callingSoundEnabled) CallToneMode.OUTGOING_RINGBACK else CallToneMode.NONE
                }
            }
            if (isDialingDirectCall) {
                return if (callingSoundEnabled) CallToneMode.OUTGOING_RINGBACK else CallToneMode.NONE
            }
            if (isSearchingRandom) {
                return if (callingSoundEnabled) CallToneMode.RANDOM_SEARCHING else CallToneMode.NONE
            }
            return CallToneMode.NONE
        }

        /**
         * Voice rooms join silently without a looping connecting beep (per Phase 1 instant-audio UX).
         * A crisp, subtle 70ms post-connect chime plays once WebRTC audio is live instead.
         */
        fun resolveRoomConnectingToneMode(
            hasJoinedLiveCall: Boolean,
            isAudioConnecting: Boolean,
            soundsEnabled: Boolean
        ): CallToneMode = CallToneMode.NONE

        /**
         * Computes residual decibel attenuation needed on top of Android's coarse hardware stream
         * volume step so the audible output accurately reaches whisper-low 2% (-34 dB total) and
         * climbs smoothly up to 100% (0 dB bypass).
         */
        fun computeResidualAttenuationDb(
            desiredNormalized: Float,
            hardwareNormalized: Float
        ): Float {
            val desired = desiredNormalized.coerceIn(0f, 1f)
            if (desired <= 0.005f) return -60f
            val hw = hardwareNormalized.coerceIn(0.01f, 1f)
            if (desired >= hw - 0.001f) return 0f
            val ratio = (desired / hw).coerceIn(0.01f, 1f)
            return (20.0 * log10(ratio.toDouble())).toFloat().coerceIn(-40f, 0f)
        }

        /**
         * Fine-grained hardware volume step curve allowing smooth mobile volume key attenuation
         * all the way down to 2% (0.02f) instead of Android's coarse 5-step STREAM_VOICE_CALL floor.
         */
        fun stepHardwareVolume(current: Float, raise: Boolean): Float {
            val clamped = current.coerceIn(0f, 1f)
            val next = if (raise) {
                when {
                    clamped < 0.02f -> 0.02f
                    clamped < 0.06f -> (clamped + 0.02f).coerceAtMost(0.06f)
                    clamped < 0.20f -> (clamped + 0.04f).coerceAtMost(0.20f)
                    else -> (clamped + 0.08f).coerceAtMost(1.0f)
                }
            } else {
                when {
                    clamped > 0.20f -> (clamped - 0.08f).coerceAtLeast(0.20f)
                    clamped > 0.06f -> (clamped - 0.04f).coerceAtLeast(0.06f)
                    else -> (clamped - 0.02f).coerceAtLeast(MIN_HARDWARE_VOLUME)
                }
            }
            return (kotlin.math.round(next * 100f) / 100f).coerceIn(MIN_HARDWARE_VOLUME, 1.0f)
        }

        fun getLocalCustomEntryAudioFile(context: Context): File? {
            val file = File(context.applicationContext.filesDir, LOCAL_AUDIO_FILENAME)
            return if (file.exists() && file.length() > 0L) file else null
        }

        fun getLocalCustomEntryAudioName(context: Context): String? {
            val file = getLocalCustomEntryAudioFile(context) ?: return null
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            return prefs.getString(KEY_LOCAL_AUDIO_NAME, null)?.takeIf { it.isNotBlank() } ?: file.name
        }

        fun saveCustomEntryAudio(context: Context, uri: Uri): Result<String> {
            val appCtx = context.applicationContext
            return try {
                var displayName = "big_boss_custom_audio"
                appCtx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) {
                            cursor.getString(idx)?.takeIf { it.isNotBlank() }?.let { displayName = it }
                        }
                    }
                }
                val outFile = File(appCtx.filesDir, LOCAL_AUDIO_FILENAME)
                val tempFile = File(appCtx.filesDir, "$LOCAL_AUDIO_FILENAME.tmp")
                var totalBytes = 0L
                val inputStream = appCtx.contentResolver.openInputStream(uri)
                    ?: return Result.failure(IllegalStateException("Could not open selected audio file."))
                inputStream.use { input ->
                    tempFile.outputStream().use { output ->
                        val buffer = ByteArray(8192)
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            totalBytes += read
                            if (totalBytes > MAX_AUDIO_BYTES) {
                                tempFile.delete()
                                return Result.failure(IllegalArgumentException("Audio file must be under 10 MB."))
                            }
                            output.write(buffer, 0, read)
                        }
                    }
                }
                if (totalBytes == 0L) {
                    tempFile.delete()
                    return Result.failure(IllegalArgumentException("Selected audio file is empty."))
                }
                if (outFile.exists()) outFile.delete()
                if (!tempFile.renameTo(outFile)) {
                    tempFile.copyTo(outFile, overwrite = true)
                    tempFile.delete()
                }
                val cleanName = displayName.take(80)
                appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putString(KEY_LOCAL_AUDIO_NAME, cleanName)
                    .apply()
                Result.success(cleanName)
            } catch (e: Exception) {
                Log.w(TAG, "Failed to save custom entry audio: ${e.message}")
                Result.failure(e)
            }
        }

        fun clearLocalCustomEntryAudio(context: Context) {
            val appCtx = context.applicationContext
            try {
                File(appCtx.filesDir, LOCAL_AUDIO_FILENAME).delete()
                appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .remove(KEY_LOCAL_AUDIO_NAME)
                    .apply()
            } catch (_: Exception) {
            }
        }
    }

    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    private val mainHandler = Handler(Looper.getMainLooper())
    private val _micLevel = MutableStateFlow(0f)
    val micLevel: StateFlow<Float> = _micLevel.asStateFlow()

    private val _speakerphoneOn = MutableStateFlow(true)
    val speakerphoneOn: StateFlow<Boolean> = _speakerphoneOn.asStateFlow()

    private val _audioOutputLabel = MutableStateFlow("Loudspeaker")
    val audioOutputLabel: StateFlow<String> = _audioOutputLabel.asStateFlow()

    private val _hasExternalHeadsetConnected = MutableStateFlow(false)
    val hasExternalHeadsetConnected: StateFlow<Boolean> = _hasExternalHeadsetConnected.asStateFlow()

    private val _deafened = MutableStateFlow(false)
    val deafened: StateFlow<Boolean> = _deafened.asStateFlow()

    private val _masterVolume = MutableStateFlow(readCurrentCallVolumeNormalized().coerceAtLeast(MIN_HARDWARE_VOLUME))
    val masterVolume: StateFlow<Float> = _masterVolume.asStateFlow()

    private val _hardwareVolumeHudTick = MutableStateFlow(0L)
    val hardwareVolumeHudTick: StateFlow<Long> = _hardwareVolumeHudTick.asStateFlow()

    private val _isPlayingSpecialAudio = MutableStateFlow(false)
    val isPlayingSpecialAudio: StateFlow<Boolean> = _isPlayingSpecialAudio.asStateFlow()

    private val _activeCallToneMode = MutableStateFlow(CallToneMode.NONE)
    val activeCallToneMode: StateFlow<CallToneMode> = _activeCallToneMode.asStateFlow()

    private val _youtubeVolume = MutableStateFlow(1.0f)
    val youtubeVolume: StateFlow<Float> = _youtubeVolume.asStateFlow()

    private val _youtubeBoostEnabled = MutableStateFlow(true)
    val youtubeBoostEnabled: StateFlow<Boolean> = _youtubeBoostEnabled.asStateFlow()

    private val _antiFanClarityEnabled = MutableStateFlow(
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_ANTI_FAN_CLARITY, true)
    )
    val antiFanClarityEnabled: StateFlow<Boolean> = _antiFanClarityEnabled.asStateFlow()

    private val _farFieldVoiceBoostEnabled = MutableStateFlow(
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_FAR_FIELD_VOICE_BOOST, true)
    )
    val farFieldVoiceBoostEnabled: StateFlow<Boolean> = _farFieldVoiceBoostEnabled.asStateFlow()

    fun setAntiFanClarityEnabled(enabled: Boolean) {
        _antiFanClarityEnabled.value = enabled
        try {
            appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_ANTI_FAN_CLARITY, enabled)
                .apply()
        } catch (_: Exception) {
        }
    }

    fun setNoiseCancellationEnabled(enabled: Boolean) {
        setAntiFanClarityEnabled(enabled)
    }

    fun setFarFieldVoiceBoostEnabled(enabled: Boolean) {
        _farFieldVoiceBoostEnabled.value = enabled
        try {
            appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_FAR_FIELD_VOICE_BOOST, enabled)
                .apply()
        } catch (_: Exception) {
        }
        applyCallVoiceLoudnessEnhancer()
    }

    private var tts: TextToSpeech? = null
    @Volatile
    private var ttsReady: Boolean = false
    private var pendingTtsPhrase: String? = null
    private var activeMediaPlayer: MediaPlayer? = null
    private var specialAudioJob: Job? = null
    private var callToneJob: Job? = null
    private var activeCallToneTrack: AudioTrack? = null
    private var activeSystemRingtone: Ringtone? = null
    private var callToneFocusRequest: AudioFocusRequest? = null
    private var dynamicsProcessing: DynamicsProcessing? = null
    private var youtubeLoudnessEnhancer: LoudnessEnhancer? = null
    private var callVoiceLoudnessEnhancer: LoudnessEnhancer? = null
    private var savedMusicStreamVolume: Int? = null
    @Volatile
    private var voiceSessionRoutingActive: Boolean = false
    @Volatile
    private var youtubeStageActive: Boolean = false
    @Volatile
    private var voiceConferenceActive: Boolean = false
    @Volatile
    private var silentPreconnectActive: Boolean = false
    @Volatile
    private var appSoundsEnabled: Boolean = true
    @Volatile
    private var userForcedSpeakerOverHeadset: Boolean = false
    @Volatile
    private var preferredNonHeadsetSpeakerOn: Boolean = true
    @Volatile
    private var lastAutoRouteRestoreMs: Long = 0L

    private var audioDeviceCallback: AudioDeviceCallback? = null
    private var commDeviceChangedListener: Any? = null
    private var headsetBroadcastReceiver: BroadcastReceiver? = null
    private val deferredRouteRestoreRunnable = Runnable {
        if (voiceConferenceActive || voiceSessionRoutingActive || silentPreconnectActive) {
            applyEffectiveVoiceRoute(
                speakerOn = preferredNonHeadsetSpeakerOn,
                userInitiated = false
            )
        }
    }

    fun setSilentPreconnectActive(active: Boolean) {
        silentPreconnectActive = active
    }

    fun setVoiceConferenceActive(active: Boolean) {
        voiceConferenceActive = active
        if (active) {
            silentPreconnectActive = false
            stopCallTone()
        }
        applyCallVoiceLoudnessEnhancer()
    }

    /**
     * Pre-warms Android's communication audio routing as soon as the user taps Call, Answer,
     * Find Random Call, or Join Voice Room so Bluetooth/wired earphones are immediately selected
     * before WebRTC opens its AudioTrack/AudioRecord (eliminating first-second earpiece blast/lag).
     */
    fun prepareVoiceAudioRouting() {
        userForcedSpeakerOverHeadset = false
        if (!voiceSessionRoutingActive) {
            voiceSessionRoutingActive = true
            if (savedMusicStreamVolume == null) {
                savedMusicStreamVolume = try {
                    audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC)
                } catch (_: Exception) {
                    null
                }
            }
        }
        refreshConnectedAudioDevice()
        applyEffectiveVoiceRoute(
            speakerOn = preferredNonHeadsetSpeakerOn,
            userInitiated = false
        )
    }

    /**
     * Inspects connected Bluetooth (SCO/BLE/A2DP) and wired/USB earphones and updates observable UI labels.
     */
    fun refreshConnectedAudioDevice(): Boolean {
        val mgr = audioManager ?: return false
        val extType = detectExternalHeadsetType(mgr)
        val connected = extType != null
        _hasExternalHeadsetConnected.value = connected
        if (connected && !userForcedSpeakerOverHeadset) {
            _speakerphoneOn.value = false
            _audioOutputLabel.value = resolveAudioOutputLabel(extType, speakerOn = false)
        } else if (!connected) {
            userForcedSpeakerOverHeadset = false
            _audioOutputLabel.value = resolveAudioOutputLabel(null, speakerOn = _speakerphoneOn.value)
        }
        return connected
    }

    fun isBluetoothHeadsetConnected(): Boolean {
        val mgr = audioManager ?: return false
        val extType = detectExternalHeadsetType(mgr)
        return extType != null && isBluetoothHeadsetType(extType)
    }

    private fun findBestExternalCommunicationDevice(mgr: AudioManager): AudioDeviceInfo? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
        return try {
            mgr.availableCommunicationDevices
                .orEmpty()
                .filter { isExternalHeadsetType(it.type) }
                .minByOrNull { externalHeadsetPriority(it.type) }
        } catch (_: Exception) {
            null
        }
    }

    private fun detectExternalHeadsetType(mgr: AudioManager): Int? {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val commExt = findBestExternalCommunicationDevice(mgr)
                if (commExt != null) return commExt.type
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                val outputExt = mgr.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
                    .orEmpty()
                    .filter { isExternalHeadsetType(it.type) }
                    .minByOrNull { externalHeadsetPriority(it.type) }
                if (outputExt != null) return outputExt.type
            }
            @Suppress("DEPRECATION")
            return when {
                mgr.isBluetoothScoOn -> AudioDeviceInfo.TYPE_BLUETOOTH_SCO
                mgr.isWiredHeadsetOn -> AudioDeviceInfo.TYPE_WIRED_HEADSET
                mgr.isBluetoothA2dpOn -> AudioDeviceInfo.TYPE_BLUETOOTH_A2DP
                else -> null
            }
        } catch (_: Exception) {
            return null
        }
    }

    /**
     * Ensures Android's call audio stream is unmuted and at an audible level without touching
     * AudioManager.mode or global DynamicsProcessing.
     */
    fun ensureCallStreamAudible() {
        if (_deafened.value) return
        try {
            val mgr = audioManager ?: return
            if (mgr.isMicrophoneMute) {
                mgr.isMicrophoneMute = false
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && mgr.isStreamMute(AudioManager.STREAM_VOICE_CALL)) {
                mgr.adjustStreamVolume(AudioManager.STREAM_VOICE_CALL, AudioManager.ADJUST_UNMUTE, 0)
            }
            val curVol = mgr.getStreamVolume(AudioManager.STREAM_VOICE_CALL)
            if (curVol <= 0) {
                val maxVol = mgr.getStreamMaxVolume(AudioManager.STREAM_VOICE_CALL).coerceAtLeast(1)
                val restored = (maxVol * 0.75f).toInt().coerceIn(1, maxVol)
                mgr.setStreamVolume(AudioManager.STREAM_VOICE_CALL, restored, 0)
            }
            releaseDynamicsProcessing()
        } catch (e: Exception) {
            Log.w(TAG, "Could not verify call stream volume: ${e.message}")
        }
    }

    /**
     * Applies clean Bluetooth / Wired Earphone / Loudspeaker / Earpiece output routing AFTER Jitsi's
     * conference joins without redundant setCommunicationDevice() calls that restart Android's Audio HAL.
     * Connected Bluetooth or wired earphones ALWAYS take automatic priority unless the user explicitly
     * tapped the Speaker button during this session.
     */
    fun applyConferenceSpeakerRouting(speakerOn: Boolean = preferredNonHeadsetSpeakerOn) {
        if (_deafened.value) return
        applyEffectiveVoiceRoute(speakerOn = speakerOn, userInitiated = false)
    }

    private fun applyEffectiveVoiceRoute(speakerOn: Boolean, userInitiated: Boolean) {
        try {
            val mgr = audioManager ?: return
            if (!voiceSessionRoutingActive) {
                voiceSessionRoutingActive = true
                if (savedMusicStreamVolume == null) {
                    savedMusicStreamVolume = mgr.getStreamVolume(AudioManager.STREAM_MUSIC)
                }
            }
            if (mgr.mode != AudioManager.MODE_IN_COMMUNICATION) {
                try {
                    mgr.mode = AudioManager.MODE_IN_COMMUNICATION
                } catch (_: Exception) {
                }
            }

            val externalType = detectExternalHeadsetType(mgr)
            val hasExternal = externalType != null
            _hasExternalHeadsetConnected.value = hasExternal

            if (userInitiated) {
                if (hasExternal) {
                    userForcedSpeakerOverHeadset = speakerOn
                } else {
                    userForcedSpeakerOverHeadset = false
                    preferredNonHeadsetSpeakerOn = speakerOn
                }
            } else if (!hasExternal) {
                userForcedSpeakerOverHeadset = false
            }

            val routeToExternal = hasExternal && !userForcedSpeakerOverHeadset
            val desiredSpeaker = if (routeToExternal) false else {
                if (userInitiated) speakerOn else preferredNonHeadsetSpeakerOn
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val devices = mgr.availableCommunicationDevices.orEmpty()
                val currentComm = mgr.communicationDevice
                val targetDevice: AudioDeviceInfo? = if (routeToExternal) {
                    findBestExternalCommunicationDevice(mgr)
                } else if (desiredSpeaker) {
                    devices.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
                } else {
                    devices.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_EARPIECE }
                }

                if (targetDevice != null) {
                    // CRITICAL ANTI-LAG CHECK: Only call setCommunicationDevice when the route actually
                    // changed; redundant calls reset Android's Audio HAL & WebRTC ADM (0.5-2s audio dropout).
                    if (currentComm?.id != targetDevice.id) {
                        val applied = mgr.setCommunicationDevice(targetDevice)
                        if (!applied) {
                            Log.w(TAG, "setCommunicationDevice returned false for type=${targetDevice.type}")
                        }
                    }
                    if (routeToExternal) {
                        _speakerphoneOn.value = false
                        _audioOutputLabel.value = resolveAudioOutputLabel(targetDevice.type, speakerOn = false)
                    } else {
                        _speakerphoneOn.value = targetDevice.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
                        _audioOutputLabel.value = resolveAudioOutputLabel(null, speakerOn = _speakerphoneOn.value)
                    }
                } else if (routeToExternal) {
                    // External wired/A2DP headset detected via GET_DEVICES_OUTPUTS but not yet exposed
                    // in availableCommunicationDevices: clear forced speaker so OS routes to earphones natively.
                    if (currentComm?.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER) {
                        mgr.clearCommunicationDevice()
                    }
                    _speakerphoneOn.value = false
                    _audioOutputLabel.value = resolveAudioOutputLabel(externalType, speakerOn = false)
                } else {
                    if (currentComm != null) {
                        mgr.clearCommunicationDevice()
                    }
                    _speakerphoneOn.value = desiredSpeaker
                    _audioOutputLabel.value = resolveAudioOutputLabel(null, speakerOn = desiredSpeaker)
                }
            } else {
                @Suppress("DEPRECATION")
                when {
                    routeToExternal && externalType != null && isBluetoothHeadsetType(externalType) -> {
                        if (mgr.isSpeakerphoneOn) {
                            mgr.isSpeakerphoneOn = false
                        }
                        if (!mgr.isBluetoothScoOn) {
                            try {
                                mgr.startBluetoothSco()
                                mgr.isBluetoothScoOn = true
                            } catch (e: Exception) {
                                Log.w(TAG, "startBluetoothSco failed: ${e.message}")
                            }
                        }
                        _speakerphoneOn.value = false
                        _audioOutputLabel.value = "Bluetooth"
                    }
                    routeToExternal -> {
                        if (mgr.isBluetoothScoOn) {
                            try {
                                mgr.stopBluetoothSco()
                                mgr.isBluetoothScoOn = false
                            } catch (_: Exception) {
                            }
                        }
                        if (mgr.isSpeakerphoneOn) {
                            mgr.isSpeakerphoneOn = false
                        }
                        _speakerphoneOn.value = false
                        _audioOutputLabel.value = "Earphones"
                    }
                    else -> {
                        if (mgr.isBluetoothScoOn) {
                            try {
                                mgr.stopBluetoothSco()
                                mgr.isBluetoothScoOn = false
                            } catch (_: Exception) {
                            }
                        }
                        if (mgr.isSpeakerphoneOn != desiredSpeaker) {
                            mgr.isSpeakerphoneOn = desiredSpeaker
                        }
                        _speakerphoneOn.value = desiredSpeaker
                        _audioOutputLabel.value = resolveAudioOutputLabel(null, speakerOn = desiredSpeaker)
                    }
                }
            }

            // If Bluetooth SCO is now active, stop any competing secondary MIC AudioRecord so WebRTC
            // has 100% exclusive access to the Bluetooth headset microphone and earpiece.
            if (routeToExternal && externalType != null && isBluetoothHeadsetType(externalType)) {
                if (activeMonitorPassive == true) {
                    stopMicMonitor()
                }
            }

            if (!_deafened.value) {
                ensureCallStreamAudible()
                applyResidualGainAttenuation(_masterVolume.value, readCurrentCallVolumeNormalized())
            }
            applyCallVoiceLoudnessEnhancer()
        } catch (e: Exception) {
            Log.w(TAG, "Could not apply voice audio route: ${e.message}")
        }
    }

    private fun registerAudioRouteListeners() {
        val mgr = audioManager ?: return
        refreshConnectedAudioDevice()

        // 1. Live wired / USB / Bluetooth attach & detach listener (API 23+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && audioDeviceCallback == null) {
            val cb = object : AudioDeviceCallback() {
                override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
                    val addedExternal = addedDevices?.any { isExternalHeadsetType(it.type) } == true
                    if (addedExternal) {
                        // Whenever user plugs in wired earphones or connects Bluetooth mid-call/room,
                        // automatically route audio to the newly connected earphones immediately.
                        userForcedSpeakerOverHeadset = false
                    }
                    refreshConnectedAudioDevice()
                    if (addedExternal && (voiceSessionRoutingActive || voiceConferenceActive || silentPreconnectActive)) {
                        mainHandler.removeCallbacks(deferredRouteRestoreRunnable)
                        mainHandler.postDelayed(deferredRouteRestoreRunnable, 80L)
                    }
                }

                override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
                    val removedExternal = removedDevices?.any { isExternalHeadsetType(it.type) } == true
                    refreshConnectedAudioDevice()
                    if (removedExternal && (voiceSessionRoutingActive || voiceConferenceActive || silentPreconnectActive)) {
                        mainHandler.removeCallbacks(deferredRouteRestoreRunnable)
                        mainHandler.postDelayed(deferredRouteRestoreRunnable, 100L)
                    }
                }
            }
            try {
                mgr.registerAudioDeviceCallback(cb, mainHandler)
                audioDeviceCallback = cb
            } catch (e: Exception) {
                Log.w(TAG, "AudioDeviceCallback registration skipped: ${e.message}")
            }
        }

        // 2. Anti-Jitsi AudioModeModule hijack guard on API 31+
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && commDeviceChangedListener == null) {
            try {
                val listener = AudioManager.OnCommunicationDeviceChangedListener { activeDevice ->
                    if (!voiceConferenceActive && !voiceSessionRoutingActive && !silentPreconnectActive) return@OnCommunicationDeviceChangedListener
                    val extDevice = findBestExternalCommunicationDevice(mgr)
                    if (extDevice != null && !userForcedSpeakerOverHeadset) {
                        val activeIsExternal = activeDevice != null && isExternalHeadsetType(activeDevice.type)
                        if (!activeIsExternal) {
                            val now = System.currentTimeMillis()
                            if (now - lastAutoRouteRestoreMs >= 180L) {
                                lastAutoRouteRestoreMs = now
                                mainHandler.removeCallbacks(deferredRouteRestoreRunnable)
                                mainHandler.postDelayed(deferredRouteRestoreRunnable, 60L)
                            }
                        } else {
                            _hasExternalHeadsetConnected.value = true
                            _speakerphoneOn.value = false
                            _audioOutputLabel.value = resolveAudioOutputLabel(activeDevice.type, speakerOn = false)
                        }
                    } else if (extDevice == null &&
                        voiceConferenceActive &&
                        preferredNonHeadsetSpeakerOn &&
                        activeDevice?.type == AudioDeviceInfo.TYPE_BUILTIN_EARPIECE
                    ) {
                        val now = System.currentTimeMillis()
                        if (now - lastAutoRouteRestoreMs >= 250L) {
                            lastAutoRouteRestoreMs = now
                            mainHandler.removeCallbacks(deferredRouteRestoreRunnable)
                            mainHandler.postDelayed(deferredRouteRestoreRunnable, 80L)
                        }
                    }
                }
                mgr.addOnCommunicationDeviceChangedListener(appContext.mainExecutor, listener)
                commDeviceChangedListener = listener
            } catch (e: Exception) {
                Log.w(TAG, "OnCommunicationDeviceChangedListener registration skipped: ${e.message}")
            }
        }

        // 3. System broadcast receiver for wired headset plug & Bluetooth SCO state changes (all APIs)
        if (headsetBroadcastReceiver == null) {
            val receiver = object : BroadcastReceiver() {
                override fun onReceive(ctx: Context?, intent: Intent?) {
                    when (intent?.action) {
                        Intent.ACTION_HEADSET_PLUG -> {
                            val plugged = intent.getIntExtra("state", 0) == 1
                            if (plugged) {
                                userForcedSpeakerOverHeadset = false
                            }
                            refreshConnectedAudioDevice()
                            if (voiceSessionRoutingActive || voiceConferenceActive || silentPreconnectActive) {
                                mainHandler.removeCallbacks(deferredRouteRestoreRunnable)
                                mainHandler.postDelayed(deferredRouteRestoreRunnable, 80L)
                            }
                        }
                        AudioManager.ACTION_SCO_AUDIO_STATE_UPDATED -> {
                            val scoState = intent.getIntExtra(
                                AudioManager.EXTRA_SCO_AUDIO_STATE,
                                AudioManager.SCO_AUDIO_STATE_ERROR
                            )
                            refreshConnectedAudioDevice()
                            if (scoState == AudioManager.SCO_AUDIO_STATE_CONNECTED) {
                                _hasExternalHeadsetConnected.value = true
                                if (!userForcedSpeakerOverHeadset) {
                                    _speakerphoneOn.value = false
                                    _audioOutputLabel.value = "Bluetooth"
                                    if (activeMonitorPassive == true) stopMicMonitor()
                                }
                            } else if (scoState == AudioManager.SCO_AUDIO_STATE_DISCONNECTED &&
                                (voiceSessionRoutingActive || voiceConferenceActive) &&
                                !userForcedSpeakerOverHeadset &&
                                isBluetoothHeadsetConnected()
                            ) {
                                val now = System.currentTimeMillis()
                                if (now - lastAutoRouteRestoreMs >= 400L) {
                                    lastAutoRouteRestoreMs = now
                                    mainHandler.removeCallbacks(deferredRouteRestoreRunnable)
                                    mainHandler.postDelayed(deferredRouteRestoreRunnable, 120L)
                                }
                            }
                        }
                    }
                }
            }
            try {
                val filter = IntentFilter().apply {
                    addAction(Intent.ACTION_HEADSET_PLUG)
                    addAction(AudioManager.ACTION_SCO_AUDIO_STATE_UPDATED)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    appContext.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
                } else {
                    @Suppress("UnspecifiedRegisterReceiverFlag")
                    appContext.registerReceiver(receiver, filter)
                }
                headsetBroadcastReceiver = receiver
            } catch (e: Exception) {
                Log.w(TAG, "Headset broadcast receiver registration skipped: ${e.message}")
            }
        }
    }

    private fun unregisterAudioRouteListeners() {
        mainHandler.removeCallbacks(deferredRouteRestoreRunnable)
        val mgr = audioManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && audioDeviceCallback != null) {
            try {
                mgr?.unregisterAudioDeviceCallback(audioDeviceCallback)
            } catch (_: Exception) {
            }
            audioDeviceCallback = null
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && commDeviceChangedListener != null) {
            try {
                val listener = commDeviceChangedListener as? AudioManager.OnCommunicationDeviceChangedListener
                if (listener != null) {
                    mgr?.removeOnCommunicationDeviceChangedListener(listener)
                }
            } catch (_: Exception) {
            }
            commDeviceChangedListener = null
        }
        headsetBroadcastReceiver?.let { receiver ->
            try {
                appContext.unregisterReceiver(receiver)
            } catch (_: Exception) {
            }
        }
        headsetBroadcastReceiver = null
    }

    fun setAppSoundsEnabled(enabled: Boolean) {
        appSoundsEnabled = enabled
        if (!enabled) {
            stopCallTone()
            specialAudioJob?.cancel()
            specialAudioJob = null
            try {
                tts?.stop()
            } catch (_: Exception) {
            }
            _isPlayingSpecialAudio.value = false
        }
    }

    init {
        registerAudioRouteListeners()
        initTtsIfNeeded()
    }

    private fun initTtsIfNeeded() {
        if (tts != null) return
        try {
            tts = TextToSpeech(appContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    ttsReady = true
                    try {
                        tts?.language = Locale.US
                        tts?.setPitch(0.86f) // Authoritative deep Big Boss vocal tone
                        tts?.setSpeechRate(0.95f)
                    } catch (_: Exception) {
                    }
                    val queued = pendingTtsPhrase
                    pendingTtsPhrase = null
                    if (!queued.isNullOrBlank()) {
                        speakTtsInternal(queued)
                    }
                } else {
                    ttsReady = false
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "TextToSpeech init unavailable: ${e.message}")
        }
    }

    private fun speakTtsInternal(text: String) {
        val clean = text.trim().take(240)
        if (clean.isBlank()) return
        try {
            if (!ttsReady) {
                pendingTtsPhrase = clean
                initTtsIfNeeded()
                return
            }
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
            tts?.setAudioAttributes(attrs)
            tts?.speak(clean, TextToSpeech.QUEUE_FLUSH, null, "vdaa_bb_${UUID.randomUUID()}")
        } catch (e: Exception) {
            Log.w(TAG, "TTS speak failed: ${e.message}")
        }
    }

    private fun readCurrentCallVolumeNormalized(): Float {
        return try {
            val mgr = audioManager ?: return 0.7f
            val max = mgr.getStreamMaxVolume(AudioManager.STREAM_VOICE_CALL).coerceAtLeast(1)
            val current = mgr.getStreamVolume(AudioManager.STREAM_VOICE_CALL)
            (current.toFloat() / max.toFloat()).coerceIn(0f, 1f)
        } catch (_: Exception) {
            0.7f
        }
    }

    private var monitorJob: Job? = null
    private var audioRecord: AudioRecord? = null
    private var activeMonitorPassive: Boolean? = null
    @Volatile
    private var lastWorkingCoexistSource: Int? = null
    @Volatile
    private var emitSpeakingLevelFlag: Boolean = true
    @Volatile
    private var pcmFrameConsumer: ((ShortArray, Int) -> Unit)? = null
    @Volatile
    private var lastWebRtcSampleMs: Long = 0L
    private var webRtcVad: ContinuousVoiceActivityDetector? = null
    private var webRtcVadBoostFlag: Boolean = true
    private var webRtcHpPrevX: Double = 0.0
    private var webRtcHpPrevY: Double = 0.0

    fun setPcmFrameConsumer(consumer: ((ShortArray, Int) -> Unit)?) {
        pcmFrameConsumer = consumer
    }

    fun setEmitSpeakingLevel(emit: Boolean) {
        emitSpeakingLevelFlag = emit
        if (!emit) {
            _micLevel.value = 0f
        }
    }

    /**
     * Ingests live 16-bit PCM frames directly from WebRTC JavaAudioDeviceModule's SamplesReadyCallback
     * so mic-level telemetry and wake-word detection work cleanly across Bluetooth, wired earphones,
     * and speakerphone without opening a competing AudioRecord on the OEM HAL.
     */
    fun offerWebRtcAudioSamples(pcmBytes: ByteArray, sampleRate: Int, channelCount: Int) {
        if (pcmBytes.size < 4) return
        val nowMs = System.currentTimeMillis()
        lastWebRtcSampleMs = nowMs

        val wantPcm = pcmFrameConsumer != null
        val wantLevel = emitSpeakingLevelFlag && (voiceConferenceActive || activeMonitorPassive != null)
        if (!wantPcm && !wantLevel) {
            return
        }

        val channels = channelCount.coerceAtLeast(1)
        val safeRate = sampleRate.coerceAtLeast(8000)
        val decimation = (safeRate / 16000).coerceAtLeast(1)
        val totalFrames = pcmBytes.size / (2 * channels)
        if (totalFrames <= 0) return
        val outCount = (totalFrames + decimation - 1) / decimation
        val mono16k = ShortArray(outCount)

        val hpAlpha = if (_antiFanClarityEnabled.value) 0.915 else 0.95
        var filteredSum = 0.0
        var filteredPeakAbs = 0
        var rawPeakAbs = 0
        var outIdx = 0
        var frameIdx = 0
        val byteStep = 2 * channels

        while (frameIdx < totalFrames && outIdx < outCount) {
            val byteOffset = frameIdx * byteStep
            val low = pcmBytes[byteOffset].toInt() and 0xFF
            val high = pcmBytes[byteOffset + 1].toInt()
            val sampleInt = (high shl 8) or low
            mono16k[outIdx++] = sampleInt.toShort()

            val rawAbs = abs(sampleInt)
            if (rawAbs > rawPeakAbs) rawPeakAbs = rawAbs

            val x = sampleInt.toDouble()
            val y = hpAlpha * (webRtcHpPrevY + x - webRtcHpPrevX)
            webRtcHpPrevX = x
            webRtcHpPrevY = y
            val yAbs = abs(y).toInt()
            if (yAbs > filteredPeakAbs) filteredPeakAbs = yAbs
            filteredSum += y * y

            frameIdx += decimation
        }

        if (outIdx <= 0) return
        if (rawPeakAbs > 0) {
            pcmFrameConsumer?.invoke(mono16k, outIdx)
        }

        if (wantLevel) {
            val boost = _farFieldVoiceBoostEnabled.value
            val vad = webRtcVad?.takeIf { webRtcVadBoostFlag == boost }
                ?: ContinuousVoiceActivityDetector(farFieldBoost = boost).also {
                    webRtcVad = it
                    webRtcVadBoostFlag = boost
                }
            val rms = if (rawPeakAbs > 0) sqrt(filteredSum / outIdx) else 0.0
            _micLevel.value = vad.processFrame(
                rms = rms,
                peakAbs = if (rawPeakAbs > 0) filteredPeakAbs else 0,
                nowMs = nowMs
            )
        } else if (_micLevel.value != 0f) {
            _micLevel.value = 0f
        }
    }

    @SuppressLint("MissingPermission")
    fun startMicMonitor(
        scope: CoroutineScope,
        hasPermission: Boolean,
        useHardwareCapture: Boolean = true,
        passiveCoexistMode: Boolean = false,
        initialDelayMs: Long = 0L,
        emitSpeakingLevel: Boolean = true
    ) {
        if (!hasPermission || !useHardwareCapture) {
            stopMicMonitor()
            _micLevel.value = 0f
            return
        }
        setEmitSpeakingLevel(emitSpeakingLevel)
        // If WebRTC's JavaAudioDeviceModule SamplesReadyCallback is actively delivering PCM frames,
        // skip opening any secondary AudioRecord completely (zero HAL contention, works on Bluetooth too).
        if (passiveCoexistMode && (System.currentTimeMillis() - lastWebRtcSampleMs) < 1200L) {
            monitorJob?.cancel()
            monitorJob = null
            activeMonitorPassive = true
            return
        }
        // Concurrent same-UID mic capture (WebRTC VOICE_COMMUNICATION + passive VAD)
        // requires Android 10 (API 29) or higher so WebRTC outbound audio is never preempted.
        // Also NEVER open a competing AudioSource.MIC recorder while a Bluetooth headset is active
        // because Android HALs tear down or starve Bluetooth SCO HFP voice capture/playback.
        if (passiveCoexistMode && (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || isBluetoothHeadsetConnected())) {
            stopMicMonitor()
            _micLevel.value = 0f
            return
        }
        if (monitorJob?.isActive == true && activeMonitorPassive == passiveCoexistMode) {
            return
        }
        stopMicMonitor()
        setEmitSpeakingLevel(emitSpeakingLevel)
        activeMonitorPassive = passiveCoexistMode
        monitorJob = scope.launch(Dispatchers.IO) {
            if (initialDelayMs > 0L) {
                delay(initialDelayMs)
            }
            if (!isActive) return@launch
            if (passiveCoexistMode && (System.currentTimeMillis() - lastWebRtcSampleMs) < 1200L) {
                return@launch
            }

            val sampleRate = 16000
            val minBuf = AudioRecord.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            if (minBuf <= 0) {
                _micLevel.value = 0f
                return@launch
            }
            val frameSamples = 320 // 20 ms contiguous frames at 16 kHz
            val recordBufferBytes = maxOf(minBuf * 2, frameSamples * 2 * 8)

            // CRITICAL WEBRTC PROTECTION:
            // In passiveCoexistMode (while Jitsi WebRTC holds VOICE_COMMUNICATION), NEVER open
            // VOICE_COMMUNICATION or VOICE_RECOGNITION and NEVER attach hardware DSP effects.
            // Android's AudioPolicyManager gives VOICE_COMMUNICATION strict priority over MIC,
            // guaranteeing our passive VAD/wake-word monitor can NEVER silence outbound room voice.
            // If an OEM HAL silences passive MIC while WebRTC is active, we exit cleanly instead
            // of escalating to VOICE_COMMUNICATION.
            val orderedSources = if (passiveCoexistMode) {
                passiveCoexistAudioSources()
            } else {
                listOf(
                    MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                    MediaRecorder.AudioSource.MIC,
                    MediaRecorder.AudioSource.VOICE_RECOGNITION
                )
            }

            val buffer = ShortArray(frameSamples)
            var recorder: AudioRecord? = null
            var noiseSuppressor: NoiseSuppressor? = null
            var echoCanceler: AcousticEchoCanceler? = null
            var sourceIdx = 0
            var passiveSilenceRetries = 0

            fun releaseAudioEffects() {
                try {
                    noiseSuppressor?.release()
                } catch (_: Throwable) {
                }
                noiseSuppressor = null
                try {
                    echoCanceler?.release()
                } catch (_: Throwable) {
                }
                echoCanceler = null
            }

            fun isWebRtcCompromised(mySessionId: Int): Boolean {
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
                return try {
                    val configs = audioManager?.activeRecordingConfigurations.orEmpty()
                    // Yield ONLY if Android AudioPolicy actually silenced another active recorder
                    // (such as WebRTC) in our app — never assume AAudio/OpenSL reports VOICE_COMMUNICATION.
                    configs.any { cfg ->
                        cfg.clientAudioSessionId != mySessionId && cfg.isClientSilenced
                    }
                } catch (_: Throwable) {
                    false
                }
            }

            try {
                while (isActive) {
                    val source = orderedSources[sourceIdx % orderedSources.size]
                    val candidate = try {
                        AudioRecord(
                            source,
                            sampleRate,
                            AudioFormat.CHANNEL_IN_MONO,
                            AudioFormat.ENCODING_PCM_16BIT,
                            recordBufferBytes
                        )
                    } catch (_: Throwable) {
                        null
                    }
                    if (candidate == null || candidate.state != AudioRecord.STATE_INITIALIZED) {
                        try {
                            candidate?.release()
                        } catch (_: Throwable) {
                        }
                        sourceIdx += 1
                        if (sourceIdx >= orderedSources.size) {
                            _micLevel.value = 0f
                            if (passiveCoexistMode) {
                                passiveSilenceRetries += 1
                                if (passiveSilenceRetries >= 3) break
                            }
                            delay(900L)
                            sourceIdx = 0
                        }
                        continue
                    }

                    // Only attach hardware DSP effects when NOT coexisting with WebRTC's own capture pipeline.
                    val sessionId = candidate.audioSessionId
                    if (!passiveCoexistMode) {
                        try {
                            if (NoiseSuppressor.isAvailable()) {
                                noiseSuppressor = NoiseSuppressor.create(sessionId)?.apply { enabled = true }
                            }
                        } catch (_: Throwable) {
                            noiseSuppressor = null
                        }
                        try {
                            if (AcousticEchoCanceler.isAvailable()) {
                                echoCanceler = AcousticEchoCanceler.create(sessionId)?.apply { enabled = true }
                            }
                        } catch (_: Throwable) {
                            echoCanceler = null
                        }
                    }

                    recorder = candidate
                    audioRecord = candidate
                    try {
                        candidate.startRecording()
                    } catch (e: Throwable) {
                        Log.w(TAG, "AudioRecord startRecording failed for source=$source: ${e.message}")
                        releaseAudioEffects()
                        try {
                            candidate.release()
                        } catch (_: Throwable) {
                        }
                        recorder = null
                        audioRecord = null
                        sourceIdx += 1
                        if (passiveCoexistMode && sourceIdx >= orderedSources.size) {
                            passiveSilenceRetries += 1
                            if (passiveSilenceRetries >= 3) {
                                _micLevel.value = 0f
                                break
                            }
                            sourceIdx = 0
                            delay(900L)
                        } else {
                            delay(150L)
                        }
                        continue
                    }

                    val vad = ContinuousVoiceActivityDetector(farFieldBoost = _farFieldVoiceBoostEnabled.value)
                    var hpPrevX = 0.0
                    var hpPrevY = 0.0
                    var consecutiveZeroPeakFrames = 0
                    var consecutiveReadErrors = 0
                    var framesSinceStart = 0
                    var yieldToWebRtc = false
                    var silencedRotateNeeded = false

                    while (isActive) {
                        if (passiveCoexistMode && (System.currentTimeMillis() - lastWebRtcSampleMs) < 500L) {
                            yieldToWebRtc = true
                            break
                        }
                        val read = candidate.read(buffer, 0, buffer.size)
                        if (read > 0) {
                            consecutiveReadErrors = 0
                            framesSinceStart += 1

                            // WebRTC Priority Guard: verify at ~60ms, ~180ms, ~360ms, and every ~1.0s
                            // that our VAD recorder has NOT silenced any other active recorder (WebRTC).
                            if (passiveCoexistMode && (framesSinceStart == 3 || framesSinceStart == 9 || framesSinceStart == 18 || framesSinceStart % 50 == 0)) {
                                if (isWebRtcCompromised(sessionId)) {
                                    Log.w(
                                        TAG,
                                        "Passive mic monitor yielded immediately to protect WebRTC voice capture (source=$source)"
                                    )
                                    yieldToWebRtc = true
                                    break
                                }
                            }

                            var rawPeakAbs = 0
                            var filteredSum = 0.0
                            var filteredPeakAbs = 0
                            val hpAlpha = if (_antiFanClarityEnabled.value) 0.915 else 0.95
                            for (i in 0 until read) {
                                val sampleInt = buffer[i].toInt()
                                val rawAbs = abs(sampleInt)
                                if (rawAbs > rawPeakAbs) rawPeakAbs = rawAbs
                                // 1st-order speech-band high-pass filter:
                                // Noise Cancel ON (~225 Hz @ 16 kHz) cuts fan/AC/street rumble while preserving far-field voice body.
                                // Standard (~130 Hz @ 16 kHz) strips 50/60 Hz mains hum.
                                val x = sampleInt.toDouble()
                                val y = hpAlpha * (hpPrevY + x - hpPrevX)
                                hpPrevX = x
                                hpPrevY = y
                                val yAbs = abs(y).toInt()
                                if (yAbs > filteredPeakAbs) filteredPeakAbs = yAbs
                                filteredSum += y * y
                            }
                            if (rawPeakAbs > 0) {
                                consecutiveZeroPeakFrames = 0
                                if (passiveCoexistMode && framesSinceStart >= 10) {
                                    lastWorkingCoexistSource = source
                                }
                                pcmFrameConsumer?.invoke(buffer, read)
                                if (emitSpeakingLevelFlag) {
                                    val rms = sqrt(filteredSum / read)
                                    _micLevel.value = vad.processFrame(
                                        rms = rms,
                                        peakAbs = filteredPeakAbs,
                                        nowMs = System.currentTimeMillis()
                                    )
                                } else if (_micLevel.value != 0f) {
                                    _micLevel.value = 0f
                                }
                            } else {
                                consecutiveZeroPeakFrames += 1
                                val clientSilenced = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                    try {
                                        candidate.activeRecordingConfiguration?.isClientSilenced == true
                                    } catch (_: Throwable) {
                                        false
                                    }
                                } else {
                                    false
                                }
                                // If OS AudioPolicy silenced this source (e.g. MIC silenced while WebRTC
                                // holds VOICE_COMMUNICATION), rotate cleanly to the next candidate source.
                                if (passiveCoexistMode && (clientSilenced || consecutiveZeroPeakFrames >= 18)) {
                                    Log.i(
                                        TAG,
                                        "Mic monitor source=$source silenced by OS AudioPolicy; rotating source"
                                    )
                                    if (lastWorkingCoexistSource == source) {
                                        lastWorkingCoexistSource = null
                                    }
                                    silencedRotateNeeded = true
                                    break
                                }
                                if (emitSpeakingLevelFlag) {
                                    _micLevel.value = vad.processFrame(
                                        rms = 0.0,
                                        peakAbs = 0,
                                        nowMs = System.currentTimeMillis()
                                    )
                                } else if (_micLevel.value != 0f) {
                                    _micLevel.value = 0f
                                }
                            }
                        } else {
                            consecutiveReadErrors += 1
                            if (consecutiveReadErrors >= 10) {
                                silencedRotateNeeded = true
                                break
                            }
                            delay(25L)
                        }
                    }

                    releaseAudioEffects()
                    try {
                        candidate.stop()
                    } catch (_: Throwable) {
                    }
                    try {
                        candidate.release()
                    } catch (_: Throwable) {
                    }
                    recorder = null
                    audioRecord = null

                    if (!isActive || yieldToWebRtc) {
                        _micLevel.value = 0f
                        break
                    }
                    if (silencedRotateNeeded) {
                        _micLevel.value = 0f
                        sourceIdx += 1
                        if (passiveCoexistMode) {
                            if (sourceIdx >= orderedSources.size) {
                                passiveSilenceRetries += 1
                                if (passiveSilenceRetries >= 2) {
                                    // Stop retrying after testing all candidate sources twice to avoid HAL thrash
                                    break
                                }
                                sourceIdx = 0
                                delay(2200L)
                            } else {
                                delay(80L)
                            }
                        } else {
                            if (sourceIdx % orderedSources.size == 0) {
                                delay(1000L)
                            } else {
                                delay(80L)
                            }
                        }
                    }
                }
            } catch (e: Throwable) {
                Log.w(TAG, "AudioRecord voice activity monitor unavailable: ${e.message}")
                _micLevel.value = 0f
            } finally {
                releaseAudioEffects()
                try {
                    recorder?.stop()
                } catch (_: Throwable) {
                }
                try {
                    recorder?.release()
                } catch (_: Throwable) {
                }
                audioRecord = null
                activeMonitorPassive = null
                _micLevel.value = 0f
            }
        }
    }

    fun stopMicMonitor() {
        monitorJob?.cancel()
        monitorJob = null
        activeMonitorPassive = null
        _micLevel.value = 0f
    }

    fun applyAudioRouting(
        speakerOn: Boolean = _speakerphoneOn.value,
        userInitiated: Boolean = false
    ) {
        applyEffectiveVoiceRoute(speakerOn = speakerOn, userInitiated = userInitiated)
    }

    fun setSpeakerphone(enabled: Boolean, userInitiated: Boolean = true) {
        applyEffectiveVoiceRoute(speakerOn = enabled, userInitiated = userInitiated)
    }

    fun resetAudioRouting() {
        mainHandler.removeCallbacks(deferredRouteRestoreRunnable)
        voiceSessionRoutingActive = false
        youtubeStageActive = false
        userForcedSpeakerOverHeadset = false
        setDeafened(false)
        releaseDynamicsProcessing()
        releaseYouTubeLoudnessEnhancer()
        releaseCallVoiceLoudnessEnhancer()
        try {
            savedMusicStreamVolume?.let { prevMusic ->
                audioManager?.setStreamVolume(AudioManager.STREAM_MUSIC, prevMusic, 0)
            }
            savedMusicStreamVolume = null
            val mgr = audioManager
            if (mgr != null) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    mgr.clearCommunicationDevice()
                } else {
                    @Suppress("DEPRECATION")
                    if (mgr.isBluetoothScoOn) {
                        try {
                            mgr.stopBluetoothSco()
                            mgr.isBluetoothScoOn = false
                        } catch (_: Exception) {
                        }
                    }
                    @Suppress("DEPRECATION")
                    mgr.isSpeakerphoneOn = false
                }
                mgr.mode = AudioManager.MODE_NORMAL
            }
        } catch (e: Exception) {
            Log.w(TAG, "Could not reset audio route: ${e.message}")
        }
        refreshConnectedAudioDevice()
    }

    fun toggleSpeakerphone(): Boolean {
        val next = !_speakerphoneOn.value
        applyEffectiveVoiceRoute(speakerOn = next, userInitiated = true)
        return _speakerphoneOn.value
    }

    private fun applyResidualGainAttenuation(desiredNormalized: Float, hardwareNormalized: Float) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
        val residualDb = computeResidualAttenuationDb(desiredNormalized, hardwareNormalized)
        try {
            // Only engage global output-mix DynamicsProcessing for explicit whisper-low volume (<18%)
            // so normal voice calls never attach a global DSP effect to session 0.
            if (desiredNormalized >= 0.18f || residualDb >= -0.25f) {
                releaseDynamicsProcessing()
                return
            }
            val dp = dynamicsProcessing ?: run {
                val config = DynamicsProcessing.Config.Builder(
                    DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
                    2,
                    false,
                    0,
                    false,
                    0,
                    false,
                    0,
                    false
                ).build()
                DynamicsProcessing(0, 0, config).also { dynamicsProcessing = it }
            }
            dp.setInputGainAllChannelsTo(residualDb)
            dp.enabled = true
        } catch (e: Throwable) {
            // Gracefully ignored on OEMs/Robolectric where global output mix session 0 is unavailable
            Log.d(TAG, "DynamicsProcessing global attenuation unavailable: ${e.message}")
        }
    }

    private fun releaseDynamicsProcessing() {
        try {
            dynamicsProcessing?.enabled = false
            dynamicsProcessing?.release()
        } catch (_: Throwable) {
        }
        dynamicsProcessing = null
    }

    fun setMasterVolume(normalizedLevel: Float, showSystemUi: Boolean = false) {
        val clamped = (kotlin.math.round(normalizedLevel.coerceIn(0f, 1f) * 100f) / 100f).coerceIn(0f, 1f)
        _masterVolume.value = clamped
        try {
            activeMediaPlayer?.setVolume(clamped, clamped)
        } catch (_: Exception) {
        }
        try {
            val mgr = audioManager ?: return
            val maxVol = mgr.getStreamMaxVolume(AudioManager.STREAM_VOICE_CALL).coerceAtLeast(1)
            val minVol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                mgr.getStreamMinVolume(AudioManager.STREAM_VOICE_CALL).coerceAtLeast(0)
            } else {
                0
            }
            val flags = if (showSystemUi) AudioManager.FLAG_SHOW_UI else 0
            if (clamped <= 0.005f) {
                _deafened.value = true
                mgr.setStreamVolume(AudioManager.STREAM_VOICE_CALL, minVol, flags)
                mgr.adjustStreamVolume(AudioManager.STREAM_VOICE_CALL, AudioManager.ADJUST_MUTE, 0)
                if (voiceSessionRoutingActive && !youtubeStageActive) {
                    mgr.setStreamVolume(AudioManager.STREAM_MUSIC, 0, 0)
                }
                applyResidualGainAttenuation(0f, 1f)
            } else {
                if (_deafened.value) {
                    _deafened.value = false
                    mgr.adjustStreamVolume(AudioManager.STREAM_VOICE_CALL, AudioManager.ADJUST_UNMUTE, 0)
                }
                val lowestAudibleIndex = if (minVol == 0 && maxVol >= 1) 1 else minVol
                // Ceil to nearest hardware step >= desired, then apply exact dB residual attenuation
                // via DynamicsProcessing so 2%..100% is genuinely audible and silky smooth.
                val rawSpan = minVol + (maxVol - minVol) * clamped
                val targetIndex = ceil(rawSpan.toDouble())
                    .toInt()
                    .coerceIn(lowestAudibleIndex, maxVol)
                mgr.setStreamVolume(AudioManager.STREAM_VOICE_CALL, targetIndex, flags)

                // Mirror proportional level to STREAM_MUSIC only when YouTube stage is NOT active,
                // so room YouTube songs retain their own independent high volume & slider control.
                if (voiceSessionRoutingActive && !youtubeStageActive) {
                    val musicMax = mgr.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                    val musicIndex = ceil((musicMax * clamped).toDouble())
                        .toInt()
                        .coerceIn(1, musicMax)
                    mgr.setStreamVolume(AudioManager.STREAM_MUSIC, musicIndex, 0)
                }

                val hardwareNormalized = (targetIndex.toFloat() / maxVol.toFloat()).coerceIn(0.01f, 1f)
                applyResidualGainAttenuation(clamped, hardwareNormalized)
            }
            applyCallVoiceLoudnessEnhancer()
        } catch (e: Exception) {
            Log.w(TAG, "Could not adjust call volume: ${e.message}")
        }
    }

    /**
     * Activates or deactivates dedicated media-stream management for the Voice Room YouTube stage.
     * Prevents Android's MODE_IN_COMMUNICATION ducking from making songs too quiet.
     */
    fun setYouTubeStageActive(active: Boolean, muted: Boolean = false) {
        youtubeStageActive = active
        try {
            val mgr = audioManager ?: return
            if (active) {
                if (savedMusicStreamVolume == null) {
                    savedMusicStreamVolume = mgr.getStreamVolume(AudioManager.STREAM_MUSIC)
                }
                applyYouTubeAudioOutput(muted = muted)
            } else {
                releaseYouTubeLoudnessEnhancer()
                if (!voiceSessionRoutingActive) {
                    savedMusicStreamVolume?.let { prev ->
                        mgr.setStreamVolume(AudioManager.STREAM_MUSIC, prev, 0)
                    }
                    savedMusicStreamVolume = null
                }
            }
            applyCallVoiceLoudnessEnhancer()
        } catch (e: Exception) {
            Log.w(TAG, "Could not update YouTube stage audio state: ${e.message}")
        }
    }

    fun setYouTubeVolume(fraction: Float, muted: Boolean = false) {
        val clamped = fraction.coerceIn(0f, 1f)
        _youtubeVolume.value = clamped
        if (youtubeStageActive) {
            applyYouTubeAudioOutput(muted = muted)
        }
    }

    fun setYouTubeBoostEnabled(enabled: Boolean, muted: Boolean = false) {
        _youtubeBoostEnabled.value = enabled
        if (youtubeStageActive) {
            applyYouTubeAudioOutput(muted = muted)
        }
    }

    private fun applyYouTubeAudioOutput(muted: Boolean) {
        val mgr = audioManager ?: return
        val vol = _youtubeVolume.value.coerceIn(0f, 1f)
        val boosted = _youtubeBoostEnabled.value
        try {
            val musicMax = mgr.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
            if (muted || vol <= 0.01f) {
                releaseYouTubeLoudnessEnhancer()
                // Mute at YouTube player level; keep STREAM_MUSIC non-destructive unless fully silenced
            } else {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && mgr.isStreamMute(AudioManager.STREAM_MUSIC)) {
                    mgr.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_UNMUTE, 0)
                }
                // Map 0.01..1.0 cleanly onto STREAM_MUSIC; when Boost is ON, bias the curve upward
                // to counter Android MODE_IN_COMMUNICATION attenuation on WebView media playback.
                val curveFraction = if (boosted) {
                    (0.35f + vol * 0.65f).coerceIn(0.35f, 1f)
                } else {
                    vol
                }
                val targetIndex = (musicMax * curveFraction).roundToInt().coerceIn(1, musicMax)
                mgr.setStreamVolume(AudioManager.STREAM_MUSIC, targetIndex, 0)
                if (boosted && vol >= 0.1f) {
                    applyYouTubeLoudnessEnhancer(gainMb = (550 * vol).roundToInt().coerceIn(150, 600))
                } else {
                    releaseYouTubeLoudnessEnhancer()
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Could not apply YouTube media volume: ${e.message}")
        }
    }

    private fun applyYouTubeLoudnessEnhancer(gainMb: Int) {
        runCatching {
            val enhancer = youtubeLoudnessEnhancer ?: LoudnessEnhancer(0).also {
                youtubeLoudnessEnhancer = it
            }
            enhancer.setTargetGain(gainMb.coerceIn(0, 650))
            if (!enhancer.enabled) {
                enhancer.enabled = true
            }
        }.onFailure { err ->
            Log.d(TAG, "LoudnessEnhancer unavailable on this device: ${err.message}")
            releaseYouTubeLoudnessEnhancer()
        }
    }

    private fun releaseYouTubeLoudnessEnhancer() {
        runCatching {
            youtubeLoudnessEnhancer?.enabled = false
            youtubeLoudnessEnhancer?.release()
        }
        youtubeLoudnessEnhancer = null
    }

    private fun applyCallVoiceLoudnessEnhancer() {
        val shouldBoost = voiceConferenceActive &&
            _farFieldVoiceBoostEnabled.value &&
            !_deafened.value &&
            _masterVolume.value >= 0.35f &&
            !youtubeStageActive
        if (!shouldBoost) {
            releaseCallVoiceLoudnessEnhancer()
            return
        }
        val targetGainMb = if (_audioOutputLabel.value == "Loudspeaker") 400 else 250
        runCatching {
            val enhancer = callVoiceLoudnessEnhancer ?: LoudnessEnhancer(0).also {
                callVoiceLoudnessEnhancer = it
            }
            enhancer.setTargetGain(targetGainMb)
            if (!enhancer.enabled) {
                enhancer.enabled = true
            }
        }.onFailure { err ->
            Log.d(TAG, "Call Voice LoudnessEnhancer unavailable on this device: ${err.message}")
            releaseCallVoiceLoudnessEnhancer()
        }
    }

    private fun releaseCallVoiceLoudnessEnhancer() {
        runCatching {
            callVoiceLoudnessEnhancer?.enabled = false
            callVoiceLoudnessEnhancer?.release()
        }
        callVoiceLoudnessEnhancer = null
    }

    fun setDeafened(deafen: Boolean) {
        if (_deafened.value == deafen) return
        _deafened.value = deafen
        applyCallVoiceLoudnessEnhancer()
        try {
            val mgr = audioManager ?: return
            mgr.adjustStreamVolume(
                AudioManager.STREAM_VOICE_CALL,
                if (deafen) AudioManager.ADJUST_MUTE else AudioManager.ADJUST_UNMUTE,
                0
            )
            if (!deafen) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && mgr.isStreamMute(AudioManager.STREAM_VOICE_CALL)) {
                    mgr.adjustStreamVolume(AudioManager.STREAM_VOICE_CALL, AudioManager.ADJUST_UNMUTE, 0)
                }
                val curVol = mgr.getStreamVolume(AudioManager.STREAM_VOICE_CALL)
                if (curVol <= 0) {
                    val maxVol = mgr.getStreamMaxVolume(AudioManager.STREAM_VOICE_CALL).coerceAtLeast(1)
                    val restored = (maxVol * 0.7f).toInt().coerceIn(1, maxVol)
                    mgr.setStreamVolume(AudioManager.STREAM_VOICE_CALL, restored, 0)
                }
                if (_masterVolume.value <= 0.005f) {
                    _masterVolume.value = readCurrentCallVolumeNormalized().coerceAtLeast(MIN_HARDWARE_VOLUME)
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Could not toggle call stream mute: ${e.message}")
        }
    }

    fun toggleDeafen(): Boolean {
        val next = !_deafened.value
        setDeafened(next)
        return next
    }

    /**
     * Handles physical Android hardware Volume Up / Volume Down button presses during live
     * voice rooms and 1-to-1 calls. Uses fine-grained software+hardware stepping all the way
     * down to 2% (0.02f) so users can lower room/call audio smoothly to whisper level.
     */
    fun adjustCallVolumeByHardwareKey(direction: Int) {
        val raise = direction == AudioManager.ADJUST_RAISE
        val nextVolume = stepHardwareVolume(_masterVolume.value, raise = raise)
        setMasterVolume(nextVolume, showSystemUi = true)
        _hardwareVolumeHudTick.value = System.currentTimeMillis()
    }

    fun refreshSystemCallVolume() {
        val normalized = readCurrentCallVolumeNormalized()
        // Preserve user's fine-grained low volume (2%..20%) when system stream is already at its minimum audible notch
        val current = _masterVolume.value
        if (current in MIN_HARDWARE_VOLUME..0.20f && normalized <= 0.25f) {
            return
        }
        _masterVolume.value = normalized.coerceAtLeast(MIN_HARDWARE_VOLUME)
        if (_masterVolume.value > 0.005f && _deafened.value) {
            _deafened.value = false
        }
    }

    fun playAnnouncementChime(scope: CoroutineScope) {
        if (!appSoundsEnabled) return
        scope.launch(Dispatchers.IO) {
            playSynthesizedTones(
                notes = listOf(660.0 to 0.18, 880.0 to 0.24)
            )
        }
    }

    /**
     * Plays the dramatic "Big Boss is coming!" entry sequence:
     * 1. Royal 3-tone brass-like fanfare chime via AudioTrack.
     * 2. If a custom audio URL (https://...) or locally uploaded SAF file exists, plays it via MediaPlayer.
     * 3. Automatically falls back to synthesized authoritative TextToSpeech voice speaking [phrase].
     */
    fun playBigBossEntrySound(
        scope: CoroutineScope,
        customAudioUrl: String = "",
        phrase: String = "Attention everyone! Big Boss is coming!",
        preferLocalUpload: Boolean = true
    ) {
        if (!appSoundsEnabled) return
        specialAudioJob?.cancel()
        stopActiveMediaPlayer()
        specialAudioJob = scope.launch(Dispatchers.IO) {
            _isPlayingSpecialAudio.value = true
            try {
                // Dramatic 3-note royal entry fanfare (D4 -> A4 -> D5 chord sweep)
                playSynthesizedTones(
                    notes = listOf(293.66 to 0.16, 440.0 to 0.16, 587.33 to 0.32)
                )
                delay(120L)

                val trimmedUrl = customAudioUrl.trim()
                val localFile = if (preferLocalUpload) getLocalCustomEntryAudioFile(appContext) else null

                val playedCustom = when {
                    trimmedUrl.startsWith("https://", ignoreCase = true) ||
                        trimmedUrl.startsWith("http://", ignoreCase = true) -> {
                        playMediaUrlOrFile(url = trimmedUrl, file = null)
                    }
                    localFile != null -> {
                        playMediaUrlOrFile(url = null, file = localFile)
                    }
                    else -> false
                }

                if (!playedCustom) {
                    withContext(Dispatchers.Main) {
                        speakTtsInternal(phrase.ifBlank { "Attention everyone! Big Boss is coming!" })
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Big Boss entry sound error: ${e.message}")
            } finally {
                _isPlayingSpecialAudio.value = false
            }
        }
    }

    /**
     * Plays a room-wide Big Boss announcement: either custom audio URL or spoken TextToSpeech.
     */
    fun speakAnnouncement(
        scope: CoroutineScope,
        text: String,
        audioUrl: String = ""
    ) {
        if (!appSoundsEnabled) return
        specialAudioJob?.cancel()
        stopActiveMediaPlayer()
        specialAudioJob = scope.launch(Dispatchers.IO) {
            _isPlayingSpecialAudio.value = true
            try {
                playSynthesizedTones(listOf(660.0 to 0.14, 880.0 to 0.22))
                delay(100L)
                val cleanUrl = audioUrl.trim()
                val playedAudio = if (cleanUrl.startsWith("https://", ignoreCase = true) ||
                    cleanUrl.startsWith("http://", ignoreCase = true)
                ) {
                    playMediaUrlOrFile(url = cleanUrl, file = null)
                } else {
                    false
                }
                if (!playedAudio && text.isNotBlank()) {
                    withContext(Dispatchers.Main) {
                        speakTtsInternal("Big Boss announcement. $text")
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Announcement audio error: ${e.message}")
            } finally {
                _isPlayingSpecialAudio.value = false
            }
        }
    }

    /**
     * Plays a crisp, ultra-subtle 70ms soft chime once a voice room connects cleanly,
     * replacing the looping connecting beep without stealing WebRTC AudioFocus.
     */
    fun playRoomConnectedChime(scope: CoroutineScope) {
        if (!appSoundsEnabled) return
        scope.launch(Dispatchers.IO) {
            try {
                val sampleRate = 22050
                val durationSec = 0.072
                val totalSamples = (sampleRate * durationSec).toInt().coerceAtLeast(100)
                val pcm = ShortArray(totalSamples)
                for (i in 0 until totalSamples) {
                    val t = i.toDouble() / sampleRate
                    val attack = (i / 140.0).coerceAtMost(1.0)
                    val release = ((totalSamples - i) / 520.0).coerceIn(0.0, 1.0)
                    val env = attack * release
                    val sig = 0.78 * sin(2.0 * Math.PI * 783.99 * t) +
                        0.22 * sin(2.0 * Math.PI * 1046.50 * t)
                    pcm[i] = (sig * 5200.0 * env).toInt()
                        .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                        .toShort()
                }
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(pcm.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                track.write(pcm, 0, pcm.size)
                track.play()
                delay(110L)
                track.stop()
                track.release()
            } catch (_: Exception) {
            }
        }
    }

    private suspend fun playMediaUrlOrFile(url: String?, file: File?): Boolean {
        return try {
            val mp = MediaPlayer()
            activeMediaPlayer = mp
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            if (file != null) {
                mp.setDataSource(file.absolutePath)
            } else if (!url.isNullOrBlank()) {
                mp.setDataSource(url)
            } else {
                mp.release()
                activeMediaPlayer = null
                return false
            }
            mp.prepare()
            mp.start()
            val maxWaitMs = mp.duration.takeIf { it in 500..25_000 }?.toLong() ?: 8_000L
            var waited = 0L
            while (mp.isPlaying && waited < maxWaitMs) {
                delay(120L)
                waited += 120L
            }
            stopActiveMediaPlayer()
            true
        } catch (e: Exception) {
            Log.w(TAG, "Custom audio playback fallback to TTS: ${e.message}")
            stopActiveMediaPlayer()
            false
        }
    }

    private suspend fun playSynthesizedTones(notes: List<Pair<Double, Double>>) {
        try {
            val sampleRate = 22050
            val totalSeconds = notes.sumOf { it.second }
            val totalSamples = (sampleRate * totalSeconds).toInt().coerceAtLeast(100)
            val pcm = ShortArray(totalSamples)
            var cursor = 0
            for ((freq, durSec) in notes) {
                val segSamples = (sampleRate * durSec).toInt().coerceAtLeast(1)
                for (i in 0 until segSamples) {
                    val idx = cursor + i
                    if (idx >= totalSamples) break
                    val t = i.toDouble() / sampleRate
                    val attack = (i / 350.0).coerceAtMost(1.0)
                    val release = ((segSamples - i) / 600.0).coerceIn(0.0, 1.0)
                    val env = attack * release
                    // Blend fundamental + warm 2nd harmonic for rich chime
                    val sig = 0.75 * sin(2.0 * Math.PI * freq * t) +
                        0.25 * sin(2.0 * Math.PI * (freq * 2.0) * t)
                    pcm[idx] = (sig * 13500.0 * env).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                }
                cursor += segSamples
            }
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(pcm.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            track.write(pcm, 0, pcm.size)
            track.play()
            delay((totalSeconds * 1000).toLong() + 100L)
            track.stop()
            track.release()
        } catch (e: Exception) {
            Log.w(TAG, "Chime playback skipped: ${e.message}")
        }
    }

    /**
     * Starts, switches, or stops looping call audio tones cleanly:
     * - [CallToneMode.RANDOM_SEARCHING]: soft ambient sonar/chime background pulse while finding a match.
     * - [CallToneMode.OUTGOING_RINGBACK]: classic telecom dual-tone (440+480 Hz) ringback for caller.
     * - [CallToneMode.INCOMING_RINGTONE]: incoming receiving ringtone for callee (device ringtone or melodic synth).
     * - [CallToneMode.CONNECTING]: soft rhythmic connecting chime played without stealing WebRTC AudioFocus
     *   if a call or room is still establishing audio, stopping immediately once connected.
     * - [CallToneMode.NONE]: stops any active tone immediately.
     */
    fun updateCallTone(scope: CoroutineScope, targetMode: CallToneMode) {
        val effectiveMode = if (appSoundsEnabled && !voiceConferenceActive) targetMode else CallToneMode.NONE
        if (_activeCallToneMode.value == effectiveMode && (effectiveMode == CallToneMode.NONE || callToneJob?.isActive == true)) {
            return
        }
        stopCallTone()
        if (effectiveMode == CallToneMode.NONE) return
        _activeCallToneMode.value = effectiveMode
        callToneJob = scope.launch(Dispatchers.IO) {
            try {
                when (effectiveMode) {
                    CallToneMode.RANDOM_SEARCHING -> loopRandomSearchingBackgroundSound()
                    CallToneMode.OUTGOING_RINGBACK -> loopOutgoingRingbackTone()
                    CallToneMode.INCOMING_RINGTONE -> loopIncomingReceivingRingtone()
                    CallToneMode.CONNECTING -> loopConnectingTone()
                    CallToneMode.NONE -> Unit
                }
            } catch (_: kotlinx.coroutines.CancellationException) {
                // Clean cancellation when call connects, ends, or user disables call sound
            } catch (e: Exception) {
                Log.w(TAG, "Call tone loop stopped: ${e.message}")
            } finally {
                stopActiveCallToneOutputs()
                if (_activeCallToneMode.value == effectiveMode) {
                    _activeCallToneMode.value = CallToneMode.NONE
                }
            }
        }
    }

    fun stopCallTone() {
        callToneJob?.cancel()
        callToneJob = null
        stopActiveCallToneOutputs()
        _activeCallToneMode.value = CallToneMode.NONE
    }

    private fun requestCallToneAudioFocus() {
        // Never steal AudioFocus or change AudioManager.mode while Jitsi WebRTC is active or pre-connecting!
        if (voiceConferenceActive || silentPreconnectActive) return
        try {
            val mgr = audioManager ?: return
            // Ensure stale MODE_IN_COMMUNICATION from a prior voice room/call does not swallow ringback/ringtone audio,
            // while never interrupting an active Jitsi silent pre-connect during ringing.
            if (!voiceSessionRoutingActive && !voiceConferenceActive && !silentPreconnectActive && mgr.mode != AudioManager.MODE_NORMAL) {
                try {
                    mgr.mode = AudioManager.MODE_NORMAL
                } catch (_: Exception) {
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                    .setAudioAttributes(attrs)
                    .setWillPauseWhenDucked(false)
                    .build()
                callToneFocusRequest = req
                mgr.requestAudioFocus(req)
            } else {
                @Suppress("DEPRECATION")
                mgr.requestAudioFocus(null, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            }
        } catch (e: Exception) {
            Log.d(TAG, "Call tone audio focus skipped: ${e.message}")
        }
    }

    private fun abandonCallToneAudioFocus() {
        try {
            val mgr = audioManager ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val req = callToneFocusRequest ?: return
                callToneFocusRequest = null
                mgr.abandonAudioFocusRequest(req)
            } else {
                // Only abandon legacy audio focus when we actually hold it outside active/preconnected calls
                if (!voiceConferenceActive && !silentPreconnectActive) {
                    @Suppress("DEPRECATION")
                    mgr.abandonAudioFocus(null)
                }
            }
        } catch (_: Exception) {
        }
    }

    private fun stopActiveCallToneOutputs() {
        try {
            activeSystemRingtone?.let { r ->
                if (r.isPlaying) r.stop()
            }
        } catch (_: Exception) {
        }
        activeSystemRingtone = null
        try {
            activeCallToneTrack?.let { t ->
                if (t.playState == AudioTrack.PLAYSTATE_PLAYING) t.stop()
                t.release()
            }
        } catch (_: Exception) {
        }
        activeCallToneTrack = null
        abandonCallToneAudioFocus()
    }

    private suspend fun loopRandomSearchingBackgroundSound() {
        requestCallToneAudioFocus()
        val sampleRate = 22050
        // Warm, clearly audible ambient searching pulse (G4 + D5 + G5 shimmer) for 0.90s every 2.05s
        val durationSec = 0.90
        val totalSamples = (sampleRate * durationSec).toInt()
        val pcm = ShortArray(totalSamples)
        for (i in 0 until totalSamples) {
            val t = i.toDouble() / sampleRate
            val env = sin(Math.PI * i.toDouble() / totalSamples)
            val wave = 0.55 * sin(2.0 * Math.PI * 392.0 * t) +
                0.30 * sin(2.0 * Math.PI * 587.33 * t) +
                0.15 * sin(2.0 * Math.PI * 783.99 * t)
            pcm[i] = (wave * 17500.0 * env)
                .toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                .toShort()
        }
        while (kotlinx.coroutines.currentCoroutineContext().let { it[Job]?.isActive == true }) {
            playCallToneBuffer(
                pcm = pcm,
                sampleRate = sampleRate,
                usage = AudioAttributes.USAGE_MEDIA,
                contentType = AudioAttributes.CONTENT_TYPE_MUSIC,
                durationMs = (durationSec * 1000).toLong()
            )
            delay(1150L)
        }
    }

    private suspend fun loopOutgoingRingbackTone() {
        requestCallToneAudioFocus()
        val sampleRate = 22050
        // Crisp telecom dual-tone ringback (440 Hz + 480 Hz), 1.5s ON / 1.8s OFF.
        // Uses USAGE_MEDIA so the caller always hears loud, clear ringing before WebRTC activates.
        val durationSec = 1.50
        val totalSamples = (sampleRate * durationSec).toInt()
        val pcm = ShortArray(totalSamples)
        for (i in 0 until totalSamples) {
            val t = i.toDouble() / sampleRate
            val fadeIn = (i / 550.0).coerceAtMost(1.0)
            val fadeOut = ((totalSamples - i) / 550.0).coerceIn(0.0, 1.0)
            val env = fadeIn * fadeOut
            val dualTone = 0.5 * sin(2.0 * Math.PI * 440.0 * t) +
                0.5 * sin(2.0 * Math.PI * 480.0 * t)
            pcm[i] = (dualTone * 21500.0 * env)
                .toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                .toShort()
        }
        while (kotlinx.coroutines.currentCoroutineContext().let { it[Job]?.isActive == true }) {
            playCallToneBuffer(
                pcm = pcm,
                sampleRate = sampleRate,
                usage = AudioAttributes.USAGE_MEDIA,
                contentType = AudioAttributes.CONTENT_TYPE_SONIFICATION,
                durationMs = (durationSec * 1000).toLong()
            )
            delay(1800L)
        }
    }

    private suspend fun loopIncomingReceivingRingtone() {
        // CRITICAL INSTANT-AUDIO FIX:
        // When WebRTC silent pre-connect is active, DO NOT launch system RingtoneManager
        // (STREAM_RING / USAGE_NOTIFICATION_RINGTONE) or steal AudioFocus — doing so forces
        // Android's AudioPolicyManager to switch the Audio HAL out of MODE_IN_COMMUNICATION,
        // causing 1.5-2.5 seconds of dead audio when the user taps Accept. Playing our bright
        // synthesized ringtone over USAGE_MEDIA keeps WebRTC's voice HAL hot and unbroken (0ms).
        if (!silentPreconnectActive) {
            requestCallToneAudioFocus()
        }
        // Use system ringtone ONLY when NOT pre-connecting WebRTC and device ringer is normal + audible.
        val canUseSystemRinger = !silentPreconnectActive && try {
            val mgr = audioManager
            mgr != null &&
                mgr.ringerMode == AudioManager.RINGER_MODE_NORMAL &&
                mgr.getStreamVolume(AudioManager.STREAM_RING) > 0
        } catch (_: Exception) {
            false
        }

        val startedNativeRingtone = if (canUseSystemRinger) {
            try {
                val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                val ringtone = uri?.let { RingtoneManager.getRingtone(appContext, it) }
                if (ringtone != null) {
                    ringtone.audioAttributes = AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        ringtone.isLooping = true
                    }
                    activeSystemRingtone = ringtone
                    ringtone.play()
                    delay(180L)
                    if (ringtone.isPlaying) {
                        true
                    } else {
                        try { ringtone.stop() } catch (_: Exception) {}
                        activeSystemRingtone = null
                        false
                    }
                } else {
                    false
                }
            } catch (e: Exception) {
                Log.w(TAG, "System ringtone unavailable, using synthesized melody: ${e.message}")
                activeSystemRingtone = null
                false
            }
        } else {
            false
        }

        if (startedNativeRingtone) {
            while (kotlinx.coroutines.currentCoroutineContext().let { it[Job]?.isActive == true }) {
                try {
                    val r = activeSystemRingtone ?: break
                    if (!r.isPlaying) r.play()
                } catch (_: Exception) {
                    break
                }
                delay(1200L)
            }
            return
        }

        // Loud, bright synthesized incoming phone ringtone melody over USAGE_MEDIA
        // (guaranteed audible on all Android phones/emulators regardless of system ringtone URI/ringer stream).
        val sampleRate = 22050
        val notes = listOf(
            523.25 to 0.14, // C5
            659.25 to 0.14, // E5
            783.99 to 0.14, // G5
            1046.50 to 0.24, // C6
            0.0 to 0.08,    // short pause
            783.99 to 0.14, // G5
            1046.50 to 0.30 // C6
        )
        val totalSec = notes.sumOf { it.second }
        val totalSamples = (sampleRate * totalSec).toInt().coerceAtLeast(100)
        val pcm = ShortArray(totalSamples)
        var cursor = 0
        for ((freq, durSec) in notes) {
            val seg = (sampleRate * durSec).toInt().coerceAtLeast(1)
            for (i in 0 until seg) {
                val idx = cursor + i
                if (idx >= totalSamples) break
                if (freq <= 0.0) {
                    pcm[idx] = 0
                    continue
                }
                val t = i.toDouble() / sampleRate
                val env = (i / 220.0).coerceAtMost(1.0) * ((seg - i) / 420.0).coerceIn(0.0, 1.0)
                val sig = 0.70 * sin(2.0 * Math.PI * freq * t) + 0.30 * sin(2.0 * Math.PI * (freq * 2.0) * t)
                pcm[idx] = (sig * 23500.0 * env)
                    .toInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                    .toShort()
            }
            cursor += seg
        }
        while (kotlinx.coroutines.currentCoroutineContext().let { it[Job]?.isActive == true }) {
            playCallToneBuffer(
                pcm = pcm,
                sampleRate = sampleRate,
                usage = AudioAttributes.USAGE_MEDIA,
                contentType = AudioAttributes.CONTENT_TYPE_SONIFICATION,
                durationMs = (totalSec * 1000).toLong()
            )
            delay(1250L)
        }
    }

    /**
     * Gentle, clearly audible rhythmic connecting sound (soft C5 -> E5 pulse every 1.25s)
     * played WITHOUT requesting AudioFocus or changing AudioManager.mode so Jitsi WebRTC
     * establishes audio cleanly in parallel and cancels this sound the millisecond audio connects.
     */
    private suspend fun loopConnectingTone() {
        val sampleRate = 22050
        val notes = listOf(
            523.25 to 0.14, // C5
            0.0 to 0.06,    // brief breath
            659.25 to 0.22  // E5
        )
        val totalSec = notes.sumOf { it.second }
        val totalSamples = (sampleRate * totalSec).toInt().coerceAtLeast(100)
        val pcm = ShortArray(totalSamples)
        var cursor = 0
        for ((freq, durSec) in notes) {
            val seg = (sampleRate * durSec).toInt().coerceAtLeast(1)
            for (i in 0 until seg) {
                val idx = cursor + i
                if (idx >= totalSamples) break
                if (freq <= 0.0) {
                    pcm[idx] = 0
                    continue
                }
                val t = i.toDouble() / sampleRate
                val fadeIn = (i / 280.0).coerceAtMost(1.0)
                val fadeOut = ((seg - i) / 480.0).coerceIn(0.0, 1.0)
                val env = fadeIn * fadeOut
                val wave = 0.78 * sin(2.0 * Math.PI * freq * t) +
                    0.22 * sin(2.0 * Math.PI * (freq * 2.0) * t)
                pcm[idx] = (wave * 17500.0 * env)
                    .toInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                    .toShort()
            }
            cursor += seg
        }
        while (kotlinx.coroutines.currentCoroutineContext().let { it[Job]?.isActive == true }) {
            playCallToneBuffer(
                pcm = pcm,
                sampleRate = sampleRate,
                usage = AudioAttributes.USAGE_MEDIA,
                contentType = AudioAttributes.CONTENT_TYPE_SONIFICATION,
                durationMs = (totalSec * 1000).toLong()
            )
            delay(850L)
        }
    }

    private suspend fun playCallToneBuffer(
        pcm: ShortArray,
        sampleRate: Int,
        usage: Int,
        contentType: Int,
        durationMs: Long
    ) {
        var track: AudioTrack? = null
        try {
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(4096)
            val bufferBytes = minBuf * 2
            track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(usage)
                        .setContentType(contentType)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(bufferBytes)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
            if (track.state != AudioTrack.STATE_INITIALIZED) {
                Log.w(TAG, "Call tone AudioTrack failed to initialize (state=${track.state})")
                delay(durationMs)
                return
            }
            activeCallToneTrack = track
            track.setVolume(AudioTrack.getMaxVolume())
            val startMs = System.currentTimeMillis()
            track.play()
            var offset = 0
            val chunkSize = 2048
            while (offset < pcm.size && kotlinx.coroutines.currentCoroutineContext().let { it[Job]?.isActive == true }) {
                val toWrite = minOf(chunkSize, pcm.size - offset)
                val written = track.write(pcm, offset, toWrite, AudioTrack.WRITE_BLOCKING)
                if (written <= 0) break
                offset += written
            }
            // Wait for any remaining buffered audio to finish playing cleanly without truncating the tone
            val elapsedMs = System.currentTimeMillis() - startMs
            val remainingMs = (durationMs - elapsedMs + 160L).coerceAtLeast(160L)
            delay(remainingMs)
        } catch (e: Exception) {
            Log.w(TAG, "Call tone AudioTrack skipped: ${e.message}")
            delay(durationMs)
        } finally {
            try {
                track?.let {
                    if (it.playState == AudioTrack.PLAYSTATE_PLAYING) it.stop()
                    it.release()
                }
            } catch (_: Exception) {
            }
            if (activeCallToneTrack === track) {
                activeCallToneTrack = null
            }
        }
    }

    fun stopActiveMediaPlayer() {
        try {
            activeMediaPlayer?.let { mp ->
                if (mp.isPlaying) mp.stop()
                mp.release()
            }
        } catch (_: Exception) {
        }
        activeMediaPlayer = null
    }

    fun releasePlayback() {
        unregisterAudioRouteListeners()
        stopCallTone()
        specialAudioJob?.cancel()
        specialAudioJob = null
        stopActiveMediaPlayer()
        releaseDynamicsProcessing()
        releaseYouTubeLoudnessEnhancer()
        releaseCallVoiceLoudnessEnhancer()
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (_: Exception) {
        }
        tts = null
        ttsReady = false
    }
}

enum class CallToneMode {
    NONE,
    RANDOM_SEARCHING,
    OUTGOING_RINGBACK,
    INCOMING_RINGTONE,
    CONNECTING
}
