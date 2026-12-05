package ai.arena.app.domain.model

import kotlinx.coroutines.flow.Flow

/** Изображение, подготовленное к отправке в модель (base64 без переносов строк). */
data class ImagePayload(val mimeType: String, val base64: String)

/** Сообщение в формате, не зависящем от конкретного провайдера. */
data class LlmMessage(
    val role: MessageRole,
    val content: String,
    val images: List<ImagePayload> = emptyList(),
)

/** Запрос на генерацию ответа. */
data class ChatRequest(
    val messages: List<LlmMessage>,
    val model: String,
    val systemPrompt: String? = null,
    val temperature: Float? = null,
    val topP: Float? = null,
    val maxTokens: Int? = null,
    val stream: Boolean = true,
)

/** События потоковой генерации. */
sealed interface StreamEvent {
    /** Очередной фрагмент текста ответа. */
    data class TextDelta(val text: String) : StreamEvent

    /** Фрагмент «размышлений» модели (reasoning_content). */
    data class ReasoningDelta(val text: String) : StreamEvent

    /** Модель, фактически обслужившая запрос (например, arena-router). */
    data class ModelReported(val model: String) : StreamEvent

    data class Usage(val promptTokens: Int?, val completionTokens: Int?) : StreamEvent

    data object Completed : StreamEvent
}

data class ModelInfo(
    val id: String,
    val displayName: String,
    val ownedBy: String? = null,
)

/**
 * Абстракция над конкретным API. Реализации: OpenAI-совместимый (в т.ч. Arena AI),
 * Anthropic Messages, Google Gemini и «свой endpoint».
 */
interface LlmProvider {
    val type: ProviderType

    /** Поток событий генерации. Ошибки передаются исключениями. */
    fun stream(request: ChatRequest, config: ProviderConfig, apiKey: String): Flow<StreamEvent>

    /** Список моделей, доступных ключу. */
    suspend fun listModels(config: ProviderConfig, apiKey: String): Result<List<ModelInfo>>
}

/** Чтение вложений для отправки в модель. */
interface AttachmentReader {
    /** Возвращает изображения (для PDF — первые страницы) или пустой список. */
    suspend fun readImages(attachment: Attachment): List<ImagePayload>

    /** Текстовое содержимое файла, если его можно прочитать как текст. */
    suspend fun readText(attachment: Attachment): String?
}
