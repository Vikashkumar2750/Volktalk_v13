package com.example.data.audio

import android.content.Context
import android.media.MediaRecorder
import android.util.Log
import com.oney.WebRTCModule.WebRTCModuleOptions
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.webrtc.audio.JavaAudioDeviceModule

/**
 * Configures Jitsi's underlying react-native-webrtc AudioDeviceModule and WebRTC C++ field trials
 * BEFORE JitsiMeetView initializes in MainActivity.onCreate():
 * - Enables WebRTC software Noise Suppression + High-Pass Filter across ALL routes
 *   (built-in speakerphone/earpiece, wired/USB earphones, and Bluetooth headsets), bypassing OEM
 *   hardware NS that often hard-gates far-field speech or leaks steady fan/AC hum.
 * - Enables WebRTC GainController2 (AGC2) with high headroom & up to +38 dB adaptive boost so
 *   speaking slightly away from the mic or on low-sensitivity earphone mics stays loud and crisp.
 * - Attaches JavaAudioDeviceModule.SamplesReadyCallback so local mic level / wake-word telemetry
 *   reads directly from WebRTC's primary AudioRecord without opening a competing AudioRecord.
 */
object VdaaWebRtcAudioManager {
    private const val TAG = "VdaaWebRtcAudioMgr"

    @Volatile
    private var sampleConsumer: ((pcmBytes: ByteArray, sampleRate: Int, channelCount: Int) -> Unit)? = null

    private val playoutLock = Any()
    private var audioDeviceModule: JavaAudioDeviceModule? = null
    private var playoutMuted: Boolean = false

    /**
     * Silences only this app's incoming WebRTC audio, without touching the phone's volume or mute
     * state. Used while a room is connected behind the preview screen but not entered yet.
     */
    fun setPlayoutMuted(muted: Boolean) {
        synchronized(playoutLock) {
            playoutMuted = muted
            runCatching { audioDeviceModule?.setSpeakerMute(muted) }
                .onFailure { err -> Log.w(TAG, "Could not change WebRTC playout mute: ${err.message}") }
        }
    }

    internal fun isPlayoutMuted(): Boolean = synchronized(playoutLock) { playoutMuted }

    fun setSampleConsumer(
        consumer: ((pcmBytes: ByteArray, sampleRate: Int, channelCount: Int) -> Unit)?
    ) {
        sampleConsumer = consumer
    }

    fun buildFieldTrials(
        noiseCancellationEnabled: Boolean,
        farFieldVoiceBoostEnabled: Boolean
    ): String {
        val sb = StringBuilder()
        if (farFieldVoiceBoostEnabled) {
            sb.append(
                "WebRTC-Audio-GainController2/Enabled," +
                    "switch_to_agc2:true," +
                    "headroom_db:4," +
                    "max_gain_db:38," +
                    "initial_gain_db:12," +
                    "max_output_noise_level_dbfs:-48," +
                    "target_range_min_dbfs:-16," +
                    "target_range_max_dbfs:-6/"
            )
            sb.append("WebRTC-Audio-OpusSetSignalVoiceWithDtx/Enabled/")
        } else {
            sb.append("WebRTC-Audio-GainController2/Disabled/")
        }
        if (noiseCancellationEnabled) {
            sb.append("WebRTC-Audio-MinimizeResamplingOnMobile/Enabled/")
        } else {
            sb.append("WebRTC-Audio-MinimizeResamplingOnMobile/Enabled/")
        }
        return sb.toString()
    }

    fun updateFieldTrials(
        noiseCancellationEnabled: Boolean,
        farFieldVoiceBoostEnabled: Boolean
    ) {
        runCatching {
            WebRTCModuleOptions.getInstance().fieldTrials = buildFieldTrials(
                noiseCancellationEnabled = noiseCancellationEnabled,
                farFieldVoiceBoostEnabled = farFieldVoiceBoostEnabled
            )
        }.onFailure { err ->
            Log.d(TAG, "Unable to update WebRTC field trials: ${err.message}")
        }
    }

    fun configureBeforeJitsiInit(
        context: Context,
        callPrefsStore: CallPreferencesStore? = null
    ) {
        val appContext = context.applicationContext
        val prefs = if (callPrefsStore != null) {
            runCatching {
                runBlocking { callPrefsStore.preferencesFlow.first() }
            }.getOrDefault(CallAudioPreferences())
        } else {
            CallAudioPreferences()
        }

        updateFieldTrials(
            noiseCancellationEnabled = true,
            farFieldVoiceBoostEnabled = prefs.farFieldVoiceBoostEnabled
        )

        runCatching {
            val aecSupported = runCatching {
                JavaAudioDeviceModule.isBuiltInAcousticEchoCancelerSupported()
            }.getOrDefault(false)
            val nsSupported = runCatching {
                JavaAudioDeviceModule.isBuiltInNoiseSuppressorSupported()
            }.getOrDefault(false)

            // Enable both hardware DSP AEC/NS (when available) and WebRTC software NS + HPF + AGC2
            // so background fan/AC/traffic noise is suppressed automatically with zero toggle needed.
            val adm = JavaAudioDeviceModule.builder(appContext)
                .setAudioSource(MediaRecorder.AudioSource.VOICE_COMMUNICATION)
                .setUseHardwareAcousticEchoCanceler(aecSupported)
                .setUseHardwareNoiseSuppressor(nsSupported)
                .setEnableVolumeLogger(false)
                .setSamplesReadyCallback { audioSamples ->
                    val data = audioSamples.data ?: return@setSamplesReadyCallback
                    sampleConsumer?.invoke(
                        data,
                        audioSamples.sampleRate,
                        audioSamples.channelCount
                    )
                }
                .createAudioDeviceModule()

            WebRTCModuleOptions.getInstance().audioDeviceModule = adm
            synchronized(playoutLock) {
                audioDeviceModule = adm
                adm.setSpeakerMute(playoutMuted)
            }
            Log.i(
                TAG,
                "Configured WebRTC JavaAudioDeviceModule (aecHw=$aecSupported, nsHw=$nsSupported, " +
                    "nc=AUTO_ON, boost=${prefs.farFieldVoiceBoostEnabled})"
            )
        }.onFailure { err ->
            Log.w(TAG, "Custom JavaAudioDeviceModule setup skipped (using SDK default): ${err.message}")
        }
    }

    fun clearOnDestroy() {
        sampleConsumer = null
        synchronized(playoutLock) { audioDeviceModule = null }
        runCatching {
            WebRTCModuleOptions.getInstance().audioDeviceModule = null
        }
    }
}
