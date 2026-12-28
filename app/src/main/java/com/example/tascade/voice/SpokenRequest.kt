package com.example.tascade.voice

import com.example.tascade.model.Recurrence
import java.util.TimeZone

/** Everything that can be read from the speech with plain code, no model. */
data class SpokenRequest(
    val transcript: String,
    val kind: VoiceKind,
    val deadline: Long?,
    /** The words behind a suggested deadline ("next week"), or null when the deadline was said exactly. */
    val vagueDeadlinePhrase: String?,
    val recurrence: Recurrence,
    val folderName: String?,
    val tags: List<String>,
    /** The spoken text with command words, filler, date, repeat, folder and tags removed. This is what the title is about. */
    val residual: String
)

private const val ART = "(?:a |an |the |my |one |some )?"
private const val THAT = "(?:that|this|it|one|them)"

/** Command phrases for tasks. Matched anywhere in the sentence and removed. */
private val TASK_COMMANDS = listOf(
    // "can you schedule that", "could you add this as a task", "would you please set a reminder for it"
    "(?:(?:can|could|would|will) you |please |just |also )*(?:schedule|add|create|make|set(?: up)?|put|save|log|note down|book)(?: me)?(?: $THAT)?(?: (?:as|in|into|on|to|for) $ART(?:new )?(?:task|to-?do|todo|reminder|calendar|list|to do list|task list))?(?: for me)?(?: please)?(?= *(?:,|\\.|!|\\?|$| and\\b| then\\b))",
    // "create a task", "add a new to-do for it", "set a reminder"
    "(?:(?:can|could|would|will) you |please |just |also )*(?:add|create|make|set(?: up)?|schedule|start|put in)(?: me)? $ART(?:new |quick )?(?:task|to-?do|todo|to do|reminder)(?: item)?(?: (?:for|about) $THAT)?(?: (?:called|named|titled|saying|that says))?(?: to| for| about| that)?",
    "\\bremind me(?: to| about| of| that)?",
    "\\b(?:put|add) (?:it|this|that) (?:on|in|to) (?:my |the )?(?:list|to-?do list|tasks?)",
    "^(?:task|to-?do|todo|to do|reminder)\\b *:?"
).map { Regex(it, RegexOption.IGNORE_CASE) }

/** Command phrases for notes. Matched anywhere and removed. */
private val NOTE_COMMANDS = listOf(
    "(?:(?:can|could|would|will) you |please |just |also )*(?:add|create|make|take|write|jot|start|save|put)(?: me| down)? $ART(?:new |quick |short )?(?:note|memo)(?: (?:for|about|of|on) $THAT)?(?: (?:called|named|titled|saying|that says))?(?: to self)?(?: that| about| saying| says| for| on| of)?",
    "(?:(?:can|could|would|will) you |please )*(?:write|jot|note|put|take) (?:this |that |it )?down(?: (?:as|in) $ART(?:note|notes))?(?: that| for me)?",
    "\\bsave (?:this|that|it) (?:as|in) $ART(?:note|notes)",
    "^(?:note|memo)(?: to self)?\\b *:?(?: (?:that|about))?"
).map { Regex(it, RegexOption.IGNORE_CASE) }

/** Words that say "task" or "note" without being a full command. Used only to pick the type. */
private val TASK_CUE = Regex("\\b(?:task|to-?do|todo|remind|reminder|schedule|deadline|due)\\b", RegexOption.IGNORE_CASE)
private val NOTE_CUE = Regex("\\b(?:note|notes|memo|jot)\\b", RegexOption.IGNORE_CASE)

/** Filler removed anywhere. Kept short and literal so real content words are not lost. */
private val FILLER = listOf(
    "\\b(?:um+|uh+|erm|hmm+)\\b,?",
    "^(?:(?:so|okay|ok|hey|hi|right|well|alright),? )+",
    "\\b(?:can|could|would|will) you(?: please)?\\b(?= *(?:,|$))",
    "\\bplease\\b",
    "\\bfor me\\b",
    "\\b(?:thanks|thank you)\\b",
    "\\b(?:i think|i guess|you know|like i said|basically|actually)\\b,?",
    // "coming up", "that's coming up", "that i have"
    "\\b(?:that(?:'s| is) )?coming up\\b",
    "\\b(?:that|which) i (?:have|need to do|got)\\b",
    "\\bthat\\b(?= *(?:,|$))"
).map { Regex(it, RegexOption.IGNORE_CASE) }

