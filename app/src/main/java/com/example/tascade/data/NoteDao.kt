package com.example.tascade.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.example.tascade.model.DeletedNote
import com.example.tascade.model.Folder
import com.example.tascade.model.HistorySummary
import com.example.tascade.model.Note
import com.example.tascade.model.NoteTagCrossRef
import com.example.tascade.model.NoteVersion
import com.example.tascade.model.Tag
import kotlinx.coroutines.flow.Flow

/** Versions kept per note. Older ones are pruned. */
const val MAX_NOTE_VERSIONS = 20
/** How long a deleted note stays recoverable. */
const val DELETED_NOTE_RETENTION_MS = 30L * 24 * 60 * 60 * 1000

// History SQL is kept as plain strings so JVM tests can run the exact same statements.

/** Saves the stored note as a version, but only if the new text really differs. */
const val ARCHIVE_VERSION_SQL =
    "INSERT INTO note_versions (noteId, title, content, timestamp, savedAt) " +
    "SELECT id, title, content, timestamp, :now FROM notes_table " +
    "WHERE id = :id AND (title != :newTitle OR content != :newContent)"

const val PRUNE_VERSIONS_SQL =
    "DELETE FROM note_versions WHERE noteId = :noteId AND id NOT IN " +
    "(SELECT id FROM note_versions WHERE noteId = :noteId ORDER BY id DESC LIMIT $MAX_NOTE_VERSIONS)"

const val ARCHIVE_DELETED_SQL =
    "INSERT OR REPLACE INTO deleted_notes (noteId, title, content, timestamp, folderId, tagIds, deletedAt) " +
    "SELECT id, title, content, timestamp, folderId, " +
    "COALESCE((SELECT group_concat(tagId) FROM note_tag_cross_ref WHERE noteId = notes_table.id), ''), :now " +
    "FROM notes_table WHERE id = :id"

/** Re-creates the note with its old id. A folder that no longer exists becomes null. Never overwrites a live note. */
const val RESTORE_DELETED_SQL =
    "INSERT OR IGNORE INTO notes_table (id, title, content, timestamp, folderId) " +
    "SELECT noteId, title, content, timestamp, (SELECT id FROM folders_table WHERE id = deleted_notes.folderId) " +
    "FROM deleted_notes WHERE noteId = :noteId"

const val PURGE_DELETED_SQL = "DELETE FROM deleted_notes WHERE deletedAt < :cutoff"

/** Versions whose note is neither live nor recoverable are dropped. */
const val PURGE_ORPHAN_VERSIONS_SQL =
    "DELETE FROM note_versions WHERE noteId NOT IN (SELECT id FROM notes_table) " +
    "AND noteId NOT IN (SELECT noteId FROM deleted_notes)"

@Dao
interface NoteDao {    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNote(note: Note): Long

    @Update
    suspend fun updateNote(note: Note)

    @Delete
    suspend fun deleteNote(note: Note)

    @Query("SELECT * FROM notes_table ORDER BY timestamp DESC")
    fun getAllNotes(): Flow<List<Note>>

    @Query("SELECT * FROM folders_table ORDER BY name COLLATE NOCASE ASC, id ASC")
    fun getAllFolders(): Flow<List<Folder>>

    @Insert
    suspend fun insertFolder(folder: Folder): Long

    @Query("UPDATE folders_table SET name = :name WHERE id = :id")
    suspend fun renameFolder(id: Int, name: String)

    /** Notes in the folder keep existing: the foreign key sets their folderId to NULL. */
    @Query("DELETE FROM folders_table WHERE id = :id")
    suspend fun deleteFolder(id: Int)

    @Query("SELECT * FROM tags_table ORDER BY name COLLATE NOCASE ASC, id ASC")
    fun getAllTags(): Flow<List<Tag>>

    @Query("SELECT * FROM note_tag_cross_ref")
    fun getAllNoteTagRefs(): Flow<List<NoteTagCrossRef>>

    @Query("INSERT OR IGNORE INTO tags_table (name) VALUES (:name)")
    suspend fun insertTagIgnore(name: String)

    @Query("SELECT id FROM tags_table WHERE name = :name COLLATE NOCASE")
    suspend fun findTagId(name: String): Int?

