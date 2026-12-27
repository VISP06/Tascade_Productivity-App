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
import com.example.tascade.data.SavedTimerState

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
    private val saveTimerState: suspend (Int, Boolean, Boolean, Long?) -> Unit
    private val nowMillis: () -> Long
    private val delayMillis: suspend (Long) -> Unit
    private var restoreJob: Job? = null
    private var timerJob: Job? = null

    private val _timerValue = MutableStateFlow(1500)
    val timerValue: StateFlow<Int> = _timerValue.asStateFlow()

    private val _isRunning = MutableStateFlow(false)
    val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

    private val _isWorkSession = MutableStateFlow(true)
    val isWorkSession: StateFlow<Boolean> = _isWorkSession.asStateFlow()

    private val _workDuration = MutableStateFlow(1500)
    val workDuration: StateFlow<Int> = _workDuration.asStateFlow()

    private val _breakDuration = MutableStateFlow(300)
    val breakDuration: StateFlow<Int> = _breakDuration.asStateFlow()

    constructor(dataStore: TimerDataStore) : super() {
        savedStateFlow = dataStore.savedStateFlow
        saveTimerState = dataStore::saveTimerState
        nowMillis = System::currentTimeMillis
        delayMillis = { delay(it) }
        restoreState()
    }

    internal constructor(
        savedStateFlow: Flow<SavedTimerState>,
        saveTimerState: suspend (Int, Boolean, Boolean, Long?) -> Unit,
        nowMillis: () -> Long,
        scope: CoroutineScope,
        delayMillis: suspend (Long) -> Unit = { delay(it) }
    ) : super(scope) {
        this.savedStateFlow = savedStateFlow
        this.saveTimerState = saveTimerState
        this.nowMillis = nowMillis
        this.delayMillis = delayMillis
        restoreState()
    }

    private fun cancelRestore() {
        restoreJob?.cancel()
        restoreJob = null
    }

    private fun cancelTimer() {
        timerJob?.cancel()
        timerJob = null
    }

    private fun restoreState() {
        restoreJob = viewModelScope.launch {
            val state = savedStateFlow.first()
            val restored = restoreTimerState(
                savedState = state,
                nowMillis = nowMillis(),
                workDuration = _workDuration.value,
                breakDuration = _breakDuration.value
            )
            // Guard against cancellation completing concurrently with state.first().
            ensureActive()
            _isWorkSession.value = restored.isWork
            _timerValue.value = restored.timeRemaining
            if (restored.isRunning) {
                startTimerInternal(preservedTargetTime = restored.targetTime)
            } else {
                _isRunning.value = false
                if (state.isRunning) {
                    saveTimerState(restored.timeRemaining, restored.isWork, false, null)
                }
            }
        }
    }

    fun pauseTimer() {
        cancelRestore()
        _isRunning.value = false
        cancelTimer()
        viewModelScope.launch {
            saveTimerState(_timerValue.value, _isWorkSession.value, false, null)
        }
    }

    fun resetTimer() {
        cancelRestore()
        _isRunning.value = false
        cancelTimer()
        _timerValue.value = _workDuration.value
        _isWorkSession.value = true
        viewModelScope.launch {
            //datastore gets resetted
            saveTimerState(_workDuration.value, true, false, null)
        }
    }

    fun startTimer() {
        cancelRestore()
        startTimerInternal(preservedTargetTime = null)
    }

    private fun startTimerInternal(preservedTargetTime: Long?) {
        if (_isRunning.value) return

        timerJob = viewModelScope.launch {
            _isRunning.value = true
            var currentTargetTime = preservedTargetTime ?: (nowMillis() + _timerValue.value * 1000L)
            saveTimerState(_timerValue.value, _isWorkSession.value, true, currentTargetTime)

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
                        viewModelScope.launch {
                            saveTimerState(remainingSeconds, isWork, true, target)
                        }
                    }
                    delayMillis(((remainingMillis - 1L) % 1000L) + 1L)
                } else if (_isWorkSession.value) {
                    val breakTargetTime = currentTargetTime + _breakDuration.value * 1000L
                    val breakRemainingMillis = breakTargetTime - now
                    if (breakRemainingMillis > 0L) {
                        val breakRemainingSeconds = ceilSeconds(breakRemainingMillis)
                        _isWorkSession.value = false
                        _timerValue.value = breakRemainingSeconds
                        currentTargetTime = breakTargetTime
                        //save state on Work->Break transition
                        saveTimerState(breakRemainingSeconds, false, true, breakTargetTime)
                    } else {
                        _isRunning.value = false
                        _isWorkSession.value = true
                        _timerValue.value = _workDuration.value
                        //save state on session end
                        saveTimerState(_workDuration.value, true, false, null)
                    }
                } else {
                    _isRunning.value = false
                    _isWorkSession.value = true
                    _timerValue.value = _workDuration.value
                    //save state on session end
                    saveTimerState(_workDuration.value, true, false, null)
                }
            }
        }
    }

    fun increaseWorkTime() {
        if (_workDuration.value < 6000){
            _workDuration.value += 60
        }
    }

    fun decreaseWorkTime() {
        if (_workDuration.value > 60) {
            _workDuration.value -= 60
        }
    }

    fun increaseBreakTime() {
        if (_breakDuration.value < 1800){
            _breakDuration.value += 60
        }
    }

    fun decreaseBreakTime() {
        if (_breakDuration.value > 60){
            _breakDuration.value -= 60
        }
    }
}

class PomodoroViewModelFactory(private val timerDataStore: TimerDataStore) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(PomodoroViewModel::class.java)) {
            return PomodoroViewModel(timerDataStore) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}