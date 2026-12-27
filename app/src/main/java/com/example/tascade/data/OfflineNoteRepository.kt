package com.example.tascade.data

import com.example.tascade.model.Folder
import com.example.tascade.model.Note
import kotlinx.coroutines.flow.Flow

class OfflineNoteRepository(private val noteDao: NoteDao) : NoteRepository {
    override fun getAllNotes(): Flow<List<Note>> = noteDao.getAllNotes()
    override suspend fun insertNote(note: Note) = noteDao.insertNote(note)
    override suspend fun updateNote(note: Note) = noteDao.updateNote(note)
    override suspend fun deleteNote(note: Note) = noteDao.deleteNote(note)
    override fun getAllFolders(): Flow<List<Folder>> = noteDao.getAllFolders()
    override suspend fun addFolder(name: String) { noteDao.insertFolder(Folder(name = name)) }
    override suspend fun renameFolder(id: Int, name: String) = noteDao.renameFolder(id, name)
    override suspend fun deleteFolder(id: Int) = noteDao.deleteFolder(id)
}

