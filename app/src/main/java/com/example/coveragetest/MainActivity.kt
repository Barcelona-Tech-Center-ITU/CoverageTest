package com.example.coveragetest

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.NetworkCell
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.work.*
import com.example.coveragetest.ui.theme.CoverageTestTheme
import com.example.giga_coverage.GatherAndSendData
import com.example.giga_coverage.GigaCoverageConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.TimeUnit

sealed class MeasurementState {
    object Idle : MeasurementState()
    object Sending : MeasurementState()
    data class Success(val time: String) : MeasurementState()
    data class Failed(val error: String) : MeasurementState()
}

class MainActivity : ComponentActivity() {

    companion object {
        private const val REQUEST_CODE = 1001
        private const val BACKGROUND_WORK_TAG = "coverage_background_measurement"
    }

    private val permissions = arrayOf(
        Manifest.permission.ACCESS_FINE_LOCATION,
        Manifest.permission.READ_PHONE_STATE
    )

    private lateinit var dataGatherer: GatherAndSendData
    private var measurementState = mutableStateOf<MeasurementState>(MeasurementState.Idle)

    private fun checkPermissions(): Boolean {
        return permissions.all {
            ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED
        }
    }

    private fun runMeasurement() {
        measurementState.value = MeasurementState.Sending
        CoroutineScope(Dispatchers.IO).launch {
            try {
                dataGatherer.processAndSendData()
                val time = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
                withContext(Dispatchers.Main) {
                    measurementState.value = MeasurementState.Success(time)
                }
            } catch (e: Exception) {
                Log.e("Coverage", "Measurement failed", e)
                withContext(Dispatchers.Main) {
                    measurementState.value = MeasurementState.Failed(e.message ?: "Unknown error")
                }
            }
        }
    }

    private fun scheduleBackgroundMeasurements() {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val workRequest = PeriodicWorkRequestBuilder<MeasurementWorker>(30, TimeUnit.MINUTES)
            .setConstraints(constraints)
            .addTag(BACKGROUND_WORK_TAG)
            .build()

        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            BACKGROUND_WORK_TAG,
            ExistingPeriodicWorkPolicy.KEEP,
            workRequest
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        GigaCoverageConfig.configure {
            baseUrl = AppConfig.apiBaseUrl
            imageUrl = AppConfig.imageUrl
        }
        dataGatherer = GatherAndSendData(this)

        setContent {
            CoverageTestTheme {
                CoverageScreen(
                    state = measurementState.value,
                    onSendClick = {
                        if (checkPermissions()) {
                            runMeasurement()
                        } else {
                            ActivityCompat.requestPermissions(this, permissions, REQUEST_CODE)
                        }
                    }
                )
            }
        }

        // Auto-send on app open and schedule background measurements
        if (checkPermissions()) {
            runMeasurement()
            scheduleBackgroundMeasurements()
        } else {
            ActivityCompat.requestPermissions(this, permissions, REQUEST_CODE)
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_CODE) {
            if (grantResults.isNotEmpty() && grantResults.all { it == PackageManager.PERMISSION_GRANTED }) {
                runMeasurement()
                scheduleBackgroundMeasurements()
            } else {
                measurementState.value = MeasurementState.Failed("Permissions are required to collect coverage data")
            }
        }
    }
}

@Composable
fun CoverageScreen(
    state: MeasurementState,
    onSendClick: () -> Unit
) {
    val backgroundColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .systemBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(32.dp)
        ) {
            Spacer(modifier = Modifier.height(48.dp))

            // Header
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.NetworkCell,
                    contentDescription = null,
                    modifier = Modifier.size(56.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Coverage Measurement",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "This app demonstrates how to use the GIGA Coverage library to collect and send network coverage data to a server.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
            }

            // Status card
            StatusCard(state = state)

            // How it works section
            HowItWorksCard()

            // Send button
            Button(
                onClick = onSendClick,
                enabled = state !is MeasurementState.Sending,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                AnimatedContent(targetState = state is MeasurementState.Sending, label = "button") { isSending ->
                    if (isSending) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp
                            )
                            Text("Sending...", fontWeight = FontWeight.SemiBold)
                        }
                    } else {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text("Send Measurement", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            // Footer
            Text(
                text = "Also sends data automatically every 30 minutes in the background.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(bottom = 16.dp)
            )
        }
    }
}

@Composable
fun StatusCard(state: MeasurementState) {
    val (icon, title, subtitle, iconTint) = when (state) {
        is MeasurementState.Idle -> StatusInfo(
            Icons.Outlined.AccessTime,
            "Not sent yet",
            "Press the button or wait for auto-send",
            MaterialTheme.colorScheme.onSurfaceVariant
        )
        is MeasurementState.Sending -> StatusInfo(
            Icons.Filled.NetworkCell,
            "Sending...",
            "Collecting data and uploading to server",
            MaterialTheme.colorScheme.primary
        )
        is MeasurementState.Success -> StatusInfo(
            Icons.Filled.CheckCircle,
            "Sent successfully",
            "Last sent at ${state.time}",
            Color(0xFF34A853)
        )
        is MeasurementState.Failed -> StatusInfo(
            Icons.Filled.Error,
            "Send failed",
            state.error,
            MaterialTheme.colorScheme.error
        )
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 4.dp,
                shape = RoundedCornerShape(14.dp),
                ambientColor = Color.Black.copy(alpha = 0.08f),
                spotColor = Color.Black.copy(alpha = 0.06f)
            ),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (state is MeasurementState.Sending) {
                CircularProgressIndicator(
                    modifier = Modifier.size(28.dp),
                    color = iconTint,
                    strokeWidth = 2.5.dp
                )
            } else {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(28.dp),
                    tint = iconTint
                )
            }
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

data class StatusInfo(
    val icon: ImageVector,
    val title: String,
    val subtitle: String,
    val tint: Color
)

@Composable
fun HowItWorksCard() {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        tonalElevation = 0.dp
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "What data is collected?",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            val items = listOf(
                "GPS location (latitude, longitude, accuracy)",
                "Signal strength (dBm and ASU)",
                "Cell info (MCC, MNC, Cell ID)",
                "Download and upload speeds",
                "Timestamp"
            )
            items.forEach { item ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Text(
                        text = "•",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = item,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
