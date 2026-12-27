package com.example.tascade.widget

import com.example.tascade.data.SavedTimerState
import com.example.tascade.model.Todo
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar

class WidgetContentTest {
    private fun at(h: Int, m: Int = 0, dayOffset: Int = 0): Long =
        Calendar.getInstance().apply {
            set(2026, Calendar.MARCH, 10, h, m, 0); set(Calendar.MILLISECOND, 0)
            add(Calendar.DAY_OF_MONTH, dayOffset)
        }.timeInMillis

    private fun todo(id: Int, deadline: Long?, done: Boolean = false) =
        Todo(id = id, title = "t$id", isCompleted = done, deadline = deadline)

    @Test
    fun todaysTasks_includesTodayAndOverdue_excludesTomorrowDoneAndUndated() {
        val now = at(12)
        val tasks = listOf(
            todo(1, at(18)),                 // later today
            todo(2, at(9)),                  // earlier today (overdue)
            todo(3, at(10, dayOffset = -2)), // overdue from days ago
            todo(4, at(0, 0, dayOffset = 1)),// exactly midnight tomorrow: not today
            todo(5, at(20), done = true),    // done
            todo(6, null)                    // no deadline
        )
        assertEquals(listOf(3, 2, 1), todaysTasks(tasks, now, 10).map { it.id })
    }

    @Test
    fun todaysTasks_respectsLimit() {
        val now = at(12)
        val tasks = (1..8).map { todo(it, at(13, it)) }
        assertEquals(listOf(1, 2, 3), todaysTasks(tasks, now, 3).map { it.id })
    }

    private val clock: (Long) -> String = { "HH:mm@$it" }

    @Test
    fun timerLine_running_showsEndTime() {
        val now = 1_000_000L
        val s = SavedTimerState(targetTime = now + 60_000, timeRemaining = 60, isRunning = true, isWork = true)
        assertEquals("FOCUS · ends HH:mm@${now + 60_000}", timerLine(s, now, clock))
    }

    @Test
    fun timerLine_idleAndPaused() {
        val idle = SavedTimerState(0L, 1500, false, true, 1500, 300, isSessionTouched = false)
        assertEquals("READY · 25:00", timerLine(idle, 0L, clock))
        val paused = SavedTimerState(0L, 754, false, true, 1500, 300, isSessionTouched = true)
        assertEquals("PAUSED FOCUS · 12:34", timerLine(paused, 0L, clock))
    }

    @Test
    fun timerLine_expiredWhileClosed_isReady() {
        val s = SavedTimerState(targetTime = 1_000L, timeRemaining = 10, isRunning = true, isWork = false, workDuration = 1500, breakDuration = 300)
        assertEquals("READY · 25:00", timerLine(s, 10_000_000L, clock))
    }
}
