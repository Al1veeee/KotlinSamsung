package com.example.task54

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import com.example.task54.ui.theme.Task54Theme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

data class CompassUiState(
    val azimuth: Float = 0f,
    val isSensorAvailable: Boolean = true
)

class CompassViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(CompassUiState())
    val uiState = _uiState.asStateFlow()

    fun setSensorAvailability(isAvailable: Boolean) {
        _uiState.value = _uiState.value.copy(isSensorAvailable = isAvailable)
    }

    fun updateAzimuth(value: Float) {
        val normalized = ((value % 360f) + 360f) % 360f
        _uiState.value = _uiState.value.copy(azimuth = normalized)
    }
}

class MainActivity : ComponentActivity(), SensorEventListener {
    private val viewModel: CompassViewModel by viewModels()

    private lateinit var sensorManager: SensorManager
    private var rotationSensor: Sensor? = null

    private val rotationMatrix = FloatArray(9)
    private val orientationAngles = FloatArray(3)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sensorManager = getSystemService(Context.SENSOR_SERVICE) as SensorManager
        rotationSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        viewModel.setSensorAvailability(rotationSensor != null)

        enableEdgeToEdge()
        setContent {
            Task54Theme {
                val state by viewModel.uiState.collectAsState()
                CompassApp(state = state)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        rotationSensor?.let { sensor ->
            sensorManager.registerListener(this, sensor, SensorManager.SENSOR_DELAY_UI)
        } ?: viewModel.setSensorAvailability(false)
    }

    override fun onPause() {
        sensorManager.unregisterListener(this)
        super.onPause()
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event?.sensor?.type != Sensor.TYPE_ROTATION_VECTOR) return

        // Convert sensor vector into screen-friendly azimuth in degrees.
        SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
        SensorManager.getOrientation(rotationMatrix, orientationAngles)
        val azimuth = Math.toDegrees(orientationAngles[0].toDouble()).toFloat()
        viewModel.updateAzimuth(azimuth)
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}

@Composable
private fun CompassApp(state: CompassUiState) {
    val backgroundBrush = Brush.verticalGradient(
        colors = listOf(
            Color(0xFF06131D),
            Color(0xFF0C2334),
            Color(0xFF081018)
        )
    )

    Scaffold { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(backgroundBrush)
                .padding(innerPadding)
                .padding(horizontal = 20.dp, vertical = 28.dp)
        ) {
            if (state.isSensorAvailable) {
                CompassScreen(
                    state = state,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                UnsupportedSensorScreen(
                    modifier = Modifier.align(Alignment.Center)
                )
            }
        }
    }
}

@Composable
private fun CompassScreen(
    state: CompassUiState,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Компас",
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Азимут: ${state.azimuth.toInt()}°",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        CompassDial(
            azimuth = state.azimuth,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .padding(8.dp)
        )

        Text(
            text = "Красная часть стрелки указывает на север",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun CompassDial(
    azimuth: Float,
    modifier: Modifier = Modifier
) {
    val animatedRotation by animateFloatAsState(
        targetValue = -azimuth,
        animationSpec = spring(
            dampingRatio = 0.82f,
            stiffness = 180f
        ),
        label = "compass_rotation"
    )

    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = Color(0xAA102938),
        tonalElevation = 8.dp,
        shadowElevation = 18.dp
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(18.dp)
        ) {
            val diameter = min(size.width, size.height)
            val radius = diameter / 2f
            val center = Offset(size.width / 2f, size.height / 2f)

            drawCircle(
                color = Color(0xFF173247),
                radius = radius,
                center = center
            )
            drawCircle(
                color = Color(0xFF2D536F),
                radius = radius * 0.92f,
                center = center,
                style = Stroke(width = radius * 0.04f)
            )

            for (index in 0 until 36) {
                val angle = Math.toRadians((index * 10).toDouble() - 90)
                val outer = Offset(
                    x = center.x + cos(angle).toFloat() * radius * 0.92f,
                    y = center.y + sin(angle).toFloat() * radius * 0.92f
                )
                val innerFactor = if (index % 3 == 0) 0.75f else 0.82f
                val inner = Offset(
                    x = center.x + cos(angle).toFloat() * radius * innerFactor,
                    y = center.y + sin(angle).toFloat() * radius * innerFactor
                )

                drawLine(
                    color = if (index % 3 == 0) Color(0xFFDAE8F3) else Color(0xFF6D879B),
                    start = inner,
                    end = outer,
                    strokeWidth = if (index % 3 == 0) radius * 0.018f else radius * 0.01f,
                    cap = StrokeCap.Round
                )
            }

            rotate(animatedRotation, center) {
                val needleHeight = radius * 0.8f
                val halfWidth = radius * 0.085f

                val northNeedle = Path().apply {
                    moveTo(center.x, center.y - needleHeight)
                    lineTo(center.x - halfWidth, center.y + radius * 0.06f)
                    lineTo(center.x + halfWidth, center.y + radius * 0.06f)
                    close()
                }
                val southNeedle = Path().apply {
                    moveTo(center.x, center.y + needleHeight * 0.62f)
                    lineTo(center.x - halfWidth, center.y - radius * 0.06f)
                    lineTo(center.x + halfWidth, center.y - radius * 0.06f)
                    close()
                }

                drawPath(
                    path = northNeedle,
                    color = Color(0xFFE94F37)
                )
                drawPath(
                    path = southNeedle,
                    color = Color(0xFFE2E8F0)
                )
            }

            drawCircle(
                color = Color(0xFF08131D),
                radius = radius * 0.08f,
                center = center
            )
            drawCircle(
                color = Color(0xFF9DB4C6),
                radius = radius * 0.03f,
                center = center
            )

            drawIntoCanvas { canvas ->
                canvas.nativeCanvas.drawText(
                    "N",
                    center.x,
                    center.y - radius * 0.58f,
                    android.graphics.Paint().apply {
                        color = android.graphics.Color.WHITE
                        textAlign = android.graphics.Paint.Align.CENTER
                        textSize = radius * 0.22f
                        isFakeBoldText = true
                    }
                )
            }
        }
    }
}

@Composable
private fun UnsupportedSensorScreen(
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "Компас",
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.onBackground,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Устройство не поддерживает датчик ориентации",
            style = MaterialTheme.typography.headlineSmall,
            color = Color(0xFFFF7A7A),
            textAlign = TextAlign.Center
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun CompassPreview() {
    Task54Theme {
        CompassApp(
            state = CompassUiState(
                azimuth = 142f,
                isSensorAvailable = true
            )
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun UnsupportedPreview() {
    Task54Theme {
        CompassApp(
            state = CompassUiState(
                isSensorAvailable = false
            )
        )
    }
}
