package com.example.tascade.voice

import com.example.tascade.model.Recurrence
import java.util.Calendar
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SpokenDateParserTest {
    private val zone = TimeZone.getTimeZone("UTC")

    private fun at(y: Int, m: Int, d: Int, h: Int = 0, min: Int = 0): Long =
        Calendar.getInstance(zone).apply { clear(); set(y, m - 1, d, h, min, 0) }.timeInMillis

    /** Wednesday 10 March 2027, 10:30. */
    private val now = at(2027, 3, 10, 10, 30)

    private fun parse(text: String) = parseSpokenWhen(text, now, zone)

    @Test fun nowIsAWednesday() {
        assertEquals(Calendar.WEDNESDAY, Calendar.getInstance(zone).apply { timeInMillis = now }.get(Calendar.DAY_OF_WEEK))
    }

    @Test fun nothingSaidMeansNothingSet() {
        val r = parse("buy milk and eggs")
        assertNull(r.deadline); assertEquals(Recurrence.NONE, r.recurrence)
    }

    @Test fun vaguePhrasesAreIgnored() {
        listOf("next week", "soon", "later", "sometime", "i may go").forEach { assertNull(it, parse(it).deadline) }
    }

    @Test fun dateWithoutTimeUsesNineAm() {
        assertEquals(at(2027, 3, 11, 9), parse("tomorrow").deadline)
        assertEquals(at(2027, 3, 12, 9), parse("the day after tomorrow").deadline)
        assertEquals(at(2027, 3, 10, 9), parse("today").deadline)
    }

    @Test fun tonightUsesEightPm() = assertEquals(at(2027, 3, 10, 20), parse("tonight").deadline)

    @Test fun timesWithAmPm() {
        assertEquals(at(2027, 3, 11, 17), parse("tomorrow at 5 pm").deadline)
        assertEquals(at(2027, 3, 11, 17, 30), parse("tomorrow at 5:30 p.m.").deadline)
        assertEquals(at(2027, 3, 11, 8), parse("tomorrow 8am").deadline)
        assertEquals(at(2027, 3, 11, 0, 15), parse("tomorrow at 12:15 am").deadline)
        assertEquals(at(2027, 3, 11, 12), parse("tomorrow at 12 pm").deadline)
    }

    @Test fun twentyFourHourTime() = assertEquals(at(2027, 3, 11, 17, 45), parse("tomorrow at 17:45").deadline)

    @Test fun timeWithoutDateIsNextTimeItHappens() {
        assertEquals(at(2027, 3, 10, 17), parse("at 5 pm").deadline)
        assertEquals(at(2027, 3, 11, 9), parse("at 9 am").deadline)
        assertEquals(at(2027, 3, 10, 12), parse("at noon").deadline)
        assertEquals(at(2027, 3, 11, 0), parse("at midnight").deadline)
    }

    @Test fun bareHourIsReadAsDaytime() {
        assertEquals(at(2027, 3, 10, 15), parse("at 3").deadline)
        assertEquals(at(2027, 3, 11, 7), parse("at 7").deadline)
        assertNull(parse("at 25").deadline)
    }

    @Test fun weekdaysMeanTheNextOne() {
        assertEquals(at(2027, 3, 12, 9), parse("on friday").deadline)
        assertEquals(at(2027, 3, 15, 9), parse("next monday").deadline)
        assertEquals(at(2027, 3, 17, 9), parse("wednesday").deadline)
        assertEquals(at(2027, 3, 12, 14), parse("friday at 2 pm").deadline)
    }

    @Test fun relativeAmounts() {
        assertEquals(at(2027, 3, 10, 12, 30), parse("in 2 hours").deadline)
        assertEquals(at(2027, 3, 10, 11, 0), parse("in half an hour").deadline)
        assertEquals(at(2027, 3, 10, 10, 45), parse("in fifteen minutes").deadline)
        assertEquals(at(2027, 3, 13, 10, 30), parse("in 3 days").deadline)
        assertEquals(at(2027, 3, 13, 14, 0), parse("in 3 days at 2 pm").deadline)
        assertEquals(at(2027, 3, 17, 10, 30), parse("in a week").deadline)
        assertEquals(at(2027, 4, 10, 10, 30), parse("in a month").deadline)
    }

    @Test fun monthAndDay() {
        assertEquals(at(2027, 3, 15, 9), parse("on march 15th").deadline)
        assertEquals(at(2027, 3, 15, 9), parse("the 15th of march").deadline)
        assertEquals(at(2027, 12, 25, 18), parse("december 25 at 6 pm").deadline)
    }

    @Test fun datesAlreadyPastMoveToNextYear() = assertEquals(at(2028, 3, 5, 9), parse("march 5").deadline)

    @Test fun explicitYearIsKept() = assertEquals(at(2028, 12, 25, 9), parse("december 25 2028").deadline)

    @Test fun impossibleDatesAreIgnored() {
        assertNull(parse("february 30").deadline)
        assertNull(parse("the 31st of april").deadline)
    }

    @Test fun repeatWords() {
        assertEquals(Recurrence.DAILY, parse("every day").recurrence)
        assertEquals(Recurrence.DAILY, parse("do it daily").recurrence)
        assertEquals(Recurrence.WEEKLY, parse("every week").recurrence)
        assertEquals(Recurrence.MONTHLY, parse("every month on the 1st").recurrence)
        assertNull(parse("every day").deadline)
    }

    @Test fun everyWeekdayRepeatsWeeklyFromNextOne() {
        val r = parse("every monday")
        assertEquals(Recurrence.WEEKLY, r.recurrence)
        assertEquals(at(2027, 3, 15, 9), r.deadline)
    }

    @Test fun repeatWithTime() {
        val r = parse("every day at 8 am")
        assertEquals(Recurrence.DAILY, r.recurrence)
        assertEquals(at(2027, 3, 11, 8), r.deadline)
    }

    @Test fun unsupportedRepeatsAreNotInvented() {
        listOf("every other day", "every 2 weeks", "every year", "yearly", "every morning").forEach {
            assertEquals(it, Recurrence.NONE, parse(it).recurrence)
        }
    }

    @Test fun spansPointIntoTheOriginalText() {
        val text = "Buy milk tomorrow at 5 PM"
        val removed = parseSpokenWhen(text, now, zone).spans.map { text.substring(it.first, it.last + 1) }
        assertEquals(listOf("tomorrow", "5 PM"), removed)
    }
}
