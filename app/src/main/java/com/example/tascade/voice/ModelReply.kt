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

/** The prompt sent to either engine. [spoken] is the request with command words, dates, folder and tags already removed. */
fun buildVoicePrompt(kind: VoiceKind, spoken: String): String {
    val thing = if (kind == VoiceKind.NOTE) "note" else "to-do task"
    return """
You turn something a person said into a $thing.
Reply with ONE JSON object and nothing else. Keys:
"title": a short title (at most 6 words) using the person's own words.
"details": extra details the person said that are not in the title. Use "" if there are none.
"suggestion": one short sentence (at most 15 words) that explains the title. Do not add any date, time, place, name or number the person did not say.

Example
Person said: buy milk and eggs for breakfast
{"title":"Buy milk and eggs","details":"for breakfast","suggestion":"Pick up milk and eggs for the next meals."}

Example
Person said: call the dentist
{"title":"Call the dentist","details":"","suggestion":"Phone the dentist to arrange a visit."}

Person said: $spoken
""".trim()
}

private const val MAX_TITLE_LENGTH = 80
private const val MAX_DETAILS_LENGTH = 300
private const val MAX_SUGGESTION_LENGTH = 160

private val STOP_WORDS = setOf(
    "the", "and", "for", "with", "that", "this", "from", "your", "you", "are", "was", "will", "have", "has", "into",
    "about", "some", "their", "them", "then", "than", "when", "what", "need", "needs", "make", "sure"
)
private val DATE_WORDS = Regex(
    "\\b(?:monday|tuesday|wednesday|thursday|friday|saturday|sunday|january|february|march|april|june|july|august|september|october|november|december|today|tomorrow|tonight|yesterday|morning|evening|noon|midnight)\\b|\\d",
    RegexOption.IGNORE_CASE
)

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

/**
 * Checks the model's raw output. Returns null when it is not a JSON object at all.
 * Each field is accepted or dropped on its own:
 * - title: 1..80 chars, one line, and mostly made of words the user said.
 * - details: at most 300 chars and mostly made of words the user said.
 * - suggestion: at most 160 chars, one line, and no date words or digits the user did not say.
 */
fun validateModelReply(raw: String, transcript: String): ModelReply? {
    val start = raw.indexOf('{')
    val end = raw.lastIndexOf('}')
    if (start < 0 || end <= start) return null
    val json = try { JSONObject(raw.substring(start, end + 1)) } catch (e: Exception) { return null }
    fun field(name: String): String? = (json.opt(name) as? String)?.let(::cleanLine)?.takeIf { it.isNotEmpty() }

    val spoken = words(transcript)
    val title = field("title")?.trimEnd('.')?.takeIf { it.length <= MAX_TITLE_LENGTH && mostlyFromSpeech(it, spoken, 0.6) }
    val details = field("details")?.takeIf { it.length <= MAX_DETAILS_LENGTH && mostlyFromSpeech(it, spoken, 0.5) }
    val spokenText = transcript.lowercase()
    val suggestion = field("suggestion")?.takeIf { s ->
        s.length <= MAX_SUGGESTION_LENGTH &&
            DATE_WORDS.findAll(s).all { it.value.lowercase() in spokenText } &&
            !s.equals(title, ignoreCase = true)
    }
    return ModelReply(title = title, details = details?.takeIf { !it.equals(title, ignoreCase = true) }, suggestion = suggestion)
}
