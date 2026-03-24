package com.example.task49

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.work.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

data class WeatherUiState(
    val status: String = "Нажмите кнопку, чтобы собрать прогноз",
    val isRunning: Boolean = false,
    val result: String = ""
)

class MainActivity : ComponentActivity() {

    private val uiState = MutableStateFlow(WeatherUiState())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        observeWork()

        setContent {
            MaterialTheme {
                val state by uiState.collectAsState()

                Scaffold(modifier = Modifier.fillMaxSize()) { padding ->
                    WeatherScreen(
                        modifier = Modifier.padding(padding),
                        state = state,
                        onStartClick = ::startWork
                    )
                }
            }
        }
    }

    private fun observeWork() {
        lifecycleScope.launch {
            WorkManager.getInstance(this@MainActivity)
                .getWorkInfosForUniqueWorkFlow(UNIQUE_WORK)
                .collectLatest { infos ->
                    updateUi(infos)
                }
        }
    }

    private fun startWork() {
        val cityWorks = CITIES.map { city ->
            OneTimeWorkRequestBuilder<CityWeatherWorker>()
                .setInputData(workDataOf(KEY_CITY to city))
                .addTag(TAG_CITY)
                .build()
        }

        val reportWork = OneTimeWorkRequestBuilder<WeatherReportWorker>()
            .setInputMerger(ArrayCreatingInputMerger::class)
            .addTag(TAG_REPORT)
            .build()

        if (cityWorks.isEmpty()) return

        val wm = WorkManager.getInstance(this)

        var continuation = wm.beginUniqueWork(
            UNIQUE_WORK,
            ExistingWorkPolicy.REPLACE,
            cityWorks.first()
        )

        if (cityWorks.size > 1) {
            continuation = continuation.then(cityWorks.drop(1))
        }

        continuation.then(reportWork).enqueue()
    }

    private fun updateUi(infos: List<WorkInfo>) {
        if (infos.isEmpty()) return

        val failed = infos.firstOrNull {
            it.state == WorkInfo.State.FAILED || it.state == WorkInfo.State.CANCELLED
        }

        val runningCity = infos.firstOrNull {
            it.state == WorkInfo.State.RUNNING && it.tags.contains(TAG_CITY)
        }

        val runningReport = infos.firstOrNull {
            it.state == WorkInfo.State.RUNNING && it.tags.contains(TAG_REPORT)
        }

        val reportDone = infos.firstOrNull {
            it.tags.contains(TAG_REPORT) && it.state == WorkInfo.State.SUCCEEDED
        }

        when {
            failed != null -> {
                uiState.value = WeatherUiState(
                    status = "Ошибка",
                    result = failed.outputData.getString(KEY_ERROR).orEmpty()
                )
            }

            reportDone != null -> {
                uiState.value = WeatherUiState(
                    status = "Отчёт готов",
                    result = reportDone.outputData.getString(KEY_REPORT_TEXT).orEmpty()
                )
            }

            runningReport != null -> {
                uiState.value = WeatherUiState(
                    status = "Формируем отчёт...",
                    isRunning = true
                )
            }

            runningCity != null || infos.any { it.state == WorkInfo.State.ENQUEUED } -> {
                val done = infos.count {
                    it.state == WorkInfo.State.SUCCEEDED && it.tags.contains(TAG_CITY)
                }

                uiState.value = WeatherUiState(
                    status = "Загружаем города: $done/${CITIES.size}",
                    isRunning = true
                )
            }

            else -> {
                uiState.value = WeatherUiState(
                    status = "Ожидание...",
                    isRunning = false
                )
            }
        }
    }

    companion object {
        private const val UNIQUE_WORK = "weather_work"
        private const val TAG_CITY = "city"
        private const val TAG_REPORT = "report"

        private val CITIES = listOf("Москва", "Лондон", "Нью-Йорк", "Токио")
    }
}

@Composable
fun WeatherScreen(
    modifier: Modifier,
    state: WeatherUiState,
    onStartClick: () -> Unit
) {
    val context = LocalContext.current

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically)
    ) {
        Text("Прогноз погоды", style = MaterialTheme.typography.headlineSmall)

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(state.status)
                Text(
                    if (state.result.isBlank())
                        "Результат появится позже"
                    else state.result
                )
            }
        }

        Button(
            onClick = onStartClick,
            enabled = !state.isRunning,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Запустить")
        }
    }
}