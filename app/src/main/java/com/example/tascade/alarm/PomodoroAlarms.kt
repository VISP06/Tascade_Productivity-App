package com.example.tascade.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build

/** Schedules the end-of-work and end-of-break alarms. */
interface PomodoroAlarms {
    /** Replaces both alarms. A null time means that alarm is not scheduled. */
    fun schedule(workEndAt: Long?, breakEndAt: Long?)
    fun cancel()
}

object NoAlarms : PomodoroAlarms {
    override fun schedule(workEndAt: Long?, breakEndAt: Long?) = Unit
    override fun cancel() = Unit
}

class AndroidPomodoroAlarms(context: Context) : PomodoroAlarms {
    private val appContext = context.applicationContext
    private val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    override fun schedule(workEndAt: Long?, breakEndAt: Long?) {
        set(PomodoroAlarmReceiver.KIND_WORK_END, workEndAt)
        set(PomodoroAlarmReceiver.KIND_BREAK_END, breakEndAt)
    }

    override fun cancel() {
        set(PomodoroAlarmReceiver.KIND_WORK_END, null)
        set(PomodoroAlarmReceiver.KIND_BREAK_END, null)
    }

    private fun set(kind: Int, triggerAt: Long?) {
        val pendingIntent = pendingIntent(kind)
        if (triggerAt == null) {
            alarmManager.cancel(pendingIntent)
            return
        }
        if (canScheduleExact(appContext)) {
            try {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
                return
            } catch (_: SecurityException) {
                // Permission revoked between the check and the call. Fall back below.
            }
        }
        // Without exact-alarm access the alarm may fire a few minutes late, but still fires.
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
    }

    private fun pendingIntent(kind: Int): PendingIntent {
        val intent = Intent(appContext, PomodoroAlarmReceiver::class.java)
            .setAction(PomodoroAlarmReceiver.ACTION_ALARM)
            .putExtra(PomodoroAlarmReceiver.EXTRA_KIND, kind)
        return PendingIntent.getBroadcast(
            appContext,
            kind,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    companion object {
        fun canScheduleExact(context: Context): Boolean {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
            val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            return am.canScheduleExactAlarms()
        }
    }
}
