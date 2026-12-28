package com.example.tascade.voice

import android.content.ComponentCallbacks2
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.Debug
import android.util.Log
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.InputData
import com.google.ai.edge.litertlm.SamplerConfig
import com.google.ai.edge.litertlm.SessionConfig
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.prompt.Generation
import com.google.mlkit.genai.prompt.TextPart
import com.google.mlkit.genai.prompt.generateContentRequest
import java.io.File
import java.util.concurrent.Executors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

internal const val TAG = "VoiceAgent"

/** Context window for prompt plus answer. The KV cache grows with this, so keep it modest. */
private const val MAX_TOKENS = 1024
/** The engine is closed after this long without a request. */
const val MODEL_IDLE_RELEASE_MS = 60_000L

internal fun pssMb(): Long = Debug.MemoryInfo().also { Debug.getMemoryInfo(it) }.totalPss / 1024L

/** Thrown when a request arrives while another one is still running. */
class VoiceBusyException : IllegalStateException("The voice assistant is still working on the last request")

/**
 * Gemini Nano through ML Kit's Prompt API (the system AICore service). The model lives in AICore, so the app holds
 * only a thin client, which is closed after every request.
 */
class GeminiNanoLlm : VoiceLlm {
    override val label = "Gemini Nano"

    override suspend fun <T> session(block: suspend (VoiceSession) -> T): T {
        val client = Generation.getClient()
        try {
            var history = ""
            val session = object : VoiceSession {
                private suspend fun send(text: String): String {
                    val response = client.generateContent(
                        generateContentRequest(TextPart(text)) {
                            temperature = 0.1f
                            topK = 10
                            maxOutputTokens = 200
                        }
                    )
                    return response.candidates.firstOrNull()?.text.orEmpty()
                }
                override suspend fun ask(prompt: VoicePrompt): String {
                    history = prompt.asSingleText()
                    return send(history).also { history += "\n$it" }
                }
                override suspend fun retry(): String = send("$history\n$RETRY_MESSAGE")
            }
            return block(session)
        } finally {
            client.close()
        }
    }

    companion object {
        /** Null when Gemini Nano is ready to use, otherwise why not. Never starts a download. */
        suspend fun unavailableReason(): String? {
            if (Build.VERSION.SDK_INT < 26) return "Gemini Nano needs Android 8 or newer"
            return try {
                val client = Generation.getClient()
                try {
                    when (client.checkStatus()) {
                        FeatureStatus.AVAILABLE -> null
                        FeatureStatus.DOWNLOADABLE, FeatureStatus.DOWNLOADING -> "Gemini Nano is not downloaded on this phone yet"
                        else -> "Gemini Nano is not supported on this phone"
                    }
                } finally {
                    client.close()
                }
            } catch (e: Throwable) {
                "Gemini Nano is not supported on this phone"
            }
        }
    }
}

/**
 * Formats a prompt in Qwen's ChatML. LiteRT-LM 0.16.1's Conversation API dropped the user text for this model file
 * (every answer was the same apology), so the app talks to a raw Session and writes the template itself.
 * The empty think block switches Qwen3's reasoning off.
 */
internal fun qwenChatMl(prompt: VoicePrompt, retry: String? = null, firstAnswer: String? = null): String = buildString {
    fun turn(role: String, text: String) = append("<|im_start|>").append(role).append('\n').append(text).append("<|im_end|>\n")
    fun answer(text: String) = append("<|im_start|>assistant\n<think>\n\n</think>\n\n").append(text).append("<|im_end|>\n")
    turn("system", prompt.instruction)
    for ((said, reply) in prompt.examples) { turn("user", said); answer(reply) }
    turn("user", prompt.request)
    if (retry != null) { answer(firstAnswer.orEmpty().take(400)); turn("user", retry) }
    append("<|im_start|>assistant\n<think>\n\n</think>\n\n")
}

/**
 * The one downloaded model of the process. Loading and inference run on a single background thread, never on the
 * main thread. [warm] loads it ahead of a request (when the mic is tapped). Requests do not overlap: a second one
 * while the first runs gets [VoiceBusyException]. The engine is released after [MODEL_IDLE_RELEASE_MS] idle, when
 * the system reports low memory, or when the model file is deleted.
 */
object LocalModel {
    private val dispatcher = Executors.newSingleThreadExecutor { r -> Thread(r, "litert-lm").apply { priority = Thread.NORM_PRIORITY - 1 } }
        .asCoroutineDispatcher()
    private val scope = CoroutineScope(SupervisorJob() + dispatcher)
    /** Guards [engine]: load, use and release never interleave. */
    private val engineLock = Mutex()
    /** Held for the length of one request, to reject overlapping ones. */
    private val requestLock = Mutex()
    private var engine: Engine? = null
    private var enginePath: String? = null
    private var idleJob: Job? = null
    private var callbacksRegistered = false

    val isLoaded: Boolean get() = engine != null

