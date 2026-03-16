package com.example.coveragetest

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.util.Log
import android.widget.Button
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.example.coveragetest.ui.theme.CoverageTestTheme

import com.example.giga_coverage.GigaCoverageConfig
import com.example.giga_coverage.GatherAndSendData
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {

    companion object {
        private const val REQUEST_CODE = 1001
    }

    private val permissions = arrayOf(
        Manifest.permission.ACCESS_FINE_LOCATION,
        Manifest.permission.READ_PHONE_STATE
    )

    private lateinit var dataGatherer: GatherAndSendData

    private fun checkPermissions(): Boolean {
        return permissions.all {
            ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED
        }
    }

    private fun runMeasurement() {
        CoroutineScope(Dispatchers.IO).launch {
            try {
                dataGatherer.processAndSendData()
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@MainActivity, "Measurement completed", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@MainActivity, "Measurement failed: ${e.message}", Toast.LENGTH_SHORT).show()
                }
                Log.e("Coverage", "Measurement failed", e)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val buttonOne = findViewById<Button>(R.id.buttonOne)
        val buttonTwo = findViewById<Button>(R.id.buttonTwo)

        GigaCoverageConfig.configure {
            baseUrl = "http://coverageapi-backend-vv1uy5-385f88-35-156-221-100.traefik.me"
            imageUrl = "https://www.mestraloposicions.cat/wp-content/uploads/2024/06/board-361516_1280.jpg" // Optional
        }
        dataGatherer = GatherAndSendData(this)

        buttonOne.setOnClickListener {
            if (checkPermissions()) {
                runMeasurement()
            } else {
                ActivityCompat.requestPermissions(this, permissions, REQUEST_CODE)
            }
        }

        buttonTwo.setOnClickListener {
            Toast.makeText(this, "Button 2 clicked", Toast.LENGTH_SHORT).show()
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
            } else {
                Toast.makeText(this, "Permissions are required for measurement", Toast.LENGTH_SHORT).show()
            }
        }
    }
}