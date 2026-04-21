package com.example.task58.presentation.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.task58.TodoListApplication
import com.example.task58.domain.model.TodoItem
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface TodoEvent {
    data class Message(val value: String) : TodoEvent
    data object TaskSaved : TodoEvent
}

data class TodoListUiState(
    val isLoading: Boolean = true,
    val tasks: List<TodoItem> = emptyList(),
    val highlightCompleted: Boolean = true
)

data class TodoEditorUiState(
    val taskId: Long? = null,
    val title: String = "",
    val description: String = "",
    val isCompleted: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

class TodoViewModel(application: Application) : AndroidViewModel(application) {
    private val container = (application as TodoListApplication).appContainer
    private val isLoading = MutableStateFlow(true)
    private val _editorState = MutableStateFlow(TodoEditorUiState())
    private val _events = MutableSharedFlow<TodoEvent>()

    val editorState = _editorState.asStateFlow()
    val events = _events.asSharedFlow()

    val listUiState = combine(
        container.observeTodosUseCase(),
        container.observeCompletedHighlightUseCase(),
        isLoading
    ) { tasks, highlightCompleted, loading ->
        TodoListUiState(
            isLoading = loading,
            tasks = tasks,
            highlightCompleted = highlightCompleted
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TodoListUiState()
    )

    init {
        viewModelScope.launch {
            container.initializeTodosUseCase()
            isLoading.value = false
        }
    }

    fun prepareNewTask() {
        _editorState.value = TodoEditorUiState()
    }

    fun loadTask(taskId: Long) {
        if (taskId == 0L) {
            prepareNewTask()
            return
        }

        viewModelScope.launch {
            val task = container.getTodoUseCase(taskId)
            _editorState.value = task?.toEditorState() ?: TodoEditorUiState()
        }
    }

    fun updateTitle(value: String) {
        _editorState.update { it.copy(title = value) }
    }

    fun updateDescription(value: String) {
        _editorState.update { it.copy(description = value) }
    }

    fun updateCompleted(value: Boolean) {
        _editorState.update { it.copy(isCompleted = value) }
    }

    fun saveTask() {
        val currentState = _editorState.value
        if (currentState.title.isBlank()) {
            viewModelScope.launch {
                _events.emit(TodoEvent.Message("Введите название задачи"))
            }
            return
        }

        viewModelScope.launch {
            container.upsertTodoUseCase(currentState.toDomain())
            _events.emit(TodoEvent.Message("Задача сохранена"))
            _events.emit(TodoEvent.TaskSaved)
        }
    }

    fun deleteTask(id: Long) {
        viewModelScope.launch {
            container.deleteTodoUseCase(id)
            _events.emit(TodoEvent.Message("Задача удалена"))
        }
    }

    fun toggleTaskCompletion(task: TodoItem, isCompleted: Boolean) {
        viewModelScope.launch {
            container.toggleTodoCompletionUseCase(task.id, isCompleted)
        }
    }

    fun setHighlightCompleted(enabled: Boolean) {
        viewModelScope.launch {
            container.setCompletedHighlightUseCase(enabled)
        }
    }

    private fun TodoItem.toEditorState(): TodoEditorUiState {
        return TodoEditorUiState(
            taskId = id,
            title = title,
            description = description,
            isCompleted = isCompleted,
            createdAt = createdAt
        )
    }

    private fun TodoEditorUiState.toDomain(): TodoItem {
        return TodoItem(
            id = taskId ?: 0L,
            title = title.trim(),
            description = description.trim(),
            isCompleted = isCompleted,
            createdAt = createdAt
        )
    }
}
