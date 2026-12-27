package com.example.tascade.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.tascade.model.FocusSession
import kotlinx.coroutines.flow.Flow

@Dao
interface SessionDao {
    // The unique index on endedAt turns a repeated insert of the same phase into a no-op.
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSession(session: FocusSession)

    @Query("SELECT * FROM focus_session_table ORDER BY endedAt ASC")
    fun getAllSessions(): Flow<List<FocusSession>>

    @Query("SELECT * FROM focus_session_table WHERE endedAt >= :fromMillis ORDER BY endedAt ASC")
    fun getSessionsSince(fromMillis: Long): Flow<List<FocusSession>>
}