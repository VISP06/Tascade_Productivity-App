package com.example.tascade.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import com.example.tascade.MainActivity
import com.example.tascade.R
import com.example.tascade.data.TimerDataStore
import com.example.tascade.data.UiPreferences
import com.example.tascade.data.TodoDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

/** Home screen widget: today's tasks and timer controls. Controls open the app, which owns the timer. */
class TascadeWidgetProvider : AppWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == AppWidgetManager.ACTION_APPWIDGET_UPDATE) {
            val pending = goAsync()
            scope.launch {
                try { refreshNow(context) } finally { pending.finish() }
            }
        } else {
            super.onReceive(context, intent)
        }
    }

    companion object {
        const val ACTION_START = "com.example.tascade.widget.START"
        const val ACTION_PAUSE = "com.example.tascade.widget.PAUSE"
        const val ACTION_RESET = "com.example.tascade.widget.RESET"
        private const val MAX_TASKS = 5
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        private val taskViews = intArrayOf(R.id.widget_task_1, R.id.widget_task_2, R.id.widget_task_3, R.id.widget_task_4, R.id.widget_task_5)

        /** Redraws every placed widget. Safe to call from anywhere, does nothing if none is placed. */
        fun refresh(context: Context) {
            val app = context.applicationContext
            scope.launch { refreshNow(app) }
        }

        private suspend fun refreshNow(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, TascadeWidgetProvider::class.java))
            if (ids.isEmpty()) return
            val now = System.currentTimeMillis()
            val tasks = todaysTasks(TodoDatabase.getDatabase(context).todoDao().getAllTodos().first(), now, MAX_TASKS)
            val timer = TimerDataStore(context).savedStateFlow.first()
            val clock = DateFormat.getTimeInstance(DateFormat.SHORT)
            val line = timerLine(timer, now) { clock.format(Date(it)) }
            val running = line.contains("ends")

            val mode = UiPreferences(context).themeMode.first()
            val palette = widgetPalette(mode, isSystemDark(context))
            val views = RemoteViews(context.packageName, R.layout.widget_tascade)
            views.setInt(R.id.widget_root, "setBackgroundResource", palette.backgroundRes)
            views.setInt(R.id.widget_toggle, "setBackgroundResource", palette.toggleRes)
            views.setInt(R.id.widget_reset, "setBackgroundResource", palette.buttonRes)
            views.setTextColor(R.id.widget_title, palette.titleColor)
            views.setTextColor(R.id.widget_toggle, palette.toggleTextColor)
            views.setTextColor(R.id.widget_reset, palette.buttonTextColor)
            views.setTextColor(R.id.widget_timer, palette.textColor)
            views.setTextColor(R.id.widget_empty, palette.textColor)
            views.setTextViewText(R.id.widget_timer, line)
            views.setTextViewText(R.id.widget_toggle, if (running) "PAUSE" else "START")
            views.setOnClickPendingIntent(R.id.widget_toggle, command(context, if (running) ACTION_PAUSE else ACTION_START, 1))
            views.setOnClickPendingIntent(R.id.widget_reset, command(context, ACTION_RESET, 2))
            views.setOnClickPendingIntent(R.id.widget_root, command(context, null, 3))
            views.setViewVisibility(R.id.widget_empty, if (tasks.isEmpty()) View.VISIBLE else View.GONE)
            taskViews.forEachIndexed { i, id ->
                val task = tasks.getOrNull(i)
                if (task == null) {
                    views.setViewVisibility(id, View.GONE)
                } else {
                    val overdue = task.isOverdue(now)
                    views.setViewVisibility(id, View.VISIBLE)
                    views.setTextColor(id, palette.textColor)
                    views.setTextViewText(id, (if (overdue) "! " else "• ") + task.title)
                }
            }
            manager.updateAppWidget(ids, views)
        }

        private fun command(context: Context, action: String?, code: Int): PendingIntent {
            val intent = Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            if (action != null) intent.action = action
            return PendingIntent.getActivity(context, code, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        }
    }
}
