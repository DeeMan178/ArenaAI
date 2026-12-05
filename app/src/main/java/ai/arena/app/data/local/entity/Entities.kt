package ai.arena.app.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "chats")
data class ChatEntity(
    @PrimaryKey val id: String,
    val title: String,
    val notebookId: String?,
    val modelId: String,
    val mode: String,
    val createdAt: Long,
    val updatedAt: Long,
    val pinned: Boolean,
)

@Entity(
    tableName = "messages",
    foreignKeys = [
        ForeignKey(
            entity = ChatEntity::class,
            parentColumns = ["id"],
            childColumns = ["chatId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("chatId"), Index(value = ["id"], unique = true)],
)
data class MessageEntity(
    /** Автоинкрементный ключ задаёт стабильный порядок сообщений в чате. */
    @PrimaryKey(autoGenerate = true) val localId: Long = 0,
    val id: String,
    val chatId: String,
    val role: String,
    val content: String,
    val reasoning: String?,
    /** JSON-массив вложений. */
    val attachments: String,
    val modelId: String?,
    val createdAt: Long,
    val status: String,
    val error: String?,
)

@Entity(tableName = "notebooks")
data class NotebookEntity(
    @PrimaryKey val id: String,
    val name: String,
    val emoji: String,
    val description: String,
    val systemPrompt: String,
    val createdAt: Long,
    val updatedAt: Long,
)

@Entity(tableName = "library_items")
data class LibraryItemEntity(
    @PrimaryKey val id: String,
    val type: String,
    val title: String,
    val content: String,
    val path: String?,
    val mimeType: String?,
    val createdAt: Long,
)

@Entity(tableName = "scheduled_tasks")
data class ScheduledTaskEntity(
    @PrimaryKey val id: String,
    val title: String,
    val prompt: String,
    val scheduleType: String,
    val intervalHours: Int,
    val nextRunAt: Long,
    val enabled: Boolean,
    val notebookId: String?,
    val lastRunAt: Long?,
    val lastResultChatId: String?,
)
