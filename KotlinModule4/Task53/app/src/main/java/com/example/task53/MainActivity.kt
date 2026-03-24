package com.example.task53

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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.task53.ui.theme.Task53Theme
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.random.Random

enum class RateDirection {
    UP, DOWN, SAME
}

data class CurrencyUiState(
    val rate: Double = 90.50,
    val previousRate: Double = 90.50,
    val direction: RateDirection = RateDirection.SAME
)

class CurrencyViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(CurrencyUiState())
    val uiState = _uiState.asStateFlow()

    private var autoUpdateJob: Job? = null

    init {
        refreshRate()
        autoUpdateJob = viewModelScope.launch {
            while (true) {
                delay(5_000)
                refreshRate()
            }
        }
    }

    fun refreshRate() {
        val currentRate = _uiState.value.rate
        val nextRate = (90.5 + Random.nextDouble(-2.0, 2.0)).coerceAtLeast(1.0)
        _uiState.value = CurrencyUiState(
            rate = nextRate,
            previousRate = currentRate,
            direction = when {
                nextRate > currentRate -> RateDirection.UP
                nextRate < currentRate -> RateDirection.DOWN
                else -> RateDirection.SAME
            }
        )
    }
}

class MainActivity : ComponentActivity() {
    private val viewModel: CurrencyViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            Task53Theme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    val state by viewModel.uiState.collectAsState()
                    CurrencyScreen(
                        modifier = Modifier.padding(innerPadding),
                        state = state,
                        onRefreshClick = viewModel::refreshRate
                    )
                }
            }
        }
    }
}

@Composable
private fun CurrencyScreen(
    modifier: Modifier = Modifier,
    state: CurrencyUiState,
    onRefreshClick: () -> Unit
) {
    val directionSymbol = when (state.direction) {
        RateDirection.UP -> "▲"
        RateDirection.DOWN -> "▼"
        RateDirection.SAME -> "•"
    }
    val directionColor = when (state.direction) {
        RateDirection.UP -> Color(0xFF2E7D32)
        RateDirection.DOWN -> Color(0xFFC62828)
        RateDirection.SAME -> Color.Gray
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterVertically)
    ) {
        Text(
            text = "Задание 13: курс валют",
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
                Text(
                    text = "USD / RUB",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    text = String.format("%.2f", state.rate),
                    fontSize = 56.sp,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    text = "$directionSymbol ${statusText(state.direction)}",
                    color = directionColor,
                    style = MaterialTheme.typography.bodyLarge
                )

                Text(
                    text = "Предыдущее значение: ${String.format("%.2f", state.previousRate)}",
                    style = MaterialTheme.typography.bodyLarge
                )
            }
        }

        Button(
            onClick = onRefreshClick,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Обновить сейчас")
        }
    }
}

private fun statusText(direction: RateDirection): String {
    return when (direction) {
        RateDirection.UP -> "Курс вырос"
        RateDirection.DOWN -> "Курс снизился"
        RateDirection.SAME -> "Без изменений"
    }
}

@Preview(showBackground = true)
@Composable
private fun CurrencyScreenPreview() {
    Task53Theme {
        CurrencyScreen(
            state = CurrencyUiState(
                rate = 91.23,
                previousRate = 90.80,
                direction = RateDirection.UP
            ),
            onRefreshClick = {}
        )
    }
}
