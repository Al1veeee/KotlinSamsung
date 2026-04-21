package com.example.task58.data.preferences

import android.app.Application
import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

private const val PREFERENCES_NAME = "todo_preferences"

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(
    name = PREFERENCES_NAME
)

class TodoPreferencesDataSource(private val application: Application) {
    private companion object {
        val HIGHLIGHT_COMPLETED = booleanPreferencesKey("highlight_completed")
        val SEED_IMPORTED = booleanPreferencesKey("seed_imported")
    }

    fun observeHighlightCompleted(): Flow<Boolean> {
        return application.dataStore.data
            .catch { error ->
                if (error is IOException) {
                    emit(emptyPreferences())
                } else {
                    throw error
                }
            }
            .map { preferences ->
                preferences[HIGHLIGHT_COMPLETED] ?: true
            }
    }

    suspend fun setHighlightCompleted(enabled: Boolean) {
        application.dataStore.edit { preferences ->
            preferences[HIGHLIGHT_COMPLETED] = enabled
        }
    }

    suspend fun isSeedImported(): Boolean {
        return application.dataStore.data.first()[SEED_IMPORTED] ?: false
    }

    suspend fun setSeedImported(imported: Boolean) {
        application.dataStore.edit { preferences ->
            preferences[SEED_IMPORTED] = imported
        }
    }
}
