package com.example.tascade

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.tascade.alarm.NoTaskReminders
import com.example.tascade.alarm.TaskReminders
import com.example.tascade.data.TodoRepository
import com.example.tascade.model.Recurrence
import com.example.tascade.model.Todo
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch


/** Returns the trimmed title, or null when it is blank. */
internal fun normalizeTaskTitle(input: String): String? = input.trim().ifEmpty { null }

/** Returns the trimmed description, or null when it is blank. */
internal fun normalizeDescription(input: String?): String? = input?.trim()?.ifEmpty { null }

class TodoViewModel(
    private val repository: TodoRepository,
    private val reminders: TaskReminders = NoTaskReminders
): ViewModel() {

    //we need the list returned to us from the database in Stateflow<todo> format and not in Flow<Todo>
    val todos: StateFlow<List<Todo>> = repository.getAllTodos()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    //the database work must run in the background and we achieve this using coroutines, the actual insertion is handled by a background worker
    fun addTodo(titleInput:String, deadline: Long? = null, recurrence: Recurrence = Recurrence.NONE, description: String? = null){
        val title = normalizeTaskTitle(titleInput) ?: return
        val newTask = Todo(
            title = title,
            isCompleted = false,
            deadline = deadline,
            recurrence = recurrence,
            description = normalizeDescription(description)
        )
        viewModelScope.launch{
            val id = repository.insertTodo(newTask)
            if (id > 0) syncReminder(newTask.copy(id = id.toInt()))
        }
    }

    private fun syncReminder(task: Todo) = syncReminder(reminders, task)

    private val _editRequest = kotlinx.coroutines.flow.MutableStateFlow<Int?>(null)
    /** A task another part of the app (the voice assistant) asked to open for editing. */
    val editRequest: StateFlow<Int?> = _editRequest

    fun requestEdit(id: Int) { _editRequest.value = id }
    fun consumeEditRequest() { _editRequest.value = null }

    fun deleteTodo(task: Todo) {
        viewModelScope.launch {
            repository.deleteTodo(task)
            reminders.cancel(task.id)
        }
    }

    /** Changes title and deadline. A blank title is rejected and nothing changes. */
    fun editTask(task: Todo, titleInput: String, deadline: Long?, recurrence: Recurrence = task.recurrence, description: String? = task.description) {
        val title = normalizeTaskTitle(titleInput) ?: return
        viewModelScope.launch {
            val cleanDescription = normalizeDescription(description)
            repository.updateDetails(task.id, title, deadline, recurrence, cleanDescription)
            syncReminder(task.copy(title = title, deadline = deadline, recurrence = recurrence, description = cleanDescription))
        }
    }

    fun updateTask(task:Todo){
        val clonedTask = task.copy(isCompleted = !task.isCompleted)
        viewModelScope.launch {
            // Only the completion flag is written, so a stale copy cannot reset nextCreated.
            val next = repository.setCompleted(task.id, clonedTask.isCompleted, System.currentTimeMillis())
            syncReminder(clonedTask)
            if (next != null) syncReminder(next)
        }
    }
}

/** Schedules the reminder for an open task with a deadline, otherwise cancels it. */
internal fun syncReminder(reminders: TaskReminders, task: Todo) {
    val deadline = task.deadline
    if (!task.isCompleted && deadline != null) reminders.schedule(task.id, task.title, deadline)
    else reminders.cancel(task.id)
}

class TodoViewModelFactory(
    private val repository: TodoRepository,
    private val reminders: TaskReminders = NoTaskReminders
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(TodoViewModel::class.java)) {
            return TodoViewModel(repository, reminders) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
