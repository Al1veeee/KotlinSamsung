package com.example.task47

import android.app.Service
import android.content.Intent
import android.os.Binder
import android.os.IBinder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.random.Random

class RandomBoundService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var generatorJob: Job? = null
    val randomNumber = kotlinx.coroutines.flow.MutableStateFlow(0)

    private val binder = LocalBinder()

    override fun onBind(intent: Intent?): IBinder {
        startGeneratorIfNeeded()
        return binder
    }

    override fun onUnbind(intent: Intent?): Boolean {
        stopGenerator()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        stopGenerator()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun startGeneratorIfNeeded() {
        if (generatorJob?.isActive == true) return
        generatorJob = serviceScope.launch {
            while (isActive) {
                randomNumber.value = Random.nextInt(0, 101)
                delay(1_000)
            }
        }
    }

    private fun stopGenerator() {
        generatorJob?.cancel()
        generatorJob = null
    }

    inner class LocalBinder : Binder() {
        fun getService(): RandomBoundService = this@RandomBoundService
    }
}
