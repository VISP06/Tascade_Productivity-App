package com.example.tascade.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent

/** Schedules one deadline notification per task. */
interface TaskReminders {
    /** Replaces any reminder for [taskId]. A deadline in the past schedules nothing. */
    fun schedule(taskId: Int, title: String, deadline: Long)
    fun cancel(taskId: Int)
}

object NoTaskReminders : TaskReminders {
    override fun schedule(taskId: Int, title: String, deadline: Long) = Unit
    override fun cancel(taskId: Int) = Unit
}

/** The reminder fires at the deadline. The request code is the task id, so each task has its own alarm. */
class AndroidTaskReminders(context: Context) : TaskReminders {
    private val appContext = context.applicationContext
    private val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    override fun schedule(taskId: Int, title: String, deadline: Long) {
        if (deadline <= System.currentTimeMillis()) {
            cancel(taskId)
            return
        }
        val pendingIntent = pendingIntent(taskId, title)
        if (AndroidPomodoroAlarms.canScheduleExact(appContext)) {
            try {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, deadline, pendingIntent)
                return
            } catch (_: SecurityException) {
                // Permission revoked between the check and the call. Fall back below.
            }
        }
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, deadline, pendingIntent)
    }

    override fun cancel(taskId: Int) {
        alarmManager.cancel(pendingIntent(taskId, ""))
    }

    private fun pendingIntent(taskId: Int, title: String): PendingIntent {
        val intent = Intent(appContext, TaskReminderReceiver::class.java)
            .setAction(TaskReminderReceiver.ACTION_REMINDER)
            .putExtra(TaskReminderReceiver.EXTRA_TASK_ID, taskId)
            .putExtra(TaskReminderReceiver.EXTRA_TITLE, title)
        return PendingIntent.getBroadcast(
            appContext,
            taskId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
