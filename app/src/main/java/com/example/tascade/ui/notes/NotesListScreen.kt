package com.example.tascade.ui.notes

import com.example.tascade.sound.Sound
import com.example.tascade.sound.SoundManager
import androidx.compose.ui.platform.LocalContext
import com.example.tascade.R
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import com.example.tascade.ui.components.NeoSnackbarHost
import androidx.compose.material.icons.filled.Delete
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.example.tascade.FolderFilter
import com.example.tascade.model.Folder
import com.example.tascade.model.Tag
import com.example.tascade.ui.components.ConfirmDialog
import com.example.tascade.ui.components.NameInputDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.tascade.model.Note
import com.example.tascade.ui.theme.BebasNeue
import com.example.tascade.util.halftoneBackground
import com.example.tascade.ui.theme.TascadeTheme

@Composable
fun NotesListScreen(
    notes: List<Note>,
    onNoteClick: (Note) -> Unit,
    onAddNoteClick: () -> Unit,
    folders: List<Folder>,
    folderFilter: FolderFilter,
    onFilterChange: (FolderFilter) -> Unit,
    onAddFolder: (String) -> Unit,
    onRenameFolder: (Int, String) -> Unit,
    onDeleteFolder: (Int) -> Unit,
    tags: List<Tag>,
    tagFilter: Int?,
    onTagFilterChange: (Int?) -> Unit,
    noteTags: Map<Int, List<Tag>>,
    onDeleteNote: (Note) -> Unit,
    onUndoDelete: (Note) -> Unit,
    onProfileClick: () -> Unit,
    globalPadding: PaddingValues,
    voiceSnackbar: SnackbarHostState? = null,
    voiceButton: @Composable () -> Unit = {}
) {
    val context = LocalContext.current
    val sounds = remember { SoundManager.get(context) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var showCreateFolder by rememberSaveable { mutableStateOf(false) }
    var showRenameFolder by rememberSaveable { mutableStateOf(false) }
    var showDeleteFolder by rememberSaveable { mutableStateOf(false) }
    val selectedFolder = (folderFilter as? FolderFilter.InFolder)?.let { f -> folders.find { it.id == f.id } }

    Scaffold(
        snackbarHost = {
            Column(Modifier.padding(globalPadding)) {
                NeoSnackbarHost(snackbarHostState)
                if (voiceSnackbar != null) NeoSnackbarHost(voiceSnackbar)
            }
        },
        topBar = {
            Column {
                NotesTopBar(title = "NOTES", onProfileClick = onProfileClick)
                FolderFilterBar(
                    folders = folders,
                    filter = folderFilter,
                    onFilterChange = { sounds.play(Sound.BUTTON_PRESS); onFilterChange(it) },
                    onNewFolder = { sounds.play(Sound.BUTTON_PRESS); showCreateFolder = true },
                    onRename = { showRenameFolder = true },
                    onDelete = { showDeleteFolder = true }
                )
                TagFilterBar(tags = tags, selectedTagId = tagFilter, onSelect = { sounds.play(Sound.BUTTON_PRESS); onTagFilterChange(it) })
            }
        },
        floatingActionButton = {
            androidx.compose.foundation.layout.Column(
                modifier = Modifier.padding(globalPadding),
                horizontalAlignment = Alignment.End,
                verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(16.dp)
            ) {
                voiceButton()
                NotesFAB(
                    onClick = {
                        sounds.play(Sound.HEAVY_CLICK)
                        onAddNoteClick()
                    }
                )
            }
        }
    ) { innerPadding ->
        if (showCreateFolder) {
            NameInputDialog(title = "NEW FOLDER", confirmLabel = "Create", onConfirm = { onAddFolder(it); showCreateFolder = false }, onDismiss = { showCreateFolder = false })
        }
        if (showRenameFolder && selectedFolder != null) {
            NameInputDialog(title = "RENAME FOLDER", initial = selectedFolder.name, confirmLabel = "Rename", onConfirm = { onRenameFolder(selectedFolder.id, it); showRenameFolder = false }, onDismiss = { showRenameFolder = false })
        }
        if (showDeleteFolder && selectedFolder != null) {
            ConfirmDialog(title = "DELETE FOLDER", message = "Delete folder '${selectedFolder.name}'? Its notes are kept and become unfiled.", confirmLabel = "Delete", onConfirm = { onDeleteFolder(selectedFolder.id); showDeleteFolder = false }, onDismiss = { showDeleteFolder = false })
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(TascadeTheme.colors.background) // Vibrant yellow
                .halftoneBackground()
                .padding(innerPadding)
        ) {
            if (notes.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    // Neo-brutalist empty state card
                    Box(
                        modifier = Modifier
                            .padding(16.dp)
                            .background(TascadeTheme.colors.softShadow)
                    ) {
                        Box(
                            modifier = Modifier
                                .offset(x = (-4).dp, y = (-4).dp)
                                .background(TascadeTheme.colors.surface)
                                .border(width = 2.dp, color = TascadeTheme.colors.border, shape = RectangleShape)
                                .padding(24.dp)
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = Icons.Default.Star,
                                    contentDescription = null,
                                    modifier = Modifier.size(48.dp),
                                    tint = TascadeTheme.colors.accent // Deep Blue
                                )
                                Spacer(modifier = Modifier.height(16.dp))
                                Text(
                                    text = "NO NOTES YET",
                                    color = TascadeTheme.colors.onSurface,
                                    fontSize = 24.sp,
                                    fontFamily = BebasNeue,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "TAP THE FAB TO CREATE A NEW ONE!",
                                    color = TascadeTheme.colors.muted,
                                    fontSize = 14.sp
                                )
                            }
                        }
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(1), // Single-column list
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(notes, key = { it.id }) { note ->
                        SwipeToDeleteBox(
                            onDelete = {
                                sounds.play(Sound.HEAVY_CLICK)
                                onDeleteNote(note)
                                snackbarHostState.currentSnackbarData?.dismiss()
                                scope.launch {
                                    val result = snackbarHostState.showSnackbar(
                                        message = "NOTE DELETED",
                                        actionLabel = "UNDO",
                                        duration = SnackbarDuration.Short
                                    )
                                    if (result == SnackbarResult.ActionPerformed) onUndoDelete(note)
                                }
                            }
                        ) {
                            NoteCard(
                                note = note,
                                tags = noteTags[note.id].orEmpty(),
                                folderName = folders.find { it.id == note.folderId }?.name,
                                onClick = {
                                    sounds.play(Sound.PAGE_TURN)
                                    onNoteClick(note)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun NotesTopBar(modifier: Modifier = Modifier, title: String, onProfileClick: () -> Unit) =
    com.example.tascade.ui.components.ScreenHeader(
        title = title,
        modifier = modifier,
        containerColor = TascadeTheme.colors.header,
        contentColor = TascadeTheme.colors.onHeader,
        onProfileClick = onProfileClick
    )

@Composable
fun NotesFAB(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val offsetAnimation by animateDpAsState(
        targetValue = if (isPressed) 0.dp else (-4).dp,
        label = "FABPress"
    )

    Box(
        modifier = modifier
            .background(TascadeTheme.colors.shadow)
            .padding(start = 4.dp, top = 4.dp)
            .clickable(
                onClick = onClick,
                interactionSource = interactionSource,
                indication = null
            )
    ) {
        Box(
            modifier = Modifier
                .offset(x = offsetAnimation, y = offsetAnimation)
                .background(TascadeTheme.colors.primary)
                .border(width = 2.dp, color = TascadeTheme.colors.border, shape = RectangleShape)
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = "Create Note",
                tint = TascadeTheme.colors.onPrimary,
                modifier = Modifier.size(28.dp)
            )
        }
    }
}

@Composable
fun NoteCard(
    note: Note,
    folderName: String? = null,
    tags: List<Tag> = emptyList(),
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val offsetAnimation by animateDpAsState(
        targetValue = if (isPressed) 0.dp else (-4).dp,
        label = "NoteCardPress"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(TascadeTheme.colors.shadow)
            .clickable(
                onClick = onClick,
                interactionSource = interactionSource,
                indication = null
            )
    ) {
        Box(
            modifier = Modifier
                .offset(x = offsetAnimation, y = offsetAnimation)
                .background(TascadeTheme.colors.surface)
                .border(width = 2.dp, color = TascadeTheme.colors.border, shape = RectangleShape)
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = note.title.ifEmpty { "Untitled" },
                    color = TascadeTheme.colors.accent, // Deep Blue
                    fontSize = 24.sp,
                    fontFamily = BebasNeue,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(8.dp))
                val dateStr = remember(note.timestamp) {
                    java.text.SimpleDateFormat("dd MMM yyyy, hh:mm a", java.util.Locale.getDefault()).format(java.util.Date(note.timestamp))
                }
                Text(
                    text = dateStr,
                    color = TascadeTheme.colors.muted,
                    fontSize = 12.sp
                )
                if (tags.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(text = tags.joinToString("  ") { "#${it.name.uppercase()}" }, color = TascadeTheme.colors.accent, fontSize = 16.sp, fontFamily = BebasNeue, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                if (folderName != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(text = "FOLDER: $folderName", color = TascadeTheme.colors.accent, fontSize = 16.sp, fontFamily = BebasNeue, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

/** Swipe either way to delete. The red background carries a black border so it matches the cards. */
@Composable
fun SwipeToDeleteBox(onDelete: () -> Unit, content: @Composable () -> Unit) {
    val state = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value != SwipeToDismissBoxValue.Settled) onDelete()
            value != SwipeToDismissBoxValue.Settled
        }
    )
    SwipeToDismissBox(
        state = state,
        backgroundContent = {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(TascadeTheme.colors.danger)
                    .border(width = 2.dp, color = TascadeTheme.colors.border, shape = RectangleShape)
                    .padding(horizontal = 24.dp),
                contentAlignment = if (state.dismissDirection == SwipeToDismissBoxValue.StartToEnd)
                    Alignment.CenterStart else Alignment.CenterEnd
            ) {
                Icon(Icons.Default.Delete, contentDescription = "Delete note", tint = TascadeTheme.colors.onPrimary, modifier = Modifier.size(32.dp))
            }
        },
        content = { content() }
    )
}
/** Chips: ALL, UNFILED, one per folder, + FOLDER. A selected folder also shows RENAME and DELETE. */
@Composable
fun FolderFilterBar(
    folders: List<Folder>,
    filter: FolderFilter,
    onFilterChange: (FolderFilter) -> Unit,
    onNewFolder: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(TascadeTheme.colors.background)
            .border(width = 2.dp, color = TascadeTheme.colors.border)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            NeoChip("ALL", filter == FolderFilter.All, { onFilterChange(FolderFilter.All) })
            NeoChip("UNFILED", filter == FolderFilter.Unfiled, { onFilterChange(FolderFilter.Unfiled) })
            folders.forEach { f ->
                NeoChip(f.name.uppercase(), (filter as? FolderFilter.InFolder)?.id == f.id, { onFilterChange(FolderFilter.InFolder(f.id)) })
            }
            NeoChip("+ FOLDER", false, onNewFolder)
        }
        if (filter is FolderFilter.InFolder) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                NeoChip("RENAME", false, onRename)
                NeoChip("DELETE FOLDER", false, onDelete, selectedColor = TascadeTheme.colors.danger)
            }
        }
    }
}
/** One-tag filter row. Tapping the selected tag clears the filter. Hidden while no tags exist. */
@Composable
fun TagFilterBar(tags: List<Tag>, selectedTagId: Int?, onSelect: (Int?) -> Unit) {
    if (tags.isEmpty()) return
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(TascadeTheme.colors.background)
            .border(width = 2.dp, color = TascadeTheme.colors.border)
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        tags.forEach { tag ->
            NeoChip("#" + tag.name.uppercase(), selectedTagId == tag.id, { onSelect(if (selectedTagId == tag.id) null else tag.id) })
        }
    }
}
