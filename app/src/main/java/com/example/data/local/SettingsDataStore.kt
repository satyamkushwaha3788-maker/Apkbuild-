package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "app_build_settings"
)

data class AppSettings(
    val themeMode: String = "DARK",      // DARK, LIGHT, SYSTEM
    val language: String = "EN",         // EN, HI, HINGLISH
    val autoValidate: Boolean = true,
    val maxAutoFixRetries: Int = 2,
    val inAppAlerts: Boolean = true,
    val soundAlerts: Boolean = false,
    val editorFontSizeSp: Int = 13,
    val wordWrap: Boolean = false
)

class SettingsRepository(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val LANGUAGE = stringPreferencesKey("app_language")
        val AUTO_VALIDATE = booleanPreferencesKey("auto_validate")
        val MAX_RETRIES = intPreferencesKey("max_auto_fix_retries")
        val IN_APP_ALERTS = booleanPreferencesKey("in_app_alerts")
        val SOUND_ALERTS = booleanPreferencesKey("sound_alerts")
        val EDITOR_FONT_SIZE = intPreferencesKey("editor_font_size")
        val WORD_WRAP = booleanPreferencesKey("word_wrap")
    }

    val settingsFlow: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        AppSettings(
            themeMode = prefs[Keys.THEME_MODE] ?: "DARK",
            language = prefs[Keys.LANGUAGE] ?: "EN",
            autoValidate = prefs[Keys.AUTO_VALIDATE] ?: true,
            maxAutoFixRetries = prefs[Keys.MAX_RETRIES] ?: 2,
            inAppAlerts = prefs[Keys.IN_APP_ALERTS] ?: true,
            soundAlerts = prefs[Keys.SOUND_ALERTS] ?: false,
            editorFontSizeSp = prefs[Keys.EDITOR_FONT_SIZE] ?: 13,
            wordWrap = prefs[Keys.WORD_WRAP] ?: false
        )
    }

    suspend fun setThemeMode(mode: String) {
        context.settingsDataStore.edit { it[Keys.THEME_MODE] = mode }
    }

    suspend fun setLanguage(lang: String) {
        context.settingsDataStore.edit { it[Keys.LANGUAGE] = lang }
    }

    suspend fun setAutoValidate(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.AUTO_VALIDATE] = enabled }
    }

    suspend fun setMaxAutoFixRetries(count: Int) {
        context.settingsDataStore.edit { it[Keys.MAX_RETRIES] = count.coerceIn(0, 5) }
    }

    suspend fun setInAppAlerts(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.IN_APP_ALERTS] = enabled }
    }

    suspend fun setSoundAlerts(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.SOUND_ALERTS] = enabled }
    }

    suspend fun setEditorFontSize(sizeSp: Int) {
        context.settingsDataStore.edit { it[Keys.EDITOR_FONT_SIZE] = sizeSp.coerceIn(10, 20) }
    }

    suspend fun setWordWrap(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.WORD_WRAP] = enabled }
    }
}
