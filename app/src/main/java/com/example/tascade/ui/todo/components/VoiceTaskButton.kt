package com.example.tascade.ui.todo.components

import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.tascade.model.Recurrence
import com.example.tascade.speech.AndroidSpeechToText
import com.example.tascade.speech.SpeechEvent
import com.example.tascade.speech.SpeechToText
import com.example.tascade.ui.notes.speechErrorMessage
import com.example.tascade.ui.theme.TascadeTheme

/**
 * Mic button for voice to tasks. Recognised text is never saved directly: it opens the task dialog
 * prefilled, and only the Add button there creates the task. Cancelling discards it.
 */
@Composable
fun VoiceTaskButton(
    onConfirmed: (title: String, deadline: Long?, recurrence: Recurrence) -> Unit,
    modifier: Modifier = Modifier,
    speechOverride: SpeechToText? = null
) {
    val context = LocalContext.current
    val speech = speechOverride ?: remember(context) { AndroidSpeechToText(context) }
    var listening by remember { mutableStateOf(false) }
    // Saveable so a recognised sentence waiting for confirmation survives rotation.
    var pendingText by rememberSaveable { mutableStateOf<String?>(null) }

    val micPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) speech.start()
        else Toast.makeText(context, "MICROPHONE PERMISSION DENIED. ALLOW IT IN SETTINGS", Toast.LENGTH_LONG).show()
    }
    LaunchedEffect(speech) {
        speech.events.collect { event ->
            when (event) {
                SpeechEvent.Listening -> listening = true
                is SpeechEvent.Partial -> Unit
                is SpeechEvent.Result -> {
                    listening = false
                    if (event.text.isNotBlank()) pendingText = event.text.trim()
                }
                is SpeechEvent.Error -> {
                    listening = false
                    Toast.makeText(context, speechErrorMessage(event.error), Toast.LENGTH_LONG).show()
                }
            }
        }
    }
    DisposableEffect(speech) { onDispose { speech.release() } }

    pendingText?.let { text ->
        TaskDialog(
            heading = "CONFIRM TASK",
            confirmLabel = "Add Task",
            initialTitle = text,
            initialDeadline = null,
            onDismiss = { pendingText = null },
            onConfirm = { title, deadline, recurrence ->
                pendingText = null
                onConfirmed(title, deadline, recurrence)
            }
        )
    }

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val offset by animateDpAsState(targetValue = if (isPressed) 0.dp else (-4).dp, label = "VoiceBtn")
    Box(
        modifier
            .clip(CircleShape)
            .background(TascadeTheme.colors.border)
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
            containerColor = if (listening) TascadeTheme.colors.danger else TascadeTheme.colors.surface,
            interactionSource = interactionSource,
            modifier = Modifier.border(3.dp, TascadeTheme.colors.border, CircleShape)
        ) {
            Icon(
                imageVector = if (listening) Icons.Filled.Stop else Icons.Filled.Mic,
                contentDescription = if (listening) "Stop listening" else "Add task by voice",
                modifier = Modifier.size(28.dp),
                tint = if (listening) TascadeTheme.colors.onPrimary else TascadeTheme.colors.onSurface
            )
        }
    }
}
