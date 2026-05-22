package com.example.justsms.model

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

class ModelDownloader(private val context: Context) {

    companion object {
        private const val TAG = "ModelDownloader"
        private const val MODEL_URL = "https://storage.googleapis.com/tfhub-modules/google/sms_spam_detection/1/model.tflite"
        private const val MODEL_FILENAME = "sms_spam_model.tflite"
    }

    /**
     * Проверка наличия модели и загрузка при необходимости
     */
    suspend fun ensureModelExists(): Boolean = withContext(Dispatchers.IO) {
        val modelFile = File(context.filesDir, MODEL_FILENAME)

        if (modelFile.exists()) {
            Log.d(TAG, "Model already exists at: ${modelFile.absolutePath}")
            return@withContext true
        }

        // Пробуем загрузить из assets
        try {
            val inputStream = context.assets.open(MODEL_FILENAME)
            val outputStream = FileOutputStream(modelFile)

            inputStream.copyTo(outputStream, 1024)
            inputStream.close()
            outputStream.close()

            Log.d(TAG, "Model copied from assets")
            return@withContext true
        } catch (e: Exception) {
            Log.e(TAG, "Error copying model from assets: ${e.message}")
        }

        // Если модели нет в assets, пробуем скачать
        try {
            downloadModel(modelFile)
        } catch (e: Exception) {
            Log.e(TAG, "Error downloading model: ${e.message}")
            return@withContext false
        }

        return@withContext modelFile.exists()
    }

    private fun downloadModel(outputFile: File) {
        val url = URL(MODEL_URL)
        val connection = url.openConnection() as HttpURLConnection

        try {
            connection.requestMethod = "GET"
            connection.connectTimeout = 15000
            connection.readTimeout = 15000

            val inputStream = connection.inputStream
            val outputStream = FileOutputStream(outputFile)

            val buffer = ByteArray(4096)
            var bytesRead: Int

            while (inputStream.read(buffer).also { bytesRead = it } != -1) {
                outputStream.write(buffer, 0, bytesRead)
            }

            inputStream.close()
            outputStream.close()

            Log.d(TAG, "Model downloaded successfully")
        } finally {
            connection.disconnect()
        }
    }

    fun getModelPath(): String {
        return File(context.filesDir, MODEL_FILENAME).absolutePath
    }
}