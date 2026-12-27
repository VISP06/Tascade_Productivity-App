package com.example.tascade

import com.example.tascade.model.Recurrence
import com.example.tascade.model.Todo
import com.example.tascade.util.nextOccurrence
import com.example.tascade.util.nextRecurrence
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class RecurrenceTest {
    private val zone = TimeZone.getTimeZone("Europe/Berlin")

    private fun at(y: Int, m: Int, d: Int, h: Int = 9, min: Int = 30): Long =
        Calendar.getInstance(zone).apply { clear(); set(y, m - 1, d, h, min, 0) }.timeInMillis

    @Test fun dailyAddsOneDay() = assertEquals(at(2024, 3, 6), nextRecurrence(at(2024, 3, 5), Recurrence.DAILY, zone))

    @Test fun dailyAcrossYearEnd() = assertEquals(at(2025, 1, 1), nextRecurrence(at(2024, 12, 31), Recurrence.DAILY, zone))

    @Test fun dailyKeepsWallClockAcrossDstChange() =
        // Berlin switches to summer time on 2024-03-31, so this day is 23 hours long.
        assertEquals(at(2024, 3, 31), nextRecurrence(at(2024, 3, 30), Recurrence.DAILY, zone))

    @Test fun weeklyAddsSevenDays() = assertEquals(at(2024, 3, 12), nextRecurrence(at(2024, 3, 5), Recurrence.WEEKLY, zone))

    @Test fun weeklyAcrossMonthAndYear() = assertEquals(at(2025, 1, 4), nextRecurrence(at(2024, 12, 28), Recurrence.WEEKLY, zone))

    @Test fun monthlyKeepsDayOfMonth() = assertEquals(at(2024, 4, 15), nextRecurrence(at(2024, 3, 15), Recurrence.MONTHLY, zone))

    @Test fun monthlyClampsToFebruaryInLeapYear() = assertEquals(at(2024, 2, 29), nextRecurrence(at(2024, 1, 31), Recurrence.MONTHLY, zone))

    @Test fun monthlyClampsToFebruaryInNonLeapYear() = assertEquals(at(2023, 2, 28), nextRecurrence(at(2023, 1, 31), Recurrence.MONTHLY, zone))

    @Test fun monthlyClampsTo30DayMonth() = assertEquals(at(2024, 4, 30), nextRecurrence(at(2024, 3, 31), Recurrence.MONTHLY, zone))

    @Test fun monthlyAcrossYearEnd() = assertEquals(at(2025, 1, 31), nextRecurrence(at(2024, 12, 31), Recurrence.MONTHLY, zone))

    @Test fun leapDayMonthly() = assertEquals(at(2024, 3, 29), nextRecurrence(at(2024, 2, 29), Recurrence.MONTHLY, zone))

    @Test fun noneReturnsInput() = assertEquals(at(2024, 3, 5), nextRecurrence(at(2024, 3, 5), Recurrence.NONE, zone))

    @Test
    fun nextOccurrenceMovesDeadlineAndKeepsTitleAndRecurrence() {
        val task = Todo(id = 5, title = "Water plants", isCompleted = true, deadline = at(2024, 3, 5),
            recurrence = Recurrence.WEEKLY, nextCreated = true)
        val next = nextOccurrence(task, completedAt = at(2024, 3, 9), zone = zone)!!
        assertEquals(0, next.id)
        assertEquals("Water plants", next.title)
        assertEquals(Recurrence.WEEKLY, next.recurrence)
        assertEquals(at(2024, 3, 12), next.deadline)
        assertFalse(next.isCompleted)
        assertFalse(next.nextCreated)
    }

    @Test
    fun nextOccurrenceWithoutDeadlineUsesCompletionTime() {
        val task = Todo(title = "Stretch", isCompleted = true, recurrence = Recurrence.DAILY)
        assertEquals(at(2024, 3, 10, 18, 0), nextOccurrence(task, at(2024, 3, 9, 18, 0), zone)!!.deadline)
    }

    @Test
    fun nonRecurringTaskHasNoNextOccurrence() =
        assertNull(nextOccurrence(Todo(title = "x", isCompleted = true), 0L, zone))
}
