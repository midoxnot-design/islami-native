package com.islami.app.sensors

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer

/**
 * Native Arabic Quran Tasmee (recitation check) helper backed by Android SpeechRecognizer.
 * No WebView or JavaScript speech shim required.
 */
object NativeTasmeeHelper {
    private val diacriticsRegex = Regex("[\\u0610-\\u061A\\u064B-\\u065F\\u0670\\u06D6-\\u06ED\\u0640]")
    private val alifRegex = Regex("[إأآٱ]")
    private val nonWordRegex = Regex("[^\\u0621-\\u064A\\s]+")

    fun normalizeArabic(text: String): String =
        text
            .replace(diacriticsRegex, "")
            .replace(alifRegex, "ا")
            .replace("ى", "ي")
            .replace("ة", "ه")
            .replace(nonWordRegex, " ")
            .trim()
            .replace(Regex("\\s+"), " ")

    fun scoreMatchPercent(expected: String, spoken: String): Int {
        val targetWords = normalizeArabic(expected).split(" ").filter { it.isNotEmpty() }
        val spokenWords = normalizeArabic(spoken).split(" ").filter { it.isNotEmpty() }.toSet()
        if (targetWords.isEmpty()) return 0
        val matched = targetWords.count { it in spokenWords }
        return ((matched.toFloat() / targetWords.size.toFloat()) * 100f).toInt().coerceIn(0, 100)
    }

    fun isAvailable(context: Context): Boolean =
        try { SpeechRecognizer.isRecognitionAvailable(context) } catch (_: Exception) { false }

    fun startListening(
        context: Context,
        onPartial: (String) -> Unit,
        onFinal: (String) -> Unit,
        onError: (Int) -> Unit
    ): SpeechRecognizer? {
        if (!isAvailable(context)) {
            onError(SpeechRecognizer.ERROR_AUDIO)
            return null
        }
        val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) = Unit
            override fun onBeginningOfSpeech() = Unit
            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit
            override fun onEndOfSpeech() = Unit
            override fun onError(error: Int) = onError(error)
            override fun onResults(results: Bundle?) {
                val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                onFinal(text)
            }
            override fun onPartialResults(partialResults: Bundle?) {
                val text = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                if (text.isNotEmpty()) onPartial(text)
            }
            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar-SA")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        recognizer.startListening(intent)
        return recognizer
    }
}
