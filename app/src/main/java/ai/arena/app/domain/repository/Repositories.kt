package ai.arena.app.domain.repository

import ai.arena.app.domain.model.AppSettings
import ai.arena.app.domain.model.Chat
import ai.arena.app.domain.model.ChatMode
import ai.arena.app.domain.model.ChatRequest
import ai.arena.app.domain.model.LibraryItem
import ai.arena.app.domain.model.LibraryItemType
import ai.arena.app.domain.model.Message
import ai.arena.app.domain.model.ModelInfo
import ai.arena.app.domain.model.Notebook
import ai.arena.app.domain.model.PinnedSiteChat
import ai.arena.app.domain.model.ProviderType
import ai.arena.app.domain.model.ScheduledTask
import ai.arena.app.domain.model.StreamEvent
import kotlinx.coroutines.flow.Flow

interface ChatRepository {
    fun observeChats(): Flow<List<Chat>>
    fun observeMessages(chatId: String): Flow<List<Message>>
    suspend fun getChat(id: String): Chat?
    suspend fun getMessages(chatId: String): List<Message>
    suspend fun createChat(title: String, notebookId: String?, modelId: String, mode: ChatMode): Chat
    suspend fun deleteChat(id: String)
    suspend fun renameChat(id: String, title: String)
    suspend fun setPinned(id: String, pinned: Boolean)
    suspend fun deleteAllChats()

    /** Вставляет новое сообщение или обновляет существующее. */
    suspend fun saveMessage(message: Message)
    suspend fun deleteMessage(id: String)

    /** Удаляет сообщение и все последующие (для перегенерации). */
    suspend fun deleteMessagesFrom(chatId: String, messageId: String)

    /** Потоковая генерация через активного провайдера. */
    fun streamCompletion(request: ChatRequest): Flow<StreamEvent>

    /** Обычный (не потоковый) запрос — для фоновых задач и проверки связи. */
    suspend fun completeOnce(request: ChatRequest): Result<String>

    suspend fun listModels(): Result<List<ModelInfo>>

    /** Проверка подключения: короткий запрос к активному провайдеру. */
    suspend fun testConnection(): Result<String>

    /** Генерация изображения (OpenAI-совместимый /images/generations). Возвращает локальный путь. */
    suspend fun generateImage(prompt: String, model: String): Result<String>
}

interface NotebookRepository {
    fun observeNotebooks(): Flow<List<Notebook>>
    suspend fun getNotebook(id: String): Notebook?
    suspend fun saveNotebook(notebook: Notebook)
    suspend fun deleteNotebook(id: String)
}

interface LibraryRepository {
    fun observeItems(type: LibraryItemType): Flow<List<LibraryItem>>
    suspend fun addItem(item: LibraryItem)
    suspend fun deleteItem(id: String)
}

interface ScheduledRepository {
    fun observeTasks(): Flow<List<ScheduledTask>>
    suspend fun getTask(id: String): ScheduledTask?
    suspend fun saveTask(task: ScheduledTask)
    suspend fun deleteTask(id: String)
    suspend fun setEnabled(id: String, enabled: Boolean)
    suspend fun markRun(id: String, ranAt: Long, nextRunAt: Long?, resultChatId: String?)
    suspend fun rescheduleAll()
}

interface SettingsRepository {
    val settings: Flow<AppSettings>
    suspend fun current(): AppSettings
    suspend fun update(transform: (AppSettings) -> AppSettings)
    suspend fun apiKey(type: ProviderType): String
    suspend fun setApiKey(type: ProviderType, key: String)
}

/**
 * Закреплённые чаты сайта Arena AI. Хранятся локально: сайт их не знает и не отдаёт,
 * поэтому список живёт только на устройстве.
 */
interface PinnedSiteChatsRepository {
    val pinned: Flow<List<PinnedSiteChat>>

    /** Закрепить или открепить: одно действие для меню «Закрепить» / «Открепить». */
    suspend fun toggle(chat: PinnedSiteChat)

    suspend fun unpin(key: String)

    /**
     * Обновить названия по свежему списку чатов сайта (ключ — путь чата).
     * Чаты, которых в списке нет, остаются как есть: список может быть неполным.
     */
    suspend fun syncTitles(titles: Map<String, String>)

    /** Убрать из закреплённых удалённые чаты. */
    suspend fun forget(keys: Set<String>)
}
