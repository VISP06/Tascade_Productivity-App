package com.example.tascade.ui.profile

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.tascade.NoteHistoryViewModel
import com.example.tascade.daysLeftToRecover
import com.example.tascade.ui.notes.BrutalButton
import com.example.tascade.ui.notes.BrutalCard
import com.example.tascade.ui.notes.formatWhen
import com.example.tascade.ui.theme.BebasNeue
import com.example.tascade.ui.theme.TascadeTheme

/** Profile section: notes with saved versions, and deleted notes that can still be recovered. */
@Composable
fun HistorySection(
    viewModel: NoteHistoryViewModel,
    onOpenNoteHistory: (noteId: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val deleted by viewModel.deletedNotes.collectAsState()
    val rows by viewModel.historyRows.collectAsState()
    val now = System.currentTimeMillis()

    BrutalCard(modifier) {
        Text("HISTORY AND RECENTLY DELETED", color = TascadeTheme.colors.onSurface, fontFamily = BebasNeue, fontSize = 24.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)

        Text("RECENTLY DELETED (KEPT 30 DAYS)", color = TascadeTheme.colors.accent, fontFamily = BebasNeue, fontSize = 18.sp, modifier = Modifier.padding(top = 8.dp))
        if (deleted.isEmpty()) {
            Text("NOTHING DELETED", color = TascadeTheme.colors.muted, fontSize = 13.sp)
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                deleted.forEach { note ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(note.title.ifEmpty { "Untitled" }, color = TascadeTheme.colors.onSurface, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${daysLeftToRecover(note.deletedAt, now)} DAYS LEFT", color = TascadeTheme.colors.muted, fontSize = 12.sp)
                        }
                        BrutalButton("RESTORE", TascadeTheme.colors.primary, TascadeTheme.colors.onPrimary, Modifier.width(110.dp)) {
                            viewModel.restoreDeleted(note.noteId) { ok ->
                                Toast.makeText(context, if (ok) "NOTE RESTORED" else "COULD NOT RESTORE", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                }
            }
        }

        Text("NOTES WITH HISTORY", color = TascadeTheme.colors.accent, fontFamily = BebasNeue, fontSize = 18.sp, modifier = Modifier.padding(top = 12.dp))
        if (rows.isEmpty()) {
            Text("NO SAVED VERSIONS YET", color = TascadeTheme.colors.muted, fontSize = 13.sp)
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                rows.forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable { onOpenNoteHistory(row.noteId) },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(row.title.ifEmpty { "Untitled" }, color = TascadeTheme.colors.onSurface, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("LAST CHANGE ${formatWhen(row.lastSavedAt)}", color = TascadeTheme.colors.muted, fontSize = 12.sp)
                        }
                        Text("${row.versionCount} ›", color = TascadeTheme.colors.onSurface, fontFamily = BebasNeue, fontSize = 22.sp)
                    }
                }
            }
        }
    }
}
