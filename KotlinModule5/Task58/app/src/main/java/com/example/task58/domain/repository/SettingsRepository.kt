package com.example.task58.domain.repository

import kotlinx.coroutines.flow.Flow

interface SettingsRepository {
    fun observeCompletedHighlight(): Flow<Boolean>
    suspend fun setCompletedHighlight(enabled: Boolean)
}
