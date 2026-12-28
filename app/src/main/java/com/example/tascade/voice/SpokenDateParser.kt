package com.example.tascade.voice

import com.example.tascade.model.Recurrence
import java.util.Calendar
import java.util.TimeZone

/** What [parseSpokenWhen] found in a sentence. Anything not said stays null / NONE. */
data class SpokenWhen(
    /** Deadline in epoch millis, or null when no date or time was spoken. */
    val deadline: Long?,
    val recurrence: Recurrence,
    /** Where the matched phrases are in the lowercase-normalised input, so callers can remove them from a title. */
    val spans: List<IntRange>
)

/** Hour used when a date is given without a time. Matches the time picker's default. */
const val DEFAULT_DEADLINE_HOUR = 9

/** Hour used for "tonight" without a time. */
private const val TONIGHT_HOUR = 20

private val WEEKDAYS = listOf("sunday", "monday", "tuesday", "wednesday", "thursday", "friday", "saturday")
private val MONTHS = listOf(
    "january", "february", "march", "april", "may", "june", "july",
    "august", "september", "october", "november", "december"
)
private val NUMBER_WORDS = mapOf(
    "a" to 1, "an" to 1, "one" to 1, "two" to 2, "three" to 3, "four" to 4, "five" to 5, "six" to 6, "seven" to 7,
    "eight" to 8, "nine" to 9, "ten" to 10, "eleven" to 11, "twelve" to 12, "fifteen" to 15, "twenty" to 20,
    "thirty" to 30, "forty" to 40, "sixty" to 60
)
private const val NUM = "(\\d{1,3}|a|an|one|two|three|four|five|six|seven|eight|nine|ten|eleven|twelve|fifteen|twenty|thirty|forty|sixty)"
private const val WEEKDAY_ALT = "sunday|monday|tuesday|wednesday|thursday|friday|saturday"
private const val MONTH_ALT = "january|february|march|april|may|june|july|august|september|october|november|december"

/** Lowercases without changing any index, so spans found in the result also point into the original text. */
fun normalizeSpeech(text: String): String = String(CharArray(text.length) { text[it].lowercaseChar() })

/**
 * Finds dates, times and repeat rules in English speech, in code (no model involved).
 *
 * Rules, all deterministic:
 * - Nothing spoken means nothing set. A deadline is only produced when a date or a time was said.
 * - A date without a time uses [DEFAULT_DEADLINE_HOUR]:00 ("tonight" uses 20:00).
 * - A time without a date means the next time it happens: today if still ahead, otherwise tomorrow.
 * - A weekday means the first such day after today ("monday" said on a Monday is next week; say "today" for today).
 * - Bare "at 5" is read as a daytime hour: 7 to 11 morning, 12 noon, 1 to 6 afternoon.
 * - Month and day without a year means the next time that date comes around.
 * - Vague phrases ("next week", "soon", "later") and unsupported repeats ("every 2 days") are ignored.
 */
