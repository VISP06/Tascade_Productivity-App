package com.example.tascade.voice

import com.example.tascade.model.Recurrence
import java.util.Calendar
import java.util.TimeZone
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceAgentTest {
    private val zone = TimeZone.getTimeZone("UTC")
    private val now = Calendar.getInstance(zone).apply { clear(); set(2027, 2, 10, 10, 30, 0) }.timeInMillis
    private fun request(text: String) = readSpokenRequest(text, now, zone)
    private fun llm(reply: String) = object : VoiceLlm { override suspend fun complete(prompt: String) = reply }

    @Test fun withoutAModelTheTitleComesFromTheSpeech() = runBlocking {
        val out = buildDraft(request("Add a task to buy milk tomorrow"), VoiceKind.TASK, null)
        val d = out.draft as VoiceDraft.Task
        assertEquals("Buy milk", d.title)
        assertNull(d.description); assertFalse(d.descriptionAiWritten); assertFalse(d.usedModel)
        assertNotNull(d.deadline)
    }

    @Test fun missingDescriptionGetsAnAiWrittenSuggestion() = runBlocking {
        val out = buildDraft(
            request("remind me to call the dentist"), VoiceKind.TASK,
            llm("""{"title":"Call the dentist","details":"","suggestion":"Phone the dentist to arrange a visit."}""")
        )
        val d = out.draft as VoiceDraft.Task
        assertEquals("Phone the dentist to arrange a visit.", d.description)
        assertTrue(d.descriptionAiWritten); assertTrue(d.usedModel)
    }

    @Test fun spokenDetailsAreNotMarkedAiWritten() = runBlocking {
        val out = buildDraft(
            request("remind me to buy milk and eggs for breakfast"), VoiceKind.TASK,
            llm("""{"title":"Buy milk and eggs","details":"for breakfast","suggestion":"Get milk and eggs for the next meals."}""")
        )
        val d = out.draft as VoiceDraft.Task
        assertEquals("for breakfast", d.description); assertFalse(d.descriptionAiWritten)
    }

    @Test fun noteContentSuggestionIsMarked() = runBlocking {
        val out = buildDraft(
            request("note ideas for the garden party"), VoiceKind.NOTE,
            llm("""{"title":"Garden party ideas","details":"","suggestion":"Collect ideas for the garden party."}""")
        )
        val d = out.draft as VoiceDraft.Note
        assertEquals("Collect ideas for the garden party.", d.content); assertTrue(d.contentAiWritten)
    }

    @Test fun noteWithoutAModelHasBlankContentForTheUser() = runBlocking {
        val d = buildDraft(request("note ideas for the garden party"), VoiceKind.NOTE, null).draft as VoiceDraft.Note
        assertEquals("", d.content); assertFalse(d.contentAiWritten); assertEquals("Ideas for the garden party", d.title)
    }

    @Test fun datesFoldersAndTagsNeverComeFromTheModel() = runBlocking {
        val reply = """{"title":"Buy milk","deadline":"2030-01-01","recurrence":"DAILY","folder":"Secret","tags":["x"],"suggestion":"Buy milk by Friday."}"""
        val task = buildDraft(request("add a task to buy milk"), VoiceKind.TASK, llm(reply)).draft as VoiceDraft.Task
        assertNull(task.deadline); assertEquals(Recurrence.NONE, task.recurrence); assertNull(task.description)
        val note = buildDraft(request("note buy milk"), VoiceKind.NOTE, llm(reply)).draft as VoiceDraft.Note
        assertNull(note.folderName); assertTrue(note.tags.isEmpty())
    }

    @Test fun spokenFieldsReachTheDraft() = runBlocking {
        val r = request("note the wifi password is on the fridge in the home folder tagged house")
        val d = buildDraft(r, VoiceKind.NOTE, null).draft as VoiceDraft.Note
        assertEquals("Home", d.folderName); assertEquals(listOf("house"), d.tags)
    }

    @Test fun brokenModelFallsBackAndReportsWhy() = runBlocking {
        val out = buildDraft(request("add a task to buy milk"), VoiceKind.TASK, llm("no json here"))
        assertEquals("Buy milk", (out.draft as VoiceDraft.Task).title)
        assertNotNull(out.modelError); assertFalse(out.draft.usedModel)
    }

    @Test fun crashingModelFallsBack() = runBlocking {
        val boom = object : VoiceLlm { override suspend fun complete(prompt: String): String = throw IllegalStateException("out of memory") }
        val out = buildDraft(request("add a task to buy milk"), VoiceKind.TASK, boom)
        assertEquals("Buy milk", (out.draft as VoiceDraft.Task).title); assertEquals("out of memory", out.modelError)
    }

    @Test fun unclearTypeMustBeAnsweredFirst() {
        try { runBlocking { buildDraft(request("buy milk"), VoiceKind.UNCLEAR, null) }; throw AssertionError("expected failure") }
        catch (e: IllegalArgumentException) { /* expected */ }
    }

    @Test fun theModelIsNotCalledWhenNothingWasSaidAboutTheContent() = runBlocking {
        var called = false
        val spy = object : VoiceLlm { override suspend fun complete(prompt: String): String { called = true; return "{}" } }
        buildDraft(request("add a task tomorrow at 5pm"), VoiceKind.TASK, spy)
        assertFalse(called)
    }

    @Test fun slowModelIsCutOff() = runBlocking {
        val slow = object : VoiceLlm { override suspend fun complete(prompt: String): String { delay(10 * MODEL_TIMEOUT_MS); return "{}" } }
        val out = kotlinx.coroutines.withTimeout(5_000) { buildDraft(request("add a task to buy milk"), VoiceKind.TASK, slow, timeoutMs = 50) }
        assertEquals("model timed out", out.modelError)
    }
}
