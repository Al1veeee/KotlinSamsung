package com.example.task58.data.repository

import com.example.task58.data.preferences.TodoPreferencesDataSource
import com.example.task58.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow

class SettingsRepositoryImpl(
    private val preferencesDataSource: TodoPreferencesDataSource
) : SettingsRepository {
    override fun observeCompletedHighlight(): Flow<Boolean> {
        return preferencesDataSource.observeHighlightCompleted()
    }

    override suspend fun setCompletedHighlight(enabled: Boolean) {
        preferencesDataSource.setHighlightCompleted(enabled)
    }
}
