package com.example.task58.data.repository

import android.app.Application
import com.example.task58.data.local.TodoDao
import com.example.task58.data.local.TodoEntity
import com.example.task58.data.local.toDomain
import com.example.task58.data.local.toEntity
import com.example.task58.data.model.SeedTodoDto
import com.example.task58.data.preferences.TodoPreferencesDataSource
import com.example.task58.domain.model.TodoItem
import com.example.task58.domain.repository.TodoRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONArray

class TodoRepositoryImpl(
    private val application: Application,
    private val todoDao: TodoDao,
    private val preferencesDataSource: TodoPreferencesDataSource
) : TodoRepository {

    override fun observeTodos(): Flow<List<TodoItem>> {
        return todoDao.observeTodos().map { items ->
            items.map { entity -> entity.toDomain() }
        }
    }

    override suspend fun getTodo(id: Long): TodoItem? = withContext(Dispatchers.IO) {
        todoDao.getTodoById(id)?.toDomain()
    }

    override suspend fun upsertTodo(todo: TodoItem) {
        withContext(Dispatchers.IO) {
            if (todo.id == 0L) {
                todoDao.insert(todo.toEntity())
            } else {
                todoDao.update(todo.toEntity())
            }
        }
    }

    override suspend fun deleteTodo(id: Long) = withContext(Dispatchers.IO) {
        todoDao.deleteById(id)
    }

    override suspend fun updateCompletion(id: Long, isCompleted: Boolean) = withContext(Dispatchers.IO) {
        val current = todoDao.getTodoById(id) ?: return@withContext
        todoDao.update(current.copy(isCompleted = isCompleted))
    }

    override suspend fun importSeedIfNeeded() = withContext(Dispatchers.IO) {
        if (preferencesDataSource.isSeedImported()) {
            return@withContext
        }

        if (todoDao.countTodos() == 0) {
            val now = System.currentTimeMillis()
            val seedTodos = readSeedTodos().mapIndexed { index, seed ->
                TodoEntity(
                    title = seed.title,
                    description = seed.description,
                    isCompleted = seed.isCompleted,
                    createdAt = now - (index * 60_000L)
                )
            }
            todoDao.insertAll(seedTodos)
        }

        preferencesDataSource.setSeedImported(true)
    }

    private fun readSeedTodos(): List<SeedTodoDto> {
        val jsonText = application.assets.open("tasks.json").bufferedReader().use { it.readText() }
        val array = JSONArray(jsonText)
        return buildList {
            for (index in 0 until array.length()) {
                val item = array.getJSONObject(index)
                add(
                    SeedTodoDto(
                        title = item.optString("title"),
                        description = item.optString("description"),
                        isCompleted = item.optBoolean("isCompleted")
                    )
                )
            }
        }
    }
}
