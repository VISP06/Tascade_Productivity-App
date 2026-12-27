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
import com.example.tascade.sound.Sound
import com.example.tascade.sound.SoundManager

/**
 * Fires at the end of a work or break session, including when the app is closed.
 * This is the only place that plays the alarm. The notification channel is silent,
 * so the sound is never doubled.
 */
class PomodoroAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_ALARM) return
        val kind = intent.getIntExtra(EXTRA_KIND, KIND_WORK_END)
        SoundManager.get(context).play(Sound.POMODORO_ALARM)
        notify(context, kind)
    }

    private fun notify(context: Context, kind: Int) {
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
        val (title, text) = if (kind == KIND_WORK_END) {
            "Work session done" to "Time for a break."
        } else {
            "Break over" to "Ready for the next focus block?"
        }
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(text)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setSilent(true)
            .setAutoCancel(true)
            .setContentIntent(open)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
        } catch (_: SecurityException) {
            // Notification permission was revoked just now. The sound already played.
        }
    }

    companion object {
        const val ACTION_ALARM = "com.example.tascade.POMODORO_ALARM"
        const val EXTRA_KIND = "kind"
        const val KIND_WORK_END = 1
        const val KIND_BREAK_END = 2
        const val CHANNEL_ID = "pomodoro_alarm"
        private const val NOTIFICATION_ID = 4001

        fun ensureChannel(manager: NotificationManager) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
            if (manager.getNotificationChannel(CHANNEL_ID) != null) return
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Pomodoro timer", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "Alerts when a work or break session ends"
                    setSound(null, null)
                }
            )
        }
    }
}
