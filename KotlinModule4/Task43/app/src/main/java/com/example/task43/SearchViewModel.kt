package com.example.task43

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray

class SearchViewModel(application: Application) : AndroidViewModel(application) {

    // Текущее значение текста, введенного в строку поиска
    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    // Список найденных репозиториев, который отображается на экране
    private val _results = MutableStateFlow<List<Repo>>(emptyList())
    val results: StateFlow<List<Repo>> = _results.asStateFlow()

    // Показывает, идет ли сейчас поиск
    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    // Здесь храним все репозитории, загруженные из JSON
    private var allRepos: List<Repo> = emptyList()

    init {
        // При создании ViewModel сразу загружаем JSON из assets
        viewModelScope.launch {
            allRepos = loadReposFromAssets()

            // По умолчанию показываем весь список
            _results.value = allRepos
        }
    }

    // Обновляет введенный пользователем текст
    fun onQueryChange(newValue: String) {
        _query.value = newValue
    }

    // Выполняет поиск по уже загруженному списку репозиториев
    suspend fun searchRepos(term: String) {
        // Включаем индикатор загрузки
        _isLoading.value = true

        // Переносим фильтрацию в фоновый поток
        val filteredRepos = withContext(Dispatchers.Default) {

            // async используется по требованию задания
            val deferred = viewModelScope.async {
                // Искусственная задержка, чтобы было видно состояние загрузки
                delay(400)

                // Если строка пустая — показываем все репозитории
                if (term.isBlank()) {
                    allRepos
                } else {
                    // Иначе фильтруем по имени, описанию и языку
                    allRepos.filter { repo ->
                        repo.fullName.contains(term, ignoreCase = true) ||
                                (repo.description?.contains(term, ignoreCase = true) == true) ||
                                (repo.language?.contains(term, ignoreCase = true) == true)
                    }
                }
            }

            deferred.await()
        }

        // Передаем найденные результаты в UI
        _results.value = filteredRepos

        // Выключаем индикатор загрузки
        _isLoading.value = false
    }

    // Загружает JSON-файл из папки assets и преобразует его в список Repo
    private suspend fun loadReposFromAssets(): List<Repo> = withContext(Dispatchers.IO) {

        // Читаем весь текст из github_repos.json
        val jsonText = getApplication<Application>()
            .assets
            .open("github_repos.json")
            .bufferedReader()
            .use { it.readText() }

        // Преобразуем текст в JSON-массив
        val jsonArray = JSONArray(jsonText)

        // Сюда будем складывать распарсенные объекты Repo
        val repos = mutableListOf<Repo>()

        // Проходим по каждому объекту в JSON-массиве
        for (i in 0 until jsonArray.length()) {
            val obj = jsonArray.getJSONObject(i)

            repos.add(
                Repo(
                    id = obj.getLong("id"),
                    fullName = obj.getString("full_name"),
                    description = if (obj.isNull("description")) null else obj.getString("description"),
                    stargazersCount = obj.getInt("stargazers_count"),
                    language = if (obj.isNull("language")) null else obj.getString("language")
                )
            )
        }

        repos
    }
}