    @Query("SELECT tagId FROM note_tag_cross_ref WHERE noteId = :noteId")
    suspend fun getTagIdsForNote(noteId: Int): List<Int>

    @Query("DELETE FROM note_tag_cross_ref WHERE noteId = :noteId")
    suspend fun clearTagsForNote(noteId: Int)

    /** Skips tag ids that no longer exist, so a stale id cannot violate the foreign key. */
    @Query("INSERT OR IGNORE INTO note_tag_cross_ref (noteId, tagId) SELECT :noteId, id FROM tags_table WHERE id IN (:tagIds)")
    suspend fun addTagsToNote(noteId: Int, tagIds: List<Int>)

    @Query("SELECT * FROM notes_table WHERE id = :id")
    suspend fun getNote(id: Int): Note?

    @Query(ARCHIVE_VERSION_SQL)
    suspend fun archiveVersion(id: Int, newTitle: String, newContent: String, now: Long)

    @Query(PRUNE_VERSIONS_SQL)
    suspend fun pruneVersions(noteId: Int)

    /** Overwrites the note and keeps what it said before as a version. */
    @Transaction
    suspend fun updateNoteWithHistory(note: Note, now: Long) {
        archiveVersion(note.id, note.title, note.content, now)
        pruneVersions(note.id)
        updateNote(note)
    }

    @Query("SELECT * FROM note_versions WHERE id = :id")
    suspend fun getVersion(id: Int): NoteVersion?

    @Query("SELECT * FROM note_versions WHERE noteId = :noteId ORDER BY id DESC")
    fun getVersions(noteId: Int): Flow<List<NoteVersion>>

    @Query("SELECT noteId, COUNT(*) AS versionCount, MAX(savedAt) AS lastSavedAt FROM note_versions WHERE noteId IN (SELECT id FROM notes_table) GROUP BY noteId ORDER BY lastSavedAt DESC")
    fun getHistorySummaries(): Flow<List<HistorySummary>>

    /** Puts a version back. The text it replaces is archived first, so nothing is lost. */
    @Transaction
    suspend fun restoreVersion(versionId: Int, now: Long): Boolean {
        val version = getVersion(versionId) ?: return false
        val current = getNote(version.noteId) ?: return false
        updateNoteWithHistory(current.copy(title = version.title, content = version.content, timestamp = now), now)
        return true
    }

    @Query(ARCHIVE_DELETED_SQL)
    suspend fun archiveDeleted(id: Int, now: Long)

    /** Deletes the note but keeps it recoverable. */
    @Transaction
    suspend fun deleteNoteWithHistory(note: Note, now: Long) {
        archiveDeleted(note.id, now)
        deleteNote(note)
    }

    @Query("SELECT * FROM deleted_notes ORDER BY deletedAt DESC")
    fun getDeletedNotes(): Flow<List<DeletedNote>>

    @Query("SELECT tagIds FROM deleted_notes WHERE noteId = :noteId")
    suspend fun getDeletedTagIds(noteId: Int): String?

    @Query(RESTORE_DELETED_SQL)
    suspend fun restoreDeletedRow(noteId: Int)

    @Query("DELETE FROM deleted_notes WHERE noteId = :noteId")
    suspend fun removeDeletedRow(noteId: Int)

    /** Brings a deleted note back with its tags. False when it is not in the recovery list. */
    @Transaction
    suspend fun restoreDeletedNote(noteId: Int): Boolean {
        val tagIds = getDeletedTagIds(noteId) ?: return false
        restoreDeletedRow(noteId)
        val ids = tagIds.split(',').mapNotNull { it.trim().toIntOrNull() }
        if (ids.isNotEmpty()) addTagsToNote(noteId, ids)
        removeDeletedRow(noteId)
        return true
    }

    @Query(PURGE_DELETED_SQL)
    suspend fun purgeDeleted(cutoff: Long)

    @Query(PURGE_ORPHAN_VERSIONS_SQL)
    suspend fun purgeOrphanVersions()

    @Transaction
    suspend fun purgeExpired(now: Long) {
        purgeDeleted(now - DELETED_NOTE_RETENTION_MS)
        purgeOrphanVersions()
    }
}