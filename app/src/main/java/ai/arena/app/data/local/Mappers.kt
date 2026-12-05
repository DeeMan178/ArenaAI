package ai.arena.app.data.local

import ai.arena.app.data.local.entity.ChatEntity
import ai.arena.app.data.local.entity.LibraryItemEntity
import ai.arena.app.data.local.entity.MessageEntity
import ai.arena.app.data.local.entity.NotebookEntity
import ai.arena.app.data.local.entity.ScheduledTaskEntity
import ai.arena.app.domain.model.Chat
import ai.arena.app.domain.model.ChatMode
import ai.arena.app.domain.model.LibraryItem
import ai.arena.app.domain.model.LibraryItemType
import ai.arena.app.domain.model.Message
import ai.arena.app.domain.model.MessageRole
import ai.arena.app.domain.model.MessageStatus
import ai.arena.app.domain.model.Notebook
import ai.arena.app.domain.model.ScheduleType
import ai.arena.app.domain.model.ScheduledTask

private inline fun <reified T : Enum<T>> String?.toEnum(fallback: T): T =
    this?.let { runCatching { enumValueOf<T>(it) }.getOrNull() } ?: fallback

fun ChatEntity.toDomain(): Chat = Chat(
    id = id,
    title = title,
    notebookId = notebookId,
    modelId = modelId,
    mode = mode.toEnum(ChatMode.CHAT),
    createdAt = createdAt,
    updatedAt = updatedAt,
    pinned = pinned,
)

fun Chat.toEntity(): ChatEntity = ChatEntity(
    id = id,
    title = title,
    notebookId = notebookId,
    modelId = modelId,
    mode = mode.name,
    createdAt = createdAt,
    updatedAt = updatedAt,
    pinned = pinned,
)

fun MessageEntity.toDomain(converters: Converters): Message = Message(
    id = id,
    chatId = chatId,
    role = role.toEnum(MessageRole.ASSISTANT),
    content = content,
    reasoning = reasoning,
    attachments = converters.toAttachments(attachments),
    modelId = modelId,
    createdAt = createdAt,
    status = status.toEnum(MessageStatus.DONE),
    error = error,
)

fun Message.toEntity(converters: Converters, localId: Long = 0): MessageEntity = MessageEntity(
    localId = localId,
    id = id,
    chatId = chatId,
    role = role.name,
    content = content,
    reasoning = reasoning,
    attachments = converters.fromAttachments(attachments),
    modelId = modelId,
    createdAt = createdAt,
    status = status.name,
    error = error,
)

fun NotebookEntity.toDomain(): Notebook = Notebook(id, name, emoji, description, systemPrompt, createdAt, updatedAt)

fun Notebook.toEntity(): NotebookEntity =
    NotebookEntity(id, name, emoji, description, systemPrompt, createdAt, updatedAt)

fun LibraryItemEntity.toDomain(): LibraryItem = LibraryItem(
    id = id,
    type = type.toEnum(LibraryItemType.PROMPT),
    title = title,
    content = content,
    path = path,
    mimeType = mimeType,
    createdAt = createdAt,
)

fun LibraryItem.toEntity(): LibraryItemEntity =
    LibraryItemEntity(id, type.name, title, content, path, mimeType, createdAt)

fun ScheduledTaskEntity.toDomain(): ScheduledTask = ScheduledTask(
    id = id,
    title = title,
    prompt = prompt,
    scheduleType = scheduleType.toEnum(ScheduleType.ONCE),
    intervalHours = intervalHours,
    nextRunAt = nextRunAt,
    enabled = enabled,
    notebookId = notebookId,
    lastRunAt = lastRunAt,
    lastResultChatId = lastResultChatId,
)

fun ScheduledTask.toEntity(): ScheduledTaskEntity = ScheduledTaskEntity(
    id = id,
    title = title,
    prompt = prompt,
    scheduleType = scheduleType.name,
    intervalHours = intervalHours,
    nextRunAt = nextRunAt,
    enabled = enabled,
    notebookId = notebookId,
    lastRunAt = lastRunAt,
    lastResultChatId = lastResultChatId,
)
