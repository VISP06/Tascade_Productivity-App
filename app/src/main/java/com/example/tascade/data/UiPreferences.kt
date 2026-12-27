package com.example.tascade.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.uiDataStore by preferencesDataStore("ui_prefs")

/** Small UI preferences. Currently only the full-screen timer dark mode. */
class UiPreferences internal constructor(private val dataStore: DataStore<Preferences>) {
    constructor(context: Context) : this(context.uiDataStore)

    companion object {
        val FULLSCREEN_DARK = booleanPreferencesKey("fullscreen_dark")
    }

    val fullScreenDark: Flow<Boolean> = dataStore.data.map { it[FULLSCREEN_DARK] ?: false }

    suspend fun setFullScreenDark(dark: Boolean) {
        dataStore.edit { it[FULLSCREEN_DARK] = dark }
    }
}
