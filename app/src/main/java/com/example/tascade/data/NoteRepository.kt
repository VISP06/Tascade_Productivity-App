package com.example.tascade.data

import com.example.tascade.model.Folder
import com.example.tascade.model.Note
import com.example.tascade.model.NoteTagCrossRef
import com.example.tascade.model.Tag
import kotlinx.coroutines.flow.Flow

interface NoteRepository {
    fun getAllNotes(): Flow<List<Note>>
    suspend fun insertNote(note: Note): Long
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
}

