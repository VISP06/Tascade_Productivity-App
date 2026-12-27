package com.example.tascade.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.tascade.data.TodoDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Alarms are cleared by a reboot or an app update, so schedule them again from the database. */
class TaskBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED && intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val appContext = context.applicationContext
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val reminders = AndroidTaskReminders(appContext)
                TodoDatabase.getDatabase(appContext).todoDao()
                    .getUpcomingDeadlines(System.currentTimeMillis())
                    .forEach { task -> reminders.schedule(task.id, task.title, task.deadline ?: return@forEach) }
            } finally {
                pending.finish()
            }
        }
    }
}
