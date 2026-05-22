package com.example.justsms

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.tensorflow.lite.Interpreter
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

data class ClassificationResult(
    val isSpam: Boolean,
    val spamProbability: Float,
    val label: String,
    val confidence: Float,
    val details: String
)

class SmsClassifier(private val context: Context) {

    companion object {
        private const val TAG = "SmsClassifier"
        private const val MODEL_INPUT_SIZE = 20
        private const val THRESHOLD = 0.5f
    }

    private var interpreter: Interpreter? = null
    private val preprocessor = TextPreprocessor(context)

    suspend fun initialize(): Boolean = withContext(Dispatchers.IO) {
        try {
            val assetManager = context.assets
            val inputStream = assetManager.open("sms_spam_model.tflite")
            val modelBuffer = inputStream.readBytes()
            inputStream.close()

            val modelFile = File(context.filesDir, "sms_spam_model.tflite")
            modelFile.writeBytes(modelBuffer)

            interpreter = Interpreter(modelFile)
            Log.d(TAG, "Model initialized successfully")
            return@withContext true
        } catch (e: Exception) {
            Log.e(TAG, "Error initializing model: ${e.message}")
            e.printStackTrace()
            return@withContext false
        }
    }

    suspend fun classifySms(smsText: String): ClassificationResult = withContext(Dispatchers.IO) {
        if (interpreter == null) {
            return@withContext ClassificationResult(
                isSpam = false,
                spamProbability = 0f,
                label = "Ошибка",
                confidence = 0f,
                details = "Модель не инициализирована"
            )
        }

        val inputFeatures = preprocessor.preprocessText(smsText)

        val inputBuffer = ByteBuffer.allocateDirect(MODEL_INPUT_SIZE * 4)
        inputBuffer.order(ByteOrder.nativeOrder())

        for (i in 0 until MODEL_INPUT_SIZE) {
            inputBuffer.putFloat(inputFeatures[i])
        }
        inputBuffer.rewind()

        val outputBuffer = ByteBuffer.allocateDirect(4)
        outputBuffer.order(ByteOrder.nativeOrder())

        interpreter?.run(inputBuffer, outputBuffer)
        outputBuffer.rewind()

        val probability = outputBuffer.float
        val isSpam = probability > THRESHOLD

        val label = if (isSpam) "🚫 СПАМ" else "✅ НЕ СПАМ"
        val confidence = if (isSpam) probability else 1 - probability

        val details = buildString {
            append("Вероятность спама: ${String.format("%.1f", probability * 100)}%\n")
            append("Длина сообщения: ${smsText.length} символов\n")
            append("Количество слов: ${smsText.split("\\s+".toRegex()).size}\n")

            val hasUrl = smsText.contains(Regex("https?://|www\\."))
            val hasPhone = smsText.contains(Regex("\\+?\\d[\\d\\-()\\s]{5,}\\d"))

            if (hasUrl) append("Обнаружена ссылка\n")
            if (hasPhone) append("Обнаружен номер телефона\n")

            if (isSpam) {
                append("\n⚠️ Рекомендуется не переходить по ссылкам и не отвечать на сообщение")
            } else {
                append("\n✓ Сообщение выглядит безопасным")
            }
        }

        ClassificationResult(
            isSpam = isSpam,
            spamProbability = probability,
            label = label,
            confidence = confidence,
            details = details
        )
    }

    fun close() {
        interpreter?.close()
        interpreter = null
    }
}