package com.example.task50

import android.Manifest
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.LocationManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.coroutines.resume

data class LocationUiState(
    val isLoading: Boolean = false,
    val address: String = "Адрес появится после запроса",
    val coordinates: String = "Координаты: --",
    val error: String = ""
)

class MainActivity : ComponentActivity() {
    private val uiState = MutableStateFlow(LocationUiState())
    private lateinit var fusedLocationClient: FusedLocationProviderClient

    private val permissionsLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        if (permissions.values.all { it }) {
            fetchAddress()
        } else {
            uiState.value = LocationUiState(
                error = "Для определения адреса нужны разрешения на геолокацию"
            )
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)
        setContent {
            MaterialTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    val state by uiState.collectAsState()
                    LocationScreen(
                        modifier = Modifier.padding(innerPadding),
                        state = state,
                        onLoadClick = ::requestAddress
                    )
                }
            }
        }
    }

    private fun requestAddress() {
        val fineGranted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarseGranted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        if (fineGranted && coarseGranted) {
            fetchAddress()
        } else {
            permissionsLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    private fun fetchAddress() {
        lifecycleScope.launch {
            uiState.value = LocationUiState(isLoading = true)

            if (!isLocationEnabled()) {
                uiState.value = LocationUiState(error = "GPS или геолокация отключены на устройстве")
                return@launch
            }

            runCatching {
                val location = fusedLocationClient.awaitCurrentLocation()
                    ?: error("Не удалось получить координаты")

                val address = reverseGeocode(location.latitude, location.longitude)
                LocationUiState(
                    address = address,
                    coordinates = "Координаты: %.5f / %.5f".format(location.latitude, location.longitude)
                )
            }.onSuccess { state ->
                uiState.value = state
            }.onFailure { error ->
                uiState.value = LocationUiState(
                    error = error.message ?: "Не удалось определить адрес"
                )
            }
        }
    }

    private suspend fun reverseGeocode(latitude: Double, longitude: Double): String {
        return withContext(Dispatchers.IO) {
            if (!Geocoder.isPresent()) {
                error("Geocoder недоступен на устройстве")
            }

            val geocoder = Geocoder(this@MainActivity, Locale("ru"))
            @Suppress("DEPRECATION")
            val addresses = geocoder.getFromLocation(latitude, longitude, 1)
            val first = addresses?.firstOrNull() ?: error("Не удалось получить адрес по координатам")

            listOfNotNull(
                first.thoroughfare,
                first.subThoroughfare,
                first.locality,
                first.countryName
            ).joinToString(", ")
        }
    }

    private fun isLocationEnabled(): Boolean {
        val manager = getSystemService(LocationManager::class.java)
        return manager.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
            manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
    }
}

private suspend fun FusedLocationProviderClient.awaitCurrentLocation() =
    suspendCancellableCoroutine { continuation ->
        val tokenSource = CancellationTokenSource()
        getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, tokenSource.token)
            .addOnSuccessListener { continuation.resume(it) }
            .addOnFailureListener { continuation.resume(null) }

        continuation.invokeOnCancellation {
            tokenSource.cancel()
        }
    }

@Composable
private fun LocationScreen(
    modifier: Modifier = Modifier,
    state: LocationUiState,
    onLoadClick: () -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically)
    ) {
        Text(
            text = "Задание 10: мой адрес",
            style = MaterialTheme.typography.headlineSmall
        )

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (state.isLoading) {
                    CircularProgressIndicator()
                }
                Text(
                    text = if (state.error.isBlank()) state.address else state.error,
                    style = MaterialTheme.typography.headlineSmall
                )
                Text(
                    text = state.coordinates,
                    style = MaterialTheme.typography.bodyLarge
                )
            }
        }

        Button(
            onClick = onLoadClick,
            enabled = !state.isLoading,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Получить мой адрес")
        }
    }
}
