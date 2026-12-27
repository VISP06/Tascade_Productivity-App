package com.example.tascade

import com.example.tascade.model.Todo
import com.example.tascade.util.combineDateAndTime
import com.example.tascade.util.deadlineHour
import com.example.tascade.util.deadlineMinute
import com.example.tascade.util.deadlineToPickerDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.TimeZone

class TaskDeadlineTest {
    private val tokyo = TimeZone.getTimeZone("Asia/Tokyo")
    private val newYork = TimeZone.getTimeZone("America/New_York")

    @Test
    fun overdueOnlyWhenUncompletedAndPast() {
        assertTrue(Todo(title = "a", isCompleted = false, deadline = 100).isOverdue(now = 101))
        assertFalse(Todo(title = "a", isCompleted = false, deadline = 100).isOverdue(now = 100))
        assertFalse(Todo(title = "a", isCompleted = true, deadline = 100).isOverdue(now = 500))
        assertFalse(Todo(title = "a", isCompleted = false, deadline = null).isOverdue(now = 500))
    }

    @Test
    fun combineAndSplitRoundTripInDifferentZones() {
        // 2024-03-05 picked in the date picker is UTC midnight of that day.
        val picked = 1709596800000L
        for (zone in listOf(tokyo, newYork)) {
            val deadline = combineDateAndTime(picked, 18, 45, zone)
            assertEquals(picked, deadlineToPickerDate(deadline, zone))
            assertEquals(18, deadlineHour(deadline, zone))
            assertEquals(45, deadlineMinute(deadline, zone))
        }
    }

    @Test
    fun combineGivesKnownInstant() {
        // 2024-03-05 09:00 in Tokyo (UTC+9) is 2024-03-05 00:00 UTC.
        assertEquals(1709596800000L, combineDateAndTime(1709596800000L, 9, 0, tokyo))
    }
}
