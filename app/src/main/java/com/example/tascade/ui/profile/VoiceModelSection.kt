package com.example.tascade.ui.profile

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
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
import com.example.tascade.data.UiPreferences
import com.example.tascade.ui.notes.BrutalButton
import com.example.tascade.ui.notes.BrutalCard
import com.example.tascade.ui.notes.NeoChip
import com.example.tascade.ui.theme.BebasNeue
import com.example.tascade.ui.theme.TascadeTheme
import com.example.tascade.voice.GeminiNanoLlm
import com.example.tascade.voice.LocalModel
import com.example.tascade.voice.VoiceModelInfo
import com.example.tascade.voice.VoiceModelStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private fun megabytes(bytes: Long) = "${(bytes + 524_288) / 1_048_576} MB"

/**
 * Preferences card for the voice assistant. By default it uses quick rule-based parsing (instant, no extra memory).
 * The on-device model is optional: Gemini Nano where the phone has it, otherwise a one-time download.
 */
@Composable
fun VoiceModelSection(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val store = remember(context) { VoiceModelStore(context) }
    val prefs = remember(context) { UiPreferences(context) }
    val useModel by prefs.voiceUseModel.collectAsState(initial = false)
    val scope = rememberCoroutineScope()
    var nanoReason by remember { mutableStateOf<String?>("checking") }
    var downloaded by remember { mutableStateOf(false) }
    var size by remember { mutableLongStateOf(0L) }
    var progress by remember { mutableLongStateOf(-1L) }
    var job by remember { mutableStateOf<Job?>(null) }
    suspend fun refreshFile() = withContext(Dispatchers.IO) { store.isDownloaded() to store.sizeOnDisk() }
    LaunchedEffect(Unit) {
        refreshFile().let { (d, s) -> downloaded = d; size = s }
        nanoReason = GeminiNanoLlm.unavailableReason()
    }
    val nano = nanoReason == null

    BrutalCard(modifier) {
        Text(
            "VOICE ASSISTANT",
            color = TascadeTheme.colors.onSurface,
            fontFamily = BebasNeue, fontSize = 24.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp
        )
        Text("ON-DEVICE MODEL", color = TascadeTheme.colors.accent, fontFamily = BebasNeue, fontSize = 18.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            NeoChip("OFF", !useModel, { scope.launch { prefs.setVoiceUseModel(false); LocalModel.release("turned off") } })
            NeoChip("ON", useModel, { scope.launch { prefs.setVoiceUseModel(true) } })
        }
        val status = when {
            !useModel -> "OFF: QUICK PARSING READS THE TITLE, DATE, REPEAT, FOLDER AND TAGS FROM YOUR WORDS. INSTANT, NO EXTRA MEMORY."
            nano -> "USING GEMINI NANO ON YOUR PHONE. NOTHING TO DOWNLOAD."
            downloaded -> "${VoiceModelInfo.NAME} IS DOWNLOADED (${megabytes(size)}). ADDS ABOUT 5-8 S AND 0.7-1 GB RAM WHILE IN USE. RELEASED AFTER A MINUTE IDLE."
            nanoReason == "checking" -> "CHECKING YOUR PHONE..."
            else -> "${nanoReason.orEmpty().uppercase()}. OPTIONAL DOWNLOAD: ${VoiceModelInfo.NAME}, " +
                "${megabytes(VoiceModelInfo.SIZE_BYTES)}, ${VoiceModelInfo.LICENSE} LICENCE, ONE TIME. UNTIL THEN QUICK PARSING IS USED."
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
                    scope.launch {
                        LocalModel.release("model deleted")
                        val freed = withContext(Dispatchers.IO) { store.delete() }
                        refreshFile().let { (d, s) -> downloaded = d; size = s }
                        Toast.makeText(context, "DELETED. FREED ${megabytes(freed)}", Toast.LENGTH_SHORT).show()
                    }
                }
                useModel && !nano && nanoReason != "checking" -> BrutalButton("DOWNLOAD ${megabytes(VoiceModelInfo.SIZE_BYTES)}", TascadeTheme.colors.primary, TascadeTheme.colors.onPrimary) {
                    progress = 0
                    job = scope.launch {
                        try {
                            var shown = 0L
                            store.download { done, _ ->
                                // Update the UI at most every 4 MB, on the main thread.
                                if (done - shown >= 4L * 1024 * 1024 || done == VoiceModelInfo.SIZE_BYTES) {
                                    shown = done
                                    scope.launch(Dispatchers.Main) { progress = done }
                                }
                            }
                        } catch (e: kotlinx.coroutines.CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            Toast.makeText(context, (e.message ?: "DOWNLOAD FAILED").uppercase(), Toast.LENGTH_LONG).show()
                        } finally {
                            progress = -1
                            refreshFile().let { (d, s) -> downloaded = d; size = s }
                        }
                    }
                }
            }
        }
    }
}
