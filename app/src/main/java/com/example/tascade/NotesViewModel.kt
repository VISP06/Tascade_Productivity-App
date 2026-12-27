package com.example.tascade

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.tascade.data.NoteRepository
import com.example.tascade.model.Folder
import com.example.tascade.model.Note
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Which notes the list shows by folder. */
sealed interface FolderFilter {
    data object All : FolderFilter
    data object Unfiled : FolderFilter
    data class InFolder(val id: Int) : FolderFilter
}

fun List<Note>.filterByFolder(filter: FolderFilter): List<Note> = when (filter) {
    FolderFilter.All -> this
    FolderFilter.Unfiled -> filter { it.folderId == null }
    is FolderFilter.InFolder -> filter { it.folderId == filter.id }
}

class NotesViewModel(private val repository: NoteRepository) : ViewModel() {

    private val _isLoaded = MutableStateFlow(false)
    /** False until the database has delivered its first list, so screens can tell "loading" from "missing". */
    val isLoaded: StateFlow<Boolean> = _isLoaded.asStateFlow()

    val notes: StateFlow<List<Note>> = repository.getAllNotes()
        .onEach { _isLoaded.value = true }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    val folders: StateFlow<List<Folder>> = repository.getAllFolders()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _folderFilter = MutableStateFlow<FolderFilter>(FolderFilter.All)
    val folderFilter: StateFlow<FolderFilter> = _folderFilter.asStateFlow()

    /** Notes after applying the folder filter. Detail/edit screens keep using [notes]. */
    val visibleNotes: StateFlow<List<Note>> = combine(notes, _folderFilter) { all, f -> all.filterByFolder(f) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    fun setFolderFilter(filter: FolderFilter) { _folderFilter.value = filter }

    fun addFolder(name: String) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch { repository.addFolder(clean) }
    }

    fun renameFolder(id: Int, name: String) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch { repository.renameFolder(id, clean) }
    }

    /** Notes in the folder are kept and become unfiled (foreign key ON DELETE SET NULL). */
    fun deleteFolder(id: Int) {
        if ((_folderFilter.value as? FolderFilter.InFolder)?.id == id) _folderFilter.value = FolderFilter.All
        viewModelScope.launch { repository.deleteFolder(id) }
    }

    fun addNote(title: String, content: String, folderId: Int? = null) {
        val newNote = Note(
            title = title,
            content = content,
            timestamp = System.currentTimeMillis(),
            folderId = folderId
        )
        viewModelScope.launch {
            repository.insertNote(newNote)
        }
    }

    fun updateNote(note: Note) {
        viewModelScope.launch {
            repository.updateNote(note)
        }
    }

    /** Re-inserts a deleted note with its original id and content (insert replaces on conflict). */
    fun restoreNote(note: Note) {
        viewModelScope.launch {
            try {
                repository.insertNote(note)
            } catch (e: android.database.sqlite.SQLiteConstraintException) {
                // Its folder was deleted after the note was; restore it unfiled instead of losing it.
                repository.insertNote(note.copy(folderId = null))
            }
        }
    }

    fun deleteNote(note: Note) {
        viewModelScope.launch {
            repository.deleteNote(note)
        }
    }
}

class NotesViewModelFactory(private val repository: NoteRepository) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(NotesViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return NotesViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}



