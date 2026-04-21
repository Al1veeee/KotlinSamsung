package com.example.task55

import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.task55.ui.theme.Task55Theme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val FILE_SUFFIX = ".txt"
private const val ENTRY_SEPARATOR = "\n---\n"

data class DiaryEntry(
    val fileName: String,
    val title: String,
    val text: String,
    val createdAt: Long
) {
    val preview: String
        get() = text.replace("\n", " ").trim().take(40).ifBlank { "Пустая запись" }
}

data class DiaryEditorState(
    val fileName: String? = null,
    val title: String = "",
    val text: String = ""
)

data class DiaryUiState(
    val isLoading: Boolean = true,
    val entries: List<DiaryEntry> = emptyList(),
    val editorState: DiaryEditorState? = null
) {
    val isEditorVisible: Boolean = editorState != null
}

class DiaryRepository(private val application: Application) {
    private val storageDir: File
        get() = application.filesDir

    suspend fun loadEntries(): List<DiaryEntry> = withContext(Dispatchers.IO) {
        storageDir.listFiles()
            .orEmpty()
            .filter { it.isFile && it.name.endsWith(FILE_SUFFIX) }
            .mapNotNull(::fileToEntry)
            .sortedByDescending { it.createdAt }
    }

    suspend fun createEntry(title: String, text: String): DiaryEntry = withContext(Dispatchers.IO) {
        val timestamp = System.currentTimeMillis()
        val safeTitle = sanitizeTitle(title)
        val fileName = buildString {
            append(timestamp)
            append('_')
            append(safeTitle.ifBlank { "entry" })
            append(FILE_SUFFIX)
        }
        val target = File(storageDir, fileName)
        target.writeText(encodeContent(title, text))
        fileToEntry(target) ?: error("Не удалось сохранить запись")
    }

    suspend fun updateEntry(fileName: String, title: String, text: String): DiaryEntry? =
        withContext(Dispatchers.IO) {
            val target = File(storageDir, fileName)
            if (!target.exists()) {
                return@withContext null
            }
            target.writeText(encodeContent(title, text))
            fileToEntry(target)
        }

    suspend fun deleteEntry(fileName: String): Boolean = withContext(Dispatchers.IO) {
        File(storageDir, fileName).delete()
    }

    private fun fileToEntry(file: File): DiaryEntry? {
        val fullText = file.readText()
        val dividerIndex = fullText.indexOf(ENTRY_SEPARATOR)
        val title = if (dividerIndex >= 0) {
            fullText.substring(0, dividerIndex)
        } else {
            ""
        }
        val text = if (dividerIndex >= 0) {
            fullText.substring(dividerIndex + ENTRY_SEPARATOR.length)
        } else {
            fullText
        }
        val timestamp = file.name.substringBefore('_').toLongOrNull() ?: file.lastModified()
        return DiaryEntry(
            fileName = file.name,
            title = title.trim(),
            text = text.trimEnd(),
            createdAt = timestamp
        )
    }

    private fun sanitizeTitle(title: String): String {
        return title
            .trim()
            .replace(Regex("[^A-Za-zА-Яа-я0-9_-]+"), "_")
            .trim('_')
            .take(30)
    }

    private fun encodeContent(title: String, text: String): String {
        return buildString {
            append(title.trim())
            append(ENTRY_SEPARATOR)
            append(text.trim())
        }
    }
}

class DiaryViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = DiaryRepository(application)

    private val _uiState = MutableStateFlow(DiaryUiState())
    val uiState = _uiState.asStateFlow()

    private val _messages = MutableSharedFlow<String>()
    val messages = _messages.asSharedFlow()

    init {
        refreshEntries()
    }

    fun createNewEntry() {
        _uiState.update {
            it.copy(editorState = DiaryEditorState())
        }
    }

    fun editEntry(entry: DiaryEntry) {
        _uiState.update {
            it.copy(
                editorState = DiaryEditorState(
                    fileName = entry.fileName,
                    title = entry.title,
                    text = entry.text
                )
            )
        }
    }

    fun updateTitle(value: String) {
        _uiState.update { state ->
            state.copy(editorState = state.editorState?.copy(title = value))
        }
    }

    fun updateText(value: String) {
        _uiState.update { state ->
            state.copy(editorState = state.editorState?.copy(text = value))
        }
    }

    fun closeEditor() {
        _uiState.update {
            it.copy(editorState = null)
        }
    }

    fun saveEntry() {
        val draft = _uiState.value.editorState ?: return
        if (draft.title.isBlank() && draft.text.isBlank()) {
            viewModelScope.launch {
                _messages.emit("Заполните заголовок или текст записи")
            }
            return
        }

        viewModelScope.launch {
            val savedEntry = withContext(Dispatchers.IO) {
                if (draft.fileName == null) {
                    repository.createEntry(draft.title, draft.text)
                } else {
                    repository.updateEntry(draft.fileName, draft.title, draft.text)
                }
            }

            if (savedEntry == null) {
                _messages.emit("Не удалось сохранить запись")
                return@launch
            }

            _uiState.update { state ->
                val updatedEntries = if (draft.fileName == null) {
                    listOf(savedEntry) + state.entries
                } else {
                    state.entries.map { current ->
                        if (current.fileName == savedEntry.fileName) savedEntry else current
                    }
                }
                state.copy(entries = updatedEntries, editorState = null)
            }
            _messages.emit("Запись сохранена")
        }
    }

    fun deleteEntry(fileName: String) {
        viewModelScope.launch {
            val isDeleted = repository.deleteEntry(fileName)
            if (isDeleted) {
                _uiState.update { state ->
                    state.copy(entries = state.entries.filterNot { it.fileName == fileName })
                }
                _messages.emit("Запись удалена")
            } else {
                _messages.emit("Не удалось удалить запись")
            }
        }
    }

    private fun refreshEntries() {
        viewModelScope.launch {
            val entries = repository.loadEntries()
            _uiState.value = DiaryUiState(
                isLoading = false,
                entries = entries
            )
        }
    }
}

