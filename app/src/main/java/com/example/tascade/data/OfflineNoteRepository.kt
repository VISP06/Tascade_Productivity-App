package com.example.tascade.data

import com.example.tascade.model.DeletedNote
import com.example.tascade.model.Folder
import com.example.tascade.model.HistorySummary
import com.example.tascade.model.Note
import com.example.tascade.model.NoteTagCrossRef
import com.example.tascade.model.NoteVersion
import com.example.tascade.model.Tag
import kotlinx.coroutines.flow.Flow

class OfflineNoteRepository(private val noteDao: NoteDao) : NoteRepository {
    override fun getAllNotes(): Flow<List<Note>> = noteDao.getAllNotes()
    override suspend fun insertNote(note: Note): Long = noteDao.insertNote(note)
    override suspend fun updateNote(note: Note) = noteDao.updateNoteWithHistory(note, System.currentTimeMillis())
    override suspend fun deleteNote(note: Note) = noteDao.deleteNoteWithHistory(note, System.currentTimeMillis())
    override fun getAllFolders(): Flow<List<Folder>> = noteDao.getAllFolders()
    override suspend fun addFolder(name: String) { noteDao.insertFolder(Folder(name = name)) }
    override suspend fun renameFolder(id: Int, name: String) = noteDao.renameFolder(id, name)
    override suspend fun deleteFolder(id: Int) = noteDao.deleteFolder(id)
    override fun getAllTags(): Flow<List<Tag>> = noteDao.getAllTags()
    override fun getAllNoteTagRefs(): Flow<List<NoteTagCrossRef>> = noteDao.getAllNoteTagRefs()
    override suspend fun createTag(name: String): Int {
        noteDao.insertTagIgnore(name)
        return noteDao.findTagId(name)!!
    }
    override suspend fun getTagIdsForNote(noteId: Int): List<Int> = noteDao.getTagIdsForNote(noteId)
    override suspend fun setNoteTags(noteId: Int, tagIds: List<Int>) {
        noteDao.clearTagsForNote(noteId)
        if (tagIds.isNotEmpty()) noteDao.addTagsToNote(noteId, tagIds)
    }
    override fun getVersions(noteId: Int): Flow<List<NoteVersion>> = noteDao.getVersions(noteId)
    override fun getHistorySummaries(): Flow<List<HistorySummary>> = noteDao.getHistorySummaries()
    override suspend fun restoreVersion(versionId: Int): Boolean = noteDao.restoreVersion(versionId, System.currentTimeMillis())
    override fun getDeletedNotes(): Flow<List<DeletedNote>> = noteDao.getDeletedNotes()
    override suspend fun restoreDeletedNote(noteId: Int): Boolean = noteDao.restoreDeletedNote(noteId)
    override suspend fun purgeExpired(now: Long) = noteDao.purgeExpired(now)
}