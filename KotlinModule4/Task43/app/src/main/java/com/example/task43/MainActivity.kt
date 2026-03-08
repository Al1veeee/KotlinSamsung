package com.example.task43

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DividerDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun SearchScreen(vm: SearchViewModel) {

    // Подписываемся на данные из ViewModel
    val query by vm.query.collectAsState()
    val results by vm.results.collectAsState()
    val isLoading by vm.isLoading.collectAsState()

    // Локальное состояние текстового поля:
    // хранит не только текст, но и положение курсора
    var tf by remember { mutableStateOf(TextFieldValue(query)) }

    // CoroutineScope, который живет внутри Compose
    val scope = rememberCoroutineScope()

    // Храним ссылку на текущую задачу поиска
    // Это нужно, чтобы отменять прошлый поиск при новом вводе текста
    var searchJob by remember { mutableStateOf<Job?>(null) }

    // Функция запускает поиск с debounce
    fun debounceSearch(text: String) {
        // Если предыдущий поиск еще не завершился — отменяем его
        searchJob?.cancel()

        // Запускаем новую coroutine-задачу
        searchJob = scope.launch {
            // Ждем 500 мс.
            // Если пользователь продолжит печатать раньше —
            // эта задача будет отменена и поиск не выполнится.
            delay(500)

            // После задержки выполняем поиск
            vm.searchRepos(text)
        }
    }

    // При первом открытии экрана показываем все репозитории
    LaunchedEffect(Unit) {
        debounceSearch("")
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        // Заголовок экрана
        Text(
            text = "Поиск GitHub репозиториев",
            style = MaterialTheme.typography.headlineSmall
        )

        Spacer(Modifier.height(12.dp))

        // Поле ввода поискового запроса
        OutlinedTextField(
            value = tf,
            onValueChange = {
                // Обновляем локальное состояние текстового поля
                tf = it

                // Передаем новый текст в ViewModel
                vm.onQueryChange(it.text)

                // Запускаем debounce-поиск
                debounceSearch(it.text)
            },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            placeholder = { Text("Начните ввод") }
        )

        Spacer(Modifier.height(16.dp))

        // Если поиск выполняется — показываем индикатор загрузки
        if (isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        }

        // Список найденных репозиториев
        LazyColumn {
            items(results, key = { it.id }) { repo ->
                RepoItem(repo)

                // Разделитель между элементами
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 8.dp),
                    thickness = DividerDefaults.Thickness,
                    color = DividerDefaults.color
                )
            }
        }
    }
}

@Composable
fun RepoItem(repo: Repo) {
    // Карточка одного найденного репозитория
    Card(
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp)
        ) {
            // Полное имя репозитория
            Text(
                text = repo.fullName,
                style = MaterialTheme.typography.titleMedium
            )

            Spacer(modifier = Modifier.height(6.dp))

            // Описание репозитория
            Text(
                text = repo.description ?: "Нет описания",
                style = MaterialTheme.typography.bodyMedium
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Нижняя строка: звезды и язык
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(text = "⭐ ${repo.stargazersCount}")
                Text(text = repo.language ?: "Unknown")
            }
        }
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            MaterialTheme(colorScheme = lightColorScheme()) {
                // Получаем ViewModel
                val vm: SearchViewModel = viewModel()

                // Показываем экран поиска
                SearchScreen(vm)
            }
        }
    }
}