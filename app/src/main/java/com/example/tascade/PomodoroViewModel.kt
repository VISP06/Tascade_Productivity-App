package com.example.tascade

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import com.example.tascade.data.TimerDataStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import com.example.tascade.data.SavedTimerState
import com.example.tascade.alarm.NoAlarms
import com.example.tascade.alarm.PomodoroAlarms

data class RestoredTimerState(
    val timeRemaining: Int,
    val isWork: Boolean,
    val isRunning: Boolean,
    val targetTime: Long = 0L
)

internal fun restoreTimerState(
    savedState: SavedTimerState,
    nowMillis: Long,
    workDuration: Int,
    breakDuration: Int
): RestoredTimerState {
    if (!savedState.isRunning || savedState.targetTime <= 0L) {
        return RestoredTimerState(
            timeRemaining = savedState.timeRemaining,
            isWork = savedState.isWork,
            isRunning = false,
            targetTime = 0L
        )
    }

    val remainingMillis = savedState.targetTime - nowMillis
    if (remainingMillis > 0L) {
        return RestoredTimerState(
            timeRemaining = ceilSeconds(remainingMillis),
            isWork = savedState.isWork,
            isRunning = true,
            targetTime = savedState.targetTime
        )
    }

    if (savedState.isWork) {
        val breakRemainingMillis = remainingMillis + breakDuration * 1000L
        if (breakRemainingMillis > 0L) {
            return RestoredTimerState(
                timeRemaining = ceilSeconds(breakRemainingMillis),
                isWork = false,
                isRunning = true,
                targetTime = savedState.targetTime + breakDuration * 1000L
            )
        }
    }

    return RestoredTimerState(
        timeRemaining = workDuration,
        isWork = true,
        isRunning = false,
        targetTime = 0L
    )
}

private fun ceilSeconds(millis: Long): Int =
    (((millis - 1L) / 1000L) + 1L).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()

class PomodoroViewModel : ViewModel {
    private val savedStateFlow: Flow<SavedTimerState>
    private val saveTimerState: suspend (Int, Boolean, Boolean, Long?, Boolean) -> Unit
    private val saveWorkDuration: suspend (Int) -> Unit
    private val saveBreakDuration: suspend (Int) -> Unit
    private val nowMillis: () -> Long
    private val alarms: PomodoroAlarms
    private val onWorkSessionCompleted: (startedAt: Long, endedAt: Long, durationSeconds: Int) -> Unit
    private var activeTargetTime = 0L
    private val delayMillis: suspend (Long) -> Unit
    private val editMutex = Mutex()
    private var restoreJob: Job? = null
    private var timerJob: Job? = null
    private var isSessionUntouched = true
    private var isRestorePending = true
    private var pendingWorkDurationDelta = 0
    private var pendingBreakDurationDelta = 0

    private val _timerValue = MutableStateFlow(TimerDataStore.DEFAULT_WORK_DURATION)
    val timerValue: StateFlow<Int> = _timerValue.asStateFlow()

    private val _isRunning = MutableStateFlow(false)
    val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

    private val _isWorkSession = MutableStateFlow(true)
    val isWorkSession: StateFlow<Boolean> = _isWorkSession.asStateFlow()

    private val _workDuration = MutableStateFlow(TimerDataStore.DEFAULT_WORK_DURATION)
    val workDuration: StateFlow<Int> = _workDuration.asStateFlow()

    private val _breakDuration = MutableStateFlow(TimerDataStore.DEFAULT_BREAK_DURATION)
    val breakDuration: StateFlow<Int> = _breakDuration.asStateFlow()

    companion object {
        private const val DURATION_STEP = 60
        private const val MIN_WORK_DURATION = 60
        private const val MAX_WORK_DURATION = 6000
        private const val MIN_BREAK_DURATION = 60
        private const val MAX_BREAK_DURATION = 1800
    }

    constructor(
        dataStore: TimerDataStore,
        alarms: PomodoroAlarms = NoAlarms,
        onWorkSessionCompleted: (Long, Long, Int) -> Unit = { _, _, _ -> }
    ) : super() {
        this.alarms = alarms
        this.onWorkSessionCompleted = onWorkSessionCompleted
        savedStateFlow = dataStore.savedStateFlow
        saveTimerState = dataStore::saveTimerState
        saveWorkDuration = dataStore::saveWorkDuration
        saveBreakDuration = dataStore::saveBreakDuration
        nowMillis = System::currentTimeMillis
        delayMillis = { delay(it) }
        restoreState()
    }

