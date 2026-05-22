package com.example.justsms

import android.content.Context
import java.io.BufferedReader
import java.io.InputStreamReader

class TextPreprocessor(private val context: Context) {

    companion object {
        private const val VOCAB_FILE = "vocab.txt"
        private const val MAX_SEQUENCE_LENGTH = 128
        private const val MODEL_INPUT_SIZE = 512 // Размерность вектора для модели
    }

    /**
     * Предобработка текста SMS
     */
    fun preprocessText(text: String): FloatArray {
        // Очистка текста
        val cleanedText = cleanText(text)

        // Токенизация
        val tokens = tokenize(cleanedText)

        // Преобразование в числовые признаки
        return extractFeatures(tokens, cleanedText)
    }

    /**
     * Очистка текста от шума
     */
    private fun cleanText(text: String): String {
        var cleaned = text.lowercase()

        // Удаление специальных символов, оставляя буквы, цифры и пробелы
        cleaned = cleaned.replace(Regex("[^a-zа-яё0-9\\s]"), " ")

        // Удаление множественных пробелов
        cleaned = cleaned.replace(Regex("\\s+"), " ").trim()

        // Замена цифровых последовательностей на токен NUMBER
        cleaned = cleaned.replace(Regex("\\b\\d+\\b"), " NUMBER ")

        // Удаление стоп-слов для русского языка
        val stopWords = setOf(
            "и", "в", "во", "не", "что", "он", "на", "я", "с", "со", "как",
            "а", "то", "все", "она", "так", "но", "же", "по", "из", "у",
            "от", "за", "для", "до", "или", "если", "бы", "его", "нам"
        )

        val words = cleaned.split(" ")
            .filter { it !in stopWords }

        return words.joinToString(" ")
    }

    /**
     * Простая токенизация
     */
    private fun tokenize(text: String): List<String> {
        return text.split(" ")
            .filter { it.isNotEmpty() }
            .take(MAX_SEQUENCE_LENGTH)
    }

    /**
     * Извлечение признаков для модели
     */
    private fun extractFeatures(tokens: List<String>, text: String): FloatArray {
        val features = FloatArray(MODEL_INPUT_SIZE)

        // Признак 1: Длина сообщения
        features[0] = text.length.toFloat() / 500f

        // Признак 2: Количество слов
        features[1] = tokens.size.toFloat() / MAX_SEQUENCE_LENGTH.toFloat()

        // Признак 3: Наличие ссылок (HTTP, HTTPS, www)
        features[2] = if (text.contains(Regex("https?://|www\\.|http://"))) 1.0f else 0.0f

        // Признак 4: Наличие номеров телефонов
        features[3] = if (text.contains(Regex("\\+?\\d[\\d\\-()\\s]{5,}\\d"))) 1.0f else 0.0f

        // Признак 5: Количество цифр
        val digitCount = text.count { it.isDigit() }
        features[4] = digitCount.toFloat() / text.length.toFloat()

        // Признак 6: Количество заглавных букв
        val upperCount = text.count { it.isUpperCase() }
        features[5] = upperCount.toFloat() / text.length.toFloat()

        // Признак 7: Наличие спам-слов
        val spamWords = setOf(
            "бесплатно", "выиграл", "приз", "акция", "скидка", "предложение",
            "кредит", "займ", "одобрен", "бесплатный", "поздравляем", "гарантировано",
            "специальное", "лимитированное", "перезвоните", "заработок", "миллион",
            "free", "win", "prize", "offer", "discount", "urgent", "limited"
        )

        features[6] = if (tokens.any { it in spamWords }) 1.0f else 0.0f

        // Признак 8-15: Хеш слова для первых 8 токенов (если есть)
        for (i in 0 until minOf(8, tokens.size)) {
            val hash = Math.abs(tokens[i].hashCode()) % 1000
            features[7 + i] = hash.toFloat() / 1000f
        }

        // Признак 16: Наличие эмоциональных знаков (!!, !?, ???)
        features[15] = if (text.contains(Regex("[!?]{2,}"))) 1.0f else 0.0f

        // Признак 17: Отношение слов к символам
        features[16] = if (text.isNotEmpty()) tokens.size.toFloat() / text.length.toFloat() else 0f

        // Признак 18: Наличие email
        features[17] = if (text.contains(Regex("[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}"))) 1.0f else 0.0f

        // Признак 19: Средняя длина слова
        features[18] = if (tokens.isNotEmpty()) tokens.sumOf { it.length }.toFloat() / tokens.size.toFloat() / 20f else 0f

        // Признак 20: Наличие ключевых финансовых слов
        val financialWords = setOf(
            "банк", "карта", "счет", "платеж", "рублей", "доллар", "перевод",
            "заблокирована", "подтвердите", "пароль", "данные", "безопасность"
        )
        features[19] = if (tokens.any { it in financialWords }) 1.0f else 0.0f

        return features
    }

    /**
     * Простое векторное представление текста (Bag of Words)
     */
    fun createBagOfWords(text: String, vocabulary: List<String>): FloatArray {
        val cleanedText = cleanText(text)
        val tokens = tokenize(cleanedText)
        val bow = FloatArray(vocabulary.size)

        for (token in tokens) {
            val index = vocabulary.indexOf(token)
            if (index != -1) {
                bow[index] += 1f
            }
        }

        // Нормализация
        val maxFreq = bow.maxOrNull() ?: 1f
        if (maxFreq > 0) {
            for (i in bow.indices) {
                bow[i] /= maxFreq
            }
        }

        return bow
    }
}