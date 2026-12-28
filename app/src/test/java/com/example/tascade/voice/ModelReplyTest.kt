package com.example.tascade.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelReplyTest {
    private val said = "buy milk and eggs for breakfast"

    @Test fun acceptsAGoodReply() {
        val r = validateModelReply("""{"title":"Buy milk and eggs","details":"for breakfast","suggestion":"Pick up milk and eggs for the next meals."}""", said)!!
        assertEquals("Buy milk and eggs", r.title)
        assertEquals("for breakfast", r.details)
        assertEquals("Pick up milk and eggs for the next meals.", r.suggestion)
    }

    @Test fun toleratesTextAroundTheJson() {
        val r = validateModelReply("Sure! ```json\n{\"title\":\"Buy milk\",\"details\":\"\",\"suggestion\":\"\"}\n```", said)!!
        assertEquals("Buy milk", r.title); assertNull(r.details); assertNull(r.suggestion)
    }

    @Test fun notJsonIsRejected() {
        assertNull(validateModelReply("I cannot help with that.", said))
        assertNull(validateModelReply("{\"title\": ", said))
        assertNull(validateModelReply("", said))
    }

    @Test fun titleUnrelatedToSpeechIsDropped() {
        val r = validateModelReply("""{"title":"Schedule quarterly review meeting","details":"","suggestion":""}""", said)!!
        assertNull(r.title)
    }

    @Test fun overlongOrMultilineTitleIsHandled() {
        assertNull(validateModelReply("""{"title":"${"buy milk ".repeat(20)}"}""", said)!!.title)
        assertEquals("Buy milk", validateModelReply("{\"title\":\"**Buy milk**\\n\"}", said)!!.title)
    }

    @Test fun wrongTypesAreDropped() {
        val r = validateModelReply("""{"title":5,"details":["a"],"suggestion":null}""", said)!!
        assertNull(r.title); assertNull(r.details); assertNull(r.suggestion)
    }

    @Test fun suggestionWithInventedDateIsDropped() {
        listOf(
            "Do it by Friday.", "Buy them before 5 pm.", "Pick up milk in March.", "Get milk tomorrow morning."
        ).forEach {
            assertNull(it, validateModelReply("""{"title":"Buy milk","suggestion":"$it"}""", said)!!.suggestion)
        }
    }

    @Test fun suggestionMayRepeatADateTheUserSaid() {
        val r = validateModelReply("""{"title":"Call Sam","suggestion":"Phone Sam on friday."}""", "call sam on friday")!!
        assertEquals("Phone Sam on friday.", r.suggestion)
    }

    @Test fun suggestionEqualToTitleIsDropped() {
        assertNull(validateModelReply("""{"title":"Buy milk","suggestion":"buy milk"}""", said)!!.suggestion)
    }

    @Test fun thinkBlocksAndNestedBracesAreHandled() {
        val r = validateModelReply("<think>maybe {x}</think>{\"title\":\"Buy milk\",\"details\":\"brand {A}\"}", "buy milk brand a")!!
        assertEquals("Buy milk", r.title)
    }

    @Test fun titleWithDateOrCommandWordsIsDropped() {
        assertNull(validateModelReply("""{"title":"Buy milk tomorrow"}""", "buy milk tomorrow")!!.title)
        assertNull(validateModelReply("""{"title":"Task: buy milk"}""", "task buy milk")!!.title)
    }

    @Test fun promptHasExamplesAndStrictFormat() {
        val p = buildVoicePrompt(VoiceKind.TASK, "buy milk")
        assertTrue(p.examples.size >= 3)
        assertTrue(p.instruction.contains("{\"title\":\"...\",\"details\":\"...\",\"suggestion\":\"...\"}"))
        p.examples.forEach { (said, answer) -> assertNotNull(said, validateModelReply(answer, said)?.title) }
        buildVoicePrompt(VoiceKind.NOTE, "x").examples.forEach { (said, answer) -> assertNotNull(said, validateModelReply(answer, said)?.title) }
    }

    @Test fun extraKeysLikeDatesAreIgnored() {
        val r = validateModelReply("""{"title":"Buy milk","deadline":"2030-01-01","folder":"Secret","tags":["x"]}""", said)!!
        assertEquals(ModelReply("Buy milk", null, null), r)
    }
}
