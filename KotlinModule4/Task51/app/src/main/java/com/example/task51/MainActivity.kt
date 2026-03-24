package com.example.task51

import android.Manifest
import android.app.AlarmManager
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow

data class ReminderUiState(
    val enabled: Boolean = false,
    val nextReminderText: String = "Следующее напоминание: не установлено",
    val info: String = "Напоминание выключено"
)

class MainActivity : ComponentActivity() {
    private val uiState = MutableStateFlow(ReminderUiState())

    private val notificationsPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { refreshState() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        refreshState()
        setContent {
            MaterialTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    val state by uiState.collectAsState()
                    ReminderScreen(
                        modifier = Modifier.padding(innerPadding),
                        state = state,
                        onToggle = {
                            if (state.enabled) disableReminder() else enableReminder()
                        }
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refreshState()
    }

    private fun enableReminder() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationsPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            return
        }

        val alarmManager = getSystemService(AlarmManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
            startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM))
            return
        }

        ReminderScheduler.scheduleReminder(this)
        refreshState()
    }

    private fun disableReminder() {
        ReminderScheduler.cancelReminder(this)
        refreshState()
    }

    private fun refreshState() {
        val enabled = ReminderPreferences.isEnabled(this)
        val nextTrigger = ReminderPreferences.getNextTriggerAt(this)
        uiState.value = ReminderUiState(
            enabled = enabled,
            nextReminderText = if (enabled && nextTrigger != null) {
                "Следующее напоминание: ${ReminderScheduler.formatTrigger(nextTrigger)}"
            } else {
                "Следующее напоминание: не установлено"
            },
            info = if (enabled) "Напоминание включено" else "Напоминание выключено"
        )
    }
}

@Composable
private fun ReminderScreen(
    modifier: Modifier = Modifier,
    state: ReminderUiState,
    onToggle: () -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically)
    ) {
        Text(
            text = "Напоминание о таблетке",
            style = MaterialTheme.typography.headlineSmall
        )

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = if (state.enabled) "● Включено" else "● Выключено",
                    color = if (state.enabled) Color(0xFF2E7D32) else Color.Gray,
                    style = MaterialTheme.typography.headlineSmall
                )
                Text(
                    text = state.nextReminderText,
                    style = MaterialTheme.typography.bodyLarge
                )
                Text(
                    text = state.info,
                    style = MaterialTheme.typography.bodyLarge
                )
            }
        }

        Button(
            onClick = onToggle,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (state.enabled) "Выключить напоминание" else "Включить напоминание")
        }
    }
}
