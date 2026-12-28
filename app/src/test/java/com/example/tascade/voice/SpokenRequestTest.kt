package com.example.tascade.voice

import com.example.tascade.model.Recurrence
import java.util.Calendar
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SpokenRequestTest {
    private val zone = TimeZone.getTimeZone("UTC")
    private fun at(y: Int, m: Int, d: Int, h: Int = 0, min: Int = 0): Long =
        Calendar.getInstance(zone).apply { clear(); set(y, m - 1, d, h, min, 0) }.timeInMillis
    private val now = at(2027, 3, 10, 10, 30)
    private fun read(text: String) = readSpokenRequest(text, now, zone)

    @Test fun hackathonSentence() {
        val r = read("I have a hackathon coming up next week, can you schedule that and create a task")
        assertEquals(VoiceKind.TASK, r.kind)
        assertEquals("hackathon", r.residual)
        assertEquals(at(2027, 3, 15, 9), r.deadline)
        assertEquals("next week", r.vagueDeadlinePhrase)
    }

    @Test fun taskWithDeadline() {
        val r = read("Add a task to buy milk tomorrow at 5pm")
        assertEquals(VoiceKind.TASK, r.kind)
        assertEquals("buy milk", r.residual)
        assertEquals(at(2027, 3, 11, 17), r.deadline)
        assertNull(r.vagueDeadlinePhrase)
        assertNull(r.folderName); assertTrue(r.tags.isEmpty())
    }

    @Test fun commandAtTheEnd() {
        val r = read("Buy a birthday present for Sam on Friday, could you add that as a task please")
        assertEquals(VoiceKind.TASK, r.kind)
        assertEquals("Buy a birthday present for Sam", r.residual)
    }

    @Test fun fillerAndLeadInsAreRemoved() {
        assertEquals("call the bank", read("Um so I need to call the bank tomorrow, remind me").residual)
        assertEquals("renew my passport", read("Okay remind me to renew my passport please").residual)
        assertEquals("pick up the dry cleaning", read("Don't forget to pick up the dry cleaning, add a task").residual)
    }

    @Test fun remindMeIsATask() {
        val r = read("Remind me to call mom every Sunday")
        assertEquals(VoiceKind.TASK, r.kind)
        assertEquals("call mom", r.residual)
        assertEquals(Recurrence.WEEKLY, r.recurrence)
    }

    @Test fun scheduleIsATaskCue() = assertEquals(VoiceKind.TASK, read("schedule the dentist appointment").kind)

    @Test fun noteWithFolderAndTags() {
        val r = read("Make a note that the wifi password is on the fridge in the home folder tagged house and important")
        assertEquals(VoiceKind.NOTE, r.kind)
        assertEquals("Home", r.folderName)
        assertEquals(listOf("house", "important"), r.tags)
        assertEquals("the wifi password is on the fridge", r.residual)
        assertNull(r.deadline)
    }

    @Test fun noCueMeansAsk() {
        assertEquals(VoiceKind.UNCLEAR, read("buy milk").kind)
        assertEquals(VoiceKind.UNCLEAR, read("I need to pick up groceries on friday").kind)
    }

    @Test fun conflictingCuesMeanAsk() = assertEquals(VoiceKind.UNCLEAR, read("the task note for the meeting").kind)

    @Test fun earliestCommandWinsAndOtherKindWordsStay() {
        val r = read("Create a task to write a note about taxes")
        assertEquals(VoiceKind.TASK, r.kind)
        assertEquals("write a note about taxes", r.residual)
        assertEquals(VoiceKind.NOTE, read("Note about the task list for the team").kind)
    }

    @Test fun todoPrefix() {
        val r = read("To do: water the plants")
        assertEquals(VoiceKind.TASK, r.kind); assertEquals("water the plants", r.residual)
    }

    @Test fun jotDownIsANote() {
        val r = read("Jot down that the meeting moved to room 4")
        assertEquals(VoiceKind.NOTE, r.kind); assertEquals("the meeting moved to room 4", r.residual)
    }

    @Test fun nothingIsInventedWhenNothingIsSaid() {
        val r = read("Create a note about my favourite books")
        assertNull(r.folderName); assertTrue(r.tags.isEmpty()); assertNull(r.deadline); assertEquals(Recurrence.NONE, r.recurrence)
        assertEquals("my favourite books", r.residual)
    }

    @Test fun folderPhrasingVariants() {
        assertEquals("Work stuff", read("note ideas for the launch to the work stuff folder").folderName)
        assertEquals("Recipes", read("note pasta sauce folder called recipes").folderName)
        assertEquals("Recipes", read("note pasta sauce and put it in the recipes folder").folderName)
        assertNull(read("note go to the folder meeting").folderName)
    }

    @Test fun tagsStopAtOtherPhrases() {
        val r = read("Note buy paint tagged home, urgent and put it in the garage folder")
        assertEquals(listOf("home", "urgent"), r.tags)
        assertEquals("Garage", r.folderName)
        assertEquals("buy paint", r.residual)
    }

    @Test fun residualLosesDanglingWords() {
        assertEquals("pay rent", read("remind me to pay rent on the 1st of april").residual)
    }

    @Test fun onlyADateLeavesNothing() = assertEquals("", read("add a task for tomorrow at 5pm").residual)

    @Test fun fallbackTitleCapitalisesAndCuts() {
        assertEquals("Buy milk", fallbackTitle("buy milk"))
        assertEquals("", fallbackTitle(""))
        val long = fallbackTitle("word ".repeat(40))
        assertTrue(long.length <= 60); assertTrue(long.endsWith("word"))
    }
}