/** Lead-ins such as "I have a", "I need to", "there's a" at the start of the remaining text. */
private val LEAD_IN = Regex(
    "^(?:and |also |so )?(?:i (?:have|'ve got|have got|got|need|want|would like|must|should|gotta|ought) (?:to )?|i'?m (?:going to|gonna|supposed to) |i(?: will|'ll) (?:need to )?|we (?:have|need|must|should) (?:to )?|there(?:'s| is) |don'?t forget (?:to |about )?|remember (?:to )?|it(?:'s| is) (?:time )?to )$ART",
    RegexOption.IGNORE_CASE
)

private const val FOLDER_WORD = "(?!(?:in|into|to|under|inside|the|my|a|an|and)\\b)[a-z0-9'&-]+"
private val FOLDER_A = Regex("\\b(?:(?:and )?(?:put|save|file|add|store) (?:it|this|that) )?(?:in|into|to|under|inside)\\s+(?:the\\s+|my\\s+)?($FOLDER_WORD(?:\\s+$FOLDER_WORD)?)\\s+folder\\b", RegexOption.IGNORE_CASE)
private val FOLDER_B = Regex("\\b(?:in |into |to )?(?:the |a )?folder\\s+(?:called\\s+|named\\s+)($FOLDER_WORD(?:\\s+$FOLDER_WORD)?)", RegexOption.IGNORE_CASE)

private val TAG_START = Regex("\\b(?:and )?(?:tagged|tags?|hashtags?|label(?:led|ed)?)\\b\\s*(?:(?:it|this|that|them|as|with|are|is|these)\\b\\s*)*", RegexOption.IGNORE_CASE)
private val TAG_STOP = Regex(
    "\\b(?:in|into|under|inside|on|at|by|due|before|after|tomorrow|today|tonight|every|daily|weekly|monthly|folder|then|remind|and (?:put|save|file|add|remind|set))\\b|[.;!?]",
    RegexOption.IGNORE_CASE
)
private const val MAX_TAGS = 5
private const val MAX_TAG_LENGTH = 24

private val EDGE_WORDS = "on|at|by|for|in|due|before|every|and|then|to|of|with|about|so|but|or|also|as|is|it|that"
private val DANGLING_START = Regex("^(?:$EDGE_WORDS)\\b", RegexOption.IGNORE_CASE)
private val DANGLING_END = Regex("\\b(?:$EDGE_WORDS|the|a|an|my|this|next|some)$", RegexOption.IGNORE_CASE)

private fun firstMatch(regexes: List<Regex>, text: String): MatchResult? =
    regexes.mapNotNull { it.find(text) }.minByOrNull { it.range.first }

private fun allMatches(regexes: List<Regex>, text: String): List<IntRange> =
    regexes.flatMap { r -> r.findAll(text).map { it.range }.filter { !it.isEmpty() } }

/**
 * Reads the type, date, repeat, folder and tags straight from the words, with no model.
 * Nothing is guessed: a field the user did not mention stays empty. Vague dates become a marked suggestion.
 */
fun readSpokenRequest(transcript: String, now: Long, zone: TimeZone = TimeZone.getDefault()): SpokenRequest {
    val text = transcript.trim().replace(Regex("\\s+"), " ")
    val removed = mutableListOf<IntRange>()

    // The type: the earliest full command wins; otherwise single cue words; otherwise ask.
    val taskCmd = firstMatch(TASK_COMMANDS, text)
    val noteCmd = firstMatch(NOTE_COMMANDS, text)
    val kind = when {
        taskCmd != null && (noteCmd == null || taskCmd.range.first <= noteCmd.range.first) -> VoiceKind.TASK
        noteCmd != null -> VoiceKind.NOTE
        else -> {
            val task = TASK_CUE.containsMatchIn(text)
            val note = NOTE_CUE.containsMatchIn(text)
            when {
                task && !note -> VoiceKind.TASK
                note && !task -> VoiceKind.NOTE
                else -> VoiceKind.UNCLEAR
            }
        }
    }
    // Remove the commands of the chosen type only, so "create a task to write a note" keeps "write a note".
    removed += when (kind) {
        VoiceKind.TASK -> allMatches(TASK_COMMANDS, text)
        VoiceKind.NOTE -> allMatches(NOTE_COMMANDS, text)
        VoiceKind.UNCLEAR -> emptyList()
    }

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

    removed += allMatches(FILLER, text)

    return SpokenRequest(
        transcript = text,
        kind = kind,
        deadline = whenInfo.deadline,
        vagueDeadlinePhrase = whenInfo.vaguePhrase,
        recurrence = whenInfo.recurrence,
        folderName = folder,
        tags = tags,
        residual = residualText(text, removed)
    )
}

