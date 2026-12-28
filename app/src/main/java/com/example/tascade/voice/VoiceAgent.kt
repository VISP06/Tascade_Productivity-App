package com.example.tascade.voice

import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout

/** A loaded model for one request. [ask] may be followed by one [retry] in the same conversation. */
interface VoiceSession {
    suspend fun ask(prompt: VoicePrompt): String
    /** Asks again after an invalid answer, with [RETRY_MESSAGE]. */
    suspend fun retry(): String
}

/** A language model. The model is loaded only inside [session] and released when it returns. */
interface VoiceLlm {
    /** Shown to the user, for example "Gemini Nano". */
    val label: String
    suspend fun <T> session(block: suspend (VoiceSession) -> T): T
}

/** Which model will draft, or why none can. */
data class EngineChoice(val llm: VoiceLlm?, val unavailableReason: String?)

/** How long the model may take, load and retry included, before the plain draft is used instead. */
const val MODEL_TIMEOUT_MS = 45_000L

/** The draft plus what happened, for the user, the log and tests. */
data class DraftOutcome(
    val draft: VoiceDraft,
    /** Raw model text of each attempt. */
    val rawModelOutputs: List<String> = emptyList(),
    val modelError: String? = null,
    val modelMillis: Long = 0
)

/**
 * Builds the draft for [request] as the chosen [kind] (the user's answer when the type was unclear).
 * Dates, repeat, folder and tags come from [request] only. The model, when there is one, only improves the title and
 * supplies a description or content; its output is validated, retried once if invalid, and anything doubtful is
 * dropped. The draft always says which engine produced it and why the model was not used, if it was not.
 */
suspend fun buildDraft(
    request: SpokenRequest,
    kind: VoiceKind,
    engine: EngineChoice,
    timeoutMs: Long = MODEL_TIMEOUT_MS
): DraftOutcome {
    require(kind != VoiceKind.UNCLEAR) { "ask the user which type first" }
    val llm = engine.llm
    var reply: ModelReply? = null
    val raws = mutableListOf<String>()
    var error: String? = null
    var millis = 0L
    if (llm != null && request.residual.isNotBlank()) {
        val started = System.nanoTime()
        try {
            withTimeout(timeoutMs) {
                llm.session { s ->
                    val first = s.ask(buildVoicePrompt(kind, request.transcript))
                    raws += first
                    reply = validateModelReply(first, request.transcript)
                    if (reply == null || (reply!!.title == null && reply!!.details == null && reply!!.suggestion == null)) {
                        val second = s.retry()
                        raws += second
                        validateModelReply(second, request.transcript)?.let { reply = it }
                    }
                }
            }
            if (reply == null) error = "${llm.label} did not answer in the expected format (tried twice)"
            else if (reply!!.title == null && reply!!.details == null && reply!!.suggestion == null) {
                error = "${llm.label}'s answer did not match what you said"
                reply = null
            }
        } catch (e: TimeoutCancellationException) {
            error = "${llm.label} took longer than ${timeoutMs / 1000} s"
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Throwable) {
            error = "${llm.label} failed: ${e.message ?: e.javaClass.simpleName}"
        }
        millis = (System.nanoTime() - started) / 1_000_000
    }

    val r = reply
    val title = r?.title ?: if (kind == VoiceKind.NOTE) noteTitle(request.residual) else fallbackTitle(request.residual)
    val text = r?.details ?: r?.suggestion
    val aiWritten = r?.details == null && r?.suggestion != null
    val source = when {
        r != null -> "DRAFTED BY ${llm!!.label.uppercase()} ON THIS PHONE"
        llm == null && engine.unavailableReason == null -> "QUICK PARSE"
        llm == null -> "NO MODEL: ${engine.unavailableReason!!.uppercase()}. TITLE TAKEN FROM YOUR WORDS"
        request.residual.isBlank() -> "NOTHING TO DRAFT BEYOND THE DATE"
        else -> "${(error ?: "model failed").uppercase()}. TITLE TAKEN FROM YOUR WORDS"
    }

    val draft = when (kind) {
        VoiceKind.TASK -> VoiceDraft.Task(
            transcript = request.transcript,
            title = title,
            description = text,
            descriptionAiWritten = aiWritten,
            deadline = request.deadline,
            deadlineSuggestedFrom = request.vagueDeadlinePhrase,
            recurrence = request.recurrence,
            usedModel = r != null,
            source = source
        )
        else -> {
            val (ruleContent, ruleSuggested) = noteContent(request.residual)
            VoiceDraft.Note(
                transcript = request.transcript,
                title = title,
                content = text ?: ruleContent,
                contentAiWritten = if (text != null) aiWritten else ruleSuggested,
                folderName = request.folderName,
                tags = request.tags,
                usedModel = r != null,
                source = source
            )
        }
    }
    return DraftOutcome(draft, raws, error, millis)
}
