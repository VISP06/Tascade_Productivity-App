package com.example.tascade.speech

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** A recogniser driven by the test. */
private class FakeRecognizer : SpeechToText {
    override val events = MutableSharedFlow<SpeechEvent>(extraBufferCapacity = 16)
    var starts = 0
    var stops = 0
    var released = false
    override fun start() { starts++ }
    override fun stop() { stops++ }
    override fun release() { released = true }
    fun send(e: SpeechEvent) { events.tryEmit(e) }
}

@OptIn(ExperimentalCoroutinesApi::class)
class ContinuousSpeechToTextTest {
    private val dispatcher = StandardTestDispatcher()
    private val scope = TestScope(dispatcher)
    private var clock = 0L
    private val inner = FakeRecognizer()
    private val speech = ContinuousSpeechToText(inner, scope, clock = { clock }, maxMillis = 60_000, maxChars = 100)
    private val seen = mutableListOf<SpeechEvent>()

    private fun startCollecting() {
        scope.launch(dispatcher) { speech.events.collect { seen += it } }
        scope.runCurrent()
    }
    private fun step() = scope.runCurrent()

    @Test fun keepsListeningThroughPausesAndJoinsTheText() {
        startCollecting()
        speech.start(); step()
        inner.send(SpeechEvent.Result("buy milk")); step()
        assertEquals(2, inner.starts)
        inner.send(SpeechEvent.Error(SpeechError.SPEECH_TIMEOUT)); step()
        assertEquals(3, inner.starts)
        inner.send(SpeechEvent.Partial("and eggs")); step()
        assertEquals(SpeechEvent.Partial("buy milk and eggs"), seen.last())
        speech.stop(); step()
        inner.send(SpeechEvent.Result("and eggs")); step()
        assertEquals(SpeechEvent.Result("buy milk and eggs"), seen.last())
        assertEquals(1, seen.count { it is SpeechEvent.Result })
    }

    @Test fun stopBetweenSessionsFinishesAtOnce() {
        startCollecting()
        speech.start(); step()
        inner.send(SpeechEvent.Error(SpeechError.NO_MATCH)); // pause: restart is queued
        speech.stop(); step()
        inner.send(SpeechEvent.Error(SpeechError.NO_MATCH)); step()
        assertEquals(SpeechEvent.Error(SpeechError.NO_MATCH), seen.last())
    }

    @Test fun stopWaitsForTheLastWordsThenGivesUp() {
        startCollecting()
        speech.start(); step()
        inner.send(SpeechEvent.Result("call mom")); step()
        speech.stop(); step()
        // The recogniser never answers after stop.
        scope.advanceTimeBy(STOP_GRACE_MS + 10); step()
        assertEquals(SpeechEvent.Result("call mom"), seen.last())
    }

    @Test fun stopsAtTheTimeLimit() {
        startCollecting()
        speech.start(); step()
        clock = 61_000
        inner.send(SpeechEvent.Result("one long ramble")); step()
        assertEquals(SpeechEvent.Result("one long ramble"), seen.last())
        assertEquals(1, inner.starts)
    }

    @Test fun stopsAtTheLengthLimit() {
        startCollecting()
        speech.start(); step()
        inner.send(SpeechEvent.Result("x".repeat(120))); step()
        val r = seen.last() as SpeechEvent.Result
        assertEquals(100, r.text.length)
    }

    @Test fun realErrorWithNothingHeardIsReported() {
        startCollecting()
        speech.start(); step()
        inner.send(SpeechEvent.Error(SpeechError.AUDIO)); step()
        assertEquals(SpeechEvent.Error(SpeechError.AUDIO), seen.last())
    }

    @Test fun realErrorKeepsWhatWasHeard() {
        startCollecting()
        speech.start(); step()
        inner.send(SpeechEvent.Result("water the plants")); step()
        inner.send(SpeechEvent.Error(SpeechError.NETWORK)); step()
        assertEquals(SpeechEvent.Result("water the plants"), seen.last())
    }

    @Test fun busyIsRetriedWithADelay() {
        startCollecting()
        speech.start(); step()
        inner.send(SpeechEvent.Error(SpeechError.BUSY)); step()
        assertEquals(1, inner.starts)
        scope.advanceTimeBy(300); step()
        assertEquals(2, inner.starts)
    }

    @Test fun cancelEndsWithoutResult() {
        startCollecting()
        speech.start(); step()
        inner.send(SpeechEvent.Result("secret")); step()
        speech.cancel(); step()
        inner.send(SpeechEvent.Result("more")); step()
        assertTrue(seen.none { it is SpeechEvent.Result })
        speech.release()
        assertTrue(inner.released)
    }

    @Test fun joinPiecesTrimsAndSkipsBlanks() = assertEquals("a b", joinPieces(listOf(" a ", "", "b")))
}
