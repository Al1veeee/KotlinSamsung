package com.example.task58.domain.usecase

import com.example.task58.domain.model.TodoItem
import com.example.task58.domain.repository.TodoRepository
import kotlinx.coroutines.flow.Flow

class ObserveTodosUseCase(
    private val repository: TodoRepository
) {
    operator fun invoke(): Flow<List<TodoItem>> = repository.observeTodos()
}

class GetTodoUseCase(
    private val repository: TodoRepository
) {
    suspend operator fun invoke(id: Long): TodoItem? = repository.getTodo(id)
}

class UpsertTodoUseCase(
    private val repository: TodoRepository
) {
    suspend operator fun invoke(todo: TodoItem) = repository.upsertTodo(todo)
}

class DeleteTodoUseCase(
    private val repository: TodoRepository
) {
    suspend operator fun invoke(id: Long) = repository.deleteTodo(id)
}

class ToggleTodoCompletionUseCase(
    private val repository: TodoRepository
) {
    suspend operator fun invoke(id: Long, isCompleted: Boolean) {
        repository.updateCompletion(id, isCompleted)
    }
}

class InitializeTodosUseCase(
    private val repository: TodoRepository
) {
    suspend operator fun invoke() = repository.importSeedIfNeeded()
}
