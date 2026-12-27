package com.example.tascade.alarm

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.tascade.MainActivity
import com.example.tascade.R

/** Shows the "task is due" notification. Uses its own channel and never plays the pomodoro alarm. */
class TaskReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_REMINDER) return
        val taskId = intent.getIntExtra(EXTRA_TASK_ID, -1)
        if (taskId < 0) return
        val title = intent.getStringExtra(EXTRA_TITLE).orEmpty()
        notify(context, taskId, title)
    }

    private fun notify(context: Context, taskId: Int, title: String) {
        // Without the permission (Android 13+) there is nothing to show. Skip quietly.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        ensureChannel(manager)

        val open = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Task due")
            .setContentText(title)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(open)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_TAG, taskId, notification)
        } catch (_: SecurityException) {
            // Permission was revoked just now.
        }
    }

    companion object {
        const val ACTION_REMINDER = "com.example.tascade.TASK_DEADLINE"
        const val EXTRA_TASK_ID = "task_id"
        const val EXTRA_TITLE = "title"
        const val CHANNEL_ID = "task_deadlines"
        private const val NOTIFICATION_TAG = "task_deadline"

        fun ensureChannel(manager: NotificationManager) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
            if (manager.getNotificationChannel(CHANNEL_ID) != null) return
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Task deadlines", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "Reminds you when a task reaches its deadline"
                }
            )
        }
    }
}
