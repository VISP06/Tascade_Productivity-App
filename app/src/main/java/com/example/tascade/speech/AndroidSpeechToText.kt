package com.example.tascade.speech

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow

/** Maps a [SpeechRecognizer] ERROR_* code to a [SpeechError]. */
fun speechErrorFromCode(code: Int): SpeechError = when (code) {
    SpeechRecognizer.ERROR_NO_MATCH -> SpeechError.NO_MATCH
    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> SpeechError.SPEECH_TIMEOUT
    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> SpeechError.NETWORK
    SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> SpeechError.BUSY
    SpeechRecognizer.ERROR_AUDIO -> SpeechError.AUDIO
    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> SpeechError.PERMISSION_DENIED
    else -> SpeechError.OTHER
}

/** [SpeechToText] backed by Android's [SpeechRecognizer]. Must be used on the main thread. */
/** [preferOfflineEnglish] asks the recogniser for English and for on-device recognition where the phone supports it. */
class AndroidSpeechToText(context: Context, private val preferOfflineEnglish: Boolean = false) : SpeechToText {
    private val appContext = context.applicationContext
    private val _events = MutableSharedFlow<SpeechEvent>(extraBufferCapacity = 16)
    override val events: Flow<SpeechEvent> = _events

    private var recognizer: SpeechRecognizer? = null

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) { _events.tryEmit(SpeechEvent.Listening) }
        override fun onBeginningOfSpeech() {}
        override fun onRmsChanged(rmsdB: Float) {}
        override fun onBufferReceived(buffer: ByteArray?) {}
        override fun onEndOfSpeech() {}
        override fun onError(error: Int) { _events.tryEmit(SpeechEvent.Error(speechErrorFromCode(error))) }
        override fun onResults(results: Bundle?) {
            val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
            _events.tryEmit(if (text.isBlank()) SpeechEvent.Error(SpeechError.NO_MATCH) else SpeechEvent.Result(text))
        }
        override fun onPartialResults(partialResults: Bundle?) {
            val text = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
            if (text.isNotBlank()) _events.tryEmit(SpeechEvent.Partial(text))
        }
        override fun onEvent(eventType: Int, params: Bundle?) {}
    }

    override fun start() {
        if (!SpeechRecognizer.isRecognitionAvailable(appContext)) {
            _events.tryEmit(SpeechEvent.Error(SpeechError.NOT_AVAILABLE))
            return
        }
        if (ContextCompat.checkSelfPermission(appContext, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            _events.tryEmit(SpeechEvent.Error(SpeechError.PERMISSION_DENIED))
            return
        }
        val r = recognizer ?: try {
            SpeechRecognizer.createSpeechRecognizer(appContext).also {
                it.setRecognitionListener(listener)
                recognizer = it
            }
        } catch (e: RuntimeException) {
            _events.tryEmit(SpeechEvent.Error(SpeechError.NOT_AVAILABLE))
            return
        }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            if (preferOfflineEnglish) {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-US")
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            }
        }
        try {
            r.startListening(intent)
        } catch (e: RuntimeException) {
            _events.tryEmit(SpeechEvent.Error(SpeechError.OTHER))
        }
    }

    override fun stop() {
        recognizer?.stopListening()
    }

    override fun release() {
        recognizer?.destroy()
        recognizer = null
    }
}
