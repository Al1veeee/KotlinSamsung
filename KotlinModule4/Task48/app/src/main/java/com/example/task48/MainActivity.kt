package com.example.task48

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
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
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.asFlow
import androidx.lifecycle.lifecycleScope
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PhotoProcessingUiState(
    val status: String = "Нажмите кнопку, чтобы начать обработку фото",
    val progress: Float = 0f,
    val isRunning: Boolean = false,
    val result: String = ""
)

class MainActivity : ComponentActivity() {
    private val uiState = MutableStateFlow(PhotoProcessingUiState())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        observeWork()
        setContent {
            MaterialTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    val state by uiState.collectAsState()
                    PhotoProcessingScreen(
                        modifier = Modifier.padding(innerPadding),
                        state = state,
                        onStartClick = ::startPhotoProcessing
                    )
                }
            }
        }
    }

    private fun observeWork() {
        lifecycleScope.launch {
            WorkManager.getInstance(this@MainActivity)
                .getWorkInfosForUniqueWorkLiveData(PHOTO_WORK_NAME)
                .asFlow()
                .collect { infos ->
                    updateState(infos)
                }
        }
    }

    private fun startPhotoProcessing() {
        val compress = OneTimeWorkRequestBuilder<CompressPhotoWorker>().addTag(TAG_COMPRESS).build()
        val watermark = OneTimeWorkRequestBuilder<WatermarkPhotoWorker>().addTag(TAG_WATERMARK).build()
        val upload = OneTimeWorkRequestBuilder<UploadPhotoWorker>().addTag(TAG_UPLOAD).build()

        WorkManager.getInstance(this)
            .beginUniqueWork(PHOTO_WORK_NAME, ExistingWorkPolicy.REPLACE, compress)
            .then(watermark)
            .then(upload)
            .enqueue()
    }

    private fun updateState(infos: List<WorkInfo>) {
        if (infos.isEmpty()) {
            return
        }

        val runningInfo = infos.firstOrNull { it.state == WorkInfo.State.RUNNING }
        val failedInfo = infos.firstOrNull { it.state == WorkInfo.State.FAILED || it.state == WorkInfo.State.CANCELLED }
        val succeededUpload = infos.firstOrNull { it.tags.contains(TAG_UPLOAD) && it.state == WorkInfo.State.SUCCEEDED }

        when {
            failedInfo != null -> {
                val message = failedInfo.outputData.getString(KEY_ERROR).orEmpty().ifBlank {
                    "Ошибка во время обработки. Цепочка отменена."
                }
                uiState.value = PhotoProcessingUiState(
                    status = "Ошибка",
                    result = message
                )
            }

            succeededUpload != null -> {
                val path = succeededUpload.outputData.getString(KEY_RESULT_PATH).orEmpty()
                uiState.value = PhotoProcessingUiState(
                    status = "Готово! Фото загружено",
                    progress = 1f,
                    result = path
                )
            }

            runningInfo != null -> {
                val progress = runningInfo.progress.getInt(KEY_PROGRESS, 0) / 100f
                val step = runningInfo.progress.getString(KEY_STEP).orEmpty().ifBlank { "Обработка..." }
                uiState.value = PhotoProcessingUiState(
                    status = step,
                    progress = progress,
                    isRunning = true
                )
            }

            infos.any { it.state == WorkInfo.State.ENQUEUED || it.state == WorkInfo.State.BLOCKED } -> {
                uiState.update {
                    it.copy(
                        status = "Подготавливаем цепочку обработки...",
                        isRunning = true
                    )
                }
            }
        }
    }

    companion object {
        private const val PHOTO_WORK_NAME = "photo_processing_chain"
        private const val TAG_COMPRESS = "compress_step"
        private const val TAG_WATERMARK = "watermark_step"
        private const val TAG_UPLOAD = "upload_step"
    }
}

@Composable
private fun PhotoProcessingScreen(
    modifier: Modifier = Modifier,
    state: PhotoProcessingUiState,
    onStartClick: () -> Unit
) {
    val context = LocalContext.current
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically)
    ) {
        Text(
            text = "Задание 8: обработка фото",
            style = MaterialTheme.typography.headlineSmall
        )

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = state.status,
                    style = MaterialTheme.typography.headlineSmall
                )
                if (state.isRunning) {
                    LinearProgressIndicator(
                        progress = { state.progress.coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Text(
                    text = if (state.result.isNotBlank()) state.result else "Результат появится после завершения цепочки",
                    style = MaterialTheme.typography.bodyLarge
                )
            }
        }

        Button(
            onClick = onStartClick,
            enabled = !state.isRunning,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Начать обработку и загрузку")
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun PhotoProcessingPreview() {
    MaterialTheme {
        PhotoProcessingScreen(
            state = PhotoProcessingUiState(
                status = "Сжимаем фото…",
                progress = 0.45f,
                isRunning = true
            ),
            onStartClick = {}
        )
    }
}
