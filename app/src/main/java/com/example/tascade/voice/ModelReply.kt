package com.example.tascade.voice

import org.json.JSONObject

/** What the model is trusted with after validation: wording only. Dates, repeat, folder and tags never come from it. */
data class ModelReply(
    val title: String?,
    /** Extra details the user actually said. */
    val details: String?,
    /** A short suggestion the model wrote from the title. */
    val suggestion: String?
)

/** One request to a model: an instruction, worked examples (user text to model answer) and the user's words. */
data class VoicePrompt(val instruction: String, val examples: List<Pair<String, String>>, val request: String) {
    /** Everything in one string, for engines without chat turns. */
    fun asSingleText(): String = buildString {
        appendLine(instruction)
        appendLine()
        for ((said, answer) in examples) {
            appendLine("Request: $said")
            appendLine(answer)
            appendLine()
        }
        appendLine("Request: $request")
    }.trim()
}

/** Sent after an invalid answer. */
const val RETRY_MESSAGE = "That was not valid. Reply again with only the JSON object, on one line, starting with {"

private val TASK_EXAMPLES = listOf(
    "I have a hackathon coming up next week, can you schedule that and create a task" to
        """{"title":"Hackathon","details":"","suggestion":"Prepare for the hackathon."}""",
    "remind me to call the dentist on friday about my broken tooth" to
        """{"title":"Call the dentist","details":"About my broken tooth","suggestion":"Phone the dentist about the broken tooth."}""",
    "add a task to buy milk eggs and bread tomorrow at 5" to
        """{"title":"Buy milk, eggs and bread","details":"","suggestion":"Pick up milk, eggs and bread from the shop."}""",
    "um so I need to finish the quarterly report for my manager by the end of the month" to
        """{"title":"Finish the quarterly report","details":"For my manager","suggestion":"Complete and hand in the quarterly report."}"""
)

private val NOTE_EXAMPLES = listOf(
    "make a note that the wifi password is on the back of the router" to
        """{"title":"Wifi password","details":"The wifi password is on the back of the router.","suggestion":"Where to find the wifi password."}""",
    "take a note about gift ideas for mom in the family folder tagged birthday" to
        """{"title":"Gift ideas for mom","details":"","suggestion":"Ideas for a present for mom."}""",
    "can you jot down that the car service is booked and costs about two hundred" to
        """{"title":"Car service","details":"The car service is booked and costs about two hundred.","suggestion":"Details of the booked car service."}"""
)

/** The prompt for [kind]. [request] is what the person said. */
fun buildVoicePrompt(kind: VoiceKind, request: String): VoicePrompt {
    val note = kind == VoiceKind.NOTE
    val instruction = """
You turn what a person said into a ${if (note) "note" else "to-do task"}. Reply with one JSON object on one line and nothing else:
{"title":"...","details":"...","suggestion":"..."}
title: 1 to 6 words naming ${if (note) "what the note is about" else "the thing to do"}, using the person's words. No dates, times, "task", "note", "remind" or "schedule".
details: ${if (note) "the information the person wants to keep, as a sentence" else "other things the person said about it"}. "" if none. Never repeat the title. No dates.
suggestion: one short sentence describing the title. Never add dates, times, places, names or numbers that were not said.
""".trim()
    return VoicePrompt(instruction, if (note) NOTE_EXAMPLES else TASK_EXAMPLES, request.trim())
}

private const val MAX_TITLE_LENGTH = 80
private const val MAX_DETAILS_LENGTH = 400
private const val MAX_SUGGESTION_LENGTH = 160

