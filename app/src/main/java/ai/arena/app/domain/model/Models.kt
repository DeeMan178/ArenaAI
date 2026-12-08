package ai.arena.app.domain.model

import kotlinx.serialization.Serializable

/** Роль сообщения в диалоге. */
enum class MessageRole { USER, ASSISTANT, SYSTEM }

/** Состояние сообщения: генерируется, готово или завершилось ошибкой. */
enum class MessageStatus { STREAMING, DONE, ERROR }

/** Режим диалога: обычный чат или режим задачи (чек-лист шагов). */
enum class ChatMode { CHAT, TASK }

/**
 * Закреплённый чат сайта Arena AI.
 *
 * Хранится локально: сайт сам закрепления не отдаёт, а переставлять элементы его разметки
 * нельзя — при подгрузке истории и пагинации порядок ломается. Приложение показывает свои
 * закреплённые отдельной секцией в боковой панели.
 *
 * [url] — полный адрес чата, [id] — часть пути (`/c/<id>` или `/chat/<id>`), [title] —
 * название на момент закрепления (обновляется по списку чатов сайта), [pinnedAt] — время
 * закрепления: по нему новые закреплённые встают сверху.
 */
@Serializable
data class PinnedSiteChat(
    val url: String,
    val id: String,
    val title: String,
    val pinnedAt: Long = 0L,
) {
    /** Ключ для сравнения и хранения: путь без домена и параметров. */
    val key: String
        get() = pathOf(url)

    companion object {
        /** Путь чата без домена, параметров и хвостового слэша: `/c/123`. */
        fun pathOf(url: String): String {
            val trimmed = url.trim()
            val withoutHost = trimmed
                .removePrefix("https://arena.ai")
                .removePrefix("http://arena.ai")
                .removePrefix("https://www.arena.ai")
            val path = withoutHost.substringBefore('?').substringBefore('#')
            return if (path.startsWith("/")) path.trimEnd('/') else "/$path".trimEnd('/')
        }

        /** Из адреса сайта собирает запись для закрепления; пусто, если это не чат. */
        fun fromUrl(url: String, title: String, now: Long): PinnedSiteChat? {
            val path = pathOf(url)
            if (path.isBlank() || path == "/") return null
            val id = path.removePrefix("/c/").removePrefix("/chat/").removePrefix("/")
            if (id.isBlank()) return null
            return PinnedSiteChat(
                url = if (url.startsWith("http")) url.substringBefore('?') else "https://arena.ai$path",
                id = id,
                title = title.trim(),
                pinnedAt = now,
            )
        }
    }
}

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
