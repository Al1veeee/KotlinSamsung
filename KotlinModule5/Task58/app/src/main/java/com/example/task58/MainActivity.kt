package com.example.task58

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.example.task58.navigation.TodoNavGraph
import com.example.task58.presentation.viewmodel.TodoViewModel
import com.example.task58.ui.theme.Task58Theme

class MainActivity : ComponentActivity() {
    private val viewModel: TodoViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            Task58Theme {
                TodoNavGraph(viewModel = viewModel)
            }
        }
    }
}