/** [text] without the [removed] ranges and lead-in phrases, tidied. */
internal fun residualText(text: String, removed: List<IntRange>): String {
    val sb = StringBuilder()
    var i = 0
    for (r in removed.sortedBy { it.first }) {
        if (r.first > i) sb.append(text, i, r.first)
        sb.append(", ")
        i = maxOf(i, r.last + 1)
    }
    if (i < text.length) sb.append(text, i, text.length)
    // Keep the longest meaningful clause: what is left between removed parts and commas.
    val clauses = sb.toString().split(Regex("[,.;!?]")).map { tidy(it) }.filter { it.isNotEmpty() }
    if (clauses.isEmpty()) return ""
    return clauses.joinToString(" ").let(::tidy)
}

private fun tidy(raw: String): String {
    var s = raw.replace(Regex("\\s+"), " ").trim(' ', ',', '.', ';', ':', '-', '!', '?', '"')
    var changed = true
    while (changed && s.isNotEmpty()) {
        val next = s.replace(LEAD_IN, "").replace(DANGLING_START, "").replace(DANGLING_END, "")
            .replace(Regex("\\s+"), " ").trim(' ', ',', '.', ';', ':', '-', '!', '?', '"')
        changed = next != s
        s = next
    }
    return s
}

private const val MAX_TITLE = 60
private val LEADING_ARTICLE = Regex("^(?:a|an|the|some)\\s+", RegexOption.IGNORE_CASE)
/** "the wifi password is on the fridge": the subject ends at the first verb. */
private val STATEMENT_VERB = Regex("\\s(?:is|are|was|were|has|have|had|will|won't|can|can't|needs?|goes|starts?|ends?|moved|costs?|opens?|closes?)\\s", RegexOption.IGNORE_CASE)

/** A plain title from the spoken text: leading article dropped, first letter capitalised, cut at a word boundary. */
fun fallbackTitle(residual: String): String {
    val t = residual.trim().replace(LEADING_ARTICLE, "")
    if (t.isEmpty()) return ""
    val cut = if (t.length <= MAX_TITLE) t else t.substring(0, MAX_TITLE).substringBeforeLast(' ', t.substring(0, MAX_TITLE))
    return cut.replaceFirstChar { it.uppercaseChar() }
}

/**
 * A note title from the spoken text. A statement ("the wifi password is on the fridge") is titled by its subject
 * ("Wifi password"); anything else by the words themselves ("a hackathon" -> "Hackathon").
 */
fun noteTitle(residual: String): String {
    val t = residual.trim()
    val verb = STATEMENT_VERB.find(" $t ")
    val subject = verb?.let { " $t ".substring(0, it.range.first).trim() }
    return if (subject != null && subject.split(' ').size in 1..5) fallbackTitle(subject) else fallbackTitle(t)
}

/**
 * Short note content from the spoken text, used when no model writes one. A statement is kept as said
 * ("The wifi password is on the fridge."). A bare topic becomes "Notes about a hackathon." — marked as suggested.
 * Returns the text and whether it was suggested rather than said.
 */
fun noteContent(residual: String): Pair<String, Boolean> {
    val t = residual.trim()
    if (t.isEmpty()) return "" to false
    val sentence = t.replaceFirstChar { it.uppercaseChar() }.let { if (it.last() in ".!?") it else "$it." }
    return if (STATEMENT_VERB.containsMatchIn(" $t ")) sentence to false
    else "Notes about ${t.replaceFirstChar { it.lowercaseChar() }}".let { if (it.last() in ".!?") it else "$it." } to true
}