fun parseSpokenWhen(raw: String, now: Long, zone: TimeZone = TimeZone.getDefault()): SpokenWhen {
    val text = normalizeSpeech(raw)
    val spans = mutableListOf<IntRange>()
    fun find(pattern: String): MatchResult? =
        Regex(pattern).find(text)?.also { spans += it.range }

    val today = Calendar.getInstance(zone).apply { timeInMillis = now; zeroTime() }

    // ---- repeat ----
    var recurrence = Recurrence.NONE
    var repeatWeekday: Int? = null
    run {
        val everyWeekday = find("\\bevery ($WEEKDAY_ALT)s?\\b")
        if (everyWeekday != null) {
            recurrence = Recurrence.WEEKLY
            repeatWeekday = WEEKDAYS.indexOf(everyWeekday.groupValues[1])
            return@run
        }
        val unsupported = Regex("\\bevery (other|\\d+|two|three|four|second|third)\\b|\\bevery (year|morning|evening|night|weekday)\\b|\\byearly\\b|\\bannually\\b")
        if (unsupported.containsMatchIn(text)) return@run
        when {
            find("\\b(every ?day|daily|each day)\\b") != null -> recurrence = Recurrence.DAILY
            find("\\b(every week|weekly|each week)\\b") != null -> recurrence = Recurrence.WEEKLY
            find("\\b(every month|monthly|each month)\\b") != null -> recurrence = Recurrence.MONTHLY
        }
    }

    // ---- time of day ----
    var hour: Int? = null
    var minute = 0
    var defaultHour = DEFAULT_DEADLINE_HOUR
    run {
        Regex("\\b(\\d{1,2})(?::(\\d{2}))?\\s?([ap])\\.?m\\b\\.?").find(text)?.let {
            val h = it.groupValues[1].toInt()
            val m = it.groupValues[2].ifEmpty { "0" }.toInt()
            if (h in 1..12 && m in 0..59) {
                hour = (h % 12) + if (it.groupValues[3] == "p") 12 else 0
                minute = m
                spans += it.range
                return@run
            }
        }
        Regex("\\b([01]?\\d|2[0-3]):([0-5]\\d)\\b").find(text)?.let {
            hour = it.groupValues[1].toInt(); minute = it.groupValues[2].toInt(); spans += it.range; return@run
        }
        find("\\bnoon\\b")?.let { hour = 12; return@run }
        find("\\bmidnight\\b")?.let { hour = 0; return@run }
        Regex("\\b(?:at|around|by) (\\d{1,2})(?: o'?clock)?\\b(?! ?(?:st|nd|rd|th|of|am|pm|:|days?|weeks?|months?|hours?|minutes?))").find(text)?.let {
            val h = it.groupValues[1].toInt()
            hour = when (h) { in 7..11 -> h; 12 -> 12; in 1..6 -> h + 12; else -> null }
            if (hour != null) spans += it.range
            return@run
        }
        if (Regex("\\btonight\\b").containsMatchIn(text)) defaultHour = TONIGHT_HOUR
    }

    // ---- relative amounts: "in 2 hours" ----
    Regex("\\bin (?:half an hour|$NUM (minutes?|hours?|days?|weeks?|months?))\\b").find(text)?.let { m ->
        spans += m.range
        val cal = Calendar.getInstance(zone).apply { timeInMillis = now }
        if (m.value.contains("half an hour")) {
            cal.add(Calendar.MINUTE, 30)
        } else {
            val n = m.groupValues[1].toIntOrNull() ?: NUMBER_WORDS[m.groupValues[1]] ?: return@let
            when {
                m.groupValues[2].startsWith("minute") -> cal.add(Calendar.MINUTE, n)
                m.groupValues[2].startsWith("hour") -> cal.add(Calendar.HOUR_OF_DAY, n)
                m.groupValues[2].startsWith("day") -> cal.add(Calendar.DAY_OF_MONTH, n)
                m.groupValues[2].startsWith("week") -> cal.add(Calendar.WEEK_OF_YEAR, n)
                else -> cal.add(Calendar.MONTH, n)
            }
        }
        // Minutes and hours are exact. Days, weeks and months keep a spoken time, otherwise the current time of day.
        val exact = m.value.contains("half an hour") || m.groupValues[2].startsWith("minute") || m.groupValues[2].startsWith("hour")
        if (!exact && hour != null) { cal.set(Calendar.HOUR_OF_DAY, hour!!); cal.set(Calendar.MINUTE, minute); cal.set(Calendar.SECOND, 0); cal.set(Calendar.MILLISECOND, 0) }
        return SpokenWhen(cal.timeInMillis, recurrence, spans.sortedBy { it.first })
    }

    // ---- date ----
    var date: Calendar? = null
    run {
        find("\\bday after tomorrow\\b")?.let { date = (today.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, 2) }; return@run }
        find("\\btomorrow\\b(?!['’]s)")?.let { date = (today.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, 1) }; return@run }
        find("\\b(today|tonight)\\b(?!['’]s)")?.let { date = today.clone() as Calendar; return@run }

        val dayFirst = Regex("\\b(?:the )?(\\d{1,2})(?:st|nd|rd|th)?(?: of)? ($MONTH_ALT)(?:,? (20\\d{2}))?\\b").find(text)
        val monthFirst = Regex("\\b($MONTH_ALT) (?:the )?(\\d{1,2})(?:st|nd|rd|th)?(?:,? (20\\d{2}))?\\b").find(text)
        val (match, day, month, year) = when {
            dayFirst != null -> Quad(dayFirst, dayFirst.groupValues[1].toInt(), MONTHS.indexOf(dayFirst.groupValues[2]), dayFirst.groupValues[3])
            monthFirst != null -> Quad(monthFirst, monthFirst.groupValues[2].toInt(), MONTHS.indexOf(monthFirst.groupValues[1]), monthFirst.groupValues[3])
            else -> Quad(null, 0, 0, "")
        }
        if (match != null) {
            val explicitYear = year.toIntOrNull()
            val candidate = dateOrNull(zone, explicitYear ?: today.get(Calendar.YEAR), month, day)
            val resolved = when {
                candidate == null -> null
                explicitYear == null && candidate.before(today) -> dateOrNull(zone, today.get(Calendar.YEAR) + 1, month, day)
                else -> candidate
            }
            if (resolved != null) { date = resolved; spans += match.range; return@run }
        }

        Regex("\\b(?:(next|this) )?($WEEKDAY_ALT)\\b").find(text)?.let { m ->
            spans += m.range
            date = nextWeekday(today, WEEKDAYS.indexOf(m.groupValues[2]))
            return@run
        }
    }
    if (date == null && repeatWeekday != null) date = nextWeekday(today, repeatWeekday!!)

    // ---- combine ----
    val day = date
    val h = hour
    val deadline = when {
        day != null -> (day.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, h ?: defaultHour); set(Calendar.MINUTE, if (h != null) minute else 0)
        }.timeInMillis
        h != null -> (today.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, h); set(Calendar.MINUTE, minute)
            if (timeInMillis <= now) add(Calendar.DAY_OF_MONTH, 1)
        }.timeInMillis
        else -> null
    }
    return SpokenWhen(deadline, recurrence, spans.sortedBy { it.first })
}

private data class Quad(val match: MatchResult?, val day: Int, val month: Int, val year: String)

private fun Calendar.zeroTime() {
    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
}

/** The first [weekday] (0 = Sunday) strictly after [today]. */
private fun nextWeekday(today: Calendar, weekday: Int): Calendar {
    val c = today.clone() as Calendar
    val current = c.get(Calendar.DAY_OF_WEEK) - 1
    var add = (weekday - current + 7) % 7
    if (add == 0) add = 7
    c.add(Calendar.DAY_OF_MONTH, add)
    return c
}

/** Midnight of the given date, or null when it does not exist (30 February). */
private fun dateOrNull(zone: TimeZone, year: Int, month: Int, day: Int): Calendar? {
    if (month !in 0..11 || day !in 1..31) return null
    val c = Calendar.getInstance(zone).apply { isLenient = false; clear(); set(year, month, day) }
    return try { c.timeInMillis; c } catch (e: IllegalArgumentException) { null }
}
