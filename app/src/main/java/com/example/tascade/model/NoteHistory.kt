package com.example.tascade.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * An earlier version of a note, saved when a saved note's title or content was overwritten.
 * There is no foreign key to notes_table on purpose: history outlives a deleted note until it is purged.
 */
@Entity(tableName = "note_versions", indices = [Index("noteId")])
data class NoteVersion(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val noteId: Int,
    val title: String,
    val content: String,
    /** When this version was last edited (the note's timestamp at that time). */
    val timestamp: Long,
    /** When it was replaced by a newer version. */
    val savedAt: Long
)

/** A deleted note kept for recovery. [tagIds] is a comma separated list of the tag ids it had. */
@Entity(tableName = "deleted_notes", indices = [Index("noteId", unique = true)])
data class DeletedNote(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val noteId: Int,
    val title: String,
    val content: String,
    val timestamp: Long,
    val folderId: Int?,
    val tagIds: String,
    val deletedAt: Long
)

/** How many versions a live note has, for the profile page. */
data class HistorySummary(val noteId: Int, val versionCount: Int, val lastSavedAt: Long)
