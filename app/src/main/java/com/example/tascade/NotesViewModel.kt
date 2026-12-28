package com.example.tascade

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.tascade.data.NoteRepository
import com.example.tascade.model.Folder
import com.example.tascade.model.Note
import com.example.tascade.model.NoteTagCrossRef
import com.example.tascade.model.Tag
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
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

/** Keeps only notes carrying [tagId]; null means no tag filter. */
fun List<Note>.filterByTag(tagId: Int?, refs: List<NoteTagCrossRef>): List<Note> {
    if (tagId == null) return this
    val ids = refs.filter { it.tagId == tagId }.map { it.noteId }.toSet()
    return filter { it.id in ids }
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

    val tags: StateFlow<List<Tag>> = repository.getAllTags()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val refs: StateFlow<List<NoteTagCrossRef>> = repository.getAllNoteTagRefs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _tagFilter = MutableStateFlow<Int?>(null)
    val tagFilter: StateFlow<Int?> = _tagFilter.asStateFlow()

    private val _folderFilter = MutableStateFlow<FolderFilter>(FolderFilter.All)
    val folderFilter: StateFlow<FolderFilter> = _folderFilter.asStateFlow()

    /** Notes after applying the folder filter. Detail/edit screens keep using [notes]. */
    val visibleNotes: StateFlow<List<Note>> = combine(notes, _folderFilter, _tagFilter, refs) { all, f, tag, r ->
        all.filterByFolder(f).filterByTag(tag, r)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    /** Tags of each note id, for cards and the editor. */
    val noteTags: StateFlow<Map<Int, List<Tag>>> = combine(tags, refs) { allTags, r ->
        val byId = allTags.associateBy { it.id }
        r.groupBy({ it.noteId }, { it.tagId }).mapValues { (_, ids) -> ids.mapNotNull { byId[it] } }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyMap())

    fun setTagFilter(tagId: Int?) { _tagFilter.value = tagId }

    /** Creates the tag if it does not exist (case-insensitive) and reports its id. */
    fun createTag(name: String, onCreated: (Int) -> Unit = {}) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch { onCreated(repository.createTag(clean)) }
    }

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

    fun addNote(title: String, content: String, folderId: Int? = null, tagIds: List<Int> = emptyList()) {
        val newNote = Note(
            title = title,
            content = content,
            timestamp = System.currentTimeMillis(),
            folderId = folderId
        )
        viewModelScope.launch {
            val id = repository.insertNote(newNote).toInt()
            repository.setNoteTags(id, tagIds)
        }
    }

    /**
     * Saves a note confirmed from the voice agent. A folder is reused when one with that name exists (ignoring case),
     * otherwise it is created. Tags are reused or created the same way.
     */
    fun addNoteFromVoice(title: String, content: String, folderName: String?, tagNames: List<String>) {
        viewModelScope.launch {
            val folderId = folderName?.trim()?.takeIf { it.isNotEmpty() }?.let { name ->
                suspend fun find() = repository.getAllFolders().first().firstOrNull { it.name.equals(name, ignoreCase = true) }?.id
                find() ?: run { repository.addFolder(name); find() }
            }
            val tagIds = tagNames.map { repository.createTag(it) }
            val id = repository.insertNote(
                Note(title = title, content = content, timestamp = System.currentTimeMillis(), folderId = folderId)
            ).toInt()
            repository.setNoteTags(id, tagIds)
        }
    }

    /** [tagIds] null leaves the note's tags unchanged. */
    fun updateNote(note: Note, tagIds: List<Int>? = null) {
        viewModelScope.launch {
            repository.updateNote(note)
            if (tagIds != null) repository.setNoteTags(note.id, tagIds)
        }
    }

    /** Brings a just-deleted note back from the recovery list: same id, content, folder and tags. */
    fun restoreNote(note: Note) {
        viewModelScope.launch {
            deleteJobs.remove(note.id)?.join()
            if (!repository.restoreDeletedNote(note.id)) {
                try {
                    repository.insertNote(note)
                } catch (e: android.database.sqlite.SQLiteConstraintException) {
                    repository.insertNote(note.copy(folderId = null))
                }
            }
        }
    }

    private val deleteJobs = mutableMapOf<Int, Job>()

    /** The note moves to the recovery list (kept 30 days) together with its tags. */
    fun deleteNote(note: Note) {
        deleteJobs[note.id] = viewModelScope.launch { repository.deleteNote(note) }
    }

    init {
        viewModelScope.launch { repository.purgeExpired() }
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




