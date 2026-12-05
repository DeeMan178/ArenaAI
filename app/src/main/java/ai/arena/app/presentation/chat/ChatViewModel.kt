package ai.arena.app.presentation.chat

import ai.arena.app.data.remote.AttachmentStore
import ai.arena.app.data.remote.MissingApiKeyException
import ai.arena.app.data.remote.toUserMessage
import ai.arena.app.domain.model.AppSettings
import ai.arena.app.domain.model.Attachment
import ai.arena.app.domain.model.AttachmentKind
import ai.arena.app.domain.model.ChatMode
import ai.arena.app.domain.model.LibraryItem
import ai.arena.app.domain.model.LibraryItemType
import ai.arena.app.domain.model.Message
import ai.arena.app.domain.model.MessageRole
import ai.arena.app.domain.model.MessageStatus
import ai.arena.app.domain.model.ModelInfo
import ai.arena.app.domain.model.Notebook
import ai.arena.app.domain.model.ProviderType
import ai.arena.app.domain.model.StreamEvent
import ai.arena.app.domain.model.prettifyModelName
import ai.arena.app.domain.repository.ChatRepository
import ai.arena.app.domain.repository.LibraryRepository
import ai.arena.app.domain.repository.NotebookRepository
import ai.arena.app.domain.repository.SettingsRepository
import ai.arena.app.domain.usecase.BuildCompletionRequestUseCase
import ai.arena.app.domain.usecase.GenerateChatTitleUseCase
import ai.arena.app.domain.usecase.TaskChecklist
import ai.arena.app.presentation.launchSafely
import ai.arena.app.presentation.voice.Speaker
import ai.arena.app.presentation.voice.VoiceInputController
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

data class ChatUiState(
    val input: String = "",
    val mode: ChatMode = ChatMode.CHAT,
    /** ID открытого чата; null — новый диалог. */
    val chatId: String? = null,
    val isTemporary: Boolean = false,
    val isStreaming: Boolean = false,
    val notebook: Notebook? = null,
    val attachments: List<Attachment> = emptyList(),
    val attaching: Boolean = false,
    val userName: String = "Дмитрий",
    val modelId: String = "",
    val modelLabel: String = "",
    val models: List<ModelInfo> = emptyList(),
    val modelsLoading: Boolean = false,
    val sendWithEnter: Boolean = true,
    val activeProvider: ProviderType = ProviderType.ARENA,
    /** Провайдер требует API-ключ, но он не задан. */
    val apiKeyMissing: Boolean = false,
    /** Показать диалог «нужен API-ключ». */
    val needsApiKey: Boolean = false,
    val error: String? = null,
    val notice: String? = null,
)

