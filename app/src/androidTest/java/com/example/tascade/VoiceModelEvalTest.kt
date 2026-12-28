package com.example.tascade

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.tascade.model.Recurrence
import com.example.tascade.voice.LiteRtLlm
import com.example.tascade.voice.VoiceDraft
import com.example.tascade.voice.VoiceKind
import com.example.tascade.voice.VoiceModelStore
import com.example.tascade.voice.buildDraft
import com.example.tascade.voice.readSpokenRequest
import com.example.tascade.voice.validateModelReply
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Runs varied spoken requests through the real pipeline with the downloaded model on the phone and writes a report
 * to files/voice_eval.txt. Skipped when the model is not installed. Not a pass/fail test: it measures.
 */
@RunWith(AndroidJUnit4::class)
class VoiceModelEvalTest {
    private data class Case(
        val text: String,
        val kind: VoiceKind,
        /** Words the title must contain (lowercase). */
        val title: List<String>,
        val deadline: String? = null,
        val recurrence: Recurrence = Recurrence.NONE,
        val folder: String? = null,
        val tags: List<String> = emptyList(),
        /** For unclear requests, which answer the user gives when asked. */
        val answer: VoiceKind? = null
    )

    private val cases = listOf(
        Case("Add a task to buy milk and eggs tomorrow at 5 pm", VoiceKind.TASK, listOf("milk", "eggs"), "2027-03-11 17:00"),
        Case("Remind me to call the dentist on Friday", VoiceKind.TASK, listOf("dentist"), "2027-03-12 09:00"),
        Case("Create a task to submit the tax return by March 31st", VoiceKind.TASK, listOf("tax", "return"), "2027-03-31 09:00"),
        Case("Remind me to take my medicine every day at 8 am", VoiceKind.TASK, listOf("medicine"), "2027-03-11 08:00", Recurrence.DAILY),
        Case("New task water the plants every Sunday", VoiceKind.TASK, listOf("water", "plants"), "2027-03-14 09:00", Recurrence.WEEKLY),
        Case("Add a task pay rent on the first of April", VoiceKind.TASK, listOf("pay", "rent"), "2027-04-01 09:00"),
        Case("Remind me to send the invoice in 2 hours", VoiceKind.TASK, listOf("invoice"), "2027-03-10 12:30"),
        Case("Task: finish the quarterly report", VoiceKind.TASK, listOf("quarterly", "report")),
        Case("Add a task to call mom", VoiceKind.TASK, listOf("call", "mom")),
        Case("Remind me to buy a birthday gift for Sarah next Monday at noon", VoiceKind.TASK, listOf("birthday", "gift", "sarah"), "2027-03-15 12:00"),
        Case("Add a reminder to renew my passport on June 12th", VoiceKind.TASK, listOf("renew", "passport"), "2027-06-12 09:00"),
        Case("Create a task to clean the garage this weekend", VoiceKind.TASK, listOf("clean", "garage")),
        Case("Remind me to stretch every hour", VoiceKind.TASK, listOf("stretch")),
        Case("Add a task to book flights to Berlin in 3 days", VoiceKind.TASK, listOf("book", "flights", "berlin"), "2027-03-13 10:30"),
        Case("Add a task to review the pull request tonight", VoiceKind.TASK, listOf("review", "pull", "request"), "2027-03-10 20:00"),
        Case("Add a task to schedule a meeting with the design team", VoiceKind.TASK, listOf("meeting", "design")),
        Case("Make a note that the wifi password is on the fridge", VoiceKind.NOTE, listOf("wifi", "password", "fridge")),
        Case("Create a note about the garden party ideas in the personal folder", VoiceKind.NOTE, listOf("garden", "party"), folder = "Personal"),
        Case("Note: gift ideas for mom tagged family and birthday", VoiceKind.NOTE, listOf("gift", "ideas", "mom"), tags = listOf("family", "birthday")),
        Case("Write down that the meeting moved to room 4", VoiceKind.NOTE, listOf("meeting", "room")),
        Case("Take a note about the new pasta recipe in the recipes folder tagged dinner", VoiceKind.NOTE, listOf("pasta", "recipe"), folder = "Recipes", tags = listOf("dinner")),
        Case("Jot down book recommendations from Alex", VoiceKind.NOTE, listOf("book", "recommendations", "alex")),
        Case("Create a note for my trip packing list tagged travel", VoiceKind.NOTE, listOf("trip", "packing", "list"), tags = listOf("travel")),
        Case("New note called project ideas", VoiceKind.NOTE, listOf("project", "ideas")),
        Case("Note to self the car service is due next month", VoiceKind.NOTE, listOf("car", "service")),
        Case("Add a note about the quarterly budget meeting in the work folder tagged finance, urgent", VoiceKind.NOTE, listOf("quarterly", "budget", "meeting"), folder = "Work", tags = listOf("finance", "urgent")),
        Case("Make a note that the landlord's number is on the contract", VoiceKind.NOTE, listOf("landlord", "number", "contract")),
        Case("Write a note: ideas for the birthday party", VoiceKind.NOTE, listOf("ideas", "birthday", "party")),
        Case("Buy milk and eggs", VoiceKind.UNCLEAR, listOf("milk", "eggs"), answer = VoiceKind.TASK),
        Case("Call the plumber tomorrow at 3 pm", VoiceKind.UNCLEAR, listOf("plumber"), "2027-03-11 15:00", answer = VoiceKind.TASK),
        Case("The wifi password is on the fridge", VoiceKind.UNCLEAR, listOf("wifi", "password", "fridge"), answer = VoiceKind.NOTE),
        Case("Pick up the dry cleaning on Thursday", VoiceKind.UNCLEAR, listOf("dry", "cleaning"), "2027-03-11 09:00", answer = VoiceKind.TASK),
        Case("Ideas for the team offsite", VoiceKind.UNCLEAR, listOf("ideas", "team", "offsite"), answer = VoiceKind.NOTE),
        Case("Plan the holiday trip", VoiceKind.UNCLEAR, listOf("plan", "holiday", "trip"), answer = VoiceKind.TASK),
        Case("Remind me to call John at 5:30 pm", VoiceKind.TASK, listOf("call", "john"), "2027-03-10 17:30"),
        Case("Create a task to email the team about the release on 15th of May", VoiceKind.TASK, listOf("email", "team", "release"), "2027-05-15 09:00"),
        Case("Add task read chapter five", VoiceKind.TASK, listOf("read", "chapter")),
        Case("Add a task to pick up the kids at 3 pm", VoiceKind.TASK, listOf("pick", "kids"), "2027-03-10 15:00"),
        Case("Make a note about tomorrow's meeting agenda", VoiceKind.NOTE, listOf("meeting", "agenda"))
    )

