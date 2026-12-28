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

/** Scripted model: answers in order, records the prompts. */
private class FakeLlm(vararg replies: String, override val label: String = "Fake") : VoiceLlm {
    val answers = ArrayDeque(replies.toList())
    val asked = mutableListOf<String>()
    var sessions = 0
    override suspend fun <T> session(block: suspend (VoiceSession) -> T): T {
        sessions++
        return block(object : VoiceSession {
            override suspend fun ask(prompt: VoicePrompt): String { asked += prompt.request; return answers.removeFirstOrNull() ?: "" }
            override suspend fun retry(): String { asked += RETRY_MESSAGE; return answers.removeFirstOrNull() ?: "" }
        })
    }
}

class VoiceAgentTest {
    private val zone = TimeZone.getTimeZone("UTC")
    private val now = Calendar.getInstance(zone).apply { clear(); set(2027, 2, 10, 10, 30, 0) }.timeInMillis
    private fun request(text: String) = readSpokenRequest(text, now, zone)
    private fun with(llm: VoiceLlm) = EngineChoice(llm, null)
    private val none = EngineChoice(null, "Gemini Nano is not supported on this phone")

    @Test fun withoutAModelTheTitleComesFromTheSpeechAndTheReasonIsShown() = runBlocking {
        val d = buildDraft(request("Add a task to buy milk tomorrow"), VoiceKind.TASK, none).draft as VoiceDraft.Task
        assertEquals("Buy milk", d.title)
        assertNull(d.description); assertFalse(d.usedModel); assertNotNull(d.deadline)
        assertTrue(d.source, d.source.contains("NO MODEL") && d.source.contains("NOT SUPPORTED"))
    }

    @Test fun hackathonExampleWithoutModel() = runBlocking {
        val d = buildDraft(request("I have a hackathon coming up next week, can you schedule that and create a task"), VoiceKind.TASK, none).draft as VoiceDraft.Task
        assertEquals("Hackathon", d.title)
        assertNotNull(d.deadline)
        assertEquals("next week", d.deadlineSuggestedFrom)
    }

    @Test fun missingDescriptionGetsAnAiWrittenSuggestion() = runBlocking {
        val llm = FakeLlm("""{"title":"Call the dentist","details":"","suggestion":"Phone the dentist to arrange a visit."}""")
        val d = buildDraft(request("remind me to call the dentist"), VoiceKind.TASK, with(llm)).draft as VoiceDraft.Task
        assertEquals("Phone the dentist to arrange a visit.", d.description)
        assertTrue(d.descriptionAiWritten); assertTrue(d.usedModel)
        assertEquals("DRAFTED BY FAKE ON THIS PHONE", d.source)
    }

    @Test fun theModelGetsTheWholeSentence() = runBlocking {
        val llm = FakeLlm("""{"title":"Hackathon"}""")
        buildDraft(request("I have a hackathon coming up next week, can you schedule that"), VoiceKind.TASK, with(llm))
        assertEquals("I have a hackathon coming up next week, can you schedule that", llm.asked.first())
    }

    @Test fun spokenDetailsAreNotMarkedAiWritten() = runBlocking {
        val llm = FakeLlm("""{"title":"Buy milk and eggs","details":"for breakfast","suggestion":"Get milk and eggs for the next meals."}""")
        val d = buildDraft(request("remind me to buy milk and eggs for breakfast"), VoiceKind.TASK, with(llm)).draft as VoiceDraft.Task
        assertEquals("for breakfast", d.description); assertFalse(d.descriptionAiWritten)
    }

    @Test fun invalidOutputIsRetriedOnceInTheSameSession() = runBlocking {
        val llm = FakeLlm("I'm sorry, I can't help.", """{"title":"Buy milk","suggestion":"Pick up milk."}""")
        val out = buildDraft(request("add a task to buy milk"), VoiceKind.TASK, with(llm))
        assertEquals(listOf("add a task to buy milk", RETRY_MESSAGE), llm.asked)
        assertEquals(1, llm.sessions)
        assertTrue(out.draft.usedModel); assertEquals(2, out.rawModelOutputs.size)
    }

    @Test fun twoInvalidAnswersFallBackAndSayWhy() = runBlocking {
        val llm = FakeLlm("nope", "still nope")
        val d = buildDraft(request("add a task to buy milk"), VoiceKind.TASK, with(llm)).draft as VoiceDraft.Task
        assertEquals("Buy milk", d.title); assertFalse(d.usedModel)
        assertTrue(d.source, d.source.contains("TRIED TWICE"))
    }

    @Test fun noteContentSuggestionIsMarked() = runBlocking {
        val llm = FakeLlm("""{"title":"Garden party ideas","details":"","suggestion":"Collect ideas for the garden party."}""")
        val d = buildDraft(request("note ideas for the garden party"), VoiceKind.NOTE, with(llm)).draft as VoiceDraft.Note
        assertEquals("Collect ideas for the garden party.", d.content); assertTrue(d.contentAiWritten)
    }

