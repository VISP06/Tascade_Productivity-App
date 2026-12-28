package com.example.tascade.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "todo_table")
data class Todo(
    @PrimaryKey(autoGenerate = true)
    val id:Int = 0,
    val title:String,
    val isCompleted:Boolean,
    /** Deadline as epoch millis, or null when the task has none. */
    val deadline: Long? = null,
    @ColumnInfo(defaultValue = "NONE")
    val recurrence: Recurrence = Recurrence.NONE,
    /** Set once the next occurrence of a recurring task exists, so it is never created twice. */
    @ColumnInfo(defaultValue = "0")
    val nextCreated: Boolean = false,
    /** Optional longer text about the task. Null when there is none. */
    val description: String? = null
) {
    /** An uncompleted task whose deadline has passed. */
    fun isOverdue(now: Long): Boolean = !isCompleted && deadline != null && deadline < now
}

enum class Recurrence(val label: String) {
    NONE("Never"), DAILY("Daily"), WEEKLY("Weekly"), MONTHLY("Monthly")
}
