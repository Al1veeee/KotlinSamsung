package com.example.task58

import android.app.Application
import com.example.task58.data.local.TodoDatabase
import com.example.task58.data.preferences.TodoPreferencesDataSource
import com.example.task58.data.repository.SettingsRepositoryImpl
import com.example.task58.data.repository.TodoRepositoryImpl
import com.example.task58.domain.usecase.DeleteTodoUseCase
import com.example.task58.domain.usecase.GetTodoUseCase
import com.example.task58.domain.usecase.InitializeTodosUseCase
import com.example.task58.domain.usecase.ObserveCompletedHighlightUseCase
import com.example.task58.domain.usecase.ObserveTodosUseCase
import com.example.task58.domain.usecase.SetCompletedHighlightUseCase
import com.example.task58.domain.usecase.ToggleTodoCompletionUseCase
import com.example.task58.domain.usecase.UpsertTodoUseCase

class TodoListApplication : Application() {
    lateinit var appContainer: AppContainer

    override fun onCreate() {
        super.onCreate()
        appContainer = AppContainer(this)
    }
}

class AppContainer(application: Application) {
    private val database = TodoDatabase.getInstance(application)
    private val preferencesDataSource = TodoPreferencesDataSource(application)
    private val todoRepository = TodoRepositoryImpl(
        application = application,
        todoDao = database.todoDao(),
        preferencesDataSource = preferencesDataSource
    )
    private val settingsRepository = SettingsRepositoryImpl(preferencesDataSource)

    val observeTodosUseCase = ObserveTodosUseCase(todoRepository)
    val getTodoUseCase = GetTodoUseCase(todoRepository)
    val upsertTodoUseCase = UpsertTodoUseCase(todoRepository)
    val deleteTodoUseCase = DeleteTodoUseCase(todoRepository)
    val toggleTodoCompletionUseCase = ToggleTodoCompletionUseCase(todoRepository)
    val initializeTodosUseCase = InitializeTodosUseCase(todoRepository)
    val observeCompletedHighlightUseCase = ObserveCompletedHighlightUseCase(settingsRepository)
    val setCompletedHighlightUseCase = SetCompletedHighlightUseCase(settingsRepository)
}
