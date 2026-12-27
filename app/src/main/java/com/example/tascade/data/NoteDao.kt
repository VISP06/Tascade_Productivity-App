package com.example.tascade.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.tascade.model.Folder
import com.example.tascade.model.Note
import kotlinx.coroutines.flow.Flow

@Dao
interface NoteDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNote(note: Note)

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
}

