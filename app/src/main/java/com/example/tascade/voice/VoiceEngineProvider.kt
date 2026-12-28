package com.example.tascade.voice

import android.content.Context

/**
 * Picks the model for a request. With the model setting off (the default) there is none and the draft comes from
 * quick rule-based parsing. With it on: Gemini Nano when the phone has it ready, otherwise the downloaded model,
 * otherwise none, with the reason. Nothing is loaded here.
 */
class VoiceEngineProvider(context: Context) {
    private val appContext = context.applicationContext
    val store = VoiceModelStore(appContext)

    suspend fun choose(useModel: Boolean): EngineChoice {
        if (!useModel) return EngineChoice(null, null)
        val nanoReason = GeminiNanoLlm.unavailableReason() ?: return EngineChoice(GeminiNanoLlm(), null)
        if (store.isDownloaded()) return EngineChoice(LiteRtLlm(appContext, store.file), null)
        return EngineChoice(null, "$nanoReason, and the optional model is not downloaded (Profile, Voice assistant)")
    }

    /** Loads the downloaded model in the background ahead of a request, when it will be used. */
    fun warm() {
        LocalModel.warm(appContext, store.file) { store.isDownloaded() }
    }
}
