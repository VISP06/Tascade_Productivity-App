package com.example.tascade.data

import com.example.tascade.model.DeletedNote
import com.example.tascade.model.Folder
import com.example.tascade.model.HistorySummary
import com.example.tascade.model.Note
import com.example.tascade.model.NoteTagCrossRef
import com.example.tascade.model.NoteVersion
import com.example.tascade.model.Tag
import kotlinx.coroutines.flow.Flow

interface NoteRepository {
    fun getAllNotes(): Flow<List<Note>>
    suspend fun insertNote(note: Note): Long
    /** Overwrites a saved note and keeps the previous text as a version. */
    suspend fun updateNote(note: Note)
    suspend fun deleteNote(note: Note)
    fun getAllFolders(): Flow<List<Folder>>
    suspend fun addFolder(name: String)
    suspend fun renameFolder(id: Int, name: String)
    suspend fun deleteFolder(id: Int)
    fun getAllTags(): Flow<List<Tag>>
    fun getAllNoteTagRefs(): Flow<List<NoteTagCrossRef>>
    /** Creates the tag if missing (case-insensitive) and returns its id. */
    suspend fun createTag(name: String): Int
    suspend fun getTagIdsForNote(noteId: Int): List<Int>
    /** Replaces the note's tags with [tagIds]. */
    suspend fun setNoteTags(noteId: Int, tagIds: List<Int>)

    /** Versions of a note, newest first. At most [MAX_NOTE_VERSIONS]. */
    fun getVersions(noteId: Int): Flow<List<NoteVersion>>
    fun getHistorySummaries(): Flow<List<HistorySummary>>
    /** Restores a version. The current text is saved as a version first. False if the note or version is gone. */
    suspend fun restoreVersion(versionId: Int): Boolean
    /** Deleted notes still inside the recovery window, newest first. */
    fun getDeletedNotes(): Flow<List<DeletedNote>>
    /** Brings a deleted note back (same id, tags, folder if it still exists). False if it is not recoverable. */
    suspend fun restoreDeletedNote(noteId: Int): Boolean
    /** Drops deleted notes older than the retention window and history nobody can reach. */
    suspend fun purgeExpired(now: Long = System.currentTimeMillis())
}