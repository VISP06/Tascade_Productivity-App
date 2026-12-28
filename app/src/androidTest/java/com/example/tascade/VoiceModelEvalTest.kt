package com.example.tascade

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.tascade.model.Recurrence
import com.example.tascade.voice.EngineChoice
import com.example.tascade.voice.LiteRtLlm
import com.example.tascade.voice.LocalModel
import com.example.tascade.voice.VoiceDraft
import com.example.tascade.voice.VoiceKind
import com.example.tascade.voice.VoiceModelStore
import com.example.tascade.voice.buildDraft
import com.example.tascade.voice.pssMb
import com.example.tascade.voice.readSpokenRequest
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Scores the voice pipeline on varied spoken requests, field by field, on the phone: once with quick parsing only and
 * once with the downloaded model (if installed). Writes files/voice_eval.txt. Measures; does not fail on a low score.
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
        /** What an unclear request is saved as (the screen's type). */
        val screen: VoiceKind = VoiceKind.TASK
    )

    // "now" is Wednesday 10 March 2027, 10:30.
    private val cases = listOf(
        Case("I have a hackathon coming up next week, can you schedule that and create a task", VoiceKind.TASK, listOf("hackathon"), "2027-03-15 09:00"),
        Case("Add a task to buy milk and eggs tomorrow at 5 pm", VoiceKind.TASK, listOf("milk", "eggs"), "2027-03-11 17:00"),
        Case("Remind me to call the dentist on Friday", VoiceKind.TASK, listOf("dentist"), "2027-03-12 09:00"),
        Case("Create a task to submit the tax return by March 31st", VoiceKind.TASK, listOf("tax", "return"), "2027-03-31 09:00"),
        Case("Remind me to take my medicine every day at 8 am", VoiceKind.TASK, listOf("medicine"), "2027-03-11 08:00", Recurrence.DAILY),
        Case("New task water the plants every Sunday", VoiceKind.TASK, listOf("water", "plants"), "2027-03-14 09:00", Recurrence.WEEKLY),
        Case("Add a task pay rent on the first of April", VoiceKind.TASK, listOf("pay", "rent"), "2027-04-01 09:00"),
        Case("Remind me to send the invoice in 2 hours", VoiceKind.TASK, listOf("invoice"), "2027-03-10 12:30"),
        Case("Task: finish the quarterly report", VoiceKind.TASK, listOf("quarterly", "report")),
        Case("Um so I need to call the bank tomorrow morning, remind me", VoiceKind.TASK, listOf("call", "bank"), "2027-03-11 09:00"),
        Case("Remind me to buy a birthday gift for Sarah next Monday at noon", VoiceKind.TASK, listOf("birthday", "gift", "sarah"), "2027-03-15 12:00"),
        Case("Add a reminder to renew my passport on June 12th", VoiceKind.TASK, listOf("renew", "passport"), "2027-06-12 09:00"),
        Case("Create a task to clean the garage this weekend", VoiceKind.TASK, listOf("clean", "garage"), "2027-03-13 09:00"),
        Case("Could you add a task to book flights to Berlin in 3 days please", VoiceKind.TASK, listOf("book", "flights", "berlin"), "2027-03-13 10:30"),
        Case("Add a task to review the pull request tonight", VoiceKind.TASK, listOf("review", "pull", "request"), "2027-03-10 20:00"),
        Case("Schedule a meeting with the design team on Thursday at 3", VoiceKind.TASK, listOf("meeting", "design"), "2027-03-11 15:00"),
        Case("Buy a present for Sam on Friday, could you add that as a task", VoiceKind.TASK, listOf("present", "sam"), "2027-03-12 09:00"),
        Case("Don't forget to pick up the dry cleaning, add a task for the end of the week", VoiceKind.TASK, listOf("dry", "cleaning"), "2027-03-12 17:00"),
        Case("Remind me to pay the electricity bill every month", VoiceKind.TASK, listOf("electricity", "bill"), null, Recurrence.MONTHLY),
        Case("Remind me to call John at 5:30 pm", VoiceKind.TASK, listOf("call", "john"), "2027-03-10 17:30"),
        Case("Create a task to email the team about the release on 15th of May", VoiceKind.TASK, listOf("email", "team", "release"), "2027-05-15 09:00"),
        Case("Add a task to pick up the kids at 3 pm", VoiceKind.TASK, listOf("pick", "kids"), "2027-03-10 15:00"),
        Case("Create a note about a hackathon", VoiceKind.NOTE, listOf("hackathon")),
        Case("Make a note that the wifi password is on the fridge", VoiceKind.NOTE, listOf("wifi", "password")),
        Case("Create a note about the garden party ideas in the personal folder", VoiceKind.NOTE, listOf("garden", "party"), folder = "Personal"),
        Case("Note: gift ideas for mom tagged family and birthday", VoiceKind.NOTE, listOf("gift", "ideas", "mom"), tags = listOf("family", "birthday")),
        Case("Write down that the meeting moved to room 4", VoiceKind.NOTE, listOf("meeting")),
        Case("Take a note about the new pasta recipe in the recipes folder tagged dinner", VoiceKind.NOTE, listOf("pasta", "recipe"), folder = "Recipes", tags = listOf("dinner")),
        Case("Jot down book recommendations from Alex", VoiceKind.NOTE, listOf("book", "recommendations")),
        Case("Create a note for my trip packing list tagged travel", VoiceKind.NOTE, listOf("trip", "packing"), tags = listOf("travel")),
        Case("New note called project ideas", VoiceKind.NOTE, listOf("project", "ideas")),
        Case("Note to self the car service is due next month", VoiceKind.NOTE, listOf("car", "service")),
        Case("Add a note about the quarterly budget meeting in the work folder tagged finance, urgent", VoiceKind.NOTE, listOf("quarterly", "budget"), folder = "Work", tags = listOf("finance", "urgent")),
        Case("Make a note about tomorrow's meeting agenda", VoiceKind.NOTE, listOf("meeting", "agenda")),
        Case("Buy milk and eggs", VoiceKind.UNCLEAR, listOf("milk", "eggs")),
        Case("Call the plumber tomorrow at 3 pm", VoiceKind.UNCLEAR, listOf("plumber"), "2027-03-11 15:00"),
        Case("The wifi password is on the fridge", VoiceKind.UNCLEAR, listOf("wifi", "password"), screen = VoiceKind.NOTE),
        Case("Pick up the dry cleaning on Thursday", VoiceKind.UNCLEAR, listOf("dry", "cleaning"), "2027-03-11 09:00"),
        Case("Ideas for the team offsite", VoiceKind.UNCLEAR, listOf("team", "offsite"), screen = VoiceKind.NOTE),
        Case("I need to renew the car insurance", VoiceKind.UNCLEAR, listOf("renew", "car", "insurance"))
    )

    private val zone = TimeZone.getDefault()
    private fun fmt(ms: Long?) = ms?.let { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).apply { timeZone = zone }.format(it) }
    private val junk = Regex("\\b(task|note|remind|reminder|schedule|tomorrow|tonight|friday|monday|thursday|week|folder|tagged|please|can you|could you)\\b")

    private fun score(engine: EngineChoice, name: String, out: StringBuilder) {
        val now = Calendar.getInstance(zone).apply { clear(); set(2027, 2, 10, 10, 30, 0) }.timeInMillis
        val fields = listOf("type", "title", "deadline", "repeat", "folder", "tags", "text")
        val right = fields.associateWith { 0 }.toMutableMap()
        val total = fields.associateWith { 0 }.toMutableMap()
        fun check(f: String, ok: Boolean, bad: MutableList<String>) { total[f] = total[f]!! + 1; if (ok) right[f] = right[f]!! + 1 else bad += f }
        var ms = 0L; var maxMs = 0L; var usedModel = 0
        out.appendLine("######## $name")
        for ((i, c) in cases.withIndex()) {
            val bad = mutableListOf<String>()
            val started = System.nanoTime()
            val request = readSpokenRequest(c.text, now, zone)
            val kind = if (request.kind == VoiceKind.UNCLEAR) c.screen else request.kind
            val outcome = runBlocking { buildDraft(request, kind, engine) }
            val took = (System.nanoTime() - started) / 1_000_000
            ms += took; maxMs = maxOf(maxMs, took)
            if (outcome.draft.usedModel) usedModel++
            check("type", request.kind == c.kind, bad)
            val d = outcome.draft
            val title = when (d) { is VoiceDraft.Task -> d.title; is VoiceDraft.Note -> d.title }
            val lower = title.lowercase()
            check("title", c.title.all { it in lower } && !junk.containsMatchIn(lower) && title.split(' ').size <= 7, bad)
            when (d) {
                is VoiceDraft.Task -> {
                    check("deadline", fmt(d.deadline) == c.deadline, bad)
                    check("repeat", d.recurrence == c.recurrence, bad)
                }
                is VoiceDraft.Note -> {
                    check("folder", d.folderName == c.folder, bad)
                    check("tags", d.tags == c.tags, bad)
                    check("text", d.content.isNotBlank() && !junk.containsMatchIn(d.content.lowercase().replace(Regex("\\bweek\\b|\\bnext month\\b"), "")), bad)
                }
            }
            val text = when (d) { is VoiceDraft.Task -> d.description; is VoiceDraft.Note -> d.content }
            out.appendLine("#${i + 1} ${c.text}")
            out.appendLine("   -> [$kind] \"$title\" | text=\"${text.orEmpty().take(80)}\" | " +
                (if (d is VoiceDraft.Task) "due=${fmt(d.deadline)} repeat=${d.recurrence}" else "folder=${(d as VoiceDraft.Note).folderName} tags=${d.tags}") +
                " | $took ms | ${d.source}")
            if (outcome.rawModelOutputs.isNotEmpty()) out.appendLine("   raw: ${outcome.rawModelOutputs.joinToString(" || ") { it.replace("\n", " ").take(200) }}")
            if (bad.isNotEmpty()) out.appendLine("   WRONG: $bad")
        }
        out.appendLine()
        out.appendLine("SCORE $name (${cases.size} requests, model used for $usedModel)")
        fields.forEach { f -> if (total[f]!! > 0) out.appendLine("  %-9s %2d/%-2d correct (%d%%)".format(f, right[f], total[f], 100 * right[f]!! / total[f]!!)) }
        out.appendLine("  avg ${ms / cases.size} ms per request, max $maxMs ms, pss now ${pssMb()} MB")
        out.appendLine()
    }

    @Test
    fun measure() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val out = StringBuilder()
        score(EngineChoice(null, null), "QUICK PARSE (rules only)", out)
        val store = VoiceModelStore(context)
        if (store.isDownloaded()) {
            score(EngineChoice(LiteRtLlm(context, store.file), null), "QWEN3 0.6B (rules + model)", out)
            LocalModel.release("eval done")
        } else out.appendLine("model not installed: model run skipped")
        File(context.filesDir, "voice_eval.txt").writeText(out.toString())
    }
}
