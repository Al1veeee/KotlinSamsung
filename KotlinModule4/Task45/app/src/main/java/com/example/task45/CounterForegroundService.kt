package com.example.task45

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo // Import this
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

object CounterStateHolder {
    val elapsedSeconds = kotlinx.coroutines.flow.MutableStateFlow(0)
}

class CounterForegroundService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var counterJob: Job? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopCounter()
            return START_NOT_STICKY
        }

        if (counterJob?.isActive == true) {
            return START_STICKY
        }

        // FIXED: Added check for Android Q+ to include the Service Type
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                buildNotification(CounterStateHolder.elapsedSeconds.value),
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            startForeground(
                NOTIFICATION_ID,
                buildNotification(CounterStateHolder.elapsedSeconds.value)
            )
        }

        counterJob = serviceScope.launch {
            while (isActive) {
                delay(1_000)
                val nextValue = CounterStateHolder.elapsedSeconds.value + 1
                CounterStateHolder.elapsedSeconds.value = nextValue
                notificationManager.notify(NOTIFICATION_ID, buildNotification(nextValue))
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        stopCounter(resetCounter = true)
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun stopCounter(resetCounter: Boolean = true) {
        counterJob?.cancel()
        counterJob = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
        if (resetCounter) {
            CounterStateHolder.elapsedSeconds.value = 0
        }
    }

    private fun buildNotification(seconds: Int): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Счётчик времени")
            .setContentText("Прошло $seconds секунд")
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE) // Optional: shows notification instantly
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Foreground counter",
                NotificationManager.IMPORTANCE_LOW
            )
            notificationManager.createNotificationChannel(channel)
        }
    }

    private val notificationManager: NotificationManager
        get() = getSystemService(NotificationManager::class.java)

    companion object {
        const val ACTION_START = "com.example.task45.action.START"
        const val ACTION_STOP = "com.example.task45.action.STOP"
        private const val CHANNEL_ID = "counter_foreground_channel"
        private const val NOTIFICATION_ID = 1001
    }
}