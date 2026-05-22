package com.example.justsms

import android.graphics.Color
import android.os.Bundle
import android.util.Log
import android.view.View
import android.view.animation.AnimationUtils
import androidx.appcompat.app.AppCompatActivity
import androidx.cardview.widget.CardView
import androidx.lifecycle.lifecycleScope
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import kotlinx.coroutines.launch
import android.widget.ProgressBar
import android.widget.TextView

class MainActivity : AppCompatActivity() {

    private lateinit var smsInput: TextInputEditText
    private lateinit var analyzeButton: MaterialButton
    private lateinit var clearButton: MaterialButton
    private lateinit var progressBar: ProgressBar
    private lateinit var resultCard: CardView
    private lateinit var resultLabel: TextView
    private lateinit var confidenceText: TextView
    private lateinit var confidenceBar: ProgressBar
    private lateinit var detailsText: TextView

    private lateinit var classifier: SmsClassifier

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        initializeViews()
        initializeClassifier()
        setupListeners()
    }

    private fun initializeViews() {
        smsInput = findViewById(R.id.smsInput)
        analyzeButton = findViewById(R.id.analyzeButton)
        clearButton = findViewById(R.id.clearButton)
        progressBar = findViewById(R.id.progressBar)
        resultCard = findViewById(R.id.resultCard)
        resultLabel = findViewById(R.id.resultLabel)
        confidenceText = findViewById(R.id.confidenceText)
        confidenceBar = findViewById(R.id.confidenceBar)
        detailsText = findViewById(R.id.detailsText)
    }

    private fun initializeClassifier() {
        classifier = SmsClassifier(this)

        lifecycleScope.launch {
            showProgress(true)
            analyzeButton.isEnabled = false

            try {
                val initialized = classifier.initialize()
                if (initialized) {
                    analyzeButton.isEnabled = true
                    updateStatus("Модель загружена, можно анализировать SMS")
                } else {
                    updateStatus("Ошибка инициализации модели")
                }
            } catch (e: Exception) {
                updateStatus("Ошибка: ${e.message}")
                Log.e("MainActivity", "Init error", e)
            }

            showProgress(false)
        }
    }

    private fun setupListeners() {
        analyzeButton.setOnClickListener {
            val smsText = smsInput.text.toString().trim()

            if (smsText.isEmpty()) {
                smsInput.error = "Введите текст SMS"
                return@setOnClickListener
            }

            analyzeSms(smsText)
        }

        clearButton.setOnClickListener {
            smsInput.text?.clear()
            resultCard.visibility = View.GONE
            smsInput.error = null
        }
    }

    private fun analyzeSms(smsText: String) {
        lifecycleScope.launch {
            showProgress(true)
            analyzeButton.isEnabled = false

            try {
                val result = classifier.classifySms(smsText)
                displayResult(result)
            } catch (e: Exception) {
                updateStatus("Ошибка анализа: ${e.message}")
                Log.e("MainActivity", "Analysis error", e)
            } finally {
                showProgress(false)
                analyzeButton.isEnabled = true
            }
        }
    }

    private fun displayResult(result: ClassificationResult) {
        resultCard.visibility = View.VISIBLE

        val animation = AnimationUtils.loadAnimation(this, android.R.anim.fade_in)
        resultCard.startAnimation(animation)

        resultLabel.text = result.label
        resultLabel.setTextColor(
            if (result.isSpam)
                Color.parseColor("#D32F2F")
            else
                Color.parseColor("#388E3C")
        )

        confidenceText.text = "Уверенность: ${String.format("%.1f", result.confidence * 100)}%"
        confidenceBar.progress = (result.confidence * 100).toInt()

        if (result.confidence > 0.9f) {
            confidenceBar.progressTintList =
                if (result.isSpam)
                    android.content.res.ColorStateList.valueOf(Color.parseColor("#D32F2F"))
                else
                    android.content.res.ColorStateList.valueOf(Color.parseColor("#388E3C"))
        } else {
            confidenceBar.progressTintList =
                android.content.res.ColorStateList.valueOf(Color.parseColor("#FFA726"))
        }

        detailsText.text = result.details
    }

    private fun showProgress(show: Boolean) {
        progressBar.visibility = if (show) View.VISIBLE else View.GONE
    }

    private fun updateStatus(message: String) {
        resultCard.visibility = View.VISIBLE
        resultLabel.text = message
        resultLabel.setTextColor(Color.parseColor("#757575"))
        confidenceText.text = ""
        confidenceBar.progress = 0
        detailsText.text = ""
    }

    override fun onDestroy() {
        super.onDestroy()
        classifier.close()
    }
}