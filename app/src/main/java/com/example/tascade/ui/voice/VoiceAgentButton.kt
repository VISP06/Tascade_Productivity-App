package com.example.tascade.ui.voice

import android.Manifest
import android.os.Build
import android.content.pm.PackageManager
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import com.example.tascade.model.Recurrence
import com.example.tascade.speech.AndroidSpeechToText
import com.example.tascade.speech.SpeechEvent
import com.example.tascade.speech.SpeechToText
import com.example.tascade.ui.notes.speechErrorMessage
import com.example.tascade.ui.theme.BebasNeue
import com.example.tascade.ui.theme.TascadeTheme
import com.example.tascade.ui.todo.components.NeoButton
import com.example.tascade.ui.todo.components.NeoPanel
import com.example.tascade.ui.todo.components.TaskDialog
import com.example.tascade.voice.VoiceDraft
import com.example.tascade.voice.VoiceEngineProvider
import com.example.tascade.voice.VoiceKind
import com.example.tascade.voice.TAG
import com.example.tascade.voice.buildDraft
import com.example.tascade.voice.readSpokenRequest
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Keeps a draft across rotation so the user's check is not thrown away. */
private val DraftSaver = Saver<VoiceDraft?, Any>(
    save = { draft ->
        when (draft) {
            null -> emptyMap<String, Any>()
            is VoiceDraft.Task -> mapOf(
                "type" to "task", "transcript" to draft.transcript, "title" to draft.title,
                "description" to (draft.description ?: ""), "hasDescription" to (draft.description != null),
                "ai" to draft.descriptionAiWritten, "deadline" to (draft.deadline ?: -1L),
                "recurrence" to draft.recurrence.name, "model" to draft.usedModel
            )
            is VoiceDraft.Note -> mapOf(
                "type" to "note", "transcript" to draft.transcript, "title" to draft.title, "content" to draft.content,
                "ai" to draft.contentAiWritten, "folder" to (draft.folderName ?: ""),
                "tags" to draft.tags.joinToString("\u0001"), "model" to draft.usedModel
            )
        }
    },
    restore = { saved ->
        @Suppress("UNCHECKED_CAST")
        val m = saved as Map<String, Any>
        when (m["type"]) {
            "task" -> VoiceDraft.Task(
                transcript = m["transcript"] as String, title = m["title"] as String,
                description = if (m["hasDescription"] as Boolean) m["description"] as String else null,
                descriptionAiWritten = m["ai"] as Boolean,
                deadline = (m["deadline"] as Long).takeIf { it >= 0 },
                recurrence = Recurrence.valueOf(m["recurrence"] as String), usedModel = m["model"] as Boolean
            )
            "note" -> VoiceDraft.Note(
                transcript = m["transcript"] as String, title = m["title"] as String, content = m["content"] as String,
                contentAiWritten = m["ai"] as Boolean, folderName = (m["folder"] as String).ifEmpty { null },
                tags = (m["tags"] as String).split("\u0001").filter { it.isNotEmpty() }, usedModel = m["model"] as Boolean
            )
            else -> null
        }
    }
)

/**
 * Mic button for the voice agent. One spoken request becomes a task or a note draft. The draft is always shown for
 * the user to check; only its Add/Save button saves anything. Asks first when it is unclear which one is wanted.
 */
