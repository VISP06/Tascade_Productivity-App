package com.example.tascade

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.tascade.data.DELETED_NOTE_RETENTION_MS
import com.example.tascade.data.NoteRepository
import com.example.tascade.model.DeletedNote
import com.example.tascade.model.NoteVersion
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** A live note that has saved versions, as shown on the profile page. */
data class HistoryRow(val noteId: Int, val title: String, val versionCount: Int, val lastSavedAt: Long)

private const val DAY_MS = 24L * 60 * 60 * 1000

/** Whole days left before a deleted note is purged. 0 means it goes within the day. */
fun daysLeftToRecover(deletedAt: Long, now: Long): Int {
    val left = deletedAt + DELETED_NOTE_RETENTION_MS - now
    return if (left <= 0) 0 else ((left + DAY_MS - 1) / DAY_MS).toInt()
}

class NoteHistoryViewModel(private val repository: NoteRepository) : ViewModel() {

    val deletedNotes: StateFlow<List<DeletedNote>> = repository.getDeletedNotes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val historyRows: StateFlow<List<HistoryRow>> =
        combine(repository.getHistorySummaries(), repository.getAllNotes()) { summaries, notes ->
            val titles = notes.associate { it.id to it.title }
            summaries.mapNotNull { s ->
                titles[s.noteId]?.let { HistoryRow(s.noteId, it, s.versionCount, s.lastSavedAt) }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    fun versions(noteId: Int): Flow<List<NoteVersion>> = repository.getVersions(noteId)

    /** [onDone] gets false when the note or version no longer exists. */
    fun restoreVersion(versionId: Int, onDone: (Boolean) -> Unit = {}) {
        viewModelScope.launch { onDone(repository.restoreVersion(versionId)) }
    }

    fun restoreDeleted(noteId: Int, onDone: (Boolean) -> Unit = {}) {
        viewModelScope.launch { onDone(repository.restoreDeletedNote(noteId)) }
    }

    init {
        viewModelScope.launch { repository.purgeExpired() }
    }
}

class NoteHistoryViewModelFactory(private val repository: NoteRepository) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(NoteHistoryViewModel::class.java)) {
            return NoteHistoryViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
