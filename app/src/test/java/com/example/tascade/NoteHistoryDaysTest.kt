package com.example.tascade

import org.junit.Assert.assertEquals
import org.junit.Test

class NoteHistoryDaysTest {
    private val day = 24L * 60 * 60 * 1000

    @Test
    fun freshlyDeleted_has30DaysLeft() = assertEquals(30, daysLeftToRecover(1000L, 1000L))

    @Test
    fun partialDayRoundsUp() = assertEquals(2, daysLeftToRecover(0L, 29 * day - 1))

    @Test
    fun expired_hasZeroLeft() {
        assertEquals(0, daysLeftToRecover(0L, 30 * day))
        assertEquals(0, daysLeftToRecover(0L, 40 * day))
    }
}
