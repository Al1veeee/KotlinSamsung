package com.example.task51

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val manager = context.getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    "Tablet reminder",
                    NotificationManager.IMPORTANCE_DEFAULT
                )
            )
        }

        manager.notify(
            NOTIFICATION_ID,
            NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("Время принять таблетку!")
                .setContentText("Ежедневное напоминание на 20:00")
                .setAutoCancel(true)
                .build()
        )

        ReminderScheduler.scheduleReminder(context)
    }

    companion object {
        private const val CHANNEL_ID = "tablet_reminder_channel"
        private const val NOTIFICATION_ID = 5101
    }
}
