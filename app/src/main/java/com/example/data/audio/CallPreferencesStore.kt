package com.example.data.audio

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.callPrefsDataStore: DataStore<Preferences> by preferencesDataStore(name = "voktalk_call_prefs")

data class CallAudioPreferences(
    val callingSoundEnabled: Boolean = true,
    val receivingToneEnabled: Boolean = true,
    val notificationsEnabled: Boolean = true,
    val soundsEnabled: Boolean = true,
    val incognitoListenerEnabled: Boolean = false,
    val noiseCancellationEnabled: Boolean = true,
    val farFieldVoiceBoostEnabled: Boolean = true
)

/**
 * Persists user-controlled call, notification, sound, noise cancellation, and privacy preferences via Jetpack DataStore:
 * - [callingSoundEnabled]: background sound during random call search + outgoing ringback tone on 1-to-1 calls.
 * - [receivingToneEnabled]: incoming receiving ringtone when a friend or match rings this device.
 * - [notificationsEnabled]: master toggle for in-app and system notifications.
 * - [soundsEnabled]: master toggle for app sounds, chimes, and call tones.
 * - [incognitoListenerEnabled]: enter rooms silently as a listener without appearing in public presence until speaking/chatting.
 * - [noiseCancellationEnabled]: filters background room, fan, AC, and street noise across earphones and built-in mics.
 * - [farFieldVoiceBoostEnabled]: high-gain adaptive vocal boost so speaking slightly away from the mic or on quiet headsets stays loud and clear.
 */
class CallPreferencesStore(context: Context) {
    private val appContext = context.applicationContext

    private object Keys {
        val CALLING_SOUND_ENABLED = booleanPreferencesKey("calling_sound_enabled")
        val RECEIVING_TONE_ENABLED = booleanPreferencesKey("receiving_tone_enabled")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val SOUNDS_ENABLED = booleanPreferencesKey("sounds_enabled")
        val INCOGNITO_LISTENER_ENABLED = booleanPreferencesKey("incognito_listener_enabled")
        val NOISE_CANCELLATION_ENABLED = booleanPreferencesKey("noise_cancellation_enabled")
        val FAR_FIELD_VOICE_BOOST_ENABLED = booleanPreferencesKey("far_field_voice_boost_enabled")
    }

    val preferencesFlow: Flow<CallAudioPreferences> = appContext.callPrefsDataStore.data.map { prefs ->
        CallAudioPreferences(
            callingSoundEnabled = prefs[Keys.CALLING_SOUND_ENABLED] ?: true,
            receivingToneEnabled = prefs[Keys.RECEIVING_TONE_ENABLED] ?: true,
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
            soundsEnabled = prefs[Keys.SOUNDS_ENABLED] ?: true,
            incognitoListenerEnabled = prefs[Keys.INCOGNITO_LISTENER_ENABLED] ?: false,
            noiseCancellationEnabled = prefs[Keys.NOISE_CANCELLATION_ENABLED] ?: true,
            farFieldVoiceBoostEnabled = prefs[Keys.FAR_FIELD_VOICE_BOOST_ENABLED] ?: true
        )
    }

    suspend fun setCallingSoundEnabled(enabled: Boolean) {
        appContext.callPrefsDataStore.edit { prefs ->
            prefs[Keys.CALLING_SOUND_ENABLED] = enabled
        }
    }

    suspend fun setReceivingToneEnabled(enabled: Boolean) {
        appContext.callPrefsDataStore.edit { prefs ->
            prefs[Keys.RECEIVING_TONE_ENABLED] = enabled
        }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        appContext.callPrefsDataStore.edit { prefs ->
            prefs[Keys.NOTIFICATIONS_ENABLED] = enabled
        }
    }

    suspend fun setSoundsEnabled(enabled: Boolean) {
        appContext.callPrefsDataStore.edit { prefs ->
            prefs[Keys.SOUNDS_ENABLED] = enabled
        }
    }

    suspend fun setIncognitoListenerEnabled(enabled: Boolean) {
        appContext.callPrefsDataStore.edit { prefs ->
            prefs[Keys.INCOGNITO_LISTENER_ENABLED] = enabled
        }
    }

    suspend fun setNoiseCancellationEnabled(enabled: Boolean) {
        appContext.callPrefsDataStore.edit { prefs ->
            prefs[Keys.NOISE_CANCELLATION_ENABLED] = enabled
        }
    }

    suspend fun setFarFieldVoiceBoostEnabled(enabled: Boolean) {
        appContext.callPrefsDataStore.edit { prefs ->
            prefs[Keys.FAR_FIELD_VOICE_BOOST_ENABLED] = enabled
        }
    }
}
