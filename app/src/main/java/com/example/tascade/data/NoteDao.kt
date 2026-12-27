package com.example.tascade.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.tascade.model.Folder
import com.example.tascade.model.Note
import com.example.tascade.model.NoteTagCrossRef
import com.example.tascade.model.Tag
import kotlinx.coroutines.flow.Flow

@Dao
interface NoteDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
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
}

