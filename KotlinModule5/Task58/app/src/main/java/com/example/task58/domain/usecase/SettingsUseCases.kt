package com.example.task58.domain.usecase

import com.example.task58.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow

class ObserveCompletedHighlightUseCase(
    private val repository: SettingsRepository
) {
    operator fun invoke(): Flow<Boolean> = repository.observeCompletedHighlight()
}

class SetCompletedHighlightUseCase(
    private val repository: SettingsRepository
) {
    suspend operator fun invoke(enabled: Boolean) {
        repository.setCompletedHighlight(enabled)
    }
}
