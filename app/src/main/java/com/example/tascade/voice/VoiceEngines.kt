package com.example.tascade.voice

import android.content.Context
import android.os.Build
import android.os.Debug
import android.util.Log
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.SamplerConfig
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.prompt.Generation
import com.google.mlkit.genai.prompt.TextPart
import com.google.mlkit.genai.prompt.generateContentRequest
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal const val TAG = "VoiceAgent"

/** Longest prompt plus answer the on-device model is given room for. Small, because the KV cache costs memory. */
private const val MAX_TOKENS = 1024
private const val MAX_OUTPUT_TOKENS = 160

private fun pssMb(): Long = Debug.MemoryInfo().also { Debug.getMemoryInfo(it) }.totalPss / 1024L

/**
 * Gemini Nano through ML Kit's Prompt API (the system AICore service). The model lives in the system, so the app
 * holds only a thin client, which is closed after every request.
 */
class GeminiNanoLlm : VoiceLlm {
    override suspend fun complete(prompt: String): String {
        val client = Generation.getClient()
        try {
            val started = System.nanoTime()
            val response = client.generateContent(
                generateContentRequest(TextPart(prompt)) {
                    temperature = 0.1f
                    topK = 10
                    maxOutputTokens = MAX_OUTPUT_TOKENS
                }
            )
            Log.i(TAG, "Gemini Nano answered in ${(System.nanoTime() - started) / 1_000_000} ms")
            return response.candidates.firstOrNull()?.text.orEmpty()
        } finally {
            client.close()
        }
    }

    companion object {
        /** True only when Gemini Nano is already usable on this phone. Never starts a download. */
        suspend fun isAvailable(): Boolean {
            if (Build.VERSION.SDK_INT < 26) return false
            return try {
                val client = Generation.getClient()
                try { client.checkStatus() == FeatureStatus.AVAILABLE } finally { client.close() }
            } catch (e: Throwable) {
                false
            }
        }
    }
}

/**
 * A small LiteRT-LM model from a file. The engine is created for the request and closed straight after it, so no
 * model memory is held while the voice feature is idle.
 */
class LiteRtLlm(private val context: Context, private val modelFile: File) : VoiceLlm {
    override suspend fun complete(prompt: String): String = withContext(Dispatchers.Default) {
        val pssBefore = pssMb()
        val loadStart = System.nanoTime()
        val config = EngineConfig(
            modelPath = modelFile.absolutePath,
            backend = Backend.CPU(),
            maxNumTokens = MAX_TOKENS,
            cacheDir = context.cacheDir.path
        )
        Engine(config).use { engine ->
            engine.initialize()
            val loadMs = (System.nanoTime() - loadStart) / 1_000_000
            val pssLoaded = pssMb()
            val genStart = System.nanoTime()
            val text = engine.createConversation(
                ConversationConfig(
                    samplerConfig = SamplerConfig(topK = 1, topP = 1.0, temperature = 0.1),
                    maxOutputToken = MAX_OUTPUT_TOKENS
                )
            ).use { conversation ->
                // Qwen3 would spend its tokens "thinking" first. Switch that off.
                conversation.sendMessage(prompt, mapOf("enable_thinking" to false)).toString()
            }
            val genMs = (System.nanoTime() - genStart) / 1_000_000
            Log.i(TAG, "LiteRT-LM load=$loadMs ms generate=$genMs ms pss before=${pssBefore}MB loaded=${pssLoaded}MB after-generate=${pssMb()}MB")
            text
        }.also {
            Log.i(TAG, "LiteRT-LM released, pss now ${pssMb()}MB")
        }
    }
}
