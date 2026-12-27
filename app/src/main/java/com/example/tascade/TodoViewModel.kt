package com.example.tascade

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.tascade.data.TodoRepository
import com.example.tascade.model.Todo
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch


/** Returns the trimmed title, or null when it is blank. */
internal fun normalizeTaskTitle(input: String): String? = input.trim().ifEmpty { null }

class TodoViewModel(private val repository: TodoRepository): ViewModel() {

    //we need the list returned to us from the database in Stateflow<todo> format and not in Flow<Todo>
    val todos: StateFlow<List<Todo>> = repository.getAllTodos()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    //the database work must run in the background and we achieve this using coroutines, the actual insertion is handled by a background worker
    fun addTodo(titleInput:String, deadline: Long? = null){
        val title = normalizeTaskTitle(titleInput) ?: return
        val newTask = Todo(
            title = title,
            isCompleted = false,
            deadline = deadline
        )
        viewModelScope.launch{
            repository.insertTodo(newTask)
        }
    }

    fun deleteTodo(task: Todo) {
        viewModelScope.launch {
            repository.deleteTodo(task)
        }
    }

    /** Changes title and deadline. A blank title is rejected and nothing changes. */
    fun editTask(task: Todo, titleInput: String, deadline: Long?) {
        val title = normalizeTaskTitle(titleInput) ?: return
        viewModelScope.launch {
            repository.updateDetails(task.id, title, deadline)
        }
    }

    fun updateTask(task:Todo){
        val clonedTask = task.copy(isCompleted = !task.isCompleted)
        viewModelScope.launch {
            repository.updateTodo(clonedTask)
        }
    }
}

class TodoViewModelFactory(private val repository: TodoRepository) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(TodoViewModel::class.java)) {
            return TodoViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
