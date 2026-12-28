package com.example.tascade.ui.voice

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarVisuals

/**
 * A voice result in the snackbar. [onEdit] is set when something was saved; the snackbar then shows Edit next to
 * Undo (the standard action).
 */
class VoiceSnackbarVisuals(
    override val message: String,
    val onEdit: (() -> Unit)?
) : SnackbarVisuals {
    override val actionLabel: String? = if (onEdit != null) "UNDO" else null
    override val withDismissAction: Boolean = false
    override val duration: SnackbarDuration = if (onEdit != null) SnackbarDuration.Long else SnackbarDuration.Short
}
