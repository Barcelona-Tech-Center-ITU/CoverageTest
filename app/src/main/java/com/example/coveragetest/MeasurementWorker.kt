package com.example.coveragetest

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.giga_coverage.GatherAndSendData
import com.example.giga_coverage.GigaCoverageConfig

class MeasurementWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        return try {
            GigaCoverageConfig.configure {
                baseUrl = AppConfig.apiBaseUrl
                imageUrl = AppConfig.imageUrl
            }
            val gatherer = GatherAndSendData(applicationContext)
            gatherer.processAndSendData()
            Log.d("MeasurementWorker", "Background measurement sent successfully")
            Result.success()
        } catch (e: Exception) {
            Log.e("MeasurementWorker", "Background measurement failed", e)
            Result.failure()
        }
    }
}
