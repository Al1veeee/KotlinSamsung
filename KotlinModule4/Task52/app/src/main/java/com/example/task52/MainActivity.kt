package com.example.task52

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.task52.ui.theme.Task52Theme
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlin.random.Random

data class FactUiState(
    val fact: String = "Нажмите кнопку, чтобы получить случайный факт",
    val isLoading: Boolean = false
)

class FactsViewModel : ViewModel() {
    private val facts = listOf(
        "Осьминоги имеют три сердца.",
        "Молния горячее поверхности Солнца.",
        "Мёд может храниться десятилетиями и не портиться.",
        "У коал отпечатки пальцев похожи на человеческие.",
        "Бананы технически считаются ягодами.",
        "Шумерская письменность старше пирамид Египта.",
        "У акул существовали предки раньше деревьев.",
        "Самая маленькая кость человека находится в ухе.",
        "На Венере сутки длиннее года.",
        "Пчёлы умеют сообщать направление танцем.",
        "Человеческий мозг потребляет много энергии даже в покое.",
        "У морских звёзд нет крови, но есть водная сосудистая система."
    )

    private val _uiState = MutableStateFlow(FactUiState())
    val uiState = _uiState.asStateFlow()

    fun getRandomFact(): Flow<String> = flow {
        delay(Random.nextLong(1_500L, 3_001L))
        emit(facts.random())
    }

    fun loadRandomFact() {
        if (_uiState.value.isLoading) return

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            getRandomFact().collect { fact ->
                _uiState.value = FactUiState(
                    fact = fact,
                    isLoading = false
                )
            }
        }
    }
}

class MainActivity : ComponentActivity() {
    private val viewModel: FactsViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            Task52Theme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    val state by viewModel.uiState.collectAsState()
                    FactsScreen(
                        modifier = Modifier.padding(innerPadding),
                        state = state,
                        onLoadClick = viewModel::loadRandomFact
                    )
                }
            }
        }
    }
}

@Composable
private fun FactsScreen(
    modifier: Modifier = Modifier,
    state: FactUiState,
    onLoadClick: () -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterVertically)
    ) {
        Text(
            text = "Задание 12: случайный факт",
            style = MaterialTheme.typography.headlineSmall
        )

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (state.isLoading) {
                    CircularProgressIndicator()
                }

                Text(
                    text = if (state.isLoading) "Загружаем новый факт..." else "Интересный факт",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    text = state.fact,
                    style = MaterialTheme.typography.bodyLarge
                )
            }
        }

        Button(
            onClick = onLoadClick,
            enabled = !state.isLoading,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (state.isLoading) "Загрузка..." else "Показать случайный факт")
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun FactsScreenPreview() {
    Task52Theme {
        FactsScreen(
            state = FactUiState(
                fact = "Осьминоги имеют три сердца.",
                isLoading = false
            ),
            onLoadClick = {}
        )
    }
}
