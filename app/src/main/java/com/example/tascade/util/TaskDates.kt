package com.example.tascade.util

import java.util.Calendar
import java.util.TimeZone

/** Date helpers for task deadlines. Pure functions, so they can be unit tested. */

/**
 * Combines the date from a Material date picker (UTC midnight millis of the chosen day)
 * with a wall-clock time in [zone]. Returns epoch millis.
 */
fun combineDateAndTime(pickerUtcMillis: Long, hour: Int, minute: Int, zone: TimeZone = TimeZone.getDefault()): Long {
    val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = pickerUtcMillis }
    return Calendar.getInstance(zone).apply {
        clear()
        set(utc.get(Calendar.YEAR), utc.get(Calendar.MONTH), utc.get(Calendar.DAY_OF_MONTH), hour, minute, 0)
    }.timeInMillis
}

/** Inverse of [combineDateAndTime]: the picker date (UTC midnight) for a deadline in [zone]. */
fun deadlineToPickerDate(deadline: Long, zone: TimeZone = TimeZone.getDefault()): Long {
    val local = Calendar.getInstance(zone).apply { timeInMillis = deadline }
    return Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        clear()
        set(local.get(Calendar.YEAR), local.get(Calendar.MONTH), local.get(Calendar.DAY_OF_MONTH))
    }.timeInMillis
}

fun deadlineHour(deadline: Long, zone: TimeZone = TimeZone.getDefault()): Int =
    Calendar.getInstance(zone).apply { timeInMillis = deadline }.get(Calendar.HOUR_OF_DAY)

fun deadlineMinute(deadline: Long, zone: TimeZone = TimeZone.getDefault()): Int =
    Calendar.getInstance(zone).apply { timeInMillis = deadline }.get(Calendar.MINUTE)

fun formatDeadline(deadline: Long, zone: TimeZone = TimeZone.getDefault()): String {
    val format = java.text.SimpleDateFormat("EEE d MMM yyyy, HH:mm", java.util.Locale.getDefault())
    format.timeZone = zone
    return format.format(java.util.Date(deadline))
}
