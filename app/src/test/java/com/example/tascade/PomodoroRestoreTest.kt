package com.example.tascade

import com.example.tascade.data.SavedTimerState
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PomodoroRestoreTest {

    @Test
    fun activeWork_restoresRemainingFromTargetTimeAndResumes() {
        val now = 1_000_000L
        val saved = SavedTimerState(
            targetTime = now + 90_000L,
            timeRemaining = 1500,
            isRunning = true,
            isWork = true
        )

        val restored = restoreTimerState(
            savedState = saved,
            nowMillis = now,
            workDuration = 1500,
            breakDuration = 300
        )

        assertEquals(
            RestoredTimerState(timeRemaining = 90, isWork = true, isRunning = true, targetTime = now + 90_000L),
            restored
        )
    }

    @Test
    fun overdueWork_transitionsToBreakSubtractingOverrun() {
        val now = 1_000_000L
        val saved = SavedTimerState(
            targetTime = now - 45_000L,
            timeRemaining = 10,
            isRunning = true,
            isWork = true
        )

        val restored = restoreTimerState(
            savedState = saved,
            nowMillis = now,
            workDuration = 1500,
            breakDuration = 300
        )

        assertEquals(
            RestoredTimerState(timeRemaining = 255, isWork = false, isRunning = true, targetTime = now + 255_000L),
            restored
        )
    }

    @Test
    fun bothPhasesExpired_returnsFreshPausedWorkSession() {
        val now = 1_000_000L
        val saved = SavedTimerState(
            targetTime = now - 300_000L,
            timeRemaining = 10,
            isRunning = true,
            isWork = true
        )

        val restored = restoreTimerState(
            savedState = saved,
            nowMillis = now,
            workDuration = 1500,
            breakDuration = 300
        )

        assertEquals(
            RestoredTimerState(timeRemaining = 1500, isWork = true, isRunning = false),
            restored
        )
    }

    @Test
    fun pausedState_keepsSavedTimeAndDoesNotResume() {
        val now = 1_000_000L
        val saved = SavedTimerState(
            targetTime = 0L,
            timeRemaining = 420,
            isRunning = false,
            isWork = false
        )

        val restored = restoreTimerState(
            savedState = saved,
            nowMillis = now,
            workDuration = 1500,
            breakDuration = 300
        )

        assertEquals(
            RestoredTimerState(timeRemaining = 420, isWork = false, isRunning = false),
            restored
        )
    }

    @Test
    fun expiredBreak_returnsFreshPausedWorkSession() {
        val now = 1_000_000L
        val saved = SavedTimerState(
            targetTime = now - 1_000L,
            timeRemaining = 30,
            isRunning = true,
            isWork = false
        )

        val restored = restoreTimerState(
            savedState = saved,
            nowMillis = now,
            workDuration = 1500,
            breakDuration = 300
        )

        assertEquals(
            RestoredTimerState(timeRemaining = 1500, isWork = true, isRunning = false),
            restored
        )
    }

    @Test
    fun activeWork_roundsPartialSecondUp() {
        val now = 1_000_000L
        val saved = SavedTimerState(
            targetTime = now + 200L,
            timeRemaining = 5,
            isRunning = true,
            isWork = true
        )

        val restored = restoreTimerState(
            savedState = saved,
            nowMillis = now,
            workDuration = 1500,
            breakDuration = 300
        )

        assertEquals(
            RestoredTimerState(timeRemaining = 1, isWork = true, isRunning = true, targetTime = now + 200L),
            restored
        )
    }

    @Test
    fun activeBreak_restoresRemainingFromTargetTimeAndKeepsBreakPhase() {
        val now = 1_000_000L
        val saved = SavedTimerState(
            targetTime = now + 120_000L,
            timeRemaining = 300,
            isRunning = true,
            isWork = false
        )

        val restored = restoreTimerState(
            savedState = saved,
            nowMillis = now,
            workDuration = 1500,
            breakDuration = 300
        )

        assertEquals(
            RestoredTimerState(timeRemaining = 120, isWork = false, isRunning = true, targetTime = now + 120_000L),
            restored
        )
    }

    private data class SavedCall(
        val timeRemaining: Int,
        val isWork: Boolean,
        val isRunning: Boolean,
        val targetTime: Long? = null
    )

    @Test
    fun viewModelRestore_runningStateStartsTimerAndPersistsRunning() {
        val now = 1_000_000L
        val saved = SavedTimerState(
            targetTime = now + 90_000L,
            timeRemaining = 1500,
            isRunning = true,
            isWork = true
        )
        val savedCalls = mutableListOf<SavedCall>()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val viewModel = PomodoroViewModel(
                savedStateFlow = flowOf(saved),
                saveTimerState = { remaining, isWork, isRunning, targetTime ->
                    savedCalls.add(SavedCall(remaining, isWork, isRunning, targetTime))
                },
                nowMillis = { now },
                scope = scope
            )

            assertTrue(viewModel.isRunning.value)
            assertTrue(viewModel.isWorkSession.value)
            assertEquals(90, viewModel.timerValue.value)
            assertEquals(
                listOf(
                    SavedCall(
                        timeRemaining = 90,
                        isWork = true,
                        isRunning = true,
                        targetTime = now + 90_000L
                    )
                ),
                savedCalls
            )
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun viewModelRestore_fullExpiryPersistsPausedWorkSession() {
        val now = 1_000_000L
        val saved = SavedTimerState(
            targetTime = now - 300_000L,
            timeRemaining = 10,
            isRunning = true,
            isWork = true
        )
        val savedCalls = mutableListOf<SavedCall>()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val viewModel = PomodoroViewModel(
                savedStateFlow = flowOf(saved),
                saveTimerState = { remaining, isWork, isRunning, targetTime ->
                    savedCalls.add(SavedCall(remaining, isWork, isRunning, targetTime))
                },
                nowMillis = { now },
                scope = scope
            )

            assertFalse(viewModel.isRunning.value)
            assertTrue(viewModel.isWorkSession.value)
            assertEquals(1500, viewModel.timerValue.value)
            assertEquals(
                listOf(SavedCall(timeRemaining = 1500, isWork = true, isRunning = false, targetTime = null)),
                savedCalls
            )
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun viewModelRestore_nearDeadlinePreservesExactTargetTime() {
        val now = 1_000_000L
        val target = now + 500L
        val saved = SavedTimerState(
            targetTime = target,
            timeRemaining = 5,
            isRunning = true,
            isWork = true
        )
        val savedCalls = mutableListOf<SavedCall>()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val viewModel = PomodoroViewModel(
                savedStateFlow = flowOf(saved),
                saveTimerState = { remaining, isWork, isRunning, targetTime ->
                    savedCalls.add(SavedCall(remaining, isWork, isRunning, targetTime))
                },
                nowMillis = { now },
                scope = scope
            )

            assertTrue(viewModel.isRunning.value)
            assertTrue(viewModel.isWorkSession.value)
            assertEquals(1, viewModel.timerValue.value)
            assertEquals(
                listOf(
                    SavedCall(
                        timeRemaining = 1,
                        isWork = true,
                        isRunning = true,
                        targetTime = target
                    )
                ),
                savedCalls
            )
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun viewModelRestore_overdueWorkPreservesExactBreakTargetTime() {
        val now = 1_000_000L
        val savedTarget = now - 45_500L
        val expectedBreakTarget = savedTarget + 300_000L
        val saved = SavedTimerState(
            targetTime = savedTarget,
            timeRemaining = 10,
            isRunning = true,
            isWork = true
        )
        val savedCalls = mutableListOf<SavedCall>()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val viewModel = PomodoroViewModel(
                savedStateFlow = flowOf(saved),
                saveTimerState = { remaining, isWork, isRunning, targetTime ->
                    savedCalls.add(SavedCall(remaining, isWork, isRunning, targetTime))
                },
                nowMillis = { now },
                scope = scope
            )

            assertTrue(viewModel.isRunning.value)
            assertFalse(viewModel.isWorkSession.value)
            assertEquals(255, viewModel.timerValue.value)
            assertEquals(
                listOf(
                    SavedCall(
                        timeRemaining = 255,
                        isWork = false,
                        isRunning = true,
                        targetTime = expectedBreakTarget
                    )
                ),
                savedCalls
            )
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun viewModelRestore_earlyResetCancelsDelayedRestore() {
        val now = 1_000_000L
        val deferred = CompletableDeferred<SavedTimerState>()
        val savedCalls = mutableListOf<SavedCall>()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val viewModel = PomodoroViewModel(
                savedStateFlow = flow { emit(deferred.await()) },
                saveTimerState = { remaining, isWork, isRunning, targetTime ->
                    savedCalls.add(SavedCall(remaining, isWork, isRunning, targetTime))
                },
                nowMillis = { now },
                scope = scope
            )

            viewModel.resetTimer()
            deferred.complete(
                SavedTimerState(
                    targetTime = now + 90_000L,
                    timeRemaining = 90,
                    isRunning = true,
                    isWork = false
                )
            )

            assertFalse(viewModel.isRunning.value)
            assertTrue(viewModel.isWorkSession.value)
            assertEquals(1500, viewModel.timerValue.value)
            assertEquals(
                listOf(SavedCall(timeRemaining = 1500, isWork = true, isRunning = false, targetTime = null)),
                savedCalls
            )
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun viewModelRestore_earlyStartCancelsDelayedRestore() {
        val now = 1_000_000L
        val deferred = CompletableDeferred<SavedTimerState>()
        val savedCalls = mutableListOf<SavedCall>()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val viewModel = PomodoroViewModel(
                savedStateFlow = flow { emit(deferred.await()) },
                saveTimerState = { remaining, isWork, isRunning, targetTime ->
                    savedCalls.add(SavedCall(remaining, isWork, isRunning, targetTime))
                },
                nowMillis = { now },
                scope = scope
            )

            viewModel.startTimer()
            deferred.complete(
                SavedTimerState(
                    targetTime = 0L,
                    timeRemaining = 420,
                    isRunning = false,
                    isWork = false
                )
            )

            assertTrue(viewModel.isRunning.value)
            assertTrue(viewModel.isWorkSession.value)
            assertEquals(1500, viewModel.timerValue.value)
            assertEquals(
                listOf(SavedCall(timeRemaining = 1500, isWork = true, isRunning = true, targetTime = null)),
                savedCalls
            )
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun viewModelRestore_earlyPauseCancelsDelayedRestore() {
        val now = 1_000_000L
        val deferred = CompletableDeferred<SavedTimerState>()
        val savedCalls = mutableListOf<SavedCall>()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val viewModel = PomodoroViewModel(
                savedStateFlow = flow { emit(deferred.await()) },
                saveTimerState = { remaining, isWork, isRunning, targetTime ->
                    savedCalls.add(SavedCall(remaining, isWork, isRunning, targetTime))
                },
                nowMillis = { now },
                scope = scope
            )

            viewModel.pauseTimer()
            deferred.complete(
                SavedTimerState(
                    targetTime = now + 90_000L,
                    timeRemaining = 90,
                    isRunning = true,
                    isWork = true
                )
            )

            assertFalse(viewModel.isRunning.value)
            assertTrue(viewModel.isWorkSession.value)
            assertEquals(1500, viewModel.timerValue.value)
            assertEquals(
                listOf(SavedCall(timeRemaining = 1500, isWork = true, isRunning = false, targetTime = null)),
                savedCalls
            )
        } finally {
            scope.cancel()
        }
    }
}
