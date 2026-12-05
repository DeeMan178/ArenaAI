package ai.arena.app.data.remote.provider

import ai.arena.app.data.remote.HttpException
import ai.arena.app.data.remote.JSON_MEDIA_TYPE
import ai.arena.app.data.remote.ModelsApi
import ai.arena.app.data.remote.USER_AGENT
import ai.arena.app.data.remote.asStringOrNull
import ai.arena.app.data.remote.dto.AnthropicMessageDto
import ai.arena.app.data.remote.dto.AnthropicRequestDto
import ai.arena.app.data.remote.parseErrorMessage
import ai.arena.app.data.remote.sseFlow
import ai.arena.app.domain.model.ChatRequest
import ai.arena.app.domain.model.LlmMessage
import ai.arena.app.domain.model.LlmProvider
import ai.arena.app.domain.model.MessageRole
import ai.arena.app.domain.model.ModelInfo
import ai.arena.app.domain.model.ProviderConfig
import ai.arena.app.domain.model.ProviderType
import ai.arena.app.domain.model.StreamEvent
import ai.arena.app.domain.model.prettifyModelName
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException

/**
 * Провайдер Anthropic Messages API. Работает и с Anthropic (api.anthropic.com),
 * и со шлюзом Arena AI в Anthropic-формате (база https://api.arena.ai).
 */
class AnthropicProvider(
    private val client: OkHttpClient,
    private val json: Json,
    private val modelsApi: ModelsApi,
) : LlmProvider {

    override val type: ProviderType = ProviderType.ANTHROPIC

    override fun stream(request: ChatRequest, config: ProviderConfig, apiKey: String): Flow<StreamEvent> = flow {
        val httpRequest = Request.Builder()
            .url(resolveMessagesUrl(config.baseUrl))
            .header("User-Agent", USER_AGENT)
            .header("x-api-key", apiKey)
            .header("anthropic-version", "2023-06-01")
            .apply { config.headers.forEach { (name, value) -> header(name, value) } }
            .header("Accept", if (request.stream) "text/event-stream" else "application/json")
            .post(buildBody(request).toRequestBody(JSON_MEDIA_TYPE))
            .build()

        var reportedModel = false
        client.sseFlow(httpRequest).collect { event ->
            val data = event.data.trim()
            if (data.isEmpty() || data == "[DONE]") return@collect
            val obj = runCatching { json.parseToJsonElement(data) as? JsonObject }.getOrNull() ?: return@collect

            when (obj["type"].asStringOrNull()) {
                "error" -> throw IOException(parseErrorMessage(data) ?: "Ошибка Anthropic API")

                "message_start" -> {
                    val message = obj["message"]?.jsonObject
                    val model = message?.get("model").asStringOrNull()
                    if (!reportedModel && model != null) {
                        reportedModel = true
                        emit(StreamEvent.ModelReported(model))
                    }
                    message?.get("usage")?.jsonObject?.let { usage ->
                        emit(
                            StreamEvent.Usage(
                                usage["input_tokens"]?.jsonPrimitive?.intOrNull,
                                usage["output_tokens"]?.jsonPrimitive?.intOrNull,
                            ),
                        )
                    }
                }

                "content_block_delta" -> {
                    val delta = obj["delta"]?.jsonObject
                    when (delta?.get("type").asStringOrNull()) {
                        "text_delta" -> delta?.get("text").asStringOrNull()
                            ?.let { emit(StreamEvent.TextDelta(it)) }

                        "thinking_delta" -> delta?.get("thinking").asStringOrNull()
                            ?.let { emit(StreamEvent.ReasoningDelta(it)) }
                    }
                }

                "message_delta" -> {
                    obj["usage"]?.jsonObject?.let { usage ->
                        emit(
                            StreamEvent.Usage(
                                null,
                                usage["output_tokens"]?.jsonPrimitive?.intOrNull,
                            ),
                        )
                    }
                }

                "ping", "content_block_start", "content_block_stop", "message_stop" -> Unit

                else -> {
                    // Полный (не потоковый) ответ: {"type":"message","content":[{"type":"text",...}]}
                    obj["content"]?.jsonArray?.forEach { block ->
                        val b = block as? JsonObject ?: return@forEach
                        when (b["type"].asStringOrNull()) {
                            "text" -> b["text"].asStringOrNull()?.let { emit(StreamEvent.TextDelta(it)) }
                            "thinking" -> b["thinking"].asStringOrNull()
                                ?.let { emit(StreamEvent.ReasoningDelta(it)) }
                        }
                    }
                    val model = obj["model"].asStringOrNull()
                    if (!reportedModel && model != null) {
                        reportedModel = true
                        emit(StreamEvent.ModelReported(model))
                    }
                }
            }
        }
        emit(StreamEvent.Completed)
    }

    override suspend fun listModels(config: ProviderConfig, apiKey: String): Result<List<ModelInfo>> = runCatching {
        val base = config.baseUrl.trim().trimEnd('/')
        val url = when {
            base.endsWith("/models") -> base
            base.endsWith("/v1") -> "$base/models"
            else -> "$base/v1/models"
        }
        val response = modelsApi.get(
            url,
            mapOf(
                "User-Agent" to USER_AGENT,
                "x-api-key" to apiKey,
                "anthropic-version" to "2023-06-01",
                "Authorization" to "Bearer $apiKey",
            ),
        )
        val body = response.body()?.string().orEmpty()
        if (!response.isSuccessful()) throw HttpException(response.code(), body, null)
        val data = (json.parseToJsonElement(body) as? JsonObject)?.get("data")?.jsonArray
            ?: throw IOException("Этот endpoint не отдаёт список моделей — введите ID модели вручную")
        data.mapNotNull { (it as? JsonObject)?.get("id").asStringOrNull() }
            .distinct()
            .map { ModelInfo(it, prettifyModelName(it)) }
    }

    private fun resolveMessagesUrl(baseUrl: String): String {
        val base = baseUrl.trim().trimEnd('/')
        return when {
            base.endsWith("/messages") -> base
            base.endsWith("/v1") -> "$base/messages"
            else -> "$base/v1/messages"
        }
    }

    private fun buildBody(request: ChatRequest): String {
        val messages = request.messages.map { message ->
            AnthropicMessageDto(
                role = if (message.role == MessageRole.ASSISTANT) "assistant" else "user",
                content = contentElement(message),
            )
        }
        return json.encodeToString(
            AnthropicRequestDto(
                model = request.model,
                maxTokens = request.maxTokens ?: 4096,
                messages = messages,
                system = request.systemPrompt?.takeIf { it.isNotBlank() },
                stream = request.stream,
                temperature = request.temperature,
                topP = request.topP,
            ),
        )
    }

    private fun contentElement(message: LlmMessage): JsonElement = buildJsonArray {
        var blocks = 0
        if (message.content.isNotBlank()) {
            blocks++
            add(buildJsonObject {
                put("type", "text")
                put("text", message.content)
            })
        }
        message.images.forEach { image ->
            blocks++
            add(buildJsonObject {
                put("type", "image")
                put(
                    "source",
                    buildJsonObject {
                        put("type", "base64")
                        put("media_type", image.mimeType)
                        put("data", image.base64)
                    },
                )
            })
        }
        if (blocks == 0) {
            // Anthropic не принимает пустой массив content.
            add(buildJsonObject {
                put("type", "text")
                put("text", " ")
            })
        }
    }
}
