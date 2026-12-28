package com.example.tascade.voice

import com.example.tascade.model.Recurrence

/** What the user asked for. [UNCLEAR] means the app must ask. */
enum class VoiceKind { TASK, NOTE, UNCLEAR }

/** A task or note proposed from speech. Nothing is saved until the user confirms the draft. */
sealed interface VoiceDraft {
    val transcript: String
    /** True when a language model helped write the draft. False for the plain fallback. */
    val usedModel: Boolean

    data class Task(
        override val transcript: String,
        val title: String,
        val description: String?,
        /** True when [description] is a suggestion written by the model, not words the user said. */
        val descriptionAiWritten: Boolean,
        val deadline: Long?,
        val recurrence: Recurrence,
        override val usedModel: Boolean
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
        override val usedModel: Boolean
    ) : VoiceDraft
}
