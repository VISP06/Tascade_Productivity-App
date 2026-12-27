package com.example.tascade.data

import com.example.tascade.model.Folder
import com.example.tascade.model.Note
import kotlinx.coroutines.flow.Flow

interface NoteRepository {
    fun getAllNotes(): Flow<List<Note>>
    suspend fun insertNote(note: Note)
    suspend fun updateNote(note: Note)
    suspend fun deleteNote(note: Note)
    fun getAllFolders(): Flow<List<Folder>>
    suspend fun addFolder(name: String)
    suspend fun renameFolder(id: Int, name: String)
    suspend fun deleteFolder(id: Int)
}