    internal constructor(
        dataStore: TimerDataStore,
        nowMillis: () -> Long,
        scope: CoroutineScope,
        delayMillis: suspend (Long) -> Unit = { delay(it) },
        alarms: PomodoroAlarms = NoAlarms,
        onWorkSessionCompleted: (Long, Long, Int) -> Unit = { _, _, _ -> }
    ) : super(scope) {
        this.alarms = alarms
        this.onWorkSessionCompleted = onWorkSessionCompleted
        savedStateFlow = dataStore.savedStateFlow
        saveTimerState = dataStore::saveTimerState
        saveWorkDuration = dataStore::saveWorkDuration
        saveBreakDuration = dataStore::saveBreakDuration
        this.nowMillis = nowMillis
        this.delayMillis = delayMillis
        restoreState()
    }

    internal constructor(
        savedStateFlow: Flow<SavedTimerState>,
        saveTimerState: suspend (Int, Boolean, Boolean, Long?) -> Unit,
        nowMillis: () -> Long,
        scope: CoroutineScope,
        delayMillis: suspend (Long) -> Unit = { delay(it) },
        saveWorkDuration: suspend (Int) -> Unit = {},
        saveBreakDuration: suspend (Int) -> Unit = {},
        alarms: PomodoroAlarms = NoAlarms,
        onWorkSessionCompleted: (Long, Long, Int) -> Unit = { _, _, _ -> }
    ) : super(scope) {
        this.alarms = alarms
        this.onWorkSessionCompleted = onWorkSessionCompleted
        this.savedStateFlow = savedStateFlow
        this.saveTimerState = { remaining, isWork, isRunning, targetTime, _ ->
            saveTimerState(remaining, isWork, isRunning, targetTime)
        }
        this.saveWorkDuration = saveWorkDuration
        this.saveBreakDuration = saveBreakDuration
        this.nowMillis = nowMillis
        this.delayMillis = delayMillis
        restoreState()
    }

    private fun enqueueTimerStateSave(
        timeRemaining: Int,
        isWork: Boolean,
        isRunning: Boolean,
        targetTime: Long?,
        isSessionTouched: Boolean
    ) {
        viewModelScope.launch {
            editMutex.withLock {
                saveTimerState(timeRemaining, isWork, isRunning, targetTime, isSessionTouched)
            }
        }
    }

    private fun enqueueWorkDurationSave(workDuration: Int) {
        viewModelScope.launch {
            editMutex.withLock {
                saveWorkDuration(workDuration)
            }
        }
    }

    private fun enqueueBreakDurationSave(breakDuration: Int) {
        viewModelScope.launch {
            editMutex.withLock {
                saveBreakDuration(breakDuration)
            }
        }
    }

    private fun cancelRestore() {
        restoreJob?.cancel()
        restoreJob = null
        if (isRestorePending) {
            isRestorePending = false
            val workDelta = pendingWorkDurationDelta
            val breakDelta = pendingBreakDurationDelta
            val hasWorkDelta = workDelta != 0
            val hasBreakDelta = breakDelta != 0
            pendingWorkDurationDelta = 0
            pendingBreakDurationDelta = 0
            if (hasWorkDelta || hasBreakDelta) {
                // The saved durations were never read, so apply the edits relative to them.
                viewModelScope.launch {
                    editMutex.withLock {
                        val saved = savedStateFlow.first()
                        val work = (saved.workDuration + workDelta).coerceIn(MIN_WORK_DURATION, MAX_WORK_DURATION)
                        val brk = (saved.breakDuration + breakDelta).coerceIn(MIN_BREAK_DURATION, MAX_BREAK_DURATION)
                        _workDuration.value = work
                        _breakDuration.value = brk
                        if (!_isRunning.value && isSessionUntouched) {
                            _timerValue.value = if (_isWorkSession.value) work else brk
                        }
                        if (work != saved.workDuration) saveWorkDuration(work)
                        if (brk != saved.breakDuration) saveBreakDuration(brk)
                    }
                }
            }
        }
    }

    private fun cancelTimer() {
        timerJob?.cancel()
        timerJob = null
    }

