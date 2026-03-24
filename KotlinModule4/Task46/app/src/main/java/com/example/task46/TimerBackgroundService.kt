package com.example.task46

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

object TimerStateHolder {
    val status = kotlinx.coroutines.flow.MutableStateFlow("Введите время и запустите таймер")
}

class TimerBackgroundService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var timerJob: Job? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val seconds = intent?.getIntExtra(EXTRA_SECONDS, 0) ?: 0
        if (seconds <= 0) {
            TimerStateHolder.status.value = "Некорректное значение таймера"
            stopSelf(startId)
            return START_NOT_STICKY
        }

        createNotificationChannel()
        timerJob?.cancel()
        TimerStateHolder.status.value = "Таймер запущен на $seconds сек."
        timerJob = serviceScope.launch {
            delay(seconds * 1000L)
            showFinishedNotification()
            TimerStateHolder.status.value = "Таймер завершён"
            stopSelf(startId)
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        timerJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun showFinishedNotification() {
        notificationManager.notify(
            NOTIFICATION_ID,
            NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle("Таймер завершён!")
                .setContentText("Время вышло")
                .setAutoCancel(true)
                .build()
        )
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Timer notifications",
                NotificationManager.IMPORTANCE_DEFAULT
            )
            notificationManager.createNotificationChannel(channel)
        }
    }

    private val notificationManager: NotificationManager
        get() = getSystemService(NotificationManager::class.java)

    companion object {
        const val EXTRA_SECONDS = "extra_seconds"
        private const val CHANNEL_ID = "timer_background_channel"
        private const val NOTIFICATION_ID = 2001
    }
}