@Composable
fun VoiceAgentButton(
    existingFolders: List<String>,
    onTaskConfirmed: (title: String, deadline: Long?, recurrence: Recurrence, description: String?) -> Unit,
    onNoteConfirmed: (title: String, content: String, folderName: String?, tags: List<String>) -> Unit,
    modifier: Modifier = Modifier,
    speechOverride: SpeechToText? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val speech = speechOverride ?: remember(context) { AndroidSpeechToText(context, preferOfflineEnglish = true) }
    val engines = remember(context) { VoiceEngineProvider(context) }
    var listening by remember { mutableStateOf(false) }
    var thinking by remember { mutableStateOf(false) }
    var job by remember { mutableStateOf<Job?>(null) }
    // Survive rotation: the sentence waiting for a type answer, and the draft being checked.
    var askTranscript by rememberSaveable { mutableStateOf<String?>(null) }
    var draft by rememberSaveable(stateSaver = DraftSaver) { mutableStateOf<VoiceDraft?>(null) }

    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val micPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) speech.start()
        else Toast.makeText(context, "MICROPHONE PERMISSION DENIED. ALLOW IT IN SETTINGS", Toast.LENGTH_LONG).show()
    }

    fun draftAs(transcript: String, kind: VoiceKind) {
        val request = readSpokenRequest(transcript, System.currentTimeMillis())
        thinking = true
        job = scope.launch {
            try {
                val llm = engines.pick()
                val outcome = buildDraft(request, kind, llm)
                Log.i(TAG, "draft: engine=${if (llm == null) "none" else llm.javaClass.simpleName} model=${outcome.modelMillis} ms error=${outcome.modelError}")
                draft = outcome.draft
            } finally {
                thinking = false
            }
        }
    }

    LaunchedEffect(speech) {
        speech.events.collect { event ->
            when (event) {
                SpeechEvent.Listening -> listening = true
                is SpeechEvent.Partial -> Unit
                is SpeechEvent.Result -> {
                    listening = false
                    val text = event.text.trim()
                    if (text.isNotEmpty()) {
                        val request = readSpokenRequest(text, System.currentTimeMillis())
                        if (request.kind == VoiceKind.UNCLEAR) askTranscript = text else draftAs(text, request.kind)
                    }
                }
                is SpeechEvent.Error -> {
                    listening = false
                    Toast.makeText(context, speechErrorMessage(event.error), Toast.LENGTH_LONG).show()
                }
            }
        }
    }
    DisposableEffect(speech) { onDispose { speech.release(); job?.cancel() } }

    askTranscript?.let { text ->
        Dialog(onDismissRequest = { askTranscript = null }) {
            NeoPanel {
                Text("TASK OR NOTE?", color = TascadeTheme.colors.onSurface, fontSize = 32.sp, fontFamily = BebasNeue)
                Spacer(Modifier.height(8.dp))
                Text("\"$text\"", color = TascadeTheme.colors.muted, fontSize = 16.sp)
                Spacer(Modifier.height(16.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NeoButton("Task", TascadeTheme.colors.primary, TascadeTheme.colors.onPrimary, Modifier.weight(1f)) {
                        askTranscript = null; draftAs(text, VoiceKind.TASK)
                    }
                    NeoButton("Note", TascadeTheme.colors.primary, TascadeTheme.colors.onPrimary, Modifier.weight(1f)) {
                        askTranscript = null; draftAs(text, VoiceKind.NOTE)
                    }
                }
                Spacer(Modifier.height(8.dp))
                NeoButton("Cancel", TascadeTheme.colors.button, TascadeTheme.colors.onSurface, Modifier.fillMaxWidth()) { askTranscript = null }
            }
        }
    }

    if (thinking) {
        Dialog(onDismissRequest = { job?.cancel(); thinking = false }) {
            NeoPanel {
                Text("DRAFTING...", color = TascadeTheme.colors.onSurface, fontSize = 32.sp, fontFamily = BebasNeue)
                Spacer(Modifier.height(12.dp))
                CircularProgressIndicator(color = TascadeTheme.colors.accent)
                Spacer(Modifier.height(12.dp))
                NeoButton("Cancel", TascadeTheme.colors.button, TascadeTheme.colors.onSurface, Modifier.fillMaxWidth()) {
                    job?.cancel(); thinking = false
                }
            }
        }
    }

    when (val d = draft) {
        is VoiceDraft.Task -> TaskDialog(
            heading = "CONFIRM TASK",
            confirmLabel = "Add Task",
            initialTitle = d.title,
            initialDeadline = d.deadline,
            initialRecurrence = d.recurrence,
            initialDescription = d.description,
            descriptionAiWritten = d.descriptionAiWritten,
            onDismiss = { draft = null },
            onConfirm = { title, deadline, recurrence, description ->
                if (deadline != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                ) notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                onTaskConfirmed(title, deadline, recurrence, description)
            }
        )
        is VoiceDraft.Note -> NoteDraftDialog(
            draft = d,
            existingFolders = existingFolders,
            onDismiss = { draft = null },
            onConfirm = onNoteConfirmed
        )
        null -> Unit
    }

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val offset by animateDpAsState(targetValue = if (isPressed) 0.dp else (-4).dp, label = "VoiceBtn")
    Box(
        modifier
            .clip(CircleShape)
            .background(TascadeTheme.colors.shadow)
            .offset(x = offset, y = offset)
    ) {
        FloatingActionButton(
            onClick = {
                when {
                    listening -> speech.stop()
                    ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                        PackageManager.PERMISSION_GRANTED -> speech.start()
                    else -> micPermission.launch(Manifest.permission.RECORD_AUDIO)
                }
            },
            shape = CircleShape,
            containerColor = if (listening) TascadeTheme.colors.danger else TascadeTheme.colors.button,
            interactionSource = interactionSource,
            modifier = Modifier.border(3.dp, TascadeTheme.colors.border, CircleShape)
        ) {
            Icon(
                imageVector = if (listening) Icons.Filled.Stop else Icons.Filled.Mic,
                contentDescription = if (listening) "Stop listening" else "Add a task or note by voice",
                modifier = Modifier.size(28.dp),
                tint = if (listening) TascadeTheme.colors.onPrimary else TascadeTheme.colors.onSurface
            )
        }
    }
}
