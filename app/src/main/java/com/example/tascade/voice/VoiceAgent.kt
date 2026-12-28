package com.example.tascade.voice

import java.util.TimeZone
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout

/** A language model that completes one prompt. Implementations load the model for the call and release it afterwards. */
interface VoiceLlm {
    suspend fun complete(prompt: String): String
}

/** How long the model may take, load included, before the plain fallback draft is used instead. */
const val MODEL_TIMEOUT_MS = 60_000L

/** The draft plus what happened, for the debug log and tests. */
data class DraftOutcome(
    val draft: VoiceDraft,
    /** Raw model text, or null when no model was used or it failed. */
    val rawModelOutput: String? = null,
    val modelError: String? = null,
    val modelMillis: Long = 0
)

/**
 * Builds the draft for [request] as the chosen [kind] (the user's answer when the type was unclear).
 * Dates, repeat, folder and tags come from [request] only. The [llm], when given, only improves the title and
 * supplies a description or content suggestion; its output is validated and anything doubtful is dropped.
 */
suspend fun buildDraft(request: SpokenRequest, kind: VoiceKind, llm: VoiceLlm?, timeoutMs: Long = MODEL_TIMEOUT_MS): DraftOutcome {
    require(kind != VoiceKind.UNCLEAR) { "ask the user which type first" }
    var reply: ModelReply? = null
    var raw: String? = null
    var error: String? = null
    var millis = 0L
    if (llm != null && request.residual.isNotBlank()) {
        val started = System.nanoTime()
        try {
            raw = withTimeout(timeoutMs) { llm.complete(buildVoicePrompt(kind, request.residual)) }
            reply = validateModelReply(raw, request.transcript)
            if (reply == null) error = "model output was not valid JSON"
        } catch (e: TimeoutCancellationException) {
            error = "model timed out"
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Throwable) {
            error = e.message ?: e.javaClass.simpleName
        }
        millis = (System.nanoTime() - started) / 1_000_000
    }

    val title = reply?.title ?: fallbackTitle(request.residual)
    val spokenDetails = reply?.details
    val suggestion = reply?.suggestion
    val text = spokenDetails ?: suggestion
    val aiWritten = spokenDetails == null && suggestion != null
    val usedModel = reply != null

    val draft = when (kind) {
        VoiceKind.TASK -> VoiceDraft.Task(
            transcript = request.transcript,
            title = title,
            description = text,
            descriptionAiWritten = aiWritten,
            deadline = request.deadline,
            recurrence = request.recurrence,
            usedModel = usedModel
        )
        else -> VoiceDraft.Note(
            transcript = request.transcript,
            title = title,
            content = text.orEmpty(),
            contentAiWritten = aiWritten,
            folderName = request.folderName,
            tags = request.tags,
            usedModel = usedModel
        )
    }
    return DraftOutcome(draft, raw, error, millis)
}
