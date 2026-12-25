package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.NightModePreference
import com.example.model.ReaderThemeMode
import com.example.model.ReadingDisplayMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.readerPrefsStore by preferencesDataStore(name = "reader_preferences")

data class ReaderPreferences(
    val nightMode: NightModePreference = NightModePreference.SYSTEM,
    val readerTheme: ReaderThemeMode = ReaderThemeMode.PAPER,
    val fontSizeSp: Float = 18f,
    val lineHeightMultiplier: Float = 1.65f,
    val speechRate: Float = 1.0f,
    val displayMode: ReadingDisplayMode = ReadingDisplayMode.AUTO_SCROLL,
    val autoScrollSpeed: Float = 1.0f,
    val autoTurnSeconds: Int = 18
)

class PreferencesRepository(private val context: Context) {
    private object Keys {
        val NIGHT_MODE = stringPreferencesKey("night_mode")
        val READER_THEME = stringPreferencesKey("reader_theme")
        val FONT_SIZE_SP = floatPreferencesKey("font_size_sp")
        val LINE_HEIGHT = floatPreferencesKey("line_height_multiplier")
        val SPEECH_RATE = floatPreferencesKey("speech_rate")
        val DISPLAY_MODE = stringPreferencesKey("reading_display_mode")
        val AUTO_SCROLL_SPEED = floatPreferencesKey("auto_scroll_speed")
        val AUTO_TURN_SECONDS = intPreferencesKey("auto_turn_seconds")
    }

    val preferences: Flow<ReaderPreferences> = context.readerPrefsStore.data.map { prefs ->
        val nightMode = NightModePreference.entries.firstOrNull {
            it.name == prefs[Keys.NIGHT_MODE]
        } ?: NightModePreference.SYSTEM
        val readerTheme = ReaderThemeMode.entries.firstOrNull {
            it.name == prefs[Keys.READER_THEME]
        } ?: ReaderThemeMode.PAPER
        val displayMode = ReadingDisplayMode.entries.firstOrNull {
            it.name == prefs[Keys.DISPLAY_MODE]
        } ?: ReadingDisplayMode.AUTO_SCROLL

        ReaderPreferences(
            nightMode = nightMode,
            readerTheme = readerTheme,
            fontSizeSp = (prefs[Keys.FONT_SIZE_SP] ?: 18f).coerceIn(14f, 28f),
            lineHeightMultiplier = (prefs[Keys.LINE_HEIGHT] ?: 1.65f).coerceIn(1.3f, 2.2f),
            speechRate = (prefs[Keys.SPEECH_RATE] ?: 1.0f).coerceIn(0.5f, 2.5f),
            displayMode = displayMode,
            autoScrollSpeed = (prefs[Keys.AUTO_SCROLL_SPEED] ?: 1.0f).coerceIn(0.4f, 2.5f),
            autoTurnSeconds = (prefs[Keys.AUTO_TURN_SECONDS] ?: 18).coerceIn(6, 60)
        )
    }

    suspend fun setNightMode(mode: NightModePreference) {
        context.readerPrefsStore.edit { prefs ->
            prefs[Keys.NIGHT_MODE] = mode.name
            when (mode) {
                NightModePreference.NIGHT -> prefs[Keys.READER_THEME] = ReaderThemeMode.NIGHT.name
                NightModePreference.DAY -> prefs[Keys.READER_THEME] = ReaderThemeMode.PAPER.name
                NightModePreference.SYSTEM -> Unit
            }
        }
    }

    suspend fun setReaderTheme(theme: ReaderThemeMode) {
        context.readerPrefsStore.edit { it[Keys.READER_THEME] = theme.name }
    }

    suspend fun setFontSize(sizeSp: Float) {
        context.readerPrefsStore.edit { it[Keys.FONT_SIZE_SP] = sizeSp.coerceIn(14f, 28f) }
    }

    suspend fun setLineHeight(multiplier: Float) {
        context.readerPrefsStore.edit { it[Keys.LINE_HEIGHT] = multiplier.coerceIn(1.3f, 2.2f) }
    }

    suspend fun setSpeechRate(rate: Float) {
        context.readerPrefsStore.edit { it[Keys.SPEECH_RATE] = rate.coerceIn(0.5f, 2.5f) }
    }

    suspend fun setDisplayMode(mode: ReadingDisplayMode) {
        context.readerPrefsStore.edit { it[Keys.DISPLAY_MODE] = mode.name }
    }

    suspend fun setAutoScrollSpeed(speed: Float) {
        context.readerPrefsStore.edit { it[Keys.AUTO_SCROLL_SPEED] = speed.coerceIn(0.4f, 2.5f) }
    }

    suspend fun setAutoTurnSeconds(seconds: Int) {
        context.readerPrefsStore.edit { it[Keys.AUTO_TURN_SECONDS] = seconds.coerceIn(6, 60) }
    }
}
