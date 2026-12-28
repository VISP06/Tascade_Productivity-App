package com.example.tascade.voice

import com.example.tascade.model.Recurrence

/** What the user asked for. [UNCLEAR] means the app must ask. */
enum class VoiceKind { TASK, NOTE, UNCLEAR }

/** A task or note proposed from speech. Nothing is saved until the user confirms the draft. */
sealed interface VoiceDraft {
    val transcript: String
    /** True when a language model helped write the draft. False for the plain fallback. */
    val usedModel: Boolean
    /** Which engine produced the draft, or why no model was used. Shown in the dialog. */
    val source: String

    data class Task(
        override val transcript: String,
        val title: String,
        val description: String?,
        /** True when [description] is a suggestion written by the model, not words the user said. */
        val descriptionAiWritten: Boolean,
        val deadline: Long?,
        /** The vague words ("next week") the deadline was guessed from, or null when it was said exactly. */
        val deadlineSuggestedFrom: String?,
        val recurrence: Recurrence,
        override val usedModel: Boolean,
        override val source: String
    ) : VoiceDraft

    data class Note(
        override val transcript: String,
        val title: String,
        /** Required to save. Blank when nothing was said and no suggestion could be made. */
        val content: String,
        /** True when [content] is a suggestion written by the model, not words the user said. */
        val contentAiWritten: Boolean,
        /** A folder the user named. It may or may not exist yet. */
        val folderName: String?,
        val tags: List<String>,
        override val usedModel: Boolean,
        override val source: String
    ) : VoiceDraft
}
