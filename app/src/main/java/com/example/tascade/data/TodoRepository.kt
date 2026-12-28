package com.example.tascade.data

import com.example.tascade.model.Recurrence
import com.example.tascade.model.Todo
import kotlinx.coroutines.flow.Flow

//this file acts as a layer between the database and the interface whose methods will be actually used by the codebase
//mainly used for easy testing and we also create offline/online version incase the app decides to expand and use cloud database. you won't have to alter any code just create an online version (ig)
interface TodoRepository {

    fun getAllTodos(): Flow<List<Todo>>

    /** Returns the new row id. */
    suspend fun insertTodo(task: Todo): Long

    suspend fun updateTodo(task: Todo)

    suspend fun deleteTodo(task: Todo)

    suspend fun getTodo(id: Int): Todo?

    suspend fun updateDetails(id: Int, title: String, deadline: Long?, recurrence: Recurrence = Recurrence.NONE, description: String? = null)

    /** Marks a task done or not done. Completing a recurring task returns its next occurrence, created at most once. */
    suspend fun setCompleted(id: Int, completed: Boolean, now: Long): Todo?
}