private val STOP_WORDS = setOf(
    "the", "and", "for", "with", "that", "this", "from", "your", "you", "are", "was", "will", "have", "has", "into",
    "about", "some", "their", "them", "then", "than", "when", "what", "need", "needs", "make", "sure", "my", "our"
)
private val DATE_WORDS = Regex(
    "\\b(?:monday|tuesday|wednesday|thursday|friday|saturday|sunday|january|february|march|april|june|july|august|september|october|november|december|today|tomorrow|tonight|yesterday|week|weekend|month|morning|evening|afternoon|noon|midnight)\\b|\\d",
    RegexOption.IGNORE_CASE
)
private val COMMAND_WORDS = Regex("\\b(?:task|to-?do|todo|note|remind(?:er)?|schedule)\\b", RegexOption.IGNORE_CASE)

private fun words(text: String): List<String> =
    Regex("[a-z0-9']+").findAll(text.lowercase()).map { it.value }.toList()

/** True when most of the meaningful words in [candidate] occur (loosely, by 4-letter stem) in [spokenWords]. */
private fun mostlyFromSpeech(candidate: String, spokenWords: List<String>, minShare: Double): Boolean {
    val stems = spokenWords.map { it.take(4) }.toSet()
    val own = words(candidate).filter { it.length >= 3 && it !in STOP_WORDS }
    if (own.isEmpty()) return false
    val hits = own.count { it.take(4) in stems }
    return hits.toDouble() / own.size >= minShare
}

private fun cleanLine(text: String): String =
    text.replace(Regex("[\\r\\n]+"), " ")
        .replace(Regex("[*_`#>]+"), "")
        .replace(Regex("\\s+"), " ")
        .trim()
        .trim('"', '\'', ' ')

/** Removes reasoning blocks and code fences some models add, and returns the first {...} object, if any. */
internal fun extractJsonObject(raw: String): String? {
    val noThink = raw.replace(Regex("(?s)<think>.*?</think>"), " ").replace(Regex("(?s)<think>.*"), " ")
    val start = noThink.indexOf('{')
    if (start < 0) return null
    var depth = 0
    var inString = false
    var escaped = false
    for (i in start until noThink.length) {
        val c = noThink[i]
        if (inString) {
            when { escaped -> escaped = false; c == '\\' -> escaped = true; c == '"' -> inString = false }
            continue
        }
        when (c) {
            '"' -> inString = true
            '{' -> depth++
            '}' -> { depth--; if (depth == 0) return noThink.substring(start, i + 1) }
        }
    }
    return null
}

/**
 * Checks the model's raw output. Returns null when there is no JSON object at all, so the caller can retry.
 * Each field is then accepted or dropped on its own:
 * - title: 1..80 chars, one line, mostly made of words the user said, no date or command words.
 * - details: at most 400 chars, mostly made of words the user said, no date words the user did not say.
 * - suggestion: at most 160 chars, one line, and no date words or digits the user did not say.
 */
fun validateModelReply(raw: String, transcript: String): ModelReply? {
    val jsonText = extractJsonObject(raw) ?: return null
    val json = try { JSONObject(jsonText) } catch (e: Exception) { return null }
    fun field(name: String): String? = (json.opt(name) as? String)?.let(::cleanLine)?.takeIf { it.isNotEmpty() }

    val spoken = words(transcript)
    val spokenText = transcript.lowercase()
    fun inventsDates(s: String) = DATE_WORDS.findAll(s).any { it.value.lowercase() !in spokenText }

    val title = field("title")?.trimEnd('.')?.takeIf {
        it.length <= MAX_TITLE_LENGTH && mostlyFromSpeech(it, spoken, 0.6) &&
            !DATE_WORDS.containsMatchIn(it) && !COMMAND_WORDS.containsMatchIn(it)
    }
    val details = field("details")?.takeIf {
        it.length <= MAX_DETAILS_LENGTH && mostlyFromSpeech(it, spoken, 0.5) && !inventsDates(it) &&
            !it.trimEnd('.').equals(title, ignoreCase = true)
    }
    val suggestion = field("suggestion")?.takeIf { s ->
        s.length <= MAX_SUGGESTION_LENGTH && !inventsDates(s) && !s.trimEnd('.').equals(title, ignoreCase = true)
    }
    return ModelReply(title = title, details = details, suggestion = suggestion)
}
