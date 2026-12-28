package com.example.tascade.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import com.example.tascade.model.Todo
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.example.tascade.model.Recurrence
import com.example.tascade.util.nextOccurrence
import kotlinx.coroutines.flow.Flow

/** Claims the right to create the next occurrence. Plain string so a JVM test can run it. */
const val CLAIM_NEXT_OCCURRENCE_SQL =
    "UPDATE todo_table SET nextCreated = 1 WHERE id = :id AND nextCreated = 0 AND recurrence != 'NONE'"

//Data Access Object is basically an interface which defines a set of methods used to interact with the database
@Dao
interface TodoDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTodo(todo: Todo): Long

    @Delete
    suspend fun deleteTodo(todo: Todo)

    @Update
    suspend fun updateTodo(todo:Todo)

    /** Changes only title, deadline and recurrence, so a stale copy of the task cannot overwrite its completion state. */
    @Query("UPDATE todo_table SET title = :title, deadline = :deadline, recurrence = :recurrence, description = :description WHERE id = :id")
    suspend fun updateDetails(id: Int, title: String, deadline: Long?, recurrence: Recurrence, description: String?)

    @Query("UPDATE todo_table SET isCompleted = :completed WHERE id = :id")
    suspend fun setCompleted(id: Int, completed: Boolean)

    @Query("SELECT * FROM todo_table WHERE id = :id")
    suspend fun getTodo(id: Int): Todo?

    /** Returns 1 the first time it runs for a recurring task, 0 after that. */
    @Query(CLAIM_NEXT_OCCURRENCE_SQL)
    suspend fun claimNextOccurrence(id: Int): Int

    /**
     * Marks the task done and, for a recurring task, inserts its next occurrence exactly once.
     * The claim and the insert run in one transaction, so a crash cannot leave the flag set without the row.
     * Returns the new occurrence, or null if none was created.
     */
    @Transaction
    suspend fun completeTask(id: Int, completedAt: Long): Todo? {
        setCompleted(id, true)
        if (claimNextOccurrence(id) == 0) return null
        val task = getTodo(id) ?: return null
        val next = nextOccurrence(task, completedAt) ?: return null
        return next.copy(id = insertTodo(next).toInt())
    }

    /** Uncompleted tasks whose deadline is still ahead; used to rebuild alarms after a reboot. */
    @Query("SELECT * FROM todo_table WHERE isCompleted = 0 AND deadline IS NOT NULL AND deadline > :now")
    suspend fun getUpcomingDeadlines(now: Long): List<Todo>

    //in old code, we used _todos.sortBy{it.isCompleted} but we don't do that here instead we just change the way in which we receive the list
    //we get the list ordered in ascending order according to isCompleted
    @Query("SELECT * FROM todo_table ORDER BY isCompleted ASC")
    fun getAllTodos(): Flow<List<Todo>>
    // Because of the Flow return type, Room also runs the query on the background thread. You don't need to explicitly make it a suspend function and call it inside a coroutine scope.
}
