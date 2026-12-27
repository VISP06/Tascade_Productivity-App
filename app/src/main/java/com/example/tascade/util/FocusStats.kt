package com.example.tascade.util

import com.example.tascade.model.FocusSession
import java.util.Calendar
import java.util.TimeZone

/*
 * Pure day-bucketing, streak and heat map logic for the profile screen.
 *
 * A "day" is a local calendar date, represented as an epoch day number (days since 1970-01-01 of that
 * local date). The number is built from the year/month/day fields of a Calendar in the given time zone,
 * and never by dividing milliseconds by 24h, so 23h and 25h DST days still count as one day each.
 * A session belongs to the local day it ended on.
 */

/** Epoch-day number of the local date that [millis] falls on in [timeZone]. */
fun localEpochDay(millis: Long, timeZone: TimeZone): Long {
    val cal = Calendar.getInstance(timeZone)
    cal.timeInMillis = millis
    return civilToEpochDay(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH))
}

/** Proleptic Gregorian date to days since 1970-01-01 (month is 1..12). */
internal fun civilToEpochDay(year: Int, month: Int, day: Int): Long {
    val y = (if (month <= 2) year - 1 else year).toLong()
    val era = Math.floorDiv(y, 400L)
    val yoe = y - era * 400
    val mp = (month + if (month > 2) -3 else 9).toLong()
    val doy = (153 * mp + 2) / 5 + day - 1
    val doe = yoe * 365 + yoe / 4 - yoe / 100 + doy
    return era * 146097 + doe - 719468
}

/** 0 = Sunday .. 6 = Saturday. 1970-01-01 was a Thursday. */
internal fun dayOfWeekSunday0(epochDay: Long): Int = Math.floorMod(epochDay + 4, 7L).toInt()

/** Total focused seconds per local day. */
fun secondsByDay(sessions: List<FocusSession>, timeZone: TimeZone): Map<Long, Int> {
    val totals = HashMap<Long, Int>()
    for (s in sessions) {
        val day = localEpochDay(s.endedAt, timeZone)
        totals[day] = (totals[day] ?: 0) + s.durationSeconds
    }
    return totals
}

/** 0 = no focus, 1..4 = increasing focused minutes. */
fun intensityLevel(seconds: Int): Int {
    val minutes = seconds / 60
    return when {
        minutes <= 0 -> 0
        minutes < 30 -> 1
        minutes < 60 -> 2
        minutes < 120 -> 3
        else -> 4
    }
}

/**
 * Consecutive days with focus time, ending today. A day without focus yet today does not break the
 * streak: it then counts back from yesterday.
 */
fun currentStreak(focusDays: Set<Long>, today: Long): Int {
    var day = if (today in focusDays) today else today - 1
    var streak = 0
    while (day in focusDays) {
        streak++
        day--
    }
    return streak
}

data class HeatCell(val epochDay: Long, val seconds: Int, val level: Int, val isToday: Boolean)

/**
 * Columns are weeks (oldest first), rows are Sunday..Saturday. The last column holds today's week.
 * Days after today are null.
 */
fun buildHeatMap(totals: Map<Long, Int>, today: Long, weeks: Int): List<List<HeatCell?>> {
    val lastWeekStart = today - dayOfWeekSunday0(today)
    return List(weeks) { w ->
        val weekStart = lastWeekStart - (weeks - 1 - w) * 7L
        List(7) { d ->
            val day = weekStart + d
            if (day > today) null else {
                val seconds = totals[day] ?: 0
                HeatCell(day, seconds, intensityLevel(seconds), day == today)
            }
        }
    }
}

data class FocusStats(
    val todaySeconds: Int,
    val weekSeconds: Int,
    val totalSeconds: Long,
    val streakDays: Int
)

/** The week runs Sunday to Saturday, like the heat map rows. */
fun computeStats(totals: Map<Long, Int>, today: Long): FocusStats {
    val weekStart = today - dayOfWeekSunday0(today)
    var week = 0
    for (d in weekStart..today) week += totals[d] ?: 0
    return FocusStats(
        todaySeconds = totals[today] ?: 0,
        weekSeconds = week,
        totalSeconds = totals.values.sumOf { it.toLong() },
        streakDays = currentStreak(totals.filterValues { it > 0 }.keys, today)
    )
}

/** "0M", "45M", "1H 05M". */
fun formatFocusTime(seconds: Long): String {
    val minutes = seconds / 60
    val h = minutes / 60
    val m = minutes % 60
    return if (h == 0L) "${m}M" else "${h}H ${m.toString().padStart(2, '0')}M"
}