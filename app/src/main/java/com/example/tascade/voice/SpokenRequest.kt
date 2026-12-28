package com.example.tascade.voice

import com.example.tascade.model.Recurrence
import java.util.TimeZone

/** Everything that can be read from the speech with plain code, no model. */
data class SpokenRequest(
    val transcript: String,
    val kind: VoiceKind,
    val deadline: Long?,
    val recurrence: Recurrence,
    val folderName: String?,
    val tags: List<String>,
    /** The spoken text with the command words, date, repeat, folder and tags removed. This is what the title is about. */
    val residual: String
)

private val TASK_PREFIX = Regex(
    "^(?:(?:hey|ok|okay) )?(?:please )?(?:(?:can|could|would) you )?(?:please )?" +
        "(?:(?:add|create|make|new|set up|set)(?: me)?(?: an?| the| my)?(?: new)? (?:task|to-?do|to do|reminder)(?: item)?" +
        "(?: (?:called|named|titled))?(?: to| that| about| for| saying)?|remind me(?: to| about| that| of)?|(?:task|to-?do|to do):?)\\b[,:]?\\s*",
    RegexOption.IGNORE_CASE
)
private val NOTE_PREFIX = Regex(
    "^(?:(?:hey|ok|okay) )?(?:please )?(?:(?:can|could|would) you )?(?:please )?" +
        "(?:(?:add|create|make|take|write|jot|start|new)(?: me)?(?: an?| the| my)?(?: new)? (?:quick )?(?:note|memo)(?: (?:called|named|titled))?(?: to self)?" +
        "(?: that| about| saying| says| for)?|(?:write|jot|note) (?:this )?down(?: that)?|note(?: to self)?(?: that| about)?:?)\\b[,:]?\\s*",
    RegexOption.IGNORE_CASE
)
private val TASK_CUE = Regex("\\b(?:task|to-?do|remind me|reminder)\\b", RegexOption.IGNORE_CASE)
private val NOTE_CUE = Regex("\\b(?:note|memo|jot down|write down)\\b", RegexOption.IGNORE_CASE)

private const val FOLDER_WORD = "(?!(?:in|into|to|under|inside|the|my|a|an|and)\\b)[a-z0-9'&-]+"
private val FOLDER_A = Regex("\\b(?:in|into|to|under|inside)\\s+(?:the\\s+|my\\s+)?($FOLDER_WORD(?:\\s+$FOLDER_WORD)?)\\s+folder\\b", RegexOption.IGNORE_CASE)
private val FOLDER_B = Regex("\\bfolder\\s+(?:called\\s+|named\\s+)($FOLDER_WORD(?:\\s+$FOLDER_WORD)?)", RegexOption.IGNORE_CASE)

private val TAG_START = Regex("\\b(?:tagged|tags?|hashtags?)\\b\\s*(?:(?:it|this|them|as|with|are|is|these)\\b\\s*)*", RegexOption.IGNORE_CASE)
private val TAG_STOP = Regex(
    "\\b(?:in|into|under|inside|on|at|by|due|before|after|tomorrow|today|tonight|every|daily|weekly|monthly|folder|then|remind|and (?:put|save|file|add|remind|set))\\b|[.;!?]",
    RegexOption.IGNORE_CASE
)
private const val MAX_TAGS = 5
private const val MAX_TAG_LENGTH = 24

private val DANGLING = Regex("^(?:on|at|by|for|in|due|before|every|and|then|to)\\b|\\b(?:on|at|by|for|in|due|before|every|and|then|this|next|to|the)$", RegexOption.IGNORE_CASE)

/**
 * Reads the type, date, repeat, folder and tags straight from the words, with no model.
 * Nothing is guessed: a field the user did not mention stays empty.
 */
fun readSpokenRequest(transcript: String, now: Long, zone: TimeZone = TimeZone.getDefault()): SpokenRequest {
    val text = transcript.trim()
    val removed = mutableListOf<IntRange>()

    // Command words at the start decide the type when present.
    var kindFromPrefix: VoiceKind? = null
    TASK_PREFIX.find(text)?.let { kindFromPrefix = VoiceKind.TASK; removed += it.range }
        ?: NOTE_PREFIX.find(text)?.let { kindFromPrefix = VoiceKind.NOTE; removed += it.range }

    val whenInfo = parseSpokenWhen(text, now, zone)
    removed += whenInfo.spans

    var folder: String? = null
    (FOLDER_A.find(text) ?: FOLDER_B.find(text))?.let {
        folder = it.groupValues[1].trim().replaceFirstChar { c -> c.uppercaseChar() }
        removed += it.range
    }

    val tags = mutableListOf<String>()
    TAG_START.find(text)?.let { start ->
        val tailStart = start.range.last + 1
        val tail = text.substring(tailStart)
        val end = TAG_STOP.find(tail)?.range?.first ?: tail.length
        val list = tail.substring(0, end)
        list.split(Regex("\\s*(?:,|&|\\band\\b)\\s*", RegexOption.IGNORE_CASE))
            .map { it.replace(Regex("[^A-Za-z0-9 _-]"), "").trim() }
            .filter { it.isNotEmpty() && it.length <= MAX_TAG_LENGTH && it.split(' ').size <= 2 }
            .forEach { name -> if (tags.none { it.equals(name, true) } && tags.size < MAX_TAGS) tags += name }
        if (tags.isNotEmpty()) removed += start.range.first until (tailStart + end)
    }

    val kind = kindFromPrefix ?: run {
        val task = TASK_CUE.containsMatchIn(text)
        val note = NOTE_CUE.containsMatchIn(text)
        when {
            task && !note -> VoiceKind.TASK
            note && !task -> VoiceKind.NOTE
            else -> VoiceKind.UNCLEAR
        }
    }

    return SpokenRequest(
        transcript = text,
        kind = kind,
        deadline = whenInfo.deadline,
        recurrence = whenInfo.recurrence,
        folderName = folder,
        tags = tags,
        residual = residualText(text, removed)
    )
}

/** [text] without the [removed] ranges, tidied. */
internal fun residualText(text: String, removed: List<IntRange>): String {
    val sb = StringBuilder()
    var i = 0
    for (r in removed.sortedBy { it.first }) {
        if (r.first > i) sb.append(text, i, r.first)
        sb.append(' ')
        i = maxOf(i, r.last + 1)
    }
    if (i < text.length) sb.append(text, i, text.length)
    var s = sb.toString().replace(Regex("\\s+"), " ").trim(' ', ',', '.', ';', ':', '-', '!', '?')
    var changed = true
    while (changed && s.isNotEmpty()) {
        val next = s.replace(DANGLING, "").trim(' ', ',', '.', ';', ':', '-', '!', '?')
        changed = next != s
        s = next
    }
    return s
}

private const val MAX_TITLE = 80

/** A plain title from the spoken text: first letter capitalised, cut at a word boundary when long. */
fun fallbackTitle(residual: String): String {
    val t = residual.trim()
    if (t.isEmpty()) return ""
    val cut = if (t.length <= MAX_TITLE) t else t.substring(0, MAX_TITLE).substringBeforeLast(' ', t.substring(0, MAX_TITLE))
    return cut.replaceFirstChar { it.uppercaseChar() }
}
