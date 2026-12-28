package com.example.tascade.ui.profile

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.tascade.ui.notes.BrutalButton
import com.example.tascade.ui.notes.BrutalCard
import com.example.tascade.ui.theme.BebasNeue
import com.example.tascade.ui.theme.TascadeTheme
import com.example.tascade.voice.GeminiNanoLlm
import com.example.tascade.voice.VoiceModelInfo
import com.example.tascade.voice.VoiceModelStore
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private fun megabytes(bytes: Long) = "${(bytes + 524_288) / 1_048_576} MB"

/**
 * Preferences card for the voice agent's model. Gemini Nano needs nothing. Otherwise an optional one-time download
 * makes drafts smarter; without it the voice agent still works and uses the words you said as the title.
 */
@Composable
fun VoiceModelSection(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val store = remember(context) { VoiceModelStore(context) }
    val scope = rememberCoroutineScope()
    var nano by remember { mutableStateOf<Boolean?>(null) }
    var downloaded by remember { mutableStateOf(store.isDownloaded()) }
    var progress by remember { mutableLongStateOf(-1L) }
    var job by remember { mutableStateOf<Job?>(null) }
    LaunchedEffect(Unit) { nano = GeminiNanoLlm.isAvailable() }

    BrutalCard(modifier) {
        Text(
            "VOICE ASSISTANT",
            color = TascadeTheme.colors.onSurface,
            fontFamily = BebasNeue, fontSize = 24.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp
        )
        val status = when {
            nano == true -> "USING GEMINI NANO ON YOUR PHONE. NOTHING TO DOWNLOAD."
            downloaded -> "${VoiceModelInfo.NAME} IS DOWNLOADED (${megabytes(store.sizeOnDisk())}). IT LOADS ONLY WHILE DRAFTING."
            nano == null -> "CHECKING YOUR PHONE..."
            else -> "NO ON-DEVICE MODEL. THE VOICE ASSISTANT USES YOUR WORDS AS THE TITLE. OPTIONAL DOWNLOAD: " +
                "${VoiceModelInfo.NAME}, ${megabytes(VoiceModelInfo.SIZE_BYTES)}, ${VoiceModelInfo.LICENSE} LICENCE, ONE TIME."
        }
        Text(status, color = TascadeTheme.colors.muted, fontSize = 12.sp)
        if (progress >= 0) {
            LinearProgressIndicator(
                progress = { (progress.toFloat() / VoiceModelInfo.SIZE_BYTES).coerceIn(0f, 1f) },
                color = TascadeTheme.colors.accent,
                trackColor = TascadeTheme.colors.button
            )
            Text("DOWNLOADING ${megabytes(progress)} OF ${megabytes(VoiceModelInfo.SIZE_BYTES)}. KEEP THIS SCREEN OPEN.",
                color = TascadeTheme.colors.muted, fontSize = 12.sp)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            when {
                progress >= 0 -> BrutalButton("CANCEL", TascadeTheme.colors.button, TascadeTheme.colors.onSurface) {
                    job?.cancel()
                }
                downloaded -> BrutalButton("DELETE MODEL", TascadeTheme.colors.danger, TascadeTheme.colors.onPrimary) {
                    val freed = store.delete()
                    downloaded = false
                    Toast.makeText(context, "DELETED. FREED ${megabytes(freed)}", Toast.LENGTH_SHORT).show()
                }
                nano == false -> BrutalButton("DOWNLOAD ${megabytes(VoiceModelInfo.SIZE_BYTES)}", TascadeTheme.colors.primary, TascadeTheme.colors.onPrimary) {
                    progress = 0
                    job = scope.launch {
                        try {
                            store.download { done, _ -> progress = done }
                            downloaded = true
                        } catch (e: kotlinx.coroutines.CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            Toast.makeText(context, (e.message ?: "DOWNLOAD FAILED").uppercase(), Toast.LENGTH_LONG).show()
                        } finally {
                            progress = -1
                        }
                    }
                }
            }
        }
    }
}
