package ai.arena.app.domain.model

import kotlinx.serialization.Serializable

/** Роль сообщения в диалоге. */
enum class MessageRole { USER, ASSISTANT, SYSTEM }

/** Состояние сообщения: генерируется, готово или завершилось ошибкой. */
enum class MessageStatus { STREAMING, DONE, ERROR }

/** Режим диалога: обычный чат или режим задачи (чек-лист шагов). */
enum class ChatMode { CHAT, TASK }

/** Тип вложения. */
enum class AttachmentKind { IMAGE, TEXT, DOCUMENT }

/** Файл, прикреплённый к сообщению. Хранится в приватной папке приложения. */
@Serializable
data class Attachment(
    val id: String,
    val path: String,
    val name: String,
    val mimeType: String,
    val sizeBytes: Long,
    val kind: AttachmentKind,
)

data class Message(
    val id: String,
    val chatId: String,
    val role: MessageRole,
    val content: String,
    val reasoning: String? = null,
    val attachments: List<Attachment> = emptyList(),
    val modelId: String? = null,
    val createdAt: Long,
    val status: MessageStatus = MessageStatus.DONE,
    val error: String? = null,
)

data class Chat(
    val id: String,
    val title: String,
    val notebookId: String?,
    val modelId: String,
    val mode: ChatMode,
    val createdAt: Long,
    val updatedAt: Long,
    val pinned: Boolean,
)

/** Блокнот — тематическая папка со своим системным промптом. */
data class Notebook(
    val id: String,
    val name: String,
    val emoji: String,
    val description: String,
    val systemPrompt: String,
    val createdAt: Long,
    val updatedAt: Long,
)

enum class LibraryItemType { PROMPT, IMAGE, FILE }

data class LibraryItem(
    val id: String,
    val type: LibraryItemType,
    val title: String,
    val content: String,
    val path: String?,
    val mimeType: String?,
    val createdAt: Long,
)

enum class ScheduleType { ONCE, DAILY, WEEKLY, INTERVAL }

/** Отложенный или регулярный запрос к модели. */
data class ScheduledTask(
    val id: String,
    val title: String,
    val prompt: String,
    val scheduleType: ScheduleType,
    val intervalHours: Int,
    val nextRunAt: Long,
    val enabled: Boolean,
    val notebookId: String?,
    val lastRunAt: Long?,
    val lastResultChatId: String?,
)
