package com.example.tascade.voice

import android.content.Context
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/**
 * The optional on-device model for phones without Gemini Nano: Qwen3-0.6B (Apache-2.0, 4-bit weights) from the
 * LiteRT Community on Hugging Face. It is downloaded once, only when the user asks, and can be deleted again.
 * The download is pinned to one commit and checked against its SHA-256, so a corrupt or swapped file is rejected.
 */
object VoiceModelInfo {
    const val NAME = "Qwen3 0.6B"
    const val LICENSE = "Apache-2.0"
    const val FILE_NAME = "qwen3-0.6b.litertlm"
    const val SIZE_BYTES = 343_490_560L
    const val SHA256 = "bf1aba9ce8d963124407353c6aa4cbf72eba78db21ae133de983eac672ce83e0"
    const val URL =
        "https://huggingface.co/litert-community/Qwen3-0.6B/resolve/8d42ab5f1db14cad987fac57aeb17d070f9e180d/" +
            "Qwen3-0.6B_dynamic_wi4b32_afp32.litertlm"
}

class VoiceModelStore(context: Context) {
    private val dir = File(context.applicationContext.filesDir, "voice")
    val file: File = File(dir, VoiceModelInfo.FILE_NAME)
    private val partial = File(dir, VoiceModelInfo.FILE_NAME + ".part")

    /** True when a complete model file is in place. Only whole, verified files are ever renamed to [file]. */
    fun isDownloaded(): Boolean = file.isFile && file.length() == VoiceModelInfo.SIZE_BYTES

    fun sizeOnDisk(): Long = (if (file.isFile) file.length() else 0L) + (if (partial.isFile) partial.length() else 0L)

    /** Removes the model (and any half-finished download). Returns the bytes freed. */
    fun delete(): Long {
        val freed = sizeOnDisk()
        file.delete()
        partial.delete()
        return freed
    }

    /**
     * Downloads and verifies the model. [onProgress] gets (bytes so far, total bytes).
     * Cancelling the coroutine stops the download and removes the partial file. Throws [IOException] on failure.
     */
    suspend fun download(onProgress: (Long, Long) -> Unit) = withContext(Dispatchers.IO) {
        dir.mkdirs()
        partial.delete()
        val connection = (URL(VoiceModelInfo.URL).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 30_000
            instanceFollowRedirects = true
        }
        try {
            if (connection.responseCode != 200) throw IOException("Download failed: HTTP ${connection.responseCode}")
            val digest = MessageDigest.getInstance("SHA-256")
            var done = 0L
            connection.inputStream.use { input ->
                partial.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val n = input.read(buffer)
                        if (n < 0) break
                        output.write(buffer, 0, n)
                        digest.update(buffer, 0, n)
                        done += n
                        onProgress(done, VoiceModelInfo.SIZE_BYTES)
                    }
                }
            }
            val hash = digest.digest().joinToString("") { "%02x".format(it) }
            if (done != VoiceModelInfo.SIZE_BYTES || hash != VoiceModelInfo.SHA256) {
                throw IOException("Downloaded file is incomplete or does not match. Try again.")
            }
            file.delete()
            if (!partial.renameTo(file)) throw IOException("Could not save the model")
        } catch (e: Throwable) {
            partial.delete()
            throw e
        } finally {
            connection.disconnect()
        }
    }
}
