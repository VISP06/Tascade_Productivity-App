package com.example.tascade

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import com.example.tascade.data.SavedTimerState
import com.example.tascade.data.TimerDataStore
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class PomodoroRestoreTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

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

    private class InMemoryPreferencesDataStore(
        initial: Preferences = emptyPreferences()
    ) : DataStore<Preferences> {
        private val state = MutableStateFlow(initial)
        override val data: Flow<Preferences> = state
        var updateDataCount = 0
            private set

        override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences {
            updateDataCount++
            val updated = transform(state.value)
            state.value = updated
            return updated
        }
    }

    private fun createDataStore(file: File, job: Job): TimerDataStore =
        TimerDataStore(
            PreferenceDataStoreFactory.create(
                scope = CoroutineScope(job + Dispatchers.IO),
                produceFile = { file }
            )
        )

    @Test
    fun timerDataStore_missingDurationKeysKeepDefaults() = runBlocking {
        val file = File(tempFolder.newFolder(), "timer_prefs.preferences_pb")
        val job = SupervisorJob()
        try {
            val store = createDataStore(file, job)
            assertEquals(
                SavedTimerState(
                    targetTime = 0L,
                    timeRemaining = 1500,
                    isRunning = false,
                    isWork = true,
                    workDuration = 1500,
                    breakDuration = 300
                ),
                store.savedStateFlow.first()
            )
        } finally {
            job.cancelAndJoin()
        }
    }

    @Test
    fun timerDataStore_persistsDurationsAcrossInstancesWithoutClobberingTimerState() = runBlocking {
        // Use an in-memory DataStore because DataStore 1.0.0's File.renameTo fails on Windows
        // when overwriting an existing preferences file across multiple edits in JVM tests.
        val backingPrefs = InMemoryPreferencesDataStore()
        val store = TimerDataStore(backingPrefs)
        store.saveTimerState(timeRemaining = 1200, isWork = true, isRunning = false)
        store.saveWorkDuration(1800)
        store.saveBreakDuration(420)

        val reopenedStore = TimerDataStore(InMemoryPreferencesDataStore(backingPrefs.data.first()))
        assertEquals(
            SavedTimerState(
                targetTime = 0L,
                timeRemaining = 1200,
                isRunning = false,
                isWork = true,
                workDuration = 1800,
                breakDuration = 420
            ),
            reopenedStore.savedStateFlow.first()
        )
        reopenedStore.saveTimerState(timeRemaining = 900, isWork = false, isRunning = false)
        assertEquals(
            SavedTimerState(
                targetTime = 0L,
                timeRemaining = 900,
                isRunning = false,
                isWork = false,
                workDuration = 1800,
                breakDuration = 420
            ),
            reopenedStore.savedStateFlow.first()
        )
    }

    @Test
    fun timerDataStore_missingTimeRemainingDefaultsToPersistedWorkDuration() = runBlocking {
        val file = File(tempFolder.newFolder(), "timer_prefs.preferences_pb")
        val job = SupervisorJob()
        try {
            val store = createDataStore(file, job)
            store.saveWorkDuration(1800)
            assertEquals(
                SavedTimerState(
                    targetTime = 0L,
                    timeRemaining = 1800,
                    isRunning = false,
                    isWork = true,
                    workDuration = 1800,
                    breakDuration = 300
                ),
                store.savedStateFlow.first()
            )
        } finally {
            job.cancelAndJoin()
        }
    }

    @Test
    fun viewModelRestore_usesPersistedDurationsForDisplayAndExpiry() {
        val now = 1_000_000L
        val overdueWorkScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val expiredScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val overdueWorkVm = PomodoroViewModel(
                savedStateFlow = flowOf(
                    SavedTimerState(
                        targetTime = now - 60_000L,
                        timeRemaining = 10,
                        isRunning = true,
                        isWork = true,
                        workDuration = 1800,
                        breakDuration = 600
                    )
                ),
                saveTimerState = { _, _, _, _ -> },
                nowMillis = { now },
                scope = overdueWorkScope
            )

            assertEquals(1800, overdueWorkVm.workDuration.value)
            assertEquals(600, overdueWorkVm.breakDuration.value)
            assertFalse(overdueWorkVm.isWorkSession.value)
            assertTrue(overdueWorkVm.isRunning.value)
            assertEquals(540, overdueWorkVm.timerValue.value)

            val expiredVm = PomodoroViewModel(
                savedStateFlow = flowOf(
                    SavedTimerState(
                        targetTime = now - 700_000L,
                        timeRemaining = 10,
                        isRunning = true,
                        isWork = true,
                        workDuration = 1800,
                        breakDuration = 600
                    )
                ),
                saveTimerState = { _, _, _, _ -> },
                nowMillis = { now },
                scope = expiredScope
            )

            assertEquals(1800, expiredVm.workDuration.value)
            assertEquals(600, expiredVm.breakDuration.value)
            assertTrue(expiredVm.isWorkSession.value)
            assertFalse(expiredVm.isRunning.value)
            assertEquals(1800, expiredVm.timerValue.value)
        } finally {
            overdueWorkScope.cancel()
            expiredScope.cancel()
        }
    }

    @Test
    fun idleUntouchedWork_changingWorkDurationUpdatesDisplayAndPersists() {
        val savedCalls = mutableListOf<SavedCall>()
        val savedWork = mutableListOf<Int>()
        val savedBreak = mutableListOf<Int>()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val viewModel = PomodoroViewModel(
                savedStateFlow = flowOf(
                    SavedTimerState(
                        targetTime = 0L,
                        timeRemaining = 1800,
                        isRunning = false,
                        isWork = true,
                        workDuration = 1800,
                        breakDuration = 420
                    )
                ),
                saveTimerState = { remaining, isWork, isRunning, targetTime ->
                    savedCalls.add(SavedCall(remaining, isWork, isRunning, targetTime))
                },
                nowMillis = { 1_000_000L },
                scope = scope,
                saveWorkDuration = { savedWork.add(it) },
                saveBreakDuration = { savedBreak.add(it) }
            )

            viewModel.increaseWorkTime()
            assertEquals(1860, viewModel.workDuration.value)
            assertEquals(1860, viewModel.timerValue.value)

            viewModel.decreaseWorkTime()
            assertEquals(1800, viewModel.workDuration.value)
            assertEquals(1800, viewModel.timerValue.value)

            viewModel.increaseBreakTime()
            assertEquals(480, viewModel.breakDuration.value)
            assertEquals(1800, viewModel.timerValue.value)

            assertEquals(listOf(1860, 1800), savedWork)
            assertEquals(listOf(480), savedBreak)
            assertTrue(savedCalls.isEmpty())
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun idleUntouchedBreak_changingBreakDurationUpdatesDisplayAndPersists() {
        val savedCalls = mutableListOf<SavedCall>()
        val savedWork = mutableListOf<Int>()
        val savedBreak = mutableListOf<Int>()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val viewModel = PomodoroViewModel(
                savedStateFlow = flowOf(
                    SavedTimerState(
                        targetTime = 0L,
                        timeRemaining = 360,
                        isRunning = false,
                        isWork = false,
                        workDuration = 1500,
                        breakDuration = 360
                    )
                ),
                saveTimerState = { remaining, isWork, isRunning, targetTime ->
                    savedCalls.add(SavedCall(remaining, isWork, isRunning, targetTime))
                },
                nowMillis = { 1_000_000L },
                scope = scope,
                saveWorkDuration = { savedWork.add(it) },
                saveBreakDuration = { savedBreak.add(it) }
            )

            viewModel.increaseBreakTime()
            assertEquals(420, viewModel.breakDuration.value)
            assertEquals(420, viewModel.timerValue.value)

            viewModel.decreaseBreakTime()
            assertEquals(360, viewModel.breakDuration.value)
            assertEquals(360, viewModel.timerValue.value)

            viewModel.increaseWorkTime()
            assertEquals(1560, viewModel.workDuration.value)
            assertEquals(360, viewModel.timerValue.value)

            assertEquals(listOf(420, 360), savedBreak)
            assertEquals(listOf(1560), savedWork)
            assertTrue(savedCalls.isEmpty())
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun pausedPartlyUsedWork_changingWorkDurationDoesNotOverwriteRemainingTime() {
        val savedCalls = mutableListOf<SavedCall>()
        val savedWork = mutableListOf<Int>()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val viewModel = PomodoroViewModel(
                savedStateFlow = flowOf(
                    SavedTimerState(
                        targetTime = 0L,
                        timeRemaining = 1200,
                        isRunning = false,
                        isWork = true,
                        workDuration = 1500,
                        breakDuration = 300
                    )
                ),
                saveTimerState = { remaining, isWork, isRunning, targetTime ->
                    savedCalls.add(SavedCall(remaining, isWork, isRunning, targetTime))
                },
                nowMillis = { 1_000_000L },
                scope = scope,
                saveWorkDuration = { savedWork.add(it) }
            )

            // Decrease past the paused remaining value (1200) to confirm it stays untouched.
            repeat(6) { viewModel.decreaseWorkTime() }
            assertEquals(1140, viewModel.workDuration.value)
            assertEquals(1200, viewModel.timerValue.value)
            assertEquals(listOf(1440, 1380, 1320, 1260, 1200, 1140), savedWork)
            assertTrue(savedCalls.isEmpty())

            viewModel.resetTimer()
            assertEquals(1140, viewModel.timerValue.value)
            viewModel.increaseWorkTime()
            assertEquals(1200, viewModel.workDuration.value)
            assertEquals(1200, viewModel.timerValue.value)
            assertEquals(listOf(1440, 1380, 1320, 1260, 1200, 1140, 1200), savedWork)
            assertEquals(
                listOf(
                    SavedCall(timeRemaining = 1140, isWork = true, isRunning = false, targetTime = null)
                ),
                savedCalls
            )
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun pausedPartlyUsedBreak_changingBreakDurationDoesNotOverwriteRemainingTime() {
        val savedCalls = mutableListOf<SavedCall>()
        val savedBreak = mutableListOf<Int>()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val viewModel = PomodoroViewModel(
                savedStateFlow = flowOf(
                    SavedTimerState(
                        targetTime = 0L,
                        timeRemaining = 120,
                        isRunning = false,
                        isWork = false,
                        workDuration = 1500,
                        breakDuration = 300
                    )
                ),
                saveTimerState = { remaining, isWork, isRunning, targetTime ->
                    savedCalls.add(SavedCall(remaining, isWork, isRunning, targetTime))
                },
                nowMillis = { 1_000_000L },
                scope = scope,
                saveBreakDuration = { savedBreak.add(it) }
            )

            repeat(4) { viewModel.decreaseBreakTime() }
            assertEquals(60, viewModel.breakDuration.value)
            assertEquals(120, viewModel.timerValue.value)
            assertEquals(listOf(240, 180, 120, 60), savedBreak)
            assertTrue(savedCalls.isEmpty())
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun runningSession_changingDurationsPersistsWithoutOverwritingTimer() {
        val now = 1_000_000L
        val savedCalls = mutableListOf<SavedCall>()
        val savedWork = mutableListOf<Int>()
        val savedBreak = mutableListOf<Int>()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val viewModel = PomodoroViewModel(
                savedStateFlow = flowOf(
                    SavedTimerState(
                        targetTime = now + 90_000L,
                        timeRemaining = 90,
                        isRunning = true,
                        isWork = true,
                        workDuration = 1500,
                        breakDuration = 300
                    )
                ),
                saveTimerState = { remaining, isWork, isRunning, targetTime ->
                    savedCalls.add(SavedCall(remaining, isWork, isRunning, targetTime))
                },
                nowMillis = { now },
                scope = scope,
                saveWorkDuration = { savedWork.add(it) },
                saveBreakDuration = { savedBreak.add(it) }
            )

            savedCalls.clear()
            viewModel.increaseWorkTime()
            viewModel.increaseBreakTime()

            assertEquals(1560, viewModel.workDuration.value)
            assertEquals(360, viewModel.breakDuration.value)
            assertEquals(90, viewModel.timerValue.value)
            assertEquals(listOf(1560), savedWork)
            assertEquals(listOf(360), savedBreak)
            assertTrue(savedCalls.isEmpty())
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun durationBounds_doNotOverflowOrPersistNoOpChanges() {
        val savedCalls = mutableListOf<SavedCall>()
        val savedWork = mutableListOf<Int>()
        val savedBreak = mutableListOf<Int>()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val minVm = PomodoroViewModel(
                savedStateFlow = flowOf(
                    SavedTimerState(
                        targetTime = 0L,
                        timeRemaining = 60,
                        isRunning = false,
                        isWork = true,
                        workDuration = 60,
                        breakDuration = 60
                    )
                ),
                saveTimerState = { remaining, isWork, isRunning, targetTime ->
                    savedCalls.add(SavedCall(remaining, isWork, isRunning, targetTime))
                },
                nowMillis = { 1_000_000L },
                scope = scope,
                saveWorkDuration = { savedWork.add(it) },
                saveBreakDuration = { savedBreak.add(it) }
            )
            minVm.decreaseWorkTime()
            minVm.decreaseBreakTime()
            assertEquals(60, minVm.workDuration.value)
            assertEquals(60, minVm.breakDuration.value)
            assertEquals(60, minVm.timerValue.value)

            val maxVm = PomodoroViewModel(
                savedStateFlow = flowOf(
                    SavedTimerState(
                        targetTime = 0L,
                        timeRemaining = 6000,
                        isRunning = false,
                        isWork = true,
                        workDuration = 6000,
                        breakDuration = 1800
                    )
                ),
                saveTimerState = { remaining, isWork, isRunning, targetTime ->
                    savedCalls.add(SavedCall(remaining, isWork, isRunning, targetTime))
                },
                nowMillis = { 1_000_000L },
                scope = scope,
                saveWorkDuration = { savedWork.add(it) },
                saveBreakDuration = { savedBreak.add(it) }
            )
            maxVm.increaseWorkTime()
            maxVm.increaseBreakTime()
            assertEquals(6000, maxVm.workDuration.value)
            assertEquals(1800, maxVm.breakDuration.value)
            assertEquals(6000, maxVm.timerValue.value)

            assertTrue(savedWork.isEmpty())
            assertTrue(savedBreak.isEmpty())
            assertTrue(savedCalls.isEmpty())
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun durationChangeBeforeRestoreCompletes_mergesIntoIdleUntouchedState() {
        val deferred = CompletableDeferred<SavedTimerState>()
        val savedCalls = mutableListOf<SavedCall>()
        val savedWork = mutableListOf<Int>()
        val savedBreak = mutableListOf<Int>()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val viewModel = PomodoroViewModel(
                savedStateFlow = flow { emit(deferred.await()) },
                saveTimerState = { remaining, isWork, isRunning, targetTime ->
                    savedCalls.add(SavedCall(remaining, isWork, isRunning, targetTime))
                },
                nowMillis = { 1_000_000L },
                scope = scope,
                saveWorkDuration = { savedWork.add(it) },
                saveBreakDuration = { savedBreak.add(it) }
            )

            viewModel.increaseWorkTime()
            viewModel.increaseBreakTime()
            assertEquals(1560, viewModel.workDuration.value)
            assertEquals(360, viewModel.breakDuration.value)
            assertTrue(savedWork.isEmpty())
            assertTrue(savedBreak.isEmpty())

            deferred.complete(
                SavedTimerState(
                    targetTime = 0L,
                    timeRemaining = 1800,
                    isRunning = false,
                    isWork = true,
                    workDuration = 1800,
                    breakDuration = 420,
                    isSessionTouched = false
                )
            )

            assertEquals(1860, viewModel.workDuration.value)
            assertEquals(480, viewModel.breakDuration.value)
            assertEquals(1860, viewModel.timerValue.value)
            assertEquals(listOf(1860), savedWork)
            assertEquals(listOf(480), savedBreak)
            assertTrue(savedCalls.isEmpty())
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun durationChangeBeforeRestoreCompletes_mergesIntoPausedStateWithoutOverwritingRemaining() {
        val deferred = CompletableDeferred<SavedTimerState>()
        val savedCalls = mutableListOf<SavedCall>()
        val savedWork = mutableListOf<Int>()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val viewModel = PomodoroViewModel(
                savedStateFlow = flow { emit(deferred.await()) },
                saveTimerState = { remaining, isWork, isRunning, targetTime ->
                    savedCalls.add(SavedCall(remaining, isWork, isRunning, targetTime))
                },
                nowMillis = { 1_000_000L },
                scope = scope,
                saveWorkDuration = { savedWork.add(it) }
            )

            viewModel.increaseWorkTime()
            deferred.complete(
                SavedTimerState(
                    targetTime = 0L,
                    timeRemaining = 1800,
                    isRunning = false,
                    isWork = true,
                    workDuration = 1800,
                    breakDuration = 300,
                    isSessionTouched = true
                )
            )

            assertEquals(1860, viewModel.workDuration.value)
            assertEquals(1800, viewModel.timerValue.value)
            assertEquals(listOf(1860), savedWork)
            assertTrue(savedCalls.isEmpty())
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun expiredRunningSession_restoresAsUntouchedAndAllowsDurationToUpdateDisplay() = runBlocking {
        val now = 1_000_000L
        val backingPrefs = InMemoryPreferencesDataStore()
        backingPrefs.edit { prefs ->
            prefs[TimerDataStore.TARGET_TIME] = now - 700_000L
            prefs[TimerDataStore.TIME_REMAINING] = 10
            prefs[TimerDataStore.IS_RUNNING] = true
            prefs[TimerDataStore.IS_WORK] = true
            prefs[TimerDataStore.WORK_DURATION] = 1800
            prefs[TimerDataStore.BREAK_DURATION] = 600
            prefs[TimerDataStore.IS_SESSION_TOUCHED] = true
        }
        val store = TimerDataStore(backingPrefs)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val viewModel = PomodoroViewModel(
                dataStore = store,
                nowMillis = { now },
                scope = scope
            )
            assertFalse(viewModel.isRunning.value)
            assertTrue(viewModel.isWorkSession.value)
            assertEquals(1800, viewModel.timerValue.value)
            assertFalse(store.savedStateFlow.first().isSessionTouched)

            viewModel.increaseWorkTime()
            assertEquals(1860, viewModel.workDuration.value)
            assertEquals(1860, viewModel.timerValue.value)
            assertEquals(
                SavedTimerState(
                    targetTime = 0L,
                    timeRemaining = 1860,
                    isRunning = false,
                    isWork = true,
                    workDuration = 1860,
                    breakDuration = 600,
                    isSessionTouched = false
                ),
                store.savedStateFlow.first()
            )
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun durationChangeBeforeRestoreCompletes_mergesIntoIdleUntouchedBreak() {
        val deferred = CompletableDeferred<SavedTimerState>()
        val savedBreak = mutableListOf<Int>()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val viewModel = PomodoroViewModel(
                savedStateFlow = flow { emit(deferred.await()) },
                saveTimerState = { _, _, _, _ -> },
                nowMillis = { 1_000_000L },
                scope = scope,
                saveBreakDuration = { savedBreak.add(it) }
            )

            viewModel.increaseBreakTime()
            deferred.complete(
                SavedTimerState(
                    targetTime = 0L,
                    timeRemaining = 360,
                    isRunning = false,
                    isWork = false,
                    workDuration = 1500,
                    breakDuration = 360,
                    isSessionTouched = false
                )
            )

            assertEquals(420, viewModel.breakDuration.value)
            assertEquals(420, viewModel.timerValue.value)
            assertFalse(viewModel.isWorkSession.value)
            assertEquals(listOf(420), savedBreak)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun durationChangeBeforeEarlyStart_flushesPendingDurationEdit() {
        val deferred = CompletableDeferred<SavedTimerState>()
        val savedCalls = mutableListOf<SavedCall>()
        val savedWork = mutableListOf<Int>()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val now = 1_000_000L
        try {
            val viewModel = PomodoroViewModel(
                savedStateFlow = flow { emit(deferred.await()) },
                saveTimerState = { remaining, isWork, isRunning, targetTime ->
                    savedCalls.add(SavedCall(remaining, isWork, isRunning, targetTime))
                },
                nowMillis = { now },
                scope = scope,
                saveWorkDuration = { savedWork.add(it) }
            )

            viewModel.increaseWorkTime()
            viewModel.startTimer()
            deferred.complete(
                SavedTimerState(
                    targetTime = 0L,
                    timeRemaining = 1800,
                    isRunning = false,
                    isWork = true,
                    workDuration = 1800,
                    breakDuration = 300,
                    isSessionTouched = false
                )
            )

            assertEquals(1860, viewModel.workDuration.value)
            assertEquals(1560, viewModel.timerValue.value)
            assertTrue(viewModel.isRunning.value)
            assertEquals(listOf(1860), savedWork)
            assertEquals(
                listOf(SavedCall(timeRemaining = 1560, isWork = true, isRunning = true, targetTime = now + 1_560_000L)),
                savedCalls
            )
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun serializedDurationEdits_doNotCompleteOutOfOrder() {
        val firstGate = CompletableDeferred<Unit>()
        val savedWork = mutableListOf<Int>()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val viewModel = PomodoroViewModel(
                savedStateFlow = flowOf(
                    SavedTimerState(
                        targetTime = 0L,
                        timeRemaining = 1500,
                        isRunning = false,
                        isWork = true,
                        workDuration = 1500,
                        breakDuration = 300,
                        isSessionTouched = false
                    )
                ),
                saveTimerState = { _, _, _, _ -> },
                nowMillis = { 1_000_000L },
                scope = scope,
                saveWorkDuration = { duration ->
                    if (duration == 1560) {
                        firstGate.await()
                    }
                    savedWork.add(duration)
                }
            )

            viewModel.increaseWorkTime() // 1560 (suspends)
            viewModel.increaseWorkTime() // 1620 (must wait behind 1560)
            assertTrue(savedWork.isEmpty())

            firstGate.complete(Unit)
            assertEquals(listOf(1560, 1620), savedWork)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun startThenPauseAtFullDurationWork_persistsTouchedAndProtectsRemainingAcrossRestore() = runBlocking {
        val now = 1_000_000L
        val backingPrefs = InMemoryPreferencesDataStore()
        val store = TimerDataStore(backingPrefs)
        val scope1 = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val scope2 = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val vm1 = PomodoroViewModel(
                dataStore = store,
                nowMillis = { now },
                scope = scope1
            )
            vm1.startTimer()
            vm1.pauseTimer()

            val persistedAfterPause = store.savedStateFlow.first()
            assertEquals(1500, persistedAfterPause.timeRemaining)
            assertTrue(persistedAfterPause.isWork)
            assertFalse(persistedAfterPause.isRunning)
            assertTrue(persistedAfterPause.isSessionTouched)

            val recreatedStore = TimerDataStore(InMemoryPreferencesDataStore(backingPrefs.data.first()))
            val vm2 = PomodoroViewModel(
                dataStore = recreatedStore,
                nowMillis = { now },
                scope = scope2
            )
            vm2.increaseWorkTime()
            vm2.decreaseWorkTime()
            vm2.decreaseWorkTime()

            assertEquals(1440, vm2.workDuration.value)
            assertEquals(1500, vm2.timerValue.value)
            val persistedAfterEdit = recreatedStore.savedStateFlow.first()
            assertEquals(1440, persistedAfterEdit.workDuration)
            assertEquals(1500, persistedAfterEdit.timeRemaining)
            assertTrue(persistedAfterEdit.isWork)
            assertFalse(persistedAfterEdit.isRunning)
            assertTrue(persistedAfterEdit.isSessionTouched)
        } finally {
            scope1.cancel()
            scope2.cancel()
        }
    }

    @Test
    fun startThenPauseAtFullDurationBreak_persistsTouchedAndProtectsRemainingAcrossRestore() = runBlocking {
        val now = 1_000_000L
        val backingPrefs = InMemoryPreferencesDataStore()
        backingPrefs.edit { prefs ->
            prefs[TimerDataStore.IS_WORK] = false
            prefs[TimerDataStore.WORK_DURATION] = 1500
            prefs[TimerDataStore.BREAK_DURATION] = 300
            prefs[TimerDataStore.TIME_REMAINING] = 300
            prefs[TimerDataStore.IS_RUNNING] = false
            prefs[TimerDataStore.IS_SESSION_TOUCHED] = false
        }
        val store = TimerDataStore(backingPrefs)
        val scope1 = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val scope2 = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val vm1 = PomodoroViewModel(
                dataStore = store,
                nowMillis = { now },
                scope = scope1
            )
            vm1.startTimer()
            vm1.pauseTimer()

            val persistedAfterPause = store.savedStateFlow.first()
            assertEquals(300, persistedAfterPause.timeRemaining)
            assertFalse(persistedAfterPause.isWork)
            assertFalse(persistedAfterPause.isRunning)
            assertTrue(persistedAfterPause.isSessionTouched)

            val recreatedStore = TimerDataStore(InMemoryPreferencesDataStore(backingPrefs.data.first()))
            val vm2 = PomodoroViewModel(
                dataStore = recreatedStore,
                nowMillis = { now },
                scope = scope2
            )
            vm2.increaseBreakTime()
            vm2.decreaseBreakTime()
            vm2.decreaseBreakTime()

            assertEquals(240, vm2.breakDuration.value)
            assertEquals(300, vm2.timerValue.value)
            assertFalse(vm2.isWorkSession.value)
            val persistedAfterEdit = recreatedStore.savedStateFlow.first()
            assertEquals(240, persistedAfterEdit.breakDuration)
            assertEquals(300, persistedAfterEdit.timeRemaining)
            assertFalse(persistedAfterEdit.isWork)
            assertFalse(persistedAfterEdit.isRunning)
            assertTrue(persistedAfterEdit.isSessionTouched)
        } finally {
            scope1.cancel()
            scope2.cancel()
        }
    }

    @Test
    fun timerDataStore_saveDurationUpdatesIdleTimerAtomicallyInSingleEdit() = runBlocking {
        val workPrefs = InMemoryPreferencesDataStore()
        val workStore = TimerDataStore(workPrefs)
        workStore.saveWorkDuration(1800)
        assertEquals(1, workPrefs.updateDataCount)
        assertEquals(
            SavedTimerState(
                targetTime = 0L,
                timeRemaining = 1800,
                isRunning = false,
                isWork = true,
                workDuration = 1800,
                breakDuration = 300,
                isSessionTouched = false
            ),
            workStore.savedStateFlow.first()
        )

        val breakPrefs = InMemoryPreferencesDataStore()
        breakPrefs.edit { prefs ->
            prefs[TimerDataStore.IS_WORK] = false
            prefs[TimerDataStore.BREAK_DURATION] = 300
            prefs[TimerDataStore.IS_RUNNING] = false
            prefs[TimerDataStore.IS_SESSION_TOUCHED] = false
        }
        val editsBeforeBreakSave = breakPrefs.updateDataCount
        val breakStore = TimerDataStore(breakPrefs)
        breakStore.saveBreakDuration(420)
        assertEquals(editsBeforeBreakSave + 1, breakPrefs.updateDataCount)
        assertEquals(
            SavedTimerState(
                targetTime = 0L,
                timeRemaining = 420,
                isRunning = false,
                isWork = false,
                workDuration = 1500,
                breakDuration = 420,
                isSessionTouched = false
            ),
            breakStore.savedStateFlow.first()
        )
    }

    @Test
    fun timerDataStore_staleDurationWriteAfterQuickStartDoesNotOverwriteRunningState() = runBlocking {
        val now = 1_000_000L
        val target = now + 1_500_000L
        val backingPrefs = InMemoryPreferencesDataStore()
        val store = TimerDataStore(backingPrefs)

        // Simulate quick Start committing before an earlier idle duration edit reaches DataStore.
        store.saveTimerState(
            timeRemaining = 1500,
            isWork = true,
            isRunning = true,
            targetTime = target,
            isSessionTouched = true
        )
        store.saveWorkDuration(1560)

        assertEquals(
            SavedTimerState(
                targetTime = target,
                timeRemaining = 1500,
                isRunning = true,
                isWork = true,
                workDuration = 1560,
                breakDuration = 300,
                isSessionTouched = true
            ),
            store.savedStateFlow.first()
        )
    }

    @Test
    fun timerDataStore_durationWriteDoesNotOverwriteFullDurationPausedOrWrongPhase() = runBlocking {
        val backingPrefs = InMemoryPreferencesDataStore()
        val store = TimerDataStore(backingPrefs)

        store.saveTimerState(
            timeRemaining = 1500,
            isWork = true,
            isRunning = false,
            targetTime = null,
            isSessionTouched = true
        )
        store.saveWorkDuration(1620)
        assertEquals(
            SavedTimerState(
                targetTime = 0L,
                timeRemaining = 1500,
                isRunning = false,
                isWork = true,
                workDuration = 1620,
                breakDuration = 300,
                isSessionTouched = true
            ),
            store.savedStateFlow.first()
        )

        val breakPrefs = InMemoryPreferencesDataStore()
        breakPrefs.edit { prefs ->
            prefs[TimerDataStore.IS_WORK] = false
            prefs[TimerDataStore.WORK_DURATION] = 1500
            prefs[TimerDataStore.BREAK_DURATION] = 300
            prefs[TimerDataStore.TIME_REMAINING] = 300
            prefs[TimerDataStore.IS_RUNNING] = false
            prefs[TimerDataStore.IS_SESSION_TOUCHED] = false
        }
        val breakStore = TimerDataStore(breakPrefs)
        breakStore.saveWorkDuration(1800)
        assertEquals(
            SavedTimerState(
                targetTime = 0L,
                timeRemaining = 300,
                isRunning = false,
                isWork = false,
                workDuration = 1800,
                breakDuration = 300,
                isSessionTouched = false
            ),
            breakStore.savedStateFlow.first()
        )
    }

    @Test
    fun timerDataStore_missingTimeRemainingOnBreakFallsBackToBreakDuration() = runBlocking {
        val customBreakPrefs = InMemoryPreferencesDataStore()
        customBreakPrefs.edit { prefs ->
            prefs[TimerDataStore.IS_WORK] = false
            prefs[TimerDataStore.WORK_DURATION] = 1800
            prefs[TimerDataStore.BREAK_DURATION] = 420
        }
        val customBreakStore = TimerDataStore(customBreakPrefs)
        assertEquals(
            SavedTimerState(
                targetTime = 0L,
                timeRemaining = 420,
                isRunning = false,
                isWork = false,
                workDuration = 1800,
                breakDuration = 420,
                isSessionTouched = false
            ),
            customBreakStore.savedStateFlow.first()
        )

        val defaultBreakPrefs = InMemoryPreferencesDataStore()
        defaultBreakPrefs.edit { prefs ->
            prefs[TimerDataStore.IS_WORK] = false
        }
        val defaultBreakStore = TimerDataStore(defaultBreakPrefs)
        assertEquals(
            SavedTimerState(
                targetTime = 0L,
                timeRemaining = 300,
                isRunning = false,
                isWork = false,
                workDuration = 1500,
                breakDuration = 300,
                isSessionTouched = false
            ),
            defaultBreakStore.savedStateFlow.first()
        )
    }

    @Test
    fun earlyStartWithPendingEdit_appliesEditRelativeToSavedCustomDuration() {
        val deferred = CompletableDeferred<SavedTimerState>()
        val savedWork = mutableListOf<Int>()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val viewModel = PomodoroViewModel(
                savedStateFlow = flow { emit(deferred.await()) },
                saveTimerState = { _, _, _, _ -> },
                nowMillis = { 1_000_000L },
                scope = scope,
                saveWorkDuration = { savedWork.add(it) }
            )

            viewModel.increaseWorkTime()
            viewModel.startTimer()
            deferred.complete(
                SavedTimerState(
                    targetTime = 0L,
                    timeRemaining = 1800,
                    isRunning = false,
                    isWork = true,
                    workDuration = 1800,
                    breakDuration = 300,
                    isSessionTouched = false
                )
            )

            assertEquals(1860, viewModel.workDuration.value)
            assertEquals(listOf(1860), savedWork)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun timerDataStore_legacyPausedPartialSessionStaysTouchedAfterDurationEdit() = runBlocking {
        val prefs = InMemoryPreferencesDataStore()
        prefs.edit {
            it[TimerDataStore.IS_WORK] = true
            it[TimerDataStore.IS_RUNNING] = false
            it[TimerDataStore.TIME_REMAINING] = 1200
        }
        val store = TimerDataStore(prefs)
        assertTrue(store.savedStateFlow.first().isSessionTouched)

        store.saveWorkDuration(1200)

        val state = store.savedStateFlow.first()
        assertEquals(1200, state.workDuration)
        assertEquals(1200, state.timeRemaining)
        assertTrue(state.isSessionTouched)

        store.saveWorkDuration(1800)
        assertEquals(1200, store.savedStateFlow.first().timeRemaining)
    }
    private class RecordingAlarms : com.example.tascade.alarm.PomodoroAlarms {
        val calls = mutableListOf<String>()
        override fun schedule(workEndAt: Long?, breakEndAt: Long?) {
            calls.add("schedule($workEndAt,$breakEndAt)")
        }
        override fun cancel() {
            calls.add("cancel")
        }
    }

    @Test
    fun alarms_scheduledOnStartForWorkAndBreakEnd_cancelledOnPauseAndReset() {
        val now = 1_000_000L
        val alarms = RecordingAlarms()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val viewModel = PomodoroViewModel(
                savedStateFlow = flowOf(
                    SavedTimerState(targetTime = 0L, timeRemaining = 1500, isRunning = false, isWork = true)
                ),
                saveTimerState = { _, _, _, _ -> },
                nowMillis = { now },
                scope = scope,
                delayMillis = { CompletableDeferred<Unit>().await() },
                alarms = alarms
            )
            alarms.calls.clear()

            viewModel.startTimer()
            val workEnd = now + 1_500_000L
            assertEquals(listOf("schedule($workEnd,${workEnd + 300_000L})"), alarms.calls)

            viewModel.pauseTimer()
            assertEquals("cancel", alarms.calls.last())

            alarms.calls.clear()
            viewModel.startTimer()
            viewModel.resetTimer()
            assertEquals("cancel", alarms.calls.last())
        } finally {
            scope.cancel()
        }
    }}
