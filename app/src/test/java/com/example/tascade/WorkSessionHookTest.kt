package com.example.tascade

import com.example.tascade.data.SavedTimerState
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkSessionHookTest {

    private data class Done(val startedAt: Long, val endedAt: Long, val seconds: Int)

    private fun withVm(
        saved: SavedTimerState,
        now: () -> Long,
        gates: MutableList<CompletableDeferred<Unit>> = mutableListOf(),
        done: MutableList<Done>,
        block: (PomodoroViewModel) -> Unit
    ) {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val vm = PomodoroViewModel(
                savedStateFlow = flowOf(saved),
                saveTimerState = { _, _, _, _ -> },
                nowMillis = now,
                scope = scope,
                delayMillis = { val g = CompletableDeferred<Unit>(); gates.add(g); g.await() },
                onWorkSessionCompleted = { s, e, d -> done.add(Done(s, e, d)) }
            )
            block(vm)
        } finally {
            scope.cancel()
        }
    }

    private val idle = SavedTimerState(targetTime = 0L, timeRemaining = 60, isRunning = false, isWork = true, workDuration = 60, breakDuration = 60)

    @Test
    fun runningWorkPhaseReachingEnd_reportsOnceWithFullDuration() {
        var now = 1_000_000L
        val done = mutableListOf<Done>()
        val gates = mutableListOf<CompletableDeferred<Unit>>()
        withVm(idle, { now }, gates, done) { vm ->
            vm.startTimer()
            val target = now + 60_000L
            assertTrue(done.isEmpty())
            // Late wake-up just past the end of work: work ends, break begins.
            now = target + 500L
            gates.removeAt(0).complete(Unit)
            assertEquals(listOf(Done(target - 60_000L, target, 60)), done)
            assertTrue(!vm.isWorkSession.value)
            // Break running and finishing does not add another session.
            now = target + 60_000L
            gates.removeAt(0).complete(Unit)
            assertEquals(1, done.size)
        }
    }

    @Test
    fun workAndBreakBothElapsedInOneStall_reportsOnce() {
        var now = 1_000_000L
        val done = mutableListOf<Done>()
        val gates = mutableListOf<CompletableDeferred<Unit>>()
        withVm(idle, { now }, gates, done) { vm ->
            vm.startTimer()
            val target = now + 60_000L
            now = target + 200_000L
            gates.removeAt(0).complete(Unit)
            assertEquals(listOf(Done(target - 60_000L, target, 60)), done)
        }
    }

    @Test
    fun pauseAndReset_doNotReport() {
        var now = 1_000_000L
        val done = mutableListOf<Done>()
        withVm(idle, { now }, done = done) { vm ->
            vm.startTimer()
            now += 30_000L
            vm.pauseTimer()
            vm.resetTimer()
            assertTrue(done.isEmpty())
        }
    }

    @Test
    fun restoreOverdueWork_whileBreakStillRunning_reportsOnce() {
        val now = 1_000_000L
        val target = now - 45_000L
        val done = mutableListOf<Done>()
        val saved = SavedTimerState(target, 10, true, true, workDuration = 1500, breakDuration = 300)
        withVm(saved, { now }, done = done) { vm ->
            assertTrue(!vm.isWorkSession.value)
            assertEquals(listOf(Done(target - 1_500_000L, target, 1500)), done)
        }
    }

    @Test
    fun restoreWhereWorkAndBreakBothExpired_reportsWork() {
        val now = 1_000_000L
        val target = now - 900_000L
        val done = mutableListOf<Done>()
        val saved = SavedTimerState(target, 10, true, true, workDuration = 1500, breakDuration = 300)
        withVm(saved, { now }, done = done) { vm ->
            assertTrue(!vm.isRunning.value)
            assertEquals(listOf(Done(target - 1_500_000L, target, 1500)), done)
        }
    }

    @Test
    fun restoreStillRunningWork_orBreak_orPaused_doesNotReport() {
        val now = 1_000_000L
        val done = mutableListOf<Done>()
        listOf(
            SavedTimerState(now + 5_000L, 5, true, true),
            SavedTimerState(now - 5_000L, 5, true, false),
            SavedTimerState(0L, 5, false, true)
        ).forEach { withVm(it, { now }, done = done) { } }
        assertTrue(done.isEmpty())
    }
}
