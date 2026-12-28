package com.example.tascade.data

import com.example.tascade.model.Recurrence
import com.example.tascade.model.Todo
import kotlinx.coroutines.flow.Flow


class OfflineTodoRepository(private val todoDao: TodoDao): TodoRepository {

    override fun getAllTodos(): Flow<List<Todo>> = todoDao.getAllTodos()

    override suspend fun updateTodo(task: Todo) = todoDao.updateTodo(task)

    override suspend fun insertTodo(task: Todo): Long = todoDao.insertTodo(task)

    override suspend fun deleteTodo(task: Todo) = todoDao.deleteTodo(task)

    override suspend fun getTodo(id: Int): Todo? = todoDao.getTodo(id)

    override suspend fun updateDetails(id: Int, title: String, deadline: Long?, recurrence: Recurrence, description: String?) =
        todoDao.updateDetails(id, title, deadline, recurrence, description)

    override suspend fun setCompleted(id: Int, completed: Boolean, now: Long): Todo? =
        if (completed) todoDao.completeTask(id, now) else { todoDao.setCompleted(id, false); null }
}

