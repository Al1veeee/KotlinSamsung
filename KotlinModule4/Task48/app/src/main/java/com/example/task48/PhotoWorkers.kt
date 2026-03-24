package com.example.task48

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import kotlinx.coroutines.delay

const val KEY_PROGRESS = "progress"
const val KEY_STEP = "step"
const val KEY_RESULT_PATH = "result_path"
const val KEY_ERROR = "error"

private suspend fun simulateStep(
    worker: CoroutineWorker,
    stepLabel: String
) {
    for (progress in 0..100 step 10) {
        worker.setProgress(
            workDataOf(
                KEY_PROGRESS to progress,
                KEY_STEP to stepLabel
            )
        )
        delay(180)
    }
}

class CompressPhotoWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork() = runCatching {
        simulateStep(this, "Сжимаем фото…")
        Result.success()
    }.getOrElse {
        Result.failure(workDataOf(KEY_ERROR to "Не удалось сжать фото"))
    }
}

class WatermarkPhotoWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork() = runCatching {
        simulateStep(this, "Добавляем водяной знак…")
        Result.success()
    }.getOrElse {
        Result.failure(workDataOf(KEY_ERROR to "Не удалось добавить водяной знак"))
    }
}

class UploadPhotoWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork() = runCatching {
        simulateStep(this, "Загружаем фото в облако…")
        Result.success(
            workDataOf(KEY_RESULT_PATH to "cloud://uploads/photo_ready_${System.currentTimeMillis()}.jpg")
        )
    }.getOrElse {
        Result.failure(workDataOf(KEY_ERROR to "Не удалось загрузить фото"))
    }
}
