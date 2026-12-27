package com.example.tascade.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * One completed work phase. endedAt is the moment the phase was due to end, so the same phase
 * can never be stored twice: the unique index makes a second insert a no-op.
 */
@Entity(tableName = "focus_session_table", indices = [Index(value = ["endedAt"], unique = true)])
data class FocusSession(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val startedAt: Long,
    val endedAt: Long,
    val durationSeconds: Int
)