    private fun restoreState() {
        restoreJob = viewModelScope.launch {
            val state = savedStateFlow.first()
            // Guard against cancellation completing concurrently with state.first().
            ensureActive()
            isRestorePending = false
            val workDelta = pendingWorkDurationDelta
            val breakDelta = pendingBreakDurationDelta
            pendingWorkDurationDelta = 0
            pendingBreakDurationDelta = 0

            val mergedWorkDuration = (state.workDuration + workDelta).coerceIn(MIN_WORK_DURATION, MAX_WORK_DURATION)
            val mergedBreakDuration = (state.breakDuration + breakDelta).coerceIn(MIN_BREAK_DURATION, MAX_BREAK_DURATION)
            val restored = restoreTimerState(
                savedState = state,
                nowMillis = nowMillis(),
                workDuration = mergedWorkDuration,
                breakDuration = mergedBreakDuration
            )
            // A work phase that ended while the app was closed still counts, once.
            if (state.isRunning && state.isWork && state.targetTime > 0L && state.targetTime <= nowMillis()) {
                reportWorkSessionCompleted(state.targetTime, mergedWorkDuration)
            }
            val restoredIsUntouched = !restored.isRunning &&
                if (state.isRunning && state.targetTime > 0L) true else !state.isSessionTouched

            _workDuration.value = mergedWorkDuration
            _breakDuration.value = mergedBreakDuration
            _isWorkSession.value = restored.isWork
            isSessionUntouched = restoredIsUntouched
            _timerValue.value = if (restoredIsUntouched) {
                if (restored.isWork) mergedWorkDuration else mergedBreakDuration
            } else {
                restored.timeRemaining
            }

            if (mergedWorkDuration != state.workDuration) {
                enqueueWorkDurationSave(mergedWorkDuration)
            }
            if (mergedBreakDuration != state.breakDuration) {
                enqueueBreakDurationSave(mergedBreakDuration)
            }

            if (restored.isRunning) {
                startTimerInternal(preservedTargetTime = restored.targetTime)
            } else {
                _isRunning.value = false
                alarms.cancel()
                if (state.isRunning) {
                    enqueueTimerStateSave(
                        timeRemaining = _timerValue.value,
                        isWork = restored.isWork,
                        isRunning = false,
                        targetTime = null,
                        isSessionTouched = !restoredIsUntouched
                    )
                }
            }
        }
    }

    /** Suspends until the saved state has been applied, so widget commands act on the real timer. */
    suspend fun awaitRestore() {
        restoreJob?.join()
    }

    fun pauseTimer() {
        cancelRestore()
        _isRunning.value = false
        cancelTimer()
        alarms.cancel()
        enqueueTimerStateSave(
            timeRemaining = _timerValue.value,
            isWork = _isWorkSession.value,
            isRunning = false,
            targetTime = null,
            isSessionTouched = !isSessionUntouched
        )
    }

    fun resetTimer() {
        cancelRestore()
        _isRunning.value = false
        cancelTimer()
        alarms.cancel()
        _timerValue.value = _workDuration.value
        _isWorkSession.value = true
        isSessionUntouched = true
        //datastore gets resetted
        enqueueTimerStateSave(
            timeRemaining = _workDuration.value,
            isWork = true,
            isRunning = false,
            targetTime = null,
            isSessionTouched = false
        )
    }

    fun startTimer() {
        cancelRestore()
        startTimerInternal(preservedTargetTime = null)
    }

