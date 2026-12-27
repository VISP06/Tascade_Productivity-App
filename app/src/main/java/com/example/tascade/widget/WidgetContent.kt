package com.example.tascade.widget

import com.example.tascade.data.SavedTimerState
import com.example.tascade.model.Todo
import com.example.tascade.restoreTimerState
import java.util.Calendar

/** End of the local day that contains [now], in epoch millis (exclusive). */
internal fun endOfDay(now: Long): Long {
    val c = Calendar.getInstance().apply { timeInMillis = now }
    c.set(Calendar.HOUR_OF_DAY, 0); c.set(Calendar.MINUTE, 0); c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0)
    c.add(Calendar.DAY_OF_MONTH, 1)
    return c.timeInMillis
}

/** Open tasks due today or already overdue, earliest deadline first. Tasks without a deadline are not "today's". */
internal fun todaysTasks(tasks: List<Todo>, now: Long, limit: Int): List<Todo> {
    val end = endOfDay(now)
    return tasks
        .filter { !it.isCompleted && it.deadline != null && it.deadline < end }
        .sortedBy { it.deadline }
        .take(limit)
}

internal fun formatMinutesSeconds(seconds: Int): String =
    "%02d:%02d".format(seconds / 60, seconds % 60)

/** One line describing the timer, using the same restore rules as the app. [clock] formats an epoch time as HH:mm. */
internal fun timerLine(state: SavedTimerState, now: Long, clock: (Long) -> String): String {
    val restored = restoreTimerState(state, now, state.workDuration, state.breakDuration)
    val phase = if (restored.isWork) "FOCUS" else "BREAK"
    return when {
        restored.isRunning -> "$phase · ends ${clock(restored.targetTime)}"
        state.isSessionTouched && restored.timeRemaining != 0 &&
            restored.timeRemaining != (if (restored.isWork) state.workDuration else state.breakDuration) ->
            "PAUSED $phase · ${formatMinutesSeconds(restored.timeRemaining)}"
        else -> "READY · ${formatMinutesSeconds(restored.timeRemaining)}"
    }
}
