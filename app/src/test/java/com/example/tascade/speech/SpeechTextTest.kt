package com.example.tascade.speech

import android.speech.SpeechRecognizer
import org.junit.Assert.assertEquals
import org.junit.Test

class SpeechTextTest {
    @Test fun appendsWithSingleSpace() = assertEquals("hello world", appendDictation("hello", " world "))
    @Test fun keepsExistingWhenSpokenBlank() = assertEquals("hello", appendDictation("hello", "   "))
    @Test fun emptyExistingGetsSpokenOnly() = assertEquals("hi", appendDictation("", "hi"))
    @Test fun noExtraSpaceAfterWhitespaceOrNewline() {
        assertEquals("a\nb", appendDictation("a\n", "b"))
        assertEquals("a b", appendDictation("a ", "b"))
    }
    @Test fun neverReplacesExistingText() {
        val existing = "line one\nline two"
        assertEquals(true, appendDictation(existing, "three").startsWith(existing))
    }

    @Test fun errorCodesMap() {
        assertEquals(SpeechError.NO_MATCH, speechErrorFromCode(SpeechRecognizer.ERROR_NO_MATCH))
        assertEquals(SpeechError.SPEECH_TIMEOUT, speechErrorFromCode(SpeechRecognizer.ERROR_SPEECH_TIMEOUT))
        assertEquals(SpeechError.NETWORK, speechErrorFromCode(SpeechRecognizer.ERROR_NETWORK))
        assertEquals(SpeechError.NETWORK, speechErrorFromCode(SpeechRecognizer.ERROR_NETWORK_TIMEOUT))
        assertEquals(SpeechError.BUSY, speechErrorFromCode(SpeechRecognizer.ERROR_RECOGNIZER_BUSY))
        assertEquals(SpeechError.AUDIO, speechErrorFromCode(SpeechRecognizer.ERROR_AUDIO))
        assertEquals(SpeechError.PERMISSION_DENIED, speechErrorFromCode(SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS))
        assertEquals(SpeechError.OTHER, speechErrorFromCode(SpeechRecognizer.ERROR_CLIENT))
    }
}
