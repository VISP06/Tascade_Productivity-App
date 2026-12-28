package com.example.tascade.ui.voice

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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.tascade.ui.theme.BebasNeue
import com.example.tascade.ui.theme.TascadeTheme
import com.example.tascade.voice.VoiceAgentViewModel
import com.example.tascade.voice.VoiceKind

/**
 * Mic button for the voice assistant. Tap to listen, tap again to stop. While listening the live transcript shows in
 * a small card above the button; while saving the button shows a small spinner. Nothing blocks the screen.
 * The result appears in the screen's snackbar (see [VoiceSnackbarVisuals]).
 */
@Composable
fun VoiceAgentButton(
    agent: VoiceAgentViewModel,
    screenKind: VoiceKind,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val state by agent.state.collectAsState()
    val micPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) agent.onMic(screenKind)
        else Toast.makeText(context, "MICROPHONE PERMISSION DENIED. ALLOW IT IN SETTINGS", Toast.LENGTH_LONG).show()
    }

    Column(modifier, horizontalAlignment = Alignment.End) {
        if (state.listening) {
            Box(
                Modifier
                    .widthIn(max = 260.dp)
                    .border(2.dp, TascadeTheme.colors.border, RectangleShape)
                    .background(TascadeTheme.colors.surface)
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Text(
                    text = state.liveText.ifEmpty { "LISTENING... TAP STOP WHEN DONE" },
                    color = if (state.liveText.isEmpty()) TascadeTheme.colors.muted else TascadeTheme.colors.onSurface,
                    fontSize = if (state.liveText.isEmpty()) 16.sp else 15.sp,
                    fontFamily = if (state.liveText.isEmpty()) BebasNeue else null,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(8.dp))
        }

        val interactionSource = remember { MutableInteractionSource() }
        val isPressed by interactionSource.collectIsPressedAsState()
        val offset by animateDpAsState(targetValue = if (isPressed) 0.dp else (-4).dp, label = "VoiceBtn")
        Box(
            Modifier
                .clip(CircleShape)
                .background(TascadeTheme.colors.shadow)
                .offset(x = offset, y = offset)
        ) {
            FloatingActionButton(
                onClick = {
                    if (state.listening || ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                        PackageManager.PERMISSION_GRANTED
                    ) agent.onMic(screenKind)
                    else micPermission.launch(Manifest.permission.RECORD_AUDIO)
                },
                shape = CircleShape,
                containerColor = if (state.listening) TascadeTheme.colors.danger else TascadeTheme.colors.button,
                interactionSource = interactionSource,
                modifier = Modifier.border(3.dp, TascadeTheme.colors.border, CircleShape)
            ) {
                when {
                    state.working -> CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        color = TascadeTheme.colors.accent,
                        strokeWidth = 3.dp
                    )
                    else -> Icon(
                        imageVector = if (state.listening) Icons.Filled.Stop else Icons.Filled.Mic,
                        contentDescription = if (state.listening) "Stop listening" else "Add a task or note by voice",
                        modifier = Modifier.size(28.dp),
                        tint = if (state.listening) TascadeTheme.colors.onPrimary else TascadeTheme.colors.onSurface
                    )
                }
            }
        }
    }
}
