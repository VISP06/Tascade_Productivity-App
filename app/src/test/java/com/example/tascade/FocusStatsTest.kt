package com.example.tascade

import com.example.tascade.model.FocusSession
import com.example.tascade.util.buildHeatMap
import com.example.tascade.util.civilToEpochDay
import com.example.tascade.util.computeStats
import com.example.tascade.util.currentStreak
import com.example.tascade.util.formatFocusTime
import com.example.tascade.util.intensityLevel
import com.example.tascade.util.localEpochDay
import com.example.tascade.util.secondsByDay
import java.util.Calendar
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FocusStatsTest {
    private val utc = TimeZone.getTimeZone("UTC")
    private val ny = TimeZone.getTimeZone("America/New_York")
    private val tokyo = TimeZone.getTimeZone("Asia/Tokyo")

    private fun at(tz: TimeZone, y: Int, mo: Int, d: Int, h: Int = 0, mi: Int = 0, s: Int = 0, ms: Int = 0): Long =
        Calendar.getInstance(tz).apply { clear(); set(y, mo - 1, d, h, mi, s); set(Calendar.MILLISECOND, ms) }.timeInMillis

    private fun session(endedAt: Long, seconds: Int) = FocusSession(startedAt = endedAt - seconds * 1000L, endedAt = endedAt, durationSeconds = seconds)

    @Test
    fun epochDay_knownDates() {
        assertEquals(0L, civilToEpochDay(1970, 1, 1))
        assertEquals(19_723L, civilToEpochDay(2024, 1, 1))
        assertEquals(19_782L, civilToEpochDay(2024, 2, 29) )
        assertEquals(19_783L, civilToEpochDay(2024, 3, 1))
    }

    @Test
    fun dayBoundary_lastMillisecondVsMidnight() {
        val before = localEpochDay(at(utc, 2024, 5, 1, 23, 59, 59, 999), utc)
        val after = localEpochDay(at(utc, 2024, 5, 2, 0, 0, 0, 0), utc)
        assertEquals(1L, after - before)
    }

    @Test
    fun sameInstant_differentLocalDayPerTimeZone() {
        val instant = at(utc, 2024, 5, 1, 20, 0) // 05:00 on May 2 in Tokyo, 16:00 May 1 in New York
        assertEquals(civilToEpochDay(2024, 5, 2), localEpochDay(instant, tokyo))
        assertEquals(civilToEpochDay(2024, 5, 1), localEpochDay(instant, ny))
    }

    @Test
    fun dstSpringForwardDay_isOneDay_andNextDayIsAdjacent() {
        // 2024-03-10 in New York has 23 hours.
        val first = localEpochDay(at(ny, 2024, 3, 10, 0, 0), ny)
        val last = localEpochDay(at(ny, 2024, 3, 10, 23, 59, 59), ny)
        val next = localEpochDay(at(ny, 2024, 3, 11, 0, 0), ny)
        assertEquals(first, last)
        assertEquals(first + 1, next)
    }

    @Test
    fun dstFallBackDay_bothRepeatedHoursSameDay() {
        // 2024-11-03 in New York has 25 hours; 01:30 happens twice.
        val firstPass = Calendar.getInstance(ny).apply { clear(); set(2024, 10, 3, 0, 0, 0) }.timeInMillis + 90 * 60_000L
        val secondPass = firstPass + 60 * 60_000L
        assertEquals(localEpochDay(firstPass, ny), localEpochDay(secondPass, ny))
        assertEquals(localEpochDay(firstPass, ny) + 1, localEpochDay(at(ny, 2024, 11, 4, 0, 0), ny))
    }

    @Test
    fun secondsByDay_sumsPerLocalDay() {
        val sessions = listOf(
            session(at(utc, 2024, 5, 1, 10), 1500),
            session(at(utc, 2024, 5, 1, 12), 1500),
            session(at(utc, 2024, 5, 2, 0, 0, 0, 0), 600)
        )
        val totals = secondsByDay(sessions, utc)
        assertEquals(3000, totals[civilToEpochDay(2024, 5, 1)])
        assertEquals(600, totals[civilToEpochDay(2024, 5, 2)])
        assertEquals(2, totals.size)
    }

    @Test
    fun emptyData() {
        val today = civilToEpochDay(2024, 5, 15)
        assertTrue(secondsByDay(emptyList(), utc).isEmpty())
        val stats = computeStats(emptyMap(), today)
        assertEquals(0, stats.todaySeconds)
        assertEquals(0, stats.weekSeconds)
        assertEquals(0L, stats.totalSeconds)
        assertEquals(0, stats.streakDays)
        assertTrue(buildHeatMap(emptyMap(), today, 15).flatten().filterNotNull().all { it.level == 0 })
    }

    @Test
    fun intensityThresholds() {
        assertEquals(0, intensityLevel(0))
        assertEquals(0, intensityLevel(59))
        assertEquals(1, intensityLevel(60))
        assertEquals(1, intensityLevel(29 * 60 + 59))
        assertEquals(2, intensityLevel(30 * 60))
        assertEquals(3, intensityLevel(60 * 60))
        assertEquals(4, intensityLevel(120 * 60))
        assertEquals(4, intensityLevel(10_000 * 60))
    }

    @Test
    fun streak_countsBackFromToday_orYesterday() {
        val today = 1000L
        assertEquals(3, currentStreak(setOf(1000L, 999L, 998L, 995L), today))
        assertEquals(2, currentStreak(setOf(999L, 998L, 995L), today)) // nothing yet today, streak alive
        assertEquals(0, currentStreak(setOf(998L, 997L), today)) // yesterday missed
        assertEquals(1, currentStreak(setOf(1000L), today))
    }

    @Test
    fun stats_todayWeekTotalAndStreak() {
        // 2024-05-15 is a Wednesday, so the week started on Sunday 2024-05-12.
        val now = at(utc, 2024, 5, 15, 9)
        val today = localEpochDay(now, utc)
        val sessions = listOf(
            session(at(utc, 2024, 5, 11, 12), 3600), // Saturday before: not this week
            session(at(utc, 2024, 5, 12, 12), 1800),
            session(at(utc, 2024, 5, 14, 12), 600),
            session(at(utc, 2024, 5, 15, 8), 1500)
        )
        val stats = computeStats(secondsByDay(sessions, utc), today)
        assertEquals(1500, stats.todaySeconds)
        assertEquals(1800 + 600 + 1500, stats.weekSeconds)
        assertEquals(3600L + 1800 + 600 + 1500, stats.totalSeconds)
        assertEquals(2, stats.streakDays) // 15th and 14th, the 13th is empty
    }

    @Test
    fun heatMap_shapeAndPlacement() {
        val today = civilToEpochDay(2024, 5, 15) // Wednesday
        val totals = mapOf(today to 3600, today - 7 to 60)
        val grid = buildHeatMap(totals, today, 4)
        assertEquals(4, grid.size)
        assertTrue(grid.all { it.size == 7 })
        val last = grid.last()
        assertEquals(today, last[3]!!.epochDay) // Sunday-first rows, Wednesday is index 3
        assertTrue(last[3]!!.isToday)
        assertEquals(3, last[3]!!.level)
        assertNull(last[4]) // Thursday is in the future
        assertEquals(1, grid[2][3]!!.level)
        assertEquals(today - 21 - 3, grid[0][0]!!.epochDay)
        assertEquals(1, grid.flatten().filterNotNull().count { it.isToday })
    }

    @Test
    fun formatting() {
        assertEquals("0M", formatFocusTime(0))
        assertEquals("45M", formatFocusTime(45 * 60L))
        assertEquals("1H 05M", formatFocusTime(65 * 60L))
        assertEquals("12H 00M", formatFocusTime(12 * 3600L))
    }
}