/**
 * Состояние чата. Сообщения берутся из Room (или из памяти для временного чата),
 * а текущий потоковый ответ живёт в [streaming] и подменяет заглушку до записи в БД —
 * так интерфейс обновляется на каждый токен без лишних запросов к базе.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ChatViewModel(
    private val chatRepository: ChatRepository,
    private val settingsRepository: SettingsRepository,
    private val notebookRepository: NotebookRepository,
    private val libraryRepository: LibraryRepository,
    private val attachmentStore: AttachmentStore,
    private val buildCompletionRequest: BuildCompletionRequestUseCase,
    private val generateChatTitle: GenerateChatTitleUseCase,
    private val voiceInput: VoiceInputController,
    private val speaker: Speaker,
) : ViewModel() {

    private val _ui = MutableStateFlow(ChatUiState())
    val ui: StateFlow<ChatUiState> = _ui.asStateFlow()

    val voiceListening: StateFlow<Boolean> = voiceInput.isListening

    private val currentChatId = MutableStateFlow<String?>(null)
    private val tempMessages = MutableStateFlow<List<Message>>(emptyList())
    private val streaming = MutableStateFlow<Message?>(null)
    private var streamJob: Job? = null

    private val baseMessages: Flow<List<Message>> = currentChatId.flatMapLatest { id ->
        if (id == null) tempMessages else chatRepository.observeMessages(id)
    }

    val messages: StateFlow<List<Message>> = combine(baseMessages, streaming) { base, live ->
        merge(base, live)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        launchSafely(onError = ::showError) {
            settingsRepository.settings.collect { settings ->
                val config = settings.activeConfig
                val models = (listOf(config.model) + config.knownModels).distinct()
                    .map { ModelInfo(it, prettifyModelName(it)) }
                val keyMissing = settings.activeProvider.requiresApiKey &&
                    settingsRepository.apiKey(settings.activeProvider).isBlank()
                _ui.update {
                    it.copy(
                        userName = settings.userName,
                        modelId = config.model,
                        modelLabel = prettifyModelName(config.model),
                        models = models,
                        sendWithEnter = settings.sendWithEnter,
                        activeProvider = settings.activeProvider,
                        apiKeyMissing = keyMissing,
                    )
                }
            }
        }
        launchSafely(onError = ::showError) {
            voiceInput.partialText.collect { text ->
                if (text.isNotBlank() && voiceInput.isListening.value) {
                    _ui.update { it.copy(input = text) }
                }
            }
        }
    }

    // ---------- Ввод ----------

    fun updateInput(text: String) = _ui.update { it.copy(input = text) }

    fun setMode(mode: ChatMode) = _ui.update { it.copy(mode = mode) }

    fun showNotice(text: String) = _ui.update { it.copy(notice = text) }

    fun consumeNotice() = _ui.update { it.copy(notice = null) }

    fun dismissError() = _ui.update { it.copy(error = null) }

    fun dismissNeedsApiKey() = _ui.update { it.copy(needsApiKey = false) }

    /** Пересчитывает, задан ли ключ (после возврата из настроек). */
    fun refreshApiKeyState() {
        launchSafely(onError = ::showError) {
            val settings = settingsRepository.current()
            val missing = settings.activeProvider.requiresApiKey &&
                settingsRepository.apiKey(settings.activeProvider).isBlank()
            _ui.update { it.copy(activeProvider = settings.activeProvider, apiKeyMissing = missing) }
        }
    }

    /** Провайдерам вроде Arena AI ключ обязателен: без него показываем диалог, а не ошибку. */
    private suspend fun ensureApiKey(): Boolean {
        val settings = settingsRepository.current()
        if (!settings.activeProvider.requiresApiKey) return true
        if (settingsRepository.apiKey(settings.activeProvider).isNotBlank()) return true
        _ui.update {
            it.copy(needsApiKey = true, activeProvider = settings.activeProvider, apiKeyMissing = true)
        }
        return false
    }

    private fun showError(error: Throwable) = _ui.update {
        it.copy(
            isStreaming = false,
            attaching = false,
            modelsLoading = false,
            error = error.toUserMessage(),
        )
    }

    fun attachUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        launchSafely(onError = ::showError) {
            _ui.update { it.copy(attaching = true) }
            var failure: String? = null
            val imported = mutableListOf<Attachment>()
            uris.forEach { uri ->
                runCatching { attachmentStore.import(uri) }
                    .onSuccess { attachment ->
                        imported += attachment
                        libraryRepository.addItem(
                            LibraryItem(
                                id = attachment.id,
                                type = if (attachment.kind == AttachmentKind.IMAGE) {
                                    LibraryItemType.IMAGE
                                } else {
                                    LibraryItemType.FILE
                                },
                                title = attachment.name,
                                content = "",
                                path = attachment.path,
                                mimeType = attachment.mimeType,
                                createdAt = System.currentTimeMillis(),
                            ),
                        )
                    }
                    .onFailure { error -> failure = error.message ?: "Не удалось прикрепить файл" }
            }
            _ui.update {
                it.copy(attachments = it.attachments + imported, attaching = false, error = failure)
            }
        }
    }

    fun removeAttachment(id: String) = _ui.update { it.copy(attachments = it.attachments.filterNot { a -> a.id == id }) }

    fun toggleVoiceInput() {
        if (voiceInput.isListening.value) {
            voiceInput.stop()
            return
        }
        if (!voiceInput.isAvailable()) {
            showNotice("Распознавание речи недоступно на этом устройстве")
            return
        }
        voiceInput.start(onFinal = { text -> _ui.update { it.copy(input = text) } })
    }

    // ---------- Модели ----------

    fun selectModel(id: String) {
        launchSafely(onError = ::showError) {
            settingsRepository.update { settings ->
                val config = settings.activeConfig
                settings.copy(providers = settings.providers + (settings.activeProvider to config.copy(model = id)))
            }
        }
    }

    fun refreshModels() {
        launchSafely(onError = ::showError) {
            if (!ensureApiKey()) return@launchSafely
            _ui.update { it.copy(modelsLoading = true) }
            chatRepository.listModels()
                .onSuccess { list ->
                    settingsRepository.update { settings ->
                        val config = settings.activeConfig
                        val merged = (listOf(config.model) + list.map { it.id }).distinct()
                        settings.copy(
                            providers = settings.providers +
                                (settings.activeProvider to config.copy(knownModels = merged)),
                        )
                    }
                    _ui.update { it.copy(modelsLoading = false, notice = "Загружено моделей: ${list.size}") }
                }
                .onFailure { error ->
                    _ui.update { it.copy(modelsLoading = false, error = error.toUserMessage()) }
                }
        }
    }

    // ---------- Управление чатами ----------

    fun newChat(notebook: Notebook? = null) {
        streamJob?.cancel()
        currentChatId.value = null
        tempMessages.value = emptyList()
        streaming.value = null
        _ui.update {
            it.copy(
                chatId = null,
                isTemporary = false,
                isStreaming = false,
                notebook = notebook,
                mode = ChatMode.CHAT,
                attachments = emptyList(),
                error = null,
            )
        }
    }

    fun openChat(chatId: String) {
        streamJob?.cancel()
        currentChatId.value = chatId
        tempMessages.value = emptyList()
        streaming.value = null
        _ui.update {
            it.copy(
                chatId = chatId,
                isTemporary = false,
                isStreaming = false,
                attachments = emptyList(),
                error = null,
            )
        }
        launchSafely(onError = ::showError) {
            val chat = chatRepository.getChat(chatId) ?: return@launchSafely
            val notebook = chat.notebookId?.let { notebookRepository.getNotebook(it) }
            _ui.update { it.copy(mode = chat.mode, notebook = notebook) }
        }
    }

    /** Временный чат не сохраняется в историю. При выключении диалог переносится в БД. */
    fun toggleTemporary() {
        if (_ui.value.isStreaming) return
        if (!_ui.value.isTemporary) {
            currentChatId.value = null
            tempMessages.value = emptyList()
            _ui.update {
                it.copy(chatId = null, isTemporary = true, notice = "Временный чат: история не сохраняется")
            }
            return
        }
        val temp = tempMessages.value
        launchSafely(onError = ::showError) {
            if (temp.isEmpty()) {
                _ui.update { it.copy(isTemporary = false) }
                return@launchSafely
            }
            val settings = settingsRepository.current()
            val chat = chatRepository.createChat(
                title = generateChatTitle(temp.first().content, temp.first().attachments.firstOrNull()?.name),
                notebookId = _ui.value.notebook?.id,
                modelId = settings.activeConfig.model,
                mode = _ui.value.mode,
            )
            temp.forEach { message -> chatRepository.saveMessage(message.copy(chatId = chat.id)) }
            tempMessages.value = emptyList()
            currentChatId.value = chat.id
            _ui.update { it.copy(chatId = chat.id, isTemporary = false, notice = "Чат сохранён в историю") }
        }
    }

    // ---------- Генерация ----------

    fun send() {
        val state = _ui.value
        if (state.isStreaming) return
        val text = state.input.trim()
        val attachments = state.attachments
        if (text.isEmpty() && attachments.isEmpty()) return

        val temporary = state.isTemporary
        launchSafely(onError = ::showError) {
            if (!ensureApiKey()) return@launchSafely
            _ui.update { it.copy(input = "", attachments = emptyList(), error = null) }
            var chatId = if (temporary) null else currentChatId.value
            if (!temporary && chatId == null) {
                val settings = settingsRepository.current()
                chatId = chatRepository.createChat(
                    title = generateChatTitle(text, attachments.firstOrNull()?.name),
                    notebookId = state.notebook?.id,
                    modelId = settings.activeConfig.model,
                    mode = state.mode,
                ).id
                currentChatId.value = chatId
                _ui.update { it.copy(chatId = chatId) }
            }
            val userMessage = Message(
                id = UUID.randomUUID().toString(),
                chatId = chatId ?: TEMP_CHAT_ID,
                role = MessageRole.USER,
                content = text,
                attachments = attachments,
                createdAt = System.currentTimeMillis(),
            )
            if (temporary) {
                tempMessages.update { it + userMessage }
            } else {
                chatRepository.saveMessage(userMessage)
            }
            val history = if (temporary) tempMessages.value else chatRepository.getMessages(chatId!!)
            generate(chatId, temporary, history, state.mode, state.notebook)
        }
    }

    /** Перегенерация последнего ответа: удаляет его и повторяет запрос. */
    fun regenerate() {
        if (_ui.value.isStreaming) return
        val list = messages.value
        val index = list.indexOfLast { it.role == MessageRole.ASSISTANT }
        if (index <= 0) return
        val assistant = list[index]
        val history = list.subList(0, index)
        if (history.lastOrNull()?.role != MessageRole.USER) return

        val temporary = _ui.value.isTemporary && currentChatId.value == null
        val chatId = currentChatId.value
        launchSafely(onError = ::showError) {
            if (!ensureApiKey()) return@launchSafely
            if (temporary) {
                tempMessages.update { list -> list.filterNot { it.id == assistant.id } }
            } else if (chatId != null) {
                chatRepository.deleteMessagesFrom(chatId, assistant.id)
            }
            generate(chatId, temporary, history, _ui.value.mode, _ui.value.notebook)
        }
    }

    fun stop() {
        streamJob?.cancel()
    }

    private fun generate(
        chatId: String?,
        temporary: Boolean,
        history: List<Message>,
        mode: ChatMode,
        notebook: Notebook?,
    ) {
        streamJob?.cancel()
        streamJob = viewModelScope.launch {
            val settings = settingsRepository.current()
            var current = Message(
                id = UUID.randomUUID().toString(),
                chatId = chatId ?: TEMP_CHAT_ID,
                role = MessageRole.ASSISTANT,
                content = "",
                modelId = settings.activeConfig.model,
                createdAt = System.currentTimeMillis(),
                status = MessageStatus.STREAMING,
            )
            streaming.value = current
            _ui.update { it.copy(isStreaming = true, error = null) }

            try {
                val request = buildCompletionRequest(history, settings, notebook, mode)
                chatRepository.streamCompletion(request).collect { event ->
                    when (event) {
                        is StreamEvent.TextDelta -> {
                            current = current.copy(content = current.content + event.text)
                            streaming.value = current
                        }

                        is StreamEvent.ReasoningDelta -> {
                            current = current.copy(reasoning = (current.reasoning ?: "") + event.text)
                            streaming.value = current
                        }

                        is StreamEvent.ModelReported -> {
                            current = current.copy(modelId = event.model)
                            streaming.value = current
                        }

                        else -> Unit
                    }
                }
                current = current.copy(status = MessageStatus.DONE)
            } catch (cancelled: CancellationException) {
                current = current.copy(status = MessageStatus.DONE)
                throw cancelled
            } catch (error: Exception) {
                if (error is MissingApiKeyException) {
                    // Ключ успели удалить: не засоряем чат сообщением об ошибке.
                    _ui.update { it.copy(needsApiKey = true, apiKeyMissing = true) }
                } else {
                    current = current.copy(status = MessageStatus.ERROR, error = error.toUserMessage())
                }
            } finally {
                // Сохраняем ответ даже при отмене (Stop) — в NonCancellable, чтобы запись не прервалась.
                withContext(NonCancellable) {
                    val finished = current
                    val worthSaving = finished.content.isNotBlank() ||
                        !finished.reasoning.isNullOrBlank() ||
                        finished.status == MessageStatus.ERROR
                    if (worthSaving) {
                        if (temporary) {
                            tempMessages.update { merge(it, finished) }
                        } else if (chatId != null) {
                            chatRepository.saveMessage(finished)
                        }
                    }
                    streaming.value = null
                    _ui.update { it.copy(isStreaming = false) }
                    if (finished.status == MessageStatus.DONE &&
                        finished.content.isNotBlank() &&
                        settings.speakResponses
                    ) {
                        speaker.speak(finished.content)
                    }
                }
            }
        }
    }

    // ---------- Действия с сообщениями ----------

    fun deleteMessage(id: String) {
        launchSafely(onError = ::showError) {
            val temporary = _ui.value.isTemporary && currentChatId.value == null
            if (temporary) {
                tempMessages.update { list -> list.filterNot { it.id == id } }
            } else {
                chatRepository.deleteMessage(id)
            }
        }
    }

    fun toggleTaskStep(messageId: String, stepIndex: Int) {
        launchSafely(onError = ::showError) {
            val message = messages.value.firstOrNull { it.id == messageId } ?: return@launchSafely
            val updated = message.copy(content = TaskChecklist.toggle(message.content, stepIndex))
            val temporary = _ui.value.isTemporary && currentChatId.value == null
            if (temporary) {
                tempMessages.update { merge(it, updated) }
            } else {
                chatRepository.saveMessage(updated)
            }
        }
    }

    fun saveToLibrary(message: Message) {
        launchSafely(onError = ::showError) {
            val title = message.content.lineSequence().firstOrNull { it.isNotBlank() }?.take(48) ?: "Ответ модели"
            libraryRepository.addItem(
                LibraryItem(
                    id = UUID.randomUUID().toString(),
                    type = LibraryItemType.PROMPT,
                    title = title,
                    content = message.content,
                    path = null,
                    mimeType = null,
                    createdAt = System.currentTimeMillis(),
                ),
            )
            showNotice("Сохранено в библиотеку")
        }
    }

    fun speak(text: String) {
        if (speaker.isSpeaking.value) speaker.stop() else speaker.speak(text)
    }

    fun setNotebook(notebook: Notebook?) = _ui.update { it.copy(notebook = notebook) }

    override fun onCleared() {
        voiceInput.destroy()
        speaker.shutdown()
        super.onCleared()
    }

    private fun merge(base: List<Message>, message: Message?): List<Message> {
        if (message == null) return base
        val index = base.indexOfFirst { it.id == message.id }
        return if (index >= 0) {
            base.toMutableList().also { it[index] = message }
        } else {
            base + message
        }
    }

    private companion object {
        const val TEMP_CHAT_ID = "temporary"
    }
}
