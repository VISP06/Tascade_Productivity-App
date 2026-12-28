package com.example.tascade.voice

import com.example.tascade.model.Recurrence
import java.util.Calendar
import java.util.TimeZone

/** What [parseSpokenWhen] found in a sentence. Anything not said stays null / NONE. */
data class SpokenWhen(
    /** Deadline in epoch millis, or null when no date or time was spoken. */
    val deadline: Long?,
    val recurrence: Recurrence,
    /** Where the matched phrases are in the input, so callers can remove them from a title. */
    val spans: List<IntRange>,
    /**
     * Set when the deadline comes from a vague phrase such as "next week". The deadline is then only a suggestion
     * and the dialog says so. Holds the words that were heard.
     */
    val vaguePhrase: String? = null
)

/** Hour used when a date is given without a time. Matches the time picker's default. */
const val DEFAULT_DEADLINE_HOUR = 9
/** Hour used for "end of the week/month", a typical end of the working day. */
private const val END_OF_DAY_HOUR = 17
private const val MORNING_HOUR = 9
private const val AFTERNOON_HOUR = 15
private const val EVENING_HOUR = 18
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
private val ORDINAL_WORDS = mapOf(
    "first" to 1, "second" to 2, "third" to 3, "fourth" to 4, "fifth" to 5, "sixth" to 6, "seventh" to 7,
    "eighth" to 8, "ninth" to 9, "tenth" to 10, "eleventh" to 11, "twelfth" to 12, "thirteenth" to 13,
    "fourteenth" to 14, "fifteenth" to 15, "sixteenth" to 16, "seventeenth" to 17, "eighteenth" to 18,
    "nineteenth" to 19, "twentieth" to 20, "thirtieth" to 30
)
private const val NUM = "(\\d{1,3}|a|an|one|two|three|four|five|six|seven|eight|nine|ten|eleven|twelve|fifteen|twenty|thirty|forty|sixty)"
private const val WEEKDAY_ALT = "sunday|monday|tuesday|wednesday|thursday|friday|saturday"
private const val MONTH_ALT = "january|february|march|april|may|june|july|august|september|october|november|december"
private const val DAY_NUM = "(\\d{1,2}(?:st|nd|rd|th)?|first|second|third|fourth|fifth|sixth|seventh|eighth|ninth|tenth|eleventh|twelfth|thirteenth|fourteenth|fifteenth|sixteenth|seventeenth|eighteenth|nineteenth|twentieth|twenty[- ]first|twenty[- ]second|twenty[- ]third|twenty[- ](?:fourth|fifth|sixth|seventh|eighth|ninth)|thirtieth|thirty[- ]first)"
private const val PART_OF_DAY = "(morning|afternoon|evening|night)"

/** Lowercases without changing any index, so spans found in the result also point into the original text. */
fun normalizeSpeech(text: String): String = String(CharArray(text.length) { text[it].lowercaseChar() })

private fun dayNumber(word: String): Int? {
    val w = word.replace('-', ' ')
    w.removeSuffix("st").removeSuffix("nd").removeSuffix("rd").removeSuffix("th").toIntOrNull()?.let { return it }
    ORDINAL_WORDS[w]?.let { return it }
    if (w.startsWith("twenty ")) ORDINAL_WORDS[w.removePrefix("twenty ")]?.let { return 20 + it }
    if (w.startsWith("thirty ")) ORDINAL_WORDS[w.removePrefix("thirty ")]?.let { return 30 + it }
    return null
}

private fun partHour(part: String) = when (part) {
    "morning" -> MORNING_HOUR
    "afternoon" -> AFTERNOON_HOUR
    "evening" -> EVENING_HOUR
    else -> TONIGHT_HOUR
}

/**
 * Finds dates, times and repeat rules in English speech, in code (no model involved).
 *
 * Rules, all deterministic:
 * - Nothing spoken means nothing set. A deadline is only produced when a date or a time was said.
 * - A date without a time uses [DEFAULT_DEADLINE_HOUR]:00. Parts of the day: morning 9, afternoon 15, evening 18,
 *   tonight/night 20.
 * - A time without a date means the next time it happens: today if still ahead, otherwise tomorrow.
 * - A weekday means the first such day after today ("monday" said on a Monday is next week; say "today" for today).
 * - Bare "at 5" is read as a daytime hour: 7 to 11 morning, 12 noon, 1 to 6 afternoon.
 * - Month and day without a year means the next time that date comes around.
 * - Vague phrases give a suggestion marked with [SpokenWhen.vaguePhrase]: "next week" = next Monday,
 *   "this week"/"end of the week" = Friday 17:00, "this weekend" = Saturday, "next weekend" = the Saturday after,
 *   "next month" = the 1st of next month, "end of the month" = its last day 17:00,
 *   "in a few days" = +3 days, "in a couple of days" = +2 days.
 * - "soon", "later", "sometime" and unsupported repeats ("every 2 days") set nothing.
 */
