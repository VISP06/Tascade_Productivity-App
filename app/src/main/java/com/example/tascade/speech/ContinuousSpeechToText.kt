package com.example.tascade.speech

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch

/** Longest single voice request. After this the text heard so far is used. */
const val MAX_LISTEN_MS = 120_000L
/** Longest text kept from one request. */
const val MAX_TRANSCRIPT_CHARS = 1_000
private const val BUSY_RETRY_MS = 250L
private const val MAX_BUSY_RETRIES = 4
/** How long to wait for the recogniser's last words after Stop. */
const val STOP_GRACE_MS = 2_000L

/**
 * Keeps listening through pauses until [stop] is called. Android's recogniser ends a session at the first pause, so
 * this restarts it each time and joins the pieces. [SpeechEvent.Partial] carries the whole text so far (joined pieces
 * plus the live partial), for a live transcript. One [SpeechEvent.Result] with the joined text ends the session.
 * Use from the main thread. [clock] is injectable for tests.
 */
class ContinuousSpeechToText(
    private val inner: SpeechToText,
    private val scope: CoroutineScope,
    private val clock: () -> Long = System::currentTimeMillis,
    private val maxMillis: Long = MAX_LISTEN_MS,
    private val maxChars: Int = MAX_TRANSCRIPT_CHARS
) : SpeechToText {
    private val _events = MutableSharedFlow<SpeechEvent>(extraBufferCapacity = 64)
    override val events: Flow<SpeechEvent> = _events

    private var collector: Job? = null
    private var restartJob: Job? = null
    private var running = false
    private var stopping = false
    /** True while [inner] has a session that will still report a Result or Error. */
    private var innerActive = false
    private var startedAt = 0L
    private var busyRetries = 0
    private val pieces = mutableListOf<String>()

    /** The joined text so far. */
    val transcript: String get() = joinPieces(pieces)

    private fun ensureCollector() {
        if (collector != null) return
        collector = scope.launch { inner.events.collect(::onInner) }
    }

    override fun start() {
        if (running) return
        ensureCollector()
        pieces.clear()
        running = true
        stopping = false
        busyRetries = 0
        startedAt = clock()
        _events.tryEmit(SpeechEvent.Listening)
        startInner()
    }

    private fun startInner() {
        innerActive = true
        inner.start()
    }

    override fun stop() {
        if (!running) return
        stopping = true
        restartJob?.cancel()
        if (innerActive) {
            inner.stop()
            // Some recognisers send nothing after stopListening. Do not leave the user waiting.
            restartJob = scope.launch {
                delay(STOP_GRACE_MS)
                if (running && stopping) { innerActive = false; inner.stop(); finish(null) }
            }
        } else finish(null)
    }

    /** Ends the session without a result, for example when the screen closes. */
    fun cancel() {
        running = false
        stopping = false
        restartJob?.cancel()
        if (innerActive) inner.stop()
        innerActive = false
    }

    override fun release() {
        cancel()
        collector?.cancel()
        collector = null
        inner.release()
    }

    private fun limitReached() =
        clock() - startedAt >= maxMillis || transcript.length >= maxChars

    private fun onInner(event: SpeechEvent) {
        if (!running) return
        when (event) {
            SpeechEvent.Listening -> Unit
            is SpeechEvent.Partial -> _events.tryEmit(SpeechEvent.Partial(joinPieces(pieces + event.text).take(maxChars)))
            is SpeechEvent.Result -> {
                innerActive = false
                busyRetries = 0
                if (event.text.isNotBlank()) pieces += event.text.trim()
                if (stopping || limitReached()) finish(null) else {
                    _events.tryEmit(SpeechEvent.Partial(transcript))
                    restart()
                }
            }
            is SpeechEvent.Error -> {
                innerActive = false
                val pause = event.error == SpeechError.NO_MATCH || event.error == SpeechError.SPEECH_TIMEOUT
                when {
                    stopping || limitReached() -> finish(event.error)
                    pause -> restart()
                    event.error == SpeechError.BUSY && busyRetries < MAX_BUSY_RETRIES -> { busyRetries++; restart(BUSY_RETRY_MS) }
                    else -> finish(event.error)
                }
            }
        }
    }

    private fun restart(afterMs: Long = 0) {
        restartJob = scope.launch {
            if (afterMs > 0) delay(afterMs)
            if (running && !stopping) startInner()
        }
    }

    /** Emits the joined text, or [error] when nothing was heard. */
    private fun finish(error: SpeechError?) {
        running = false
        stopping = false
        val text = transcript.take(maxChars)
        _events.tryEmit(
            when {
                text.isNotBlank() -> SpeechEvent.Result(text)
                else -> SpeechEvent.Error(error ?: SpeechError.NO_MATCH)
            }
        )
    }
}

/** Joins recogniser pieces with single spaces. */
internal fun joinPieces(pieces: List<String>): String =
    pieces.map { it.trim() }.filter { it.isNotEmpty() }.joinToString(" ")
