package com.example.task51

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object ReminderScheduler {
    fun scheduleReminder(context: Context) {
        val triggerAt = calculateNextTrigger()
        val alarmManager = context.getSystemService(AlarmManager::class.java)
        alarmManager.setExactAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            triggerAt,
            reminderPendingIntent(context)
        )
        ReminderPreferences.save(context, enabled = true, nextTriggerAt = triggerAt)
    }

    fun cancelReminder(context: Context) {
        val alarmManager = context.getSystemService(AlarmManager::class.java)
        alarmManager.cancel(reminderPendingIntent(context))
        ReminderPreferences.save(context, enabled = false, nextTriggerAt = null)
    }

    fun restoreReminder(context: Context) {
        if (ReminderPreferences.isEnabled(context)) {
            scheduleReminder(context)
        }
    }

    fun formatTrigger(triggerAt: Long): String {
        val now = Calendar.getInstance()
        val trigger = Calendar.getInstance().apply { timeInMillis = triggerAt }
        val prefix = if (
            now.get(Calendar.YEAR) == trigger.get(Calendar.YEAR) &&
            now.get(Calendar.DAY_OF_YEAR) == trigger.get(Calendar.DAY_OF_YEAR)
        ) {
            "сегодня"
        } else {
            "завтра"
        }
        val time = SimpleDateFormat("HH:mm", Locale("ru")).format(Date(triggerAt))
        return "$prefix в $time"
    }

    private fun calculateNextTrigger(): Long {
        return Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 20)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }.timeInMillis
    }

    fun reminderPendingIntent(context: Context): PendingIntent {
        return PendingIntent.getBroadcast(
            context,
            5100,
            Intent(context, ReminderReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
