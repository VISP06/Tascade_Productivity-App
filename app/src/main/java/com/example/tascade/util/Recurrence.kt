package com.example.tascade.util

import com.example.tascade.model.Recurrence
import com.example.tascade.model.Todo
import java.util.Calendar
import java.util.TimeZone

/**
 * The date one [recurrence] period after [from], keeping the wall-clock time in [zone].
 * Monthly keeps the day of month, clamped to the length of the next month (Jan 31 -> Feb 28/29).
 * Returns [from] for [Recurrence.NONE].
 */
fun nextRecurrence(from: Long, recurrence: Recurrence, zone: TimeZone = TimeZone.getDefault()): Long {
    val cal = Calendar.getInstance(zone).apply { timeInMillis = from }
    when (recurrence) {
        Recurrence.NONE -> return from
        Recurrence.DAILY -> cal.add(Calendar.DAY_OF_MONTH, 1)
        Recurrence.WEEKLY -> cal.add(Calendar.WEEK_OF_YEAR, 1)
        // Calendar.add clamps the day to the last day of the resulting month.
        Recurrence.MONTHLY -> cal.add(Calendar.MONTH, 1)
    }
    return cal.timeInMillis
}

/**
 * The task that follows [task] once it is completed at [completedAt], or null if it does not repeat.
 * The deadline moves one period forward from the old deadline, or from [completedAt] if there was none.
 */
fun nextOccurrence(task: Todo, completedAt: Long, zone: TimeZone = TimeZone.getDefault()): Todo? {
    if (task.recurrence == Recurrence.NONE) return null
    return Todo(
        title = task.title,
        isCompleted = false,
        deadline = nextRecurrence(task.deadline ?: completedAt, task.recurrence, zone),
        recurrence = task.recurrence,
        nextCreated = false,
        description = task.description
    )
}
