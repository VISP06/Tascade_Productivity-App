package com.example.tascade.voice

import android.content.Context

/** Which engine will draft the next request. */
enum class VoiceEngineKind { GEMINI_NANO, DOWNLOADED_MODEL, NONE }

/**
 * Picks the model for a request: Gemini Nano when the phone already has it, otherwise the downloaded model, otherwise
 * none (the plain fallback draft). Nothing is loaded here; engines load their model only inside [VoiceLlm.complete].
 */
class VoiceEngineProvider(context: Context) {
    private val appContext = context.applicationContext
    val store = VoiceModelStore(appContext)

    suspend fun kind(): VoiceEngineKind = when {
        GeminiNanoLlm.isAvailable() -> VoiceEngineKind.GEMINI_NANO
        store.isDownloaded() -> VoiceEngineKind.DOWNLOADED_MODEL
        else -> VoiceEngineKind.NONE
    }

    suspend fun pick(): VoiceLlm? = when (kind()) {
        VoiceEngineKind.GEMINI_NANO -> GeminiNanoLlm()
        VoiceEngineKind.DOWNLOADED_MODEL -> LiteRtLlm(appContext, store.file)
        VoiceEngineKind.NONE -> null
    }
}
