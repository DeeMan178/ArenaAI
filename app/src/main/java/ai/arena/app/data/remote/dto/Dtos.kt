package ai.arena.app.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

// ---------- OpenAI-совместимый формат (в том числе Arena AI) ----------

@Serializable
data class OpenAiChatRequestDto(
    val model: String,
    val messages: List<OpenAiMessageDto>,
    val stream: Boolean = false,
    val temperature: Float? = null,
    @SerialName("top_p") val topP: Float? = null,
    @SerialName("max_tokens") val maxTokens: Int? = null,
)

@Serializable
data class OpenAiMessageDto(
    val role: String,
    /** Строка или массив частей (текст + изображения). */
    val content: JsonElement,
)

@Serializable
data class OpenAiModelsResponseDto(
    val data: List<OpenAiModelDto> = emptyList(),
)

@Serializable
data class OpenAiModelDto(
    val id: String,
    @SerialName("owned_by") val ownedBy: String? = null,
)

// ---------- Anthropic Messages API ----------

@Serializable
data class AnthropicRequestDto(
    val model: String,
    @SerialName("max_tokens") val maxTokens: Int,
    val messages: List<AnthropicMessageDto>,
    val system: String? = null,
    val stream: Boolean = false,
    val temperature: Float? = null,
    @SerialName("top_p") val topP: Float? = null,
)

@Serializable
data class AnthropicMessageDto(
    val role: String,
    val content: JsonElement,
)

// ---------- Google Gemini ----------

@Serializable
data class GeminiRequestDto(
    val contents: List<GeminiContentDto>,
    val systemInstruction: GeminiContentDto? = null,
    val generationConfig: GeminiGenerationConfigDto? = null,
)

@Serializable
data class GeminiContentDto(
    val role: String? = null,
    val parts: List<GeminiPartDto>,
)

@Serializable
data class GeminiPartDto(
    val text: String? = null,
    val inlineData: GeminiInlineDataDto? = null,
)

@Serializable
data class GeminiInlineDataDto(
    val mimeType: String,
    val data: String,
)

@Serializable
data class GeminiGenerationConfigDto(
    val temperature: Float? = null,
    val topP: Float? = null,
    val maxOutputTokens: Int? = null,
)