fun parseSpokenWhen(raw: String, now: Long, zone: TimeZone = TimeZone.getDefault()): SpokenWhen {
    val text = normalizeSpeech(raw)
    val spans = mutableListOf<IntRange>()
    fun find(pattern: String): MatchResult? =
        Regex(pattern).find(text)?.also { spans += it.range }

    val today = Calendar.getInstance(zone).apply { timeInMillis = now; zeroTime() }
    fun plusDays(n: Int) = (today.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, n) }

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
        val unsupported = Regex("\\bevery (other|\\d+|two|three|four|second|third|hour)\\b|\\bevery (year|morning|evening|night|weekday)\\b|\\byearly\\b|\\bannually\\b|\\bhourly\\b")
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
    var partHourDefault: Int? = null
    run {
        Regex("\\b(\\d{1,2})(?::(\\d{2}))?\\s?([ap])\\.?m\\b\\.?").find(text)?.let {
            val h = it.groupValues[1].toInt()
            val m = it.groupValues[2].ifEmpty { "0" }.toInt()
            if (h in 1..12 && m in 0..59) {
                hour = (h % 12) + if (it.groupValues[3] == "p") 12 else 0
                minute = m
                spans += it.range
                // "at" in front belongs to the time.
                Regex("\\b(?:at|around|by)\\s*$").find(text.substring(0, it.range.first))?.let { a -> spans += a.range }
                return@run
            }
        }
        Regex("\\b(?:(?:at|around|by) )?([01]?\\d|2[0-3]):([0-5]\\d)\\b").find(text)?.let {
            hour = it.groupValues[1].toInt(); minute = it.groupValues[2].toInt(); spans += it.range; return@run
        }
        find("\\b(?:at |by |around )?noon\\b")?.let { hour = 12; return@run }
        find("\\b(?:at |by |around )?midnight\\b")?.let { hour = 0; return@run }
        Regex("\\b(?:at|around|by) (\\d{1,2})(?: o'?clock)?\\b(?! ?(?:st|nd|rd|th|of|am|pm|:|days?|weeks?|months?|hours?|minutes?|people|items?))").find(text)?.let {
            val h = it.groupValues[1].toInt()
            hour = when (h) { in 7..11 -> h; 12 -> 12; in 1..6 -> h + 12; else -> null }
            if (hour != null) spans += it.range
            return@run
        }
    }
    // "tomorrow morning", "this evening", "friday night", "tonight": the part of the day sets the hour when no time was said.
    Regex("\\b(?:in the |this )?$PART_OF_DAY\\b").find(text)?.let { m ->
        // Only counts next to another date word or as "this evening" / "in the morning", never "night shift" alone.
        val before = text.substring(0, m.range.first)
        val linked = m.value.startsWith("this ") || m.value.startsWith("in the ") ||
            Regex("\\b(?:today|tomorrow|$WEEKDAY_ALT)\\s*$").containsMatchIn(before)
        if (linked) {
            spans += m.range
            if (hour == null) partHourDefault = partHour(m.groupValues[1])
            else if (m.groupValues[1] != "morning" && hour!! in 1..11) hour = hour!! + 12
        }
    }
    if (Regex("\\btonight\\b").containsMatchIn(text) && hour == null) partHourDefault = TONIGHT_HOUR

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
    var vague: String? = null
    var vagueHour: Int? = null
    run {
        find("\\b(?:on |by )?(?:the )?day after tomorrow\\b")?.let { date = plusDays(2); return@run }
        find("\\b(?:on |by |for )?tomorrow\\b(?!['’]s)")?.let { date = plusDays(1); return@run }
        find("\\b(?:for |by )?(today|tonight)\\b(?!['’]s)")?.let { date = today.clone() as Calendar; return@run }

        val dayFirst = Regex("\\b(?:(?:on|by|for) )?(?:the )?$DAY_NUM(?: of)? ($MONTH_ALT)(?:,? (20\\d{2}))?\\b").find(text)
        val monthFirst = Regex("\\b(?:(?:on|by|for) )?($MONTH_ALT) (?:the )?$DAY_NUM(?:,? (20\\d{2}))?\\b").find(text)
        val parsed = when {
            dayFirst != null -> dayNumber(dayFirst.groupValues[1])?.let { Triple(dayFirst, it, MONTHS.indexOf(dayFirst.groupValues[2]) to dayFirst.groupValues[3]) }
            monthFirst != null -> dayNumber(monthFirst.groupValues[2])?.let { Triple(monthFirst, it, MONTHS.indexOf(monthFirst.groupValues[1]) to monthFirst.groupValues[3]) }
            else -> null
        }
        if (parsed != null) {
            val (match, day, monthYear) = parsed
            val (month, year) = monthYear
            val explicitYear = year.toIntOrNull()
            val candidate = dateOrNull(zone, explicitYear ?: today.get(Calendar.YEAR), month, day)
            val resolved = when {
                candidate == null -> null
                explicitYear == null && candidate.before(today) -> dateOrNull(zone, today.get(Calendar.YEAR) + 1, month, day)
                else -> candidate
            }
            if (resolved != null) { date = resolved; spans += match.range; return@run }
        }

        // "on the 15th" without a month: the next 15th.
        Regex("\\b(?:on|by|for) the $DAY_NUM\\b(?! (?:of )?(?:$MONTH_ALT))").find(text)?.let { m ->
            val day = dayNumber(m.groupValues[1]) ?: return@let
            var c = dateOrNull(zone, today.get(Calendar.YEAR), today.get(Calendar.MONTH), day)
            if (c == null || c.before(today)) {
                val next = (today.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, 1); add(Calendar.MONTH, 1) }
                c = dateOrNull(zone, next.get(Calendar.YEAR), next.get(Calendar.MONTH), day)
            }
            if (c != null) { date = c; spans += m.range; return@run }
        }

        Regex("\\b(?:(?:on|by|for|this|next|coming|on next|on this) )*($WEEKDAY_ALT)\\b").find(text)?.let { m ->
            spans += m.range
            date = nextWeekday(today, WEEKDAYS.indexOf(m.groupValues[1]))
            return@run
        }

        // ---- vague dates: a suggestion the user can change ----
        val weekday = today.get(Calendar.DAY_OF_WEEK) - 1
        find("\\b(?:(?:by|before|at|for|on) )?(?:the )?end of (?:the |this )?month\\b")?.let { m ->
            date = (today.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH)) }
            vague = m.value.trim(); vagueHour = END_OF_DAY_HOUR; return@run
        }
        find("\\b(?:(?:by|before|at|for|on) )?(?:the )?end of (?:the |this )?week\\b|\\b(?:(?:sometime|later) )?this week\\b|\\blater in the week\\b")?.let { m ->
            date = if (weekday in 1..4) nextWeekday(today, 5) else if (weekday == 5) today.clone() as Calendar else nextWeekday(today, 5)
            vague = m.value.trim(); vagueHour = END_OF_DAY_HOUR; return@run
        }
        find("\\b(?:(?:on|over|for|by) )?next weekend\\b")?.let { m ->
            date = (nextWeekday(today, 1).clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, 5) }
            vague = m.value.trim(); return@run
        }
        find("\\b(?:(?:on|over|for|by|at) )?(?:this |the )?weekend\\b")?.let { m ->
            date = if (weekday == 6) today.clone() as Calendar else nextWeekday(today, 6)
            vague = m.value.trim(); return@run
        }
        find("\\b(?:(?:sometime|by|for|in|early) )?(?:the )?next week\\b|\\b(?:in )?the coming week\\b|\\bin a week or so\\b")?.let { m ->
            date = nextWeekday(today, 1)
            vague = m.value.trim(); return@run
        }
        find("\\b(?:(?:sometime|by|for|in|early) )?(?:the )?next month\\b")?.let { m ->
            date = (today.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, 1); add(Calendar.MONTH, 1) }
            vague = m.value.trim(); return@run
        }
        find("\\bin a (?:few|couple of|couple) days\\b")?.let { m ->
            date = plusDays(if (m.value.contains("few")) 3 else 2)
            vague = m.value.trim(); return@run
        }
    }
    if (date == null && repeatWeekday != null) date = nextWeekday(today, repeatWeekday!!)

    // ---- combine ----
    val day = date
    val h = hour
    val deadline = when {
        day != null -> (day.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, h ?: partHourDefault ?: vagueHour ?: DEFAULT_DEADLINE_HOUR)
            set(Calendar.MINUTE, if (h != null) minute else 0)
        }.timeInMillis
        h != null || partHourDefault != null -> (today.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, h ?: partHourDefault!!); set(Calendar.MINUTE, if (h != null) minute else 0)
            if (timeInMillis <= now) add(Calendar.DAY_OF_MONTH, 1)
        }.timeInMillis
        else -> null
    }
    return SpokenWhen(deadline, recurrence, spans.sortedBy { it.first }, vaguePhrase = if (deadline != null) vague else null)
}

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
