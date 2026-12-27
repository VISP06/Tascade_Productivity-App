package com.example.tascade

import com.example.tascade.alarm.TaskReminders
import com.example.tascade.model.Todo
import org.junit.Assert.assertEquals
import org.junit.Test

class TaskReminderSyncTest {
    private class Recorder : TaskReminders {
        val calls = mutableListOf<String>()
        override fun schedule(taskId: Int, title: String, deadline: Long) { calls += "schedule $taskId $title $deadline" }
        override fun cancel(taskId: Int) { calls += "cancel $taskId" }
    }

    @Test
    fun openTaskWithDeadlineIsScheduled() {
        val r = Recorder()
        syncReminder(r, Todo(id = 3, title = "Pay rent", isCompleted = false, deadline = 1000L))
        assertEquals(listOf("schedule 3 Pay rent 1000"), r.calls)
    }

    @Test
    fun completedTaskIsCancelled() {
        val r = Recorder()
        syncReminder(r, Todo(id = 3, title = "Pay rent", isCompleted = true, deadline = 1000L))
        assertEquals(listOf("cancel 3"), r.calls)
    }

    @Test
    fun clearedDeadlineIsCancelled() {
        val r = Recorder()
        syncReminder(r, Todo(id = 4, title = "x", isCompleted = false, deadline = null))
        assertEquals(listOf("cancel 4"), r.calls)
    }
}
