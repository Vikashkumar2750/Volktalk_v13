package com.example.data.theme

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.themeDataStore: DataStore<Preferences> by preferencesDataStore(name = "vdaa_theme_prefs")

/**
 * Persists the user's selected appearance mode (Dark Mode vs Light Mode) locally via DataStore.
 * Defaults to Dark Mode (`true`) to preserve Vdaa Talk's signature midnight studio aesthetic.
 */
class ThemePreferencesStore(context: Context) {
    private val appContext = context.applicationContext

    private object Keys {
        val IS_DARK_MODE = booleanPreferencesKey("is_dark_mode")
    }

    val isDarkModeFlow: Flow<Boolean> = appContext.themeDataStore.data.map { prefs ->
        prefs[Keys.IS_DARK_MODE] ?: true
    }

    suspend fun setDarkMode(isDark: Boolean) {
        appContext.themeDataStore.edit { prefs ->
            prefs[Keys.IS_DARK_MODE] = isDark
        }
    }
}
