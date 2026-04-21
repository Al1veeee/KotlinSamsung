package com.example.task57

import android.Manifest
import android.app.Application
import android.content.ContentValues
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import coil.compose.AsyncImage
import com.example.task57.ui.theme.Task57Theme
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

data class ExportablePhoto(
    val fileName: String,
    val absolutePath: String,
    val createdAt: Long
)

data class GalleryExportUiState(
    val photos: List<ExportablePhoto> = emptyList(),
    val selectedPhoto: ExportablePhoto? = null
)

class ExportPhotoRepository(private val application: Application) {
    private val picturesDir: File
        get() = application.getExternalFilesDir(Environment.DIRECTORY_PICTURES)
            ?: File(application.filesDir, "pictures").apply { mkdirs() }

    fun createPhotoFile(): File {
        picturesDir.mkdirs()
        val name = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        return File(picturesDir, "IMG_${name}.jpg")
    }

    suspend fun scanPhotos(): List<ExportablePhoto> = withContext(Dispatchers.IO) {
        picturesDir.listFiles()
            .orEmpty()
            .filter { it.isFile && it.extension.equals("jpg", ignoreCase = true) }
            .sortedByDescending { it.lastModified() }
            .map {
                ExportablePhoto(
                    fileName = it.name,
                    absolutePath = it.absolutePath,
                    createdAt = it.lastModified()
                )
            }
    }

    suspend fun exportToGallery(photo: ExportablePhoto): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = application.contentResolver
            val contentValues = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, photo.fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(
                        MediaStore.Images.Media.RELATIVE_PATH,
                        "${Environment.DIRECTORY_PICTURES}/Task57Export"
                    )
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }

            val uri = resolver.insert(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                contentValues
            ) ?: error("Не удалось создать запись MediaStore")

            try {
                resolver.openOutputStream(uri)?.use { output ->
                    File(photo.absolutePath).inputStream().use { input ->
                        input.copyTo(output)
                    }
                } ?: error("Не удалось открыть файл для экспорта")

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    contentValues.clear()
                    contentValues.put(MediaStore.Images.Media.IS_PENDING, 0)
                    resolver.update(uri, contentValues, null, null)
                }
            } catch (error: Throwable) {
                resolver.delete(uri, null, null)
                throw error
            }
        }
    }
}

class GalleryExportViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = ExportPhotoRepository(application)

    private val _uiState = MutableStateFlow(GalleryExportUiState())
    val uiState = _uiState.asStateFlow()

    private val _messages = MutableSharedFlow<String>()
    val messages = _messages.asSharedFlow()

    private var pendingPhotoFile: File? = null

    init {
        reloadPhotos()
    }

    fun prepareCaptureUri(): Uri {
        val file = repository.createPhotoFile()
        pendingPhotoFile = file
        return FileProvider.getUriForFile(
            getApplication(),
            "${getApplication<Application>().packageName}.fileprovider",
            file
        )
    }

    fun onCaptureFinished(success: Boolean) {
        viewModelScope.launch {
            if (success) {
                reloadPhotos()
            } else {
                pendingPhotoFile?.delete()
                _messages.emit("Не удалось сохранить фото")
            }
            pendingPhotoFile = null
        }
    }

    fun openPhoto(photo: ExportablePhoto) {
        _uiState.update { it.copy(selectedPhoto = photo) }
    }

    fun closePreview() {
        _uiState.update { it.copy(selectedPhoto = null) }
    }

    fun exportPhoto(photo: ExportablePhoto) {
        viewModelScope.launch {
            val result = repository.exportToGallery(photo)
            if (result.isSuccess) {
                _messages.emit("Фото добавлено в галерею")
            } else {
                _messages.emit("Экспорт не удался")
            }
        }
    }

    private fun reloadPhotos() {
        viewModelScope.launch {
            val photos = repository.scanPhotos()
            _uiState.value = GalleryExportUiState(
                photos = photos,
                selectedPhoto = _uiState.value.selectedPhoto
            )
        }
    }
}

class MainActivity : ComponentActivity() {
    private val viewModel: GalleryExportViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            Task57Theme {
                GalleryExportApp(viewModel = viewModel)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GalleryExportApp(viewModel: GalleryExportViewModel) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var pendingCaptureUri by remember { mutableStateOf<Uri?>(null) }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        viewModel.onCaptureFinished(success)
        pendingCaptureUri = null
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            pendingCaptureUri = viewModel.prepareCaptureUri()
            pendingCaptureUri?.let(cameraLauncher::launch)
        }
    }

    fun launchCamera() {
        val hasPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED

        if (hasPermission) {
            pendingCaptureUri = viewModel.prepareCaptureUri()
            pendingCaptureUri?.let(cameraLauncher::launch)
        } else {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("Фотогалерея с экспортом") }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = ::launchCamera,
                modifier = Modifier.navigationBarsPadding()
            ) {
                Text("+")
            }
        }
    ) { innerPadding ->
        if (uiState.photos.isEmpty()) {
            EmptyGalleryExportState(
                onTakePhotoClick = ::launchCamera,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(
                    items = uiState.photos,
                    key = { it.fileName }
                ) { photo ->
                    ExportPhotoGridItem(
                        photo = photo,
                        onOpen = { viewModel.openPhoto(photo) },
                        onExport = { viewModel.exportPhoto(photo) }
                    )
                }
            }
        }
    }

    uiState.selectedPhoto?.let { photo ->
        ExportPhotoPreviewDialog(
            photo = photo,
            onDismiss = viewModel::closePreview,
            onExport = { viewModel.exportPhoto(photo) }
        )
    }
}

@Composable
private fun EmptyGalleryExportState(
    onTakePhotoClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "У вас пока нет фото",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            text = "Сделайте первое фото и экспортируйте его в общую галерею телефона",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp, bottom = 16.dp)
        )
        Button(onClick = onTakePhotoClick) {
            Text("Сделать первое фото")
        }
    }
}

@Composable
private fun ExportPhotoGridItem(
    photo: ExportablePhoto,
    onOpen: () -> Unit,
    onExport: () -> Unit
) {
    var isMenuExpanded by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .clickable(onClick = onOpen)
    ) {
        Box {
            AsyncImage(
                model = File(photo.absolutePath),
                contentDescription = photo.fileName,
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.05f)),
                contentScale = ContentScale.Crop
            )
            TextButton(
                onClick = { isMenuExpanded = true },
                modifier = Modifier.align(Alignment.TopEnd)
            ) {
                Text("⋮")
            }
            DropdownMenu(
                expanded = isMenuExpanded,
                onDismissRequest = { isMenuExpanded = false }
            ) {
                DropdownMenuItem(
                    text = { Text("Экспорт в галерею") },
                    onClick = {
                        isMenuExpanded = false
                        onExport()
                    }
                )
            }
        }
    }
}

@Composable
private fun ExportPhotoPreviewDialog(
    photo: ExportablePhoto,
    onDismiss: () -> Unit,
    onExport: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Card {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AsyncImage(
                    model = File(photo.absolutePath),
                    contentDescription = photo.fileName,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f),
                    contentScale = ContentScale.Crop
                )
                Text(
                    text = photo.fileName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Снято: ${formatExportPhotoDate(photo.createdAt)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = onExport,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Экспорт в галерею")
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Закрыть")
                }
            }
        }
    }
}

private fun formatExportPhotoDate(timestamp: Long): String {
    return SimpleDateFormat("dd.MM.yyyy HH:mm", Locale("ru")).format(Date(timestamp))
}
