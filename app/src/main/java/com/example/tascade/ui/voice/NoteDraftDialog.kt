package com.example.tascade.ui.voice

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.tascade.ui.theme.BebasNeue
import com.example.tascade.ui.theme.TascadeTheme
import com.example.tascade.ui.todo.components.NeoButton
import com.example.tascade.ui.todo.components.NeoPanel

/** Splits "work, home" into clean tag names. Blank pieces and repeats (ignoring case) are dropped. */
internal fun parseTagField(text: String): List<String> =
    text.split(',', ';').map { it.trim().trimStart('#') }.filter { it.isNotEmpty() }
        .fold(emptyList()) { acc, tag -> if (acc.any { it.equals(tag, true) }) acc else acc + tag }

/**
 * The note a voice request produced, for the user to check and edit. Saving happens only from the Save button.
 * Folder and tags are empty unless the user said them.
 */
@Composable
fun NoteDraftDialog(
    draft: com.example.tascade.voice.VoiceDraft.Note,
    existingFolders: List<String>,
    onDismiss: () -> Unit,
    onConfirm: (title: String, content: String, folderName: String?, tags: List<String>) -> Unit
) {
    var title by rememberSaveable { mutableStateOf(draft.title) }
    var content by rememberSaveable { mutableStateOf(draft.content) }
    var folder by rememberSaveable { mutableStateOf(draft.folderName.orEmpty()) }
    var tags by rememberSaveable { mutableStateOf(draft.tags.joinToString(", ")) }
    val canSave = title.isNotBlank() && content.isNotBlank()
    val folderIsNew = folder.isNotBlank() && existingFolders.none { it.equals(folder.trim(), true) }

    Dialog(onDismissRequest = onDismiss) {
        NeoPanel {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("CONFIRM NOTE", color = TascadeTheme.colors.onSurface, fontSize = 32.sp, fontFamily = BebasNeue)
                Spacer(Modifier.height(12.dp))
                DraftField(title, { title = it }, "Title")
                Spacer(Modifier.height(12.dp))
                DraftField(content, { content = it }, "Content (required)", minLines = 3)
                if (draft.contentAiWritten && content == draft.content && content.isNotBlank()) {
                    AiWrittenLabel()
                }
                Spacer(Modifier.height(12.dp))
                DraftField(folder, { folder = it }, "Folder (optional)")
                if (folderIsNew) SmallHint("A NEW FOLDER WITH THIS NAME WILL BE CREATED")
                Spacer(Modifier.height(12.dp))
                DraftField(tags, { tags = it }, "Tags, separated by commas (optional)")
                Spacer(Modifier.height(20.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    NeoButton(text = "Cancel", container = TascadeTheme.colors.button, content = TascadeTheme.colors.onSurface, onClick = onDismiss)
                    NeoButton(
                        text = "Save Note",
                        container = TascadeTheme.colors.primary,
                        content = TascadeTheme.colors.onPrimary,
                        enabled = canSave,
                        onClick = {
                            onConfirm(title.trim(), content.trim(), folder.trim().ifEmpty { null }, parseTagField(tags))
                            onDismiss()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun DraftField(value: String, onChange: (String) -> Unit, label: String, minLines: Int = 1) {
    TextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        minLines = minLines,
        modifier = Modifier
            .fillMaxWidth()
            .border(width = 3.dp, color = TascadeTheme.colors.border)
            .background(color = TascadeTheme.colors.inputSurface)
    )
}

@Composable
private fun AiWrittenLabel() {
    Spacer(Modifier.height(4.dp))
    Text(
        text = "AI-WRITTEN SUGGESTION. EDIT OR CLEAR IT.",
        color = TascadeTheme.colors.accent,
        fontSize = 16.sp,
        fontFamily = BebasNeue
    )
}

@Composable
private fun SmallHint(text: String) {
    Spacer(Modifier.height(4.dp))
    Text(text = text, color = TascadeTheme.colors.muted, fontSize = 14.sp, fontFamily = BebasNeue)
}