    @Test fun noteWithoutAModelGetsRuleContent() = runBlocking {
        val d = buildDraft(request("note ideas for the garden party"), VoiceKind.NOTE, none).draft as VoiceDraft.Note
        assertEquals("Ideas for the garden party", d.title)
        assertEquals("Notes about ideas for the garden party.", d.content); assertTrue(d.contentAiWritten)
    }

    @Test fun hackathonNote() = runBlocking {
        val d = buildDraft(request("Create a note about a hackathon"), VoiceKind.NOTE, EngineChoice(null, null)).draft as VoiceDraft.Note
        assertEquals("Hackathon", d.title)
        assertEquals("Notes about a hackathon.", d.content)
        assertEquals("QUICK PARSE", d.source)
    }

    @Test fun statementNoteKeepsTheWordsAsContent() = runBlocking {
        val d = buildDraft(request("Make a note that the wifi password is on the fridge"), VoiceKind.NOTE, none).draft as VoiceDraft.Note
        assertEquals("Wifi password", d.title)
        assertEquals("The wifi password is on the fridge.", d.content); assertFalse(d.contentAiWritten)
    }

    @Test fun messagesSayWhatWasSavedAndWhatWasGuessed() = runBlocking {
        val t = buildDraft(request("I have a hackathon coming up next week, create a task"), VoiceKind.TASK, EngineChoice(null, null)).draft as VoiceDraft.Task
        val m = taskMessage(t)
        assertTrue(m, m.startsWith("TASK ADDED: HACKATHON. DUE ") && m.contains("GUESSED FROM \"NEXT WEEK\""))
        val n = buildDraft(request("Create a note about a hackathon"), VoiceKind.NOTE, EngineChoice(null, null)).draft as VoiceDraft.Note
        assertEquals("NOTE SAVED: HACKATHON. CONTENT SUGGESTED, TAP EDIT TO CHANGE", noteMessage(n))
    }

    @Test fun datesFoldersAndTagsNeverComeFromTheModel() = runBlocking {
        val reply = """{"title":"Buy milk","deadline":"2030-01-01","recurrence":"DAILY","folder":"Secret","tags":["x"],"suggestion":"Buy milk by Friday."}"""
        val task = buildDraft(request("add a task to buy milk"), VoiceKind.TASK, with(FakeLlm(reply))).draft as VoiceDraft.Task
        assertNull(task.deadline); assertEquals(Recurrence.NONE, task.recurrence); assertNull(task.description)
        val note = buildDraft(request("note buy milk"), VoiceKind.NOTE, with(FakeLlm(reply))).draft as VoiceDraft.Note
        assertNull(note.folderName); assertTrue(note.tags.isEmpty())
    }

    @Test fun spokenFieldsReachTheDraft() = runBlocking {
        val d = buildDraft(request("note the wifi password is on the fridge in the home folder tagged house"), VoiceKind.NOTE, none).draft as VoiceDraft.Note
        assertEquals("Home", d.folderName); assertEquals(listOf("house"), d.tags)
    }

    @Test fun crashingModelFallsBackAndSaysWhy() = runBlocking {
        val boom = object : VoiceLlm {
            override val label = "Boom"
            override suspend fun <T> session(block: suspend (VoiceSession) -> T): T = throw IllegalStateException("out of memory")
        }
        val d = buildDraft(request("add a task to buy milk"), VoiceKind.TASK, with(boom)).draft as VoiceDraft.Task
        assertEquals("Buy milk", d.title); assertTrue(d.source, d.source.contains("OUT OF MEMORY"))
    }

    @Test fun unclearTypeMustBeAnsweredFirst() {
        try { runBlocking { buildDraft(request("buy milk"), VoiceKind.UNCLEAR, none) }; throw AssertionError("expected failure") }
        catch (e: IllegalArgumentException) { /* expected */ }
    }

    @Test fun theModelIsNotCalledWhenOnlyADateWasSaid() = runBlocking {
        val llm = FakeLlm("{}")
        buildDraft(request("add a task tomorrow at 5pm"), VoiceKind.TASK, with(llm))
        assertEquals(0, llm.sessions)
    }

    @Test fun slowModelIsCutOff() = runBlocking {
        val slow = object : VoiceLlm {
            override val label = "Slow"
            override suspend fun <T> session(block: suspend (VoiceSession) -> T): T { delay(60_000); error("unreachable") }
        }
        val out = kotlinx.coroutines.withTimeout(5_000) { buildDraft(request("add a task to buy milk"), VoiceKind.TASK, with(slow), timeoutMs = 50) }
        assertTrue(out.modelError!!, out.modelError!!.contains("took longer"))
    }
}