class MainActivity : ComponentActivity() {
    private val viewModel: DiaryViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            Task55Theme {
                DiaryApp(viewModel = viewModel)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DiaryApp(viewModel: DiaryViewModel) {
    val uiState by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (uiState.isEditorVisible) "Новая запись" else "Личный дневник"
                    )
                }
            )
        },
        floatingActionButton = {
            if (!uiState.isEditorVisible) {
                FloatingActionButton(
                    onClick = viewModel::createNewEntry,
                    modifier = Modifier.navigationBarsPadding()
                ) {
                    Text("+")
                }
            }
        }
    ) { innerPadding ->
        if (uiState.isEditorVisible) {
            DiaryEditorScreen(
                editorState = uiState.editorState ?: DiaryEditorState(),
                onTitleChange = viewModel::updateTitle,
                onTextChange = viewModel::updateText,
                onSaveClick = viewModel::saveEntry,
                onBackClick = viewModel::closeEditor,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            )
        } else {
            DiaryListScreen(
                isLoading = uiState.isLoading,
                entries = uiState.entries,
                onAddClick = viewModel::createNewEntry,
                onEntryClick = viewModel::editEntry,
                onDeleteClick = viewModel::deleteEntry,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            )
        }
    }
}

@Composable
private fun DiaryEditorScreen(
    editorState: DiaryEditorState,
    onTitleChange: (String) -> Unit,
    onTextChange: (String) -> Unit,
    onSaveClick: () -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        OutlinedTextField(
            value = editorState.title,
            onValueChange = onTitleChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Заголовок (опционально)") },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            singleLine = true
        )
        OutlinedTextField(
            value = editorState.text,
            onValueChange = onTextChange,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            label = { Text("Текст записи") },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            minLines = 10
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            TextButton(
                onClick = onBackClick,
                modifier = Modifier.weight(1f)
            ) {
                Text("Назад")
            }
            Button(
                onClick = onSaveClick,
                modifier = Modifier.weight(1f)
            ) {
                Text("Сохранить")
            }
        }
    }
}

@Composable
private fun DiaryListScreen(
    isLoading: Boolean,
    entries: List<DiaryEntry>,
    onAddClick: () -> Unit,
    onEntryClick: (DiaryEntry) -> Unit,
    onDeleteClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    when {
        isLoading -> {
            Box(
                modifier = modifier,
                contentAlignment = Alignment.Center
            ) {
                Text("Загружаем записи...")
            }
        }

        entries.isEmpty() -> {
            EmptyDiaryState(
                onAddClick = onAddClick,
                modifier = modifier
            )
        }

        else -> {
            LazyColumn(
                modifier = modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Text(
                        text = "Все записи",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
                items(
                    items = entries,
                    key = { it.fileName }
                ) { entry ->
                    DiaryEntryCard(
                        entry = entry,
                        onClick = { onEntryClick(entry) },
                        onDeleteClick = { onDeleteClick(entry.fileName) }
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyDiaryState(
    onAddClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "У вас пока нет записей",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            text = "Нажмите +, чтобы создать первую",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp, bottom = 16.dp)
        )
        Button(onClick = onAddClick) {
            Text("Новая запись")
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DiaryEntryCard(
    entry: DiaryEntry,
    onClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    var isMenuExpanded by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onClick,
                onLongClick = { isMenuExpanded = true }
            )
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = entry.title.ifBlank { "Без заголовка" },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = entry.preview,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = formatTimestamp(entry.createdAt),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            DropdownMenu(
                expanded = isMenuExpanded,
                onDismissRequest = { isMenuExpanded = false }
            ) {
                DropdownMenuItem(
                    text = { Text("Удалить") },
                    onClick = {
                        isMenuExpanded = false
                        onDeleteClick()
                    }
                )
            }
        }
    }
}

private fun formatTimestamp(timestamp: Long): String {
    val formatter = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale("ru"))
    return formatter.format(Date(timestamp))
}
