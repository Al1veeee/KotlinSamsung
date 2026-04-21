package com.example.task58.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.material3.SnackbarHostState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.task58.presentation.ui.screen.TodoEditorScreen
import com.example.task58.presentation.ui.screen.TodoListScreen
import com.example.task58.presentation.viewmodel.TodoEvent
import com.example.task58.presentation.viewmodel.TodoViewModel

private object TodoRoutes {
    const val LIST = "todo_list"
    const val EDITOR = "todo_editor/{taskId}"

    fun editor(taskId: Long): String = "todo_editor/$taskId"
}

@Composable
fun TodoNavGraph(viewModel: TodoViewModel) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val listState by viewModel.listUiState.collectAsStateWithLifecycle()
    val editorState by viewModel.editorState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is TodoEvent.Message -> snackbarHostState.showSnackbar(event.value)
                TodoEvent.TaskSaved -> navController.popBackStack()
            }
        }
    }

    NavHost(
        navController = navController,
        startDestination = TodoRoutes.LIST
    ) {
        composable(TodoRoutes.LIST) {
            TodoListScreen(
                state = listState,
                snackbarHostState = snackbarHostState,
                onAddClick = {
                    viewModel.prepareNewTask()
                    navController.navigate(TodoRoutes.editor(0L))
                },
                onToggleHighlight = viewModel::setHighlightCompleted,
                onToggleCompleted = viewModel::toggleTaskCompletion,
                onEditClick = { id ->
                    navController.navigate(TodoRoutes.editor(id))
                },
                onDeleteClick = viewModel::deleteTask
            )
        }

        composable(
            route = TodoRoutes.EDITOR,
            arguments = listOf(
                navArgument("taskId") {
                    type = NavType.LongType
                }
            )
        ) { backStackEntry ->
            val taskId = backStackEntry.arguments?.getLong("taskId") ?: 0L
            LaunchedEffect(taskId) {
                viewModel.loadTask(taskId)
            }

            TodoEditorScreen(
                state = editorState,
                snackbarHostState = snackbarHostState,
                onBackClick = { navController.popBackStack() },
                onTitleChange = viewModel::updateTitle,
                onDescriptionChange = viewModel::updateDescription,
                onCompletedChange = viewModel::updateCompleted,
                onSaveClick = viewModel::saveTask
            )
        }
    }
}
