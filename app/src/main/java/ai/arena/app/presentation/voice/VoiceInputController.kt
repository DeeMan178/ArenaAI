package ai.arena.app.presentation.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Обёртка над системным SpeechRecognizer: распознавание речи для голосового ввода
 * и для Live-режима. Все методы вызываются из главного потока.
 */
class VoiceInputController(private val context: Context) {

    private var recognizer: SpeechRecognizer? = null
    private var onFinal: ((String) -> Unit)? = null
    private var onEnd: (() -> Unit)? = null
    private var active = false

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _partialText = MutableStateFlow("")
    val partialText: StateFlow<String> = _partialText.asStateFlow()

    /** Уровень громкости 0..1 — для анимации звуковой волны. */
    private val _level = MutableStateFlow(0f)
    val level: StateFlow<Float> = _level.asStateFlow()

    fun isAvailable(): Boolean = SpeechRecognizer.isRecognitionAvailable(context)

    fun start(
        language: String = "ru-RU",
        onFinal: (String) -> Unit,
        onEnd: () -> Unit = {},
    ) {
        if (!isAvailable()) {
            onEnd()
            return
        }
        this.onFinal = onFinal
        this.onEnd = onEnd
        if (recognizer == null) {
            recognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
                setRecognitionListener(listener)
            }
        }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, language)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        _partialText.value = ""
        _level.value = 0f
        active = true
        _isListening.value = true
        runCatching { recognizer?.startListening(intent) }.onFailure {
            active = false
            _isListening.value = false
            onEnd()
        }
    }

    /** Останавливает распознавание и возвращает накопленный текст. */
    fun stop() {
        if (active) runCatching { recognizer?.stopListening() }
    }

    fun cancel() {
        active = false
        runCatching { recognizer?.cancel() }
        _isListening.value = false
        _level.value = 0f
    }

    fun destroy() {
        active = false
        runCatching { recognizer?.destroy() }
        recognizer = null
        _isListening.value = false
    }

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) = Unit

        override fun onBeginningOfSpeech() = Unit

        override fun onRmsChanged(rmsdB: Float) {
            _level.value = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
        }

        override fun onBufferReceived(buffer: ByteArray?) = Unit

        override fun onEndOfSpeech() {
            _level.value = 0f
        }

        override fun onError(error: Int) {
            if (!active) return
            active = false
            _isListening.value = false
            _level.value = 0f
            onEnd?.invoke()
        }

        override fun onResults(results: Bundle?) {
            if (!active) return
            active = false
            _isListening.value = false
            _level.value = 0f
            val text = results
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()
                .orEmpty()
            if (text.isNotBlank()) {
                _partialText.value = text
                onFinal?.invoke(text)
            }
            onEnd?.invoke()
        }

        override fun onPartialResults(partialResults: Bundle?) {
            if (!active) return
            val text = partialResults
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()
                .orEmpty()
            if (text.isNotBlank()) _partialText.value = text
        }

        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }
}
