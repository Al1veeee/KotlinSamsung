package com.example.task56

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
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
import com.example.task56.ui.theme.Task56Theme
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

data class GalleryPhoto(
    val fileName: String,
    val absolutePath: String,
    val createdAt: Long
)

data class GalleryUiState(
    val photos: List<GalleryPhoto> = emptyList(),
    val selectedPhoto: GalleryPhoto? = null
)

class PhotoRepository(private val application: Application) {
    private val picturesDir: File
        get() = application.getExternalFilesDir(Environment.DIRECTORY_PICTURES)
            ?: File(application.filesDir, "pictures").apply { mkdirs() }

    fun createPhotoFile(): File {
        picturesDir.mkdirs()
        val name = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        return File(picturesDir, "IMG_${name}.jpg")
    }

    suspend fun scanPhotos(): List<GalleryPhoto> = withContext(Dispatchers.IO) {
        picturesDir.listFiles()
            .orEmpty()
            .filter { it.isFile && it.extension.equals("jpg", ignoreCase = true) }
            .sortedByDescending { it.lastModified() }
            .map {
                GalleryPhoto(
                    fileName = it.name,
                    absolutePath = it.absolutePath,
                    createdAt = it.lastModified()
                )
            }
    }
}

class GalleryViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = PhotoRepository(application)

    private val _uiState = MutableStateFlow(GalleryUiState())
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

    fun openPhoto(photo: GalleryPhoto) {
        _uiState.update { it.copy(selectedPhoto = photo) }
    }

    fun closePreview() {
        _uiState.update { it.copy(selectedPhoto = null) }
    }

    private fun reloadPhotos() {
        viewModelScope.launch {
            val photos = repository.scanPhotos()
            _uiState.value = GalleryUiState(
                photos = photos,
                selectedPhoto = _uiState.value.selectedPhoto
            )
        }
    }
}

class MainActivity : ComponentActivity() {
    private val viewModel: GalleryViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            Task56Theme {
                GalleryApp(viewModel = viewModel)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GalleryApp(viewModel: GalleryViewModel) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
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
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Личная фотогалерея") }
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
            EmptyGalleryState(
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
                    PhotoGridItem(
                        photo = photo,
                        onClick = { viewModel.openPhoto(photo) }
                    )
                }
            }
        }
    }

    uiState.selectedPhoto?.let { photo ->
        PhotoPreviewDialog(
            photo = photo,
            onDismiss = viewModel::closePreview
        )
    }
}

@Composable
private fun EmptyGalleryState(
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
            text = "Сделайте первое фото, и оно появится в приватной галерее приложения",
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
private fun PhotoGridItem(
    photo: GalleryPhoto,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .clickable(onClick = onClick)
    ) {
        AsyncImage(
            model = File(photo.absolutePath),
            contentDescription = photo.fileName,
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.05f)),
            contentScale = ContentScale.Crop
        )
    }
}

@Composable
private fun PhotoPreviewDialog(
    photo: GalleryPhoto,
    onDismiss: () -> Unit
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
                    text = "Создано: ${formatPhotoDate(photo.createdAt)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Закрыть")
                }
            }
        }
    }
}

private fun formatPhotoDate(timestamp: Long): String {
    return SimpleDateFormat("dd.MM.yyyy HH:mm", Locale("ru")).format(Date(timestamp))
}
