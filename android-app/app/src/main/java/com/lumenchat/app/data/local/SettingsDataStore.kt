package com.lumenchat.app.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.lumenchat.app.data.model.AppSettings
import com.lumenchat.app.data.model.ReplyMode
import com.lumenchat.app.data.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore by preferencesDataStore(name = "lumen_settings")

class SettingsDataStore(private val context: Context) {

    private object Keys {
        val SYSTEM_INSTRUCTION = stringPreferencesKey("system_instruction")
        val AUTO_READ_RESPONSES = booleanPreferencesKey("auto_read_responses")
        val SPEECH_RATE = floatPreferencesKey("speech_rate")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val SERVER_URL = stringPreferencesKey("server_url")
        val REPLY_MODE = stringPreferencesKey("reply_mode")
    }

    val settingsFlow: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        val rawTheme = prefs[Keys.THEME_MODE] ?: ThemeMode.SYSTEM.name
        val parsedTheme = runCatching { ThemeMode.valueOf(rawTheme) }.getOrDefault(ThemeMode.SYSTEM)
        AppSettings(
            // People who never edited the old "Lumen" introduction get the new name
            systemInstruction = prefs[Keys.SYSTEM_INSTRUCTION]
                ?.let { if (it.startsWith("You are Lumen,")) it.replaceFirst("Lumen", "Doves AI") else it }
                ?: AppSettings.DEFAULT_SYSTEM_INSTRUCTION,
            autoReadResponses = prefs[Keys.AUTO_READ_RESPONSES] ?: false,
            speechRate = (prefs[Keys.SPEECH_RATE] ?: 1.0f).coerceIn(0.75f, 1.5f),
            themeMode = parsedTheme,
            serverUrl = prefs[Keys.SERVER_URL].orEmpty(),
            replyMode = ReplyMode.entries.firstOrNull { it.name == prefs[Keys.REPLY_MODE] }
                ?: ReplyMode.FAST
        )
    }

    suspend fun updateSystemInstruction(instruction: String) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.SYSTEM_INSTRUCTION] = instruction.take(4000)
        }
    }

    suspend fun updateAutoReadResponses(enabled: Boolean) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.AUTO_READ_RESPONSES] = enabled
        }
    }

    suspend fun updateSpeechRate(rate: Float) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.SPEECH_RATE] = rate.coerceIn(0.75f, 1.5f)
        }
    }

    suspend fun updateThemeMode(mode: ThemeMode) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
        }
    }

    suspend fun updateReplyMode(mode: ReplyMode) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.REPLY_MODE] = mode.name
        }
    }

    suspend fun updateServerUrl(url: String) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.SERVER_URL] = url.trim().trimEnd('/').take(300)
        }
    }
}
