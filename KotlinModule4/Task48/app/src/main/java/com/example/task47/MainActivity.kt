package com.example.task47

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Bundle
import android.os.IBinder
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import com.example.task47.ui.theme.Task47Theme
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val latestNumber = MutableStateFlow<Int?>(null)
    private val isBound = MutableStateFlow(false)
    private var service: RandomBoundService? = null
    private var collectorJob: Job? = null

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            val localBinder = binder as? RandomBoundService.LocalBinder ?: return
            service = localBinder.getService()
            isBound.value = true
            collectorJob?.cancel()
            collectorJob = lifecycleScope.launch {
                service?.randomNumber?.collect { value ->
                    latestNumber.value = value
                }
            }
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            collectorJob?.cancel()
            collectorJob = null
            service = null
            isBound.value = false
            latestNumber.value = null
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            Task47Theme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    val number by latestNumber.asStateFlow().collectAsState()
                    val bound by isBound.asStateFlow().collectAsState()
                    RandomNumberScreen(
                        modifier = Modifier.padding(innerPadding),
                        currentNumber = number,
                        isBound = bound,
                        onBindClick = ::bindRandomService,
                        onUnbindClick = ::unbindRandomService
                    )
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        if (isBound.value) {
            unbindRandomService()
        }
    }

    private fun bindRandomService() {
        if (isBound.value) return
        bindService(
            Intent(this, RandomBoundService::class.java),
            connection,
            Context.BIND_AUTO_CREATE
        )
    }

    private fun unbindRandomService() {
        if (!isBound.value) return
        collectorJob?.cancel()
        collectorJob = null
        unbindService(connection)
        service = null
        isBound.value = false
        latestNumber.value = null
    }
}

@Composable
private fun RandomNumberScreen(
    modifier: Modifier = Modifier,
    currentNumber: Int? = null,
    isBound: Boolean = false,
    onBindClick: () -> Unit = {},
    onUnbindClick: () -> Unit = {}
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Задание 7: bind-service",
            style = MaterialTheme.typography.headlineSmall
        )

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = currentNumber?.toString() ?: "--",
                    fontSize = 56.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (isBound) "Сервис подключён и обновляет число каждую секунду" else "Сервис не подключён",
                    style = MaterialTheme.typography.bodyLarge
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Button(
                onClick = onBindClick,
                enabled = !isBound,
                modifier = Modifier.weight(1f)
            ) {
                Text("Подключиться")
            }
            Button(
                onClick = onUnbindClick,
                enabled = isBound,
                modifier = Modifier.weight(1f)
            ) {
                Text("Отключиться")
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun RandomNumberScreenPreview() {
    Task47Theme {
        RandomNumberScreen(currentNumber = 42, isBound = true)
    }
}

