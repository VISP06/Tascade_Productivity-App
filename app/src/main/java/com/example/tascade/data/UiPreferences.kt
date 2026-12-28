package com.example.tascade.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.tascade.ui.theme.ThemeMode
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.uiDataStore by preferencesDataStore("ui_prefs")

/** Small UI preferences: the app theme mode and the full-screen timer's own dark mode. */
class UiPreferences internal constructor(private val dataStore: DataStore<Preferences>) {
    constructor(context: Context) : this(context.uiDataStore)

    companion object {
        val FULLSCREEN_DARK = booleanPreferencesKey("fullscreen_dark")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val VOICE_USE_MODEL = booleanPreferencesKey("voice_use_model")
    }

    val fullScreenDark: Flow<Boolean> = dataStore.data.map { it[FULLSCREEN_DARK] ?: false }

    suspend fun setFullScreenDark(dark: Boolean) {
        dataStore.edit { it[FULLSCREEN_DARK] = dark }
    }

    /** Light, dark or system. Defaults to light, which is how the app looked before. */
    val themeMode: Flow<ThemeMode> = dataStore.data.map { ThemeMode.fromName(it[THEME_MODE]) }

    /**
     * Whether the voice assistant asks an on-device model to word the title and description. Off by default: quick
     * rule-based parsing is instant and uses no extra memory.
     */
    val voiceUseModel: Flow<Boolean> = dataStore.data.map { it[VOICE_USE_MODEL] ?: false }

    suspend fun setVoiceUseModel(on: Boolean) {
        dataStore.edit { it[VOICE_USE_MODEL] = on }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { it[THEME_MODE] = mode.name }
    }
}