    private fun registerMemoryCallbacks(context: Context) {
        if (callbacksRegistered) return
        callbacksRegistered = true
        context.applicationContext.registerComponentCallbacks(object : ComponentCallbacks2 {
            override fun onTrimMemory(level: Int) {
                // Background or memory pressure: give the memory back.
                if (level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) release("trim memory level $level")
            }
            override fun onConfigurationChanged(newConfig: Configuration) {}
            @Deprecated("Deprecated in Java")
            override fun onLowMemory() { release("low memory") }
        })
    }

    /** Starts loading [file] in the background if it is not loaded. Returns at once. */
    fun warm(context: Context, file: File, isReady: () -> Boolean) {
        registerMemoryCallbacks(context)
        scope.launch {
            // The file check runs here, off the main thread. Skip if a request already holds the model.
            if (!isReady() || requestLock.isLocked) return@launch
            runCatching { engineLock.withLock { loadLocked(context, file) } }
            scheduleIdleRelease()
        }
    }

    /** Must be called with [engineLock] held. */
    private suspend fun loadLocked(context: Context, file: File): Engine {
        idleJob?.cancel()
        engine?.let { if (enginePath == file.absolutePath) return it }
        closeEngineLocked()
        return withContext(dispatcher) {
            val before = pssMb()
            val started = System.nanoTime()
            Engine(
                EngineConfig(
                    modelPath = file.absolutePath,
                    backend = Backend.CPU(),
                    maxNumTokens = MAX_TOKENS,
                    cacheDir = context.cacheDir.path
                )
            ).also {
                it.initialize()
                engine = it
                enginePath = file.absolutePath
                Log.i(TAG, "model loaded in ${(System.nanoTime() - started) / 1_000_000} ms, pss ${before}MB -> ${pssMb()}MB")
            }
        }
    }

    /**
     * Runs one request. Throws [VoiceBusyException] if another is running. The engine lock is held throughout, so
     * a low-memory or idle release waits until the request ends instead of freeing the model under it.
     */
    suspend fun <T> use(context: Context, file: File, block: suspend (Engine) -> T): T {
        if (!requestLock.tryLock()) throw VoiceBusyException()
        try {
            registerMemoryCallbacks(context)
            return engineLock.withLock { block(loadLocked(context, file)) }
        } finally {
            requestLock.unlock()
            scheduleIdleRelease()
        }
    }

    /** Runs one generation on the model thread. Cancelling stops the native call and waits for it to end. */
    internal suspend fun generate(engine: Engine, text: String): String = coroutineScope {
        val started = System.nanoTime()
        val session = withContext(dispatcher) {
            engine.createSession(SessionConfig(SamplerConfig(topK = 1, topP = 1.0, temperature = 0.1, seed = 0), null))
        }
        val call = async(dispatcher) { session.generateContent(listOf(InputData.Text(text))) }
        try {
            call.await().also { Log.i(TAG, "model answered in ${(System.nanoTime() - started) / 1_000_000} ms, pss ${pssMb()}MB") }
        } catch (e: CancellationException) {
            // cancelProcess is meant to be called from another thread while generation runs.
            runCatching { session.cancelProcess() }
            withContext(NonCancellable) { runCatching { call.join() } }
            throw e
        } finally {
            withContext(NonCancellable + dispatcher) { runCatching { session.close() } }
        }
    }

    private fun scheduleIdleRelease() {
        idleJob?.cancel()
        idleJob = scope.launch {
            delay(MODEL_IDLE_RELEASE_MS)
            release("idle")
        }
    }

    /** Frees the engine (waits for a running request to finish first). */
    fun release(reason: String) {
        scope.launch {
            engineLock.withLock { if (engine != null) { closeEngineLocked(); Log.i(TAG, "model released ($reason), pss ${pssMb()}MB") } }
        }
    }

    private suspend fun closeEngineLocked() {
        val e = engine ?: return
        engine = null
        enginePath = null
        withContext(NonCancellable + dispatcher) { runCatching { e.close() } }
    }
}

/** The downloaded Qwen3 model through [LocalModel]. One request: a first answer and at most one retry. */
class LiteRtLlm(private val context: Context, private val modelFile: File) : VoiceLlm {
    override val label: String = VoiceModelInfo.NAME

    override suspend fun <T> session(block: suspend (VoiceSession) -> T): T =
        LocalModel.use(context, modelFile) { engine ->
            var lastPrompt: VoicePrompt? = null
            var lastAnswer: String? = null
            block(object : VoiceSession {
                override suspend fun ask(prompt: VoicePrompt): String {
                    lastPrompt = prompt
                    return LocalModel.generate(engine, qwenChatMl(prompt)).also { lastAnswer = it }
                }
                override suspend fun retry(): String {
                    val p = lastPrompt ?: error("ask first")
                    return LocalModel.generate(engine, qwenChatMl(p, RETRY_MESSAGE, lastAnswer))
                }
            })
        }
}
