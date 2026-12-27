package com.example.tascade.speech

import kotlinx.coroutines.flow.Flow

/** Why speech recognition did not produce text. */
enum class SpeechError {
    /** No recognition service on the device. */
    NOT_AVAILABLE,
    /** RECORD_AUDIO is not granted. */
    PERMISSION_DENIED,
    /** Speech was heard but nothing was recognised. */
    NO_MATCH,
    /** Nothing was said before the timeout. */
    SPEECH_TIMEOUT,
    NETWORK,
    /** The recognizer is busy with another request. */
    BUSY,
    /** Microphone or audio capture problem. */
    AUDIO,
    OTHER
}

/** What a [SpeechToText] reports while a session runs. */
sealed interface SpeechEvent {
    /** The microphone is open and listening. */
    data object Listening : SpeechEvent
    /** Best guess so far. Not final; may be replaced by later partials or the [Result]. */
    data class Partial(val text: String) : SpeechEvent
    /** Final text for the session. Ends the session. */
    data class Result(val text: String) : SpeechEvent
    /** Ends the session without text. */
    data class Error(val error: SpeechError) : SpeechEvent
}

/**
 * Generic one-shot speech recognition. Not tied to notes, so other features (for example voice to tasks) can reuse it.
 * Call [start], collect [events], call [stop] to end early and [release] when done. Use from the main thread.
 */
interface SpeechToText {
    val events: Flow<SpeechEvent>
    /** Begins a session. Failures (no service, no permission) arrive as [SpeechEvent.Error]. */
    fun start()
    /** Stops listening; a final [SpeechEvent.Result] or [SpeechEvent.Error] still follows. */
    fun stop()
    /** Frees the recognizer. The instance cannot be used afterwards. */
    fun release()
}

/** Appends dictated [spoken] text after [existing] text, separated by one space. Never replaces [existing]. */
fun appendDictation(existing: String, spoken: String): String {
    val add = spoken.trim()
    if (add.isEmpty()) return existing
    if (existing.isEmpty() || existing.last().isWhitespace()) return existing + add
    return "$existing $add"
}
