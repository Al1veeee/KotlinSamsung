package com.example.task58.domain.repository

import com.example.task58.domain.model.TodoItem
import kotlinx.coroutines.flow.Flow

interface TodoRepository {
    fun observeTodos(): Flow<List<TodoItem>>
    suspend fun getTodo(id: Long): TodoItem?
    suspend fun upsertTodo(todo: TodoItem)
    suspend fun deleteTodo(id: Long)
    suspend fun updateCompletion(id: Long, isCompleted: Boolean)
    suspend fun importSeedIfNeeded()
}
