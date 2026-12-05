package ai.arena.app.presentation.live

import ai.arena.app.data.remote.toUserMessage
import ai.arena.app.domain.model.ChatMode
import ai.arena.app.domain.model.Message
import ai.arena.app.domain.model.MessageRole
import ai.arena.app.domain.model.StreamEvent
import ai.arena.app.domain.repository.ChatRepository
import ai.arena.app.domain.repository.SettingsRepository
import ai.arena.app.domain.usecase.BuildCompletionRequestUseCase
import ai.arena.app.presentation.voice.Speaker
import ai.arena.app.presentation.voice.VoiceInputController
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

data class LiveUiState(
    val listening: Boolean = false,
    val speaking: Boolean = false,
    val userText: String = "",
    val assistantText: String = "",
    val status: String = "Говорите…",
    val error: String? = null,
)

/**
 * Голосовой диалог (Live-режим): распознавание речи → запрос к модели → озвучивание ответа
 * по предложениям → автоматическое возвращение к прослушиванию.
 */
class LiveViewModel(
    private val chatRepository: ChatRepository,
    private val settingsRepository: SettingsRepository,
    private val buildCompletionRequest: BuildCompletionRequestUseCase,
    private val voiceInput: VoiceInputController,
    private val speaker: Speaker,
) : ViewModel() {

    private val _ui = MutableStateFlow(LiveUiState())
    val ui: StateFlow<LiveUiState> = _ui.asStateFlow()

    /** Уровень громкости микрофона 0..1 для анимации. */
    val level: StateFlow<Float> = voiceInput.level

    /** Промежуточный текст распознавания, пока пользователь говорит. */
    val partialText: StateFlow<String> = voiceInput.partialText

    private var job: Job? = null
    private var history: List<Message> = emptyList()
    private var lastUtteranceId: String? = null
    private var started = false
    private var idleRestarts = 0

    init {
        speaker.onUtteranceDone = { id ->
            if (started && id == lastUtteranceId) beginListening()
        }
        speaker.onUtteranceError = {
            if (started && job?.isActive != true && !_ui.value.listening) beginListening()
        }
        viewModelScope.launch {
            speaker.isSpeaking.collect { speaking -> _ui.update { it.copy(speaking = speaking) } }
        }
    }

    fun start() {
        started = true
        job?.cancel()
        history = emptyList()
        lastUtteranceId = null
        idleRestarts = 0
        _ui.value = LiveUiState()
        if (!voiceInput.isAvailable()) {
            _ui.update { it.copy(error = "Распознавание речи недоступно на этом устройстве") }
            return
        }
        beginListening()
    }

    fun stopAll() {
        started = false
        job?.cancel()
        voiceInput.cancel()
        speaker.stop()
        _ui.update { it.copy(listening = false, speaking = false, status = "Говорите…") }
    }

    fun onMicClick() {
        idleRestarts = 0
        when {
            _ui.value.listening -> voiceInput.cancel()
            _ui.value.speaking || job?.isActive == true -> {
                job?.cancel()
                speaker.stop()
                beginListening()
            }

            else -> beginListening()
        }
    }

    private fun beginListening() {
        if (!started) return
        lastUtteranceId = null
        _ui.update { it.copy(listening = true, userText = "", status = "Слушаю…") }
        voiceInput.start(
            onFinal = { text ->
                idleRestarts = 0
                handleSpeech(text)
            },
            onEnd = {
                _ui.update { it.copy(listening = false) }
                if (started && job?.isActive != true && !speaker.isSpeaking.value) {
                    if (idleRestarts < MAX_IDLE_RESTARTS) {
                        // Тишина или ошибка распознавания — продолжаем слушать.
                        idleRestarts++
                        beginListening()
                    } else {
                        _ui.update { it.copy(status = "Не удалось распознать речь. Нажмите на микрофон") }
                    }
                }
            },
        )
    }

    private fun handleSpeech(text: String) {
        job?.cancel()
        job = viewModelScope.launch {
            _ui.update {
                it.copy(userText = text, assistantText = "", status = "Думаю…", error = null)
            }
            val settings = settingsRepository.current()
            val userMessage = Message(
                id = UUID.randomUUID().toString(),
                chatId = LIVE_CHAT_ID,
                role = MessageRole.USER,
                content = text,
                createdAt = System.currentTimeMillis(),
            )
            val request = buildCompletionRequest(history + userMessage, settings, null, ChatMode.CHAT)
            val buffer = StringBuilder()
            var spoken = 0

            try {
                chatRepository.streamCompletion(request).collect { event ->
                    if (event is StreamEvent.TextDelta) {
                        buffer.append(event.text)
                        _ui.update { it.copy(assistantText = buffer.toString()) }
                        val current = buffer.toString()
                        val sentenceEnd = current.lastIndexOfAny(charArrayOf('.', '!', '?', '\n'))
                        if (sentenceEnd >= spoken && speaker.available) {
                            lastUtteranceId = speaker.enqueue(current.substring(spoken, sentenceEnd + 1))
                            spoken = sentenceEnd + 1
                        }
                    }
                }

                val rest = buffer.substring(spoken)
                if (rest.isNotBlank() && speaker.available) {
                    lastUtteranceId = speaker.enqueue(rest)
                }

                history = (
                    history + userMessage + Message(
                        id = UUID.randomUUID().toString(),
                        chatId = LIVE_CHAT_ID,
                        role = MessageRole.ASSISTANT,
                        content = buffer.toString(),
                        createdAt = System.currentTimeMillis(),
                    )
                    ).takeLast(12)

                if (lastUtteranceId == null || !speaker.available) {
                    beginListening()
                } else {
                    _ui.update { it.copy(status = "Отвечаю…") }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _ui.update { it.copy(error = error.toUserMessage(), status = "Слушаю…") }
                beginListening()
            }
        }
    }

    override fun onCleared() {
        voiceInput.destroy()
        speaker.shutdown()
        super.onCleared()
    }

    private companion object {
        const val LIVE_CHAT_ID = "live"
        const val MAX_IDLE_RESTARTS = 3
    }
}
