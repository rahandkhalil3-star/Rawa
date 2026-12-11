package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AppPreferences
import com.example.model.FlashPattern
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "ronachat_prefs")

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val FLASH_ON_SILENT = booleanPreferencesKey("flash_on_silent")
        val FLASH_ON_VIBRATE = booleanPreferencesKey("flash_on_vibrate")
        val FLASH_PATTERN = stringPreferencesKey("flash_pattern")
        val DARK_THEME = booleanPreferencesKey("dark_theme")
    }

    val preferencesFlow: Flow<AppPreferences> = context.dataStore.data.map { prefs ->
        AppPreferences(
            flashOnSilent = prefs[Keys.FLASH_ON_SILENT] ?: true,
            flashOnVibrate = prefs[Keys.FLASH_ON_VIBRATE] ?: true,
            flashPattern = FlashPattern.fromRaw(prefs[Keys.FLASH_PATTERN]),
            darkThemeEnabled = prefs[Keys.DARK_THEME] ?: false
        )
    }

    suspend fun setFlashOnSilent(enabled: Boolean) {
        context.dataStore.edit { it[Keys.FLASH_ON_SILENT] = enabled }
    }

    suspend fun setFlashOnVibrate(enabled: Boolean) {
        context.dataStore.edit { it[Keys.FLASH_ON_VIBRATE] = enabled }
    }

    suspend fun setFlashPattern(pattern: FlashPattern) {
        context.dataStore.edit { it[Keys.FLASH_PATTERN] = pattern.name }
    }

    suspend fun setDarkThemeEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DARK_THEME] = enabled }
    }
}
