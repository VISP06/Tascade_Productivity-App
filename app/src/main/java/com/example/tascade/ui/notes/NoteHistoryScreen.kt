package com.example.tascade.ui.notes

import android.text.format.DateUtils
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.tascade.model.NoteVersion
import com.example.tascade.ui.components.ConfirmDialog
import com.example.tascade.ui.theme.BebasNeue
import com.example.tascade.util.halftoneBackground
import com.example.tascade.ui.theme.TascadeTheme

internal fun formatWhen(millis: Long): String =
    DateUtils.formatDateTime(
        null, millis,
        DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_ABBREV_MONTH or DateUtils.FORMAT_SHOW_YEAR
    )

/** Older versions of one note. Restoring one keeps the current text as a new version. */
@Composable
fun NoteHistoryScreen(
    noteTitle: String,
    versions: List<NoteVersion>,
    onRestore: (versionId: Int, onDone: (Boolean) -> Unit) -> Unit,
    onNavigateUp: () -> Unit,
    globalPadding: PaddingValues
) {
    val context = LocalContext.current
    var selectedId by rememberSaveable { mutableStateOf<Int?>(null) }
    var confirmRestore by rememberSaveable { mutableStateOf(false) }
    val selected = versions.firstOrNull { it.id == selectedId }

    if (selected != null && confirmRestore) {
        ConfirmDialog(
            title = "RESTORE THIS VERSION?",
            message = "The text now in the note is saved to history first, so you can come back to it.",
            confirmLabel = "Restore",
            onConfirm = {
                confirmRestore = false
                selectedId = null
                onRestore(selected.id) { ok ->
                    Toast.makeText(context, if (ok) "VERSION RESTORED" else "COULD NOT RESTORE", Toast.LENGTH_SHORT).show()
                    if (ok) onNavigateUp()
                }
            },
            onDismiss = { confirmRestore = false }
        )
    }

    Scaffold(
        topBar = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
                    .background(TascadeTheme.colors.header)
                    .border(width = 3.dp, color = TascadeTheme.colors.border)
                    .padding(start = 16.dp, top = 40.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Box(modifier = Modifier.size(48.dp).background(TascadeTheme.colors.shadow).clickable(onClick = onNavigateUp)) {
                        Box(
                            modifier = Modifier
                                .offset(x = (-3).dp, y = (-3).dp)
                                .background(TascadeTheme.colors.surface)
                                .border(2.dp, TascadeTheme.colors.border, RectangleShape)
                                .fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) { Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = TascadeTheme.colors.onSurface) }
                    }
                    Text(
                        text = "HISTORY",
                        color = TascadeTheme.colors.onHeader,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 5.sp,
                        fontSize = 44.sp,
                        fontFamily = BebasNeue
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(TascadeTheme.colors.background)
                .halftoneBackground()
                .padding(innerPadding)
        ) {
            if (selected != null && !confirmRestore) {
                VersionDetail(
                    version = selected,
                    onClose = { selectedId = null },
                    onRestore = { confirmRestore = true },
                    modifier = Modifier.padding(16.dp)
                )
            } else if (versions.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    BrutalCard(Modifier.padding(24.dp)) {
                        Text("NO EARLIER VERSIONS YET", fontFamily = BebasNeue, fontSize = 24.sp, color = TascadeTheme.colors.onSurface)
                        Text("EDIT AND SAVE \"$noteTitle\" TO START ITS HISTORY", color = TascadeTheme.colors.muted, fontSize = 13.sp)
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(versions, key = { it.id }) { v ->
                        BrutalCard(Modifier.clickable { selectedId = v.id }) {
                            Text("EDITED ${formatWhen(v.timestamp)}", color = TascadeTheme.colors.muted, fontSize = 12.sp)
                            Text(
                                v.title.ifEmpty { "Untitled" },
                                color = TascadeTheme.colors.accent, fontFamily = BebasNeue, fontSize = 24.sp, fontWeight = FontWeight.Bold,
                                maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                            Text(v.content.ifEmpty { "No content" }, color = TascadeTheme.colors.onSurface, fontSize = 14.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VersionDetail(version: NoteVersion, onClose: () -> Unit, onRestore: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            BrutalCard {
                Text("EDITED ${formatWhen(version.timestamp)}", color = TascadeTheme.colors.muted, fontSize = 12.sp)
                Text(version.title.ifEmpty { "Untitled" }, color = TascadeTheme.colors.accent, fontFamily = BebasNeue, fontSize = 32.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Text(version.content.ifEmpty { "No content" }, color = TascadeTheme.colors.onSurface, fontSize = 16.sp, lineHeight = 24.sp)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            BrutalButton("BACK", TascadeTheme.colors.button, TascadeTheme.colors.onSurface, Modifier.weight(1f), onClose)
            BrutalButton("RESTORE", TascadeTheme.colors.primary, TascadeTheme.colors.onPrimary, Modifier.weight(1f), onRestore)
        }
    }
}

@Composable
internal fun BrutalCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(modifier = modifier.fillMaxWidth().background(TascadeTheme.colors.softShadow)) {
        Column(
            modifier = Modifier
                .offset(x = (-4).dp, y = (-4).dp)
                .background(TascadeTheme.colors.surface)
                .border(2.dp, TascadeTheme.colors.border, RectangleShape)
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) { content() }
    }
}

@Composable
internal fun BrutalButton(label: String, container: Color, text: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(modifier = modifier.background(TascadeTheme.colors.shadow).clickable(onClick = onClick)) {
        Box(
            modifier = Modifier
                .offset(x = (-4).dp, y = (-4).dp)
                .background(container)
                .border(2.dp, TascadeTheme.colors.border, RectangleShape)
                .fillMaxWidth()
                .padding(vertical = 14.dp),
            contentAlignment = Alignment.Center
        ) { Text(label, color = text, fontSize = 22.sp, fontFamily = BebasNeue, fontWeight = FontWeight.Bold) }
    }
}
