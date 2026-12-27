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
                listOf(SavedCall(timeRemaining = 1500, isWork = true, isRunning = true, targetTime = now + 1_500_000L)),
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

    @Test
    fun startTimer_establishesAbsoluteTargetAndCompensatesSchedulingDrift() {
        var now = 1_000_000L
        val expectedTarget = now + 1_500_000L
        val savedCalls = mutableListOf<SavedCall>()
        val requestedDelays = mutableListOf<Long>()
        val stepGate = mutableListOf<CompletableDeferred<Unit>>()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val viewModel = PomodoroViewModel(
                savedStateFlow = flowOf(
                    SavedTimerState(targetTime = 0L, timeRemaining = 1500, isRunning = false, isWork = true)
                ),
                saveTimerState = { remaining, isWork, isRunning, targetTime ->
                    savedCalls.add(SavedCall(remaining, isWork, isRunning, targetTime))
                },
                nowMillis = { now },
                scope = scope,
                delayMillis = { millis ->
                    requestedDelays.add(millis)
                    val gate = CompletableDeferred<Unit>()
                    stepGate.add(gate)
                    gate.await()
                }
            )

            viewModel.startTimer()
            assertEquals(listOf(1000L), requestedDelays)
            assertEquals(1500, viewModel.timerValue.value)
            assertEquals(
                listOf(SavedCall(timeRemaining = 1500, isWork = true, isRunning = true, targetTime = expectedTarget)),
                savedCalls
            )

            // Simulate a 350ms late wake-up (total 1350ms elapsed instead of 1000ms).
            now += 1_350L
            stepGate.removeAt(0).complete(Unit)
            assertEquals(1499, viewModel.timerValue.value)
            assertEquals(650L, requestedDelays.last())

            // Simulate a 4.1s stall jumping past 1495 (periodic save check on 1495 skipped, target still exact).
            now = expectedTarget - 1_493_400L
            stepGate.removeAt(0).complete(Unit)
            assertEquals(1494, viewModel.timerValue.value)
            assertEquals(400L, requestedDelays.last())

            // Next exact second hits 1490? Advance to 1490s remaining (periodic save keeps exact targetTime).
            now = expectedTarget - 1_490_000L
            stepGate.removeAt(0).complete(Unit)
            assertEquals(1490, viewModel.timerValue.value)
            assertEquals(1000L, requestedDelays.last())
            assertEquals(
                listOf(
                    SavedCall(timeRemaining = 1500, isWork = true, isRunning = true, targetTime = expectedTarget),
                    SavedCall(timeRemaining = 1490, isWork = true, isRunning = true, targetTime = expectedTarget)
                ),
                savedCalls
            )
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun restoredNearDeadline_preservesSubSecondTargetAndAutoTransitionsToBreakWithoutReanchoring() {
        var now = 1_000_000L
        val workTarget = now + 250L
        val expectedBreakTarget = workTarget + 300_000L
        val savedCalls = mutableListOf<SavedCall>()
        val requestedDelays = mutableListOf<Long>()
        val stepGate = mutableListOf<CompletableDeferred<Unit>>()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val viewModel = PomodoroViewModel(
                savedStateFlow = flowOf(
                    SavedTimerState(targetTime = workTarget, timeRemaining = 5, isRunning = true, isWork = true)
                ),
                saveTimerState = { remaining, isWork, isRunning, targetTime ->
                    savedCalls.add(SavedCall(remaining, isWork, isRunning, targetTime))
                },
                nowMillis = { now },
                scope = scope,
                delayMillis = { millis ->
                    requestedDelays.add(millis)
                    val gate = CompletableDeferred<Unit>()
                    stepGate.add(gate)
                    gate.await()
                }
            )

            assertEquals(1, viewModel.timerValue.value)
            assertEquals(listOf(250L), requestedDelays)
            assertEquals(
                listOf(SavedCall(timeRemaining = 1, isWork = true, isRunning = true, targetTime = workTarget)),
                savedCalls
            )

            // Wake up 150ms after workTarget; break target stays anchored to workTarget + 300s.
            now = workTarget + 150L
            stepGate.removeAt(0).complete(Unit)

            assertTrue(viewModel.isRunning.value)
            assertFalse(viewModel.isWorkSession.value)
            assertEquals(300, viewModel.timerValue.value)
            assertEquals(850L, requestedDelays.last())
            assertEquals(
                SavedCall(timeRemaining = 300, isWork = false, isRunning = true, targetTime = expectedBreakTarget),
                savedCalls.last()
            )

            // Advance past breakTarget; session ends and resets to paused fresh work session.
            now = expectedBreakTarget + 50L
            stepGate.removeAt(0).complete(Unit)

            assertFalse(viewModel.isRunning.value)
            assertTrue(viewModel.isWorkSession.value)
            assertEquals(1500, viewModel.timerValue.value)
            assertEquals(
                SavedCall(timeRemaining = 1500, isWork = true, isRunning = false, targetTime = null),
                savedCalls.last()
            )
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun workOverrunPastEntireBreak_endsSessionPaused() {
        var now = 1_000_000L
        val workTarget = now + 500L
        val savedCalls = mutableListOf<SavedCall>()
        val stepGate = mutableListOf<CompletableDeferred<Unit>>()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val viewModel = PomodoroViewModel(
                savedStateFlow = flowOf(
                    SavedTimerState(targetTime = workTarget, timeRemaining = 1, isRunning = true, isWork = true)
                ),
                saveTimerState = { remaining, isWork, isRunning, targetTime ->
                    savedCalls.add(SavedCall(remaining, isWork, isRunning, targetTime))
                },
                nowMillis = { now },
                scope = scope,
                delayMillis = {
                    val gate = CompletableDeferred<Unit>()
                    stepGate.add(gate)
                    gate.await()
                }
            )

            now = workTarget + 300_000L
            stepGate.removeAt(0).complete(Unit)

            assertFalse(viewModel.isRunning.value)
            assertTrue(viewModel.isWorkSession.value)
            assertEquals(1500, viewModel.timerValue.value)
            assertEquals(
                SavedCall(timeRemaining = 1500, isWork = true, isRunning = false, targetTime = null),
                savedCalls.last()
            )
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun pauseAndRestart_cancelsPreviousTimerLoop() {
        var now = 1_000_000L
        val savedCalls = mutableListOf<SavedCall>()
        val requestedDelays = mutableListOf<Long>()
        val stepGate = mutableListOf<CompletableDeferred<Unit>>()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val viewModel = PomodoroViewModel(
                savedStateFlow = flowOf(
                    SavedTimerState(targetTime = 0L, timeRemaining = 1500, isRunning = false, isWork = true)
                ),
                saveTimerState = { remaining, isWork, isRunning, targetTime ->
                    savedCalls.add(SavedCall(remaining, isWork, isRunning, targetTime))
                },
                nowMillis = { now },
                scope = scope,
                delayMillis = { millis ->
                    requestedDelays.add(millis)
                    val gate = CompletableDeferred<Unit>()
                    stepGate.add(gate)
                    gate.await()
                }
            )

            viewModel.startTimer()
            val firstGate = stepGate.removeAt(0)

            now += 2_000L
            viewModel.pauseTimer()
            viewModel.startTimer()
            val restartedTarget = now + 1_500_000L

            assertEquals(1, stepGate.size)
            assertEquals(2, requestedDelays.size)
            // Completing the old gate must not resume the cancelled loop.
            firstGate.complete(Unit)
            assertEquals(2, requestedDelays.size)
            assertTrue(viewModel.isRunning.value)
            assertEquals(1500, viewModel.timerValue.value)
            assertEquals(
                SavedCall(timeRemaining = 1500, isWork = true, isRunning = true, targetTime = restartedTarget),
                savedCalls.last()
            )
        } finally {
            scope.cancel()
        }
    }
}