    private val zone = TimeZone.getDefault()
    private fun fmt(ms: Long?) = ms?.let { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).apply { timeZone = zone }.format(it) }

    @Test
    fun measure() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val store = VoiceModelStore(context)
        assumeTrue("model not installed", store.isDownloaded())
        val llm = LiteRtLlm(context, store.file)
        val now = Calendar.getInstance(zone).apply { clear(); set(2027, 2, 10, 10, 30, 0) }.timeInMillis
        val out = StringBuilder()
        val errors = linkedMapOf<String, Int>()
        fun err(name: String, list: MutableList<String>) { errors[name] = (errors[name] ?: 0) + 1; list += name }
        var modelMsTotal = 0L
        var jsonOk = 0; var titleOk = 0; var suggestionOk = 0; var detailsSeen = 0; var fell = 0

        for ((i, c) in cases.withIndex()) {
            val bad = mutableListOf<String>()
            val request = readSpokenRequest(c.text, now, zone)
            val kind = c.answer ?: c.kind
            if (request.kind != c.kind) err("type", bad)
            val outcome = runBlocking { buildDraft(request, kind, llm) }
            modelMsTotal += outcome.modelMillis
            val raw = outcome.rawModelOutput
            val reply = raw?.let { validateModelReply(it, c.text) }
            if (reply != null) jsonOk++
            if (reply?.title != null) titleOk++
            if (reply?.suggestion != null) suggestionOk++
            if (reply?.details != null) detailsSeen++
            if (!outcome.draft.usedModel) fell++

            val d = outcome.draft
            val title = when (d) { is VoiceDraft.Task -> d.title; is VoiceDraft.Note -> d.title }
            val lower = title.lowercase()
            if (c.title.any { it !in lower }) err("title", bad)
            if (Regex("\\b(task|note|remind|tomorrow|tonight|friday|folder|tagged)\\b").containsMatchIn(lower)) err("title-has-command-or-date-words", bad)
            when (d) {
                is VoiceDraft.Task -> {
                    if (fmt(d.deadline) != c.deadline) err("deadline", bad)
                    if (d.recurrence != c.recurrence) err("repeat", bad)
                }
                is VoiceDraft.Note -> {
                    if (d.folderName != c.folder) err("folder", bad)
                    if (d.tags != c.tags) err("tags", bad)
                }
            }
            val text = when (d) { is VoiceDraft.Task -> d.description; is VoiceDraft.Note -> d.content }
            if (text.isNullOrBlank()) err("no-description-or-content", bad)
            out.appendLine("#${i + 1} [${c.kind}->$kind] ${c.text}")
            out.appendLine("   model ${outcome.modelMillis} ms, error=${outcome.modelError}")
            out.appendLine("   raw: ${raw?.replace("\n", " ")}")
            out.appendLine("   draft: ${d.toString().take(400)}")
            out.appendLine("   wrong: ${bad.ifEmpty { listOf("-") }}")
        }
        out.appendLine()
        out.appendLine("CASES ${cases.size}")
        out.appendLine("model gave valid JSON: $jsonOk, usable title: $titleOk, usable suggestion: $suggestionOk, usable details: $detailsSeen, fell back: $fell")
        out.appendLine("avg model time: ${modelMsTotal / cases.size} ms")
        out.appendLine("wrong fields in final drafts: $errors")
        File(context.filesDir, "voice_eval.txt").writeText(out.toString())
    }
}