    private fun startTimerInternal(preservedTargetTime: Long?) {
        if (_isRunning.value) return

        timerJob = viewModelScope.launch {
            _isRunning.value = true
            isSessionUntouched = false
            var currentTargetTime = preservedTargetTime ?: (nowMillis() + _timerValue.value * 1000L)
            editMutex.withLock {
                saveTimerState(_timerValue.value, _isWorkSession.value, true, currentTargetTime, true)
            }
            scheduleAlarms(_isWorkSession.value, currentTargetTime)

            while (_isRunning.value) {
                val now = nowMillis()
                val remainingMillis = currentTargetTime - now
                if (remainingMillis > 0L) {
                    val remainingSeconds = ceilSeconds(remainingMillis)
                    val previousSeconds = _timerValue.value
                    _timerValue.value = remainingSeconds
                    if (remainingSeconds != previousSeconds && remainingSeconds % 5 == 0) {
                        val isWork = _isWorkSession.value
                        val target = currentTargetTime
                        enqueueTimerStateSave(remainingSeconds, isWork, true, target, true)
                    }
                    delayMillis(((remainingMillis - 1L) % 1000L) + 1L)
                } else if (_isWorkSession.value) {
                    reportWorkSessionCompleted(currentTargetTime, _workDuration.value)
                    val breakTargetTime = currentTargetTime + _breakDuration.value * 1000L
                    val breakRemainingMillis = breakTargetTime - now
                    if (breakRemainingMillis > 0L) {
                        val breakRemainingSeconds = ceilSeconds(breakRemainingMillis)
                        _isWorkSession.value = false
                        _timerValue.value = breakRemainingSeconds
                        currentTargetTime = breakTargetTime
                        scheduleAlarms(false, breakTargetTime)
                        //save state on Work->Break transition
                        editMutex.withLock {
                            saveTimerState(breakRemainingSeconds, false, true, breakTargetTime, true)
                        }
                    } else {
                        _isRunning.value = false
                        alarms.cancel()
                        _isWorkSession.value = true
                        _timerValue.value = _workDuration.value
                        isSessionUntouched = true
                        //save state on session end
                        editMutex.withLock {
                            saveTimerState(_workDuration.value, true, false, null, false)
                        }
                    }
                } else {
                    _isRunning.value = false
                    alarms.cancel()
                    _isWorkSession.value = true
                    _timerValue.value = _workDuration.value
                    isSessionUntouched = true
                    //save state on session end
                    editMutex.withLock {
                        saveTimerState(_workDuration.value, true, false, null, false)
                    }
                }
            }
        }
    }

    private fun reportWorkSessionCompleted(endedAt: Long, durationSeconds: Int) {
        onWorkSessionCompleted(endedAt - durationSeconds * 1000L, endedAt, durationSeconds)
    }

    private fun scheduleAlarms(isWork: Boolean, targetTime: Long) {
        activeTargetTime = targetTime
        if (isWork) {
            alarms.schedule(targetTime, targetTime + _breakDuration.value * 1000L)
        } else {
            alarms.schedule(null, targetTime)
        }
    }

    /** Re-registers the alarms, for example after the user grants exact-alarm access. */
    fun refreshAlarms() {
        if (_isRunning.value && activeTargetTime > 0L) scheduleAlarms(_isWorkSession.value, activeTargetTime)
    }

    fun increaseWorkTime() = adjustWorkDuration(DURATION_STEP)

    fun decreaseWorkTime() = adjustWorkDuration(-DURATION_STEP)

    fun increaseBreakTime() = adjustBreakDuration(DURATION_STEP)

    fun decreaseBreakTime() = adjustBreakDuration(-DURATION_STEP)

    private fun adjustWorkDuration(delta: Int) {
        val nextDuration = (_workDuration.value + delta).coerceIn(MIN_WORK_DURATION, MAX_WORK_DURATION)
        if (nextDuration == _workDuration.value) return
        val appliedDelta = nextDuration - _workDuration.value
        _workDuration.value = nextDuration
        if (!_isRunning.value && _isWorkSession.value && isSessionUntouched) {
            _timerValue.value = nextDuration
        }
        if (isRestorePending) {
            pendingWorkDurationDelta += appliedDelta
            return
        }
        enqueueWorkDurationSave(nextDuration)
    }

    private fun adjustBreakDuration(delta: Int) {
        val nextDuration = (_breakDuration.value + delta).coerceIn(MIN_BREAK_DURATION, MAX_BREAK_DURATION)
        if (nextDuration == _breakDuration.value) return
        val appliedDelta = nextDuration - _breakDuration.value
        _breakDuration.value = nextDuration
        if (_isRunning.value && _isWorkSession.value) refreshAlarms()
        if (!_isRunning.value && !_isWorkSession.value && isSessionUntouched) {
            _timerValue.value = nextDuration
        }
        if (isRestorePending) {
            pendingBreakDurationDelta += appliedDelta
            return
        }
        enqueueBreakDurationSave(nextDuration)
    }
}

class PomodoroViewModelFactory(
    private val timerDataStore: TimerDataStore,
    private val alarms: PomodoroAlarms = NoAlarms,
    private val onWorkSessionCompleted: (Long, Long, Int) -> Unit = { _, _, _ -> }
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(PomodoroViewModel::class.java)) {
            return PomodoroViewModel(timerDataStore, alarms, onWorkSessionCompleted) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}