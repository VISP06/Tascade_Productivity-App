package com.example.tascade.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore("timer_prefs")

data class SavedTimerState(
    val targetTime: Long,
    val timeRemaining: Int,
    val isRunning: Boolean,
    val isWork: Boolean,
    val workDuration: Int = TimerDataStore.DEFAULT_WORK_DURATION,
    val breakDuration: Int = TimerDataStore.DEFAULT_BREAK_DURATION,
    val isSessionTouched: Boolean = isRunning ||
        timeRemaining != if (isWork) workDuration else breakDuration
)

class TimerDataStore internal constructor(
    private val dataStore: DataStore<Preferences>
) {
    constructor(context: Context) : this(context.dataStore)

    companion object {
        //we use future time because when the user closes the app and re opens at a later point in time then
        //then it will show the time that was saved when started which is wrong as time has passed since then
        val TARGET_TIME = longPreferencesKey("target_time")
        val TIME_REMAINING = intPreferencesKey("time_remaining")
        val IS_RUNNING = booleanPreferencesKey("is_running")
        val IS_WORK = booleanPreferencesKey("is_work")
        val WORK_DURATION = intPreferencesKey("work_duration")
        val BREAK_DURATION = intPreferencesKey("break_duration")
        val IS_SESSION_TOUCHED = booleanPreferencesKey("is_session_touched")
        const val DEFAULT_WORK_DURATION = 1500
        const val DEFAULT_BREAK_DURATION = 300
    }

    private fun isPersistedSessionTouched(
        prefs: Preferences,
        isRunning: Boolean,
        isWork: Boolean,
        workDuration: Int,
        breakDuration: Int
    ): Boolean {
        val fallbackTimeRemaining = if (isWork) workDuration else breakDuration
        val timeRemaining = prefs[TIME_REMAINING] ?: fallbackTimeRemaining
        return prefs[IS_SESSION_TOUCHED] ?: (isRunning || timeRemaining != fallbackTimeRemaining)
    }

    // Read the single package
    val savedStateFlow: Flow<SavedTimerState> = dataStore.data.map { prefs ->
        val workDuration = prefs[WORK_DURATION] ?: DEFAULT_WORK_DURATION
        val breakDuration = prefs[BREAK_DURATION] ?: DEFAULT_BREAK_DURATION
        val isWork = prefs[IS_WORK] ?: true
        val isRunning = prefs[IS_RUNNING] ?: false
        val fallbackTimeRemaining = if (isWork) workDuration else breakDuration
        val timeRemaining = prefs[TIME_REMAINING] ?: fallbackTimeRemaining
        val isSessionTouched = isPersistedSessionTouched(
            prefs = prefs,
            isRunning = isRunning,
            isWork = isWork,
            workDuration = workDuration,
            breakDuration = breakDuration
        )
        SavedTimerState(
            targetTime = prefs[TARGET_TIME] ?: 0L,
            timeRemaining = timeRemaining,
            isRunning = isRunning,
            isWork = isWork,
            workDuration = workDuration,
            breakDuration = breakDuration,
            isSessionTouched = isSessionTouched
        )
    }

    suspend fun saveTimerState(
        timeRemaining: Int,
        isWork: Boolean,
        isRunning: Boolean,
        targetTime: Long? = null,
        isSessionTouched: Boolean = true
    ) {
        dataStore.edit { prefs ->
            prefs[TIME_REMAINING] = timeRemaining
            prefs[IS_WORK] = isWork
            prefs[IS_RUNNING] = isRunning
            prefs[IS_SESSION_TOUCHED] = isSessionTouched

            if (isRunning) {
                prefs[TARGET_TIME] = targetTime ?: (System.currentTimeMillis() + (timeRemaining * 1000L))
            } else {
                prefs[TARGET_TIME] = 0L
            }
        }
    }

    suspend fun saveWorkDuration(workDuration: Int) {
        saveDuration(isWorkTarget = true, newDuration = workDuration)
    }

    suspend fun saveBreakDuration(breakDuration: Int) {
        saveDuration(isWorkTarget = false, newDuration = breakDuration)
    }

    private suspend fun saveDuration(isWorkTarget: Boolean, newDuration: Int) {
        dataStore.edit { prefs ->
            val workDuration = prefs[WORK_DURATION] ?: DEFAULT_WORK_DURATION
            val breakDuration = prefs[BREAK_DURATION] ?: DEFAULT_BREAK_DURATION
            val isRunning = prefs[IS_RUNNING] ?: false
            val isWork = prefs[IS_WORK] ?: true
            val isTouched = isPersistedSessionTouched(
                prefs = prefs,
                isRunning = isRunning,
                isWork = isWork,
                workDuration = workDuration,
                breakDuration = breakDuration
            )
            // Legacy saves have no touched flag and derive it from the durations.
            // Persist it before the duration changes so a partial session stays protected.
            if (prefs[IS_SESSION_TOUCHED] == null) {
                prefs[IS_SESSION_TOUCHED] = isTouched
            }
            prefs[if (isWorkTarget) WORK_DURATION else BREAK_DURATION] = newDuration
            if (!isRunning && isWork == isWorkTarget && !isTouched) {
                prefs[TIME_REMAINING] = newDuration
                prefs[IS_WORK] = isWorkTarget
                prefs[IS_RUNNING] = false
                prefs[TARGET_TIME] = 0L
                prefs[IS_SESSION_TOUCHED] = false
            }
        }
    }
}