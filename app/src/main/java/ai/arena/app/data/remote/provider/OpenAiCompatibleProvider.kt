package ai.arena.app.data.remote.provider

import ai.arena.app.data.remote.HttpException
import ai.arena.app.data.remote.JSON_MEDIA_TYPE
import ai.arena.app.data.remote.ModelsApi
import ai.arena.app.data.remote.USER_AGENT
import ai.arena.app.data.remote.asStringOrNull
import ai.arena.app.data.remote.dto.OpenAiChatRequestDto
import ai.arena.app.data.remote.dto.OpenAiMessageDto
import ai.arena.app.data.remote.sseFlow
import ai.arena.app.domain.model.ChatRequest
import ai.arena.app.domain.model.LlmMessage
import ai.arena.app.domain.model.LlmProvider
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
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException

/**
 * Провайдер для OpenAI-совместимого API: официальный Arena AI (api.arena.ai/v1),
 * OpenAI, OpenRouter, Ollama, vLLM и др. В режиме [tolerant] дополнительно понимает
 * нестандартные ответы «своего endpoint» (content / text / response / output_text).
 */
class OpenAiCompatibleProvider(
    private val client: OkHttpClient,
    private val json: Json,
    private val modelsApi: ModelsApi,
    private val tolerant: Boolean,
) : LlmProvider {

    override val type: ProviderType = ProviderType.OPENAI

    override fun stream(request: ChatRequest, config: ProviderConfig, apiKey: String): Flow<StreamEvent> = flow {
        val httpRequest = Request.Builder()
            .url(resolveChatUrl(config.baseUrl))
            .header("User-Agent", USER_AGENT)
            .apply {
                if (apiKey.isNotBlank()) header("Authorization", "Bearer $apiKey")
                config.headers.forEach { (name, value) -> header(name, value) }
            }
            .header("Accept", if (request.stream) "text/event-stream" else "application/json")
            .post(buildBody(request).toRequestBody(JSON_MEDIA_TYPE))
            .build()

        var reportedModel = false
        client.sseFlow(httpRequest).collect { event ->
            val data = event.data.trim()
            if (data.isEmpty() || data == "[DONE]") return@collect
            val obj = runCatching { json.parseToJsonElement(data) as? JsonObject }.getOrNull() ?: return@collect
            extract(obj).forEach { streamEvent ->
                if (streamEvent is StreamEvent.ModelReported) {
                    if (!reportedModel) {
                        reportedModel = true
                        emit(streamEvent)
                    }
                } else {
                    emit(streamEvent)
                }
            }
        }
        emit(StreamEvent.Completed)
    }

    override suspend fun listModels(config: ProviderConfig, apiKey: String): Result<List<ModelInfo>> = runCatching {
        val base = config.baseUrl.trim().trimEnd('/')
        val url = if (base.endsWith("/models")) base else "$base/models"
        val headers = buildMap {
            put("User-Agent", USER_AGENT)
            if (apiKey.isNotBlank()) put("Authorization", "Bearer $apiKey")
            putAll(config.headers)
        }
        val response = modelsApi.get(url, headers)
        val body = response.body()?.string().orEmpty()
        if (!response.isSuccessful()) throw HttpException(response.code(), body, null)
        val obj = json.parseToJsonElement(body) as? JsonObject
            ?: throw IOException("Неожиданный формат списка моделей")
        val data = obj["data"]?.jsonArray
            ?: throw IOException("Этот endpoint не отдаёт список моделей — введите ID модели вручную")
        data.mapNotNull { (it as? JsonObject)?.get("id").asStringOrNull() }
            .distinct()
            .map { ModelInfo(it, prettifyModelName(it)) }
    }

    private fun resolveChatUrl(baseUrl: String): String {
        val base = baseUrl.trim().trimEnd('/')
        return if (base.endsWith("/chat/completions")) base else "$base/chat/completions"
    }

    private fun buildBody(request: ChatRequest): String {
        val messages = buildList {
            request.systemPrompt?.takeIf { it.isNotBlank() }
                ?.let { add(OpenAiMessageDto("system", JsonPrimitive(it))) }
            request.messages.forEach { add(OpenAiMessageDto(it.role.name.lowercase(), contentElement(it))) }
        }
        return json.encodeToString(
            OpenAiChatRequestDto(
                model = request.model,
                messages = messages,
                stream = request.stream,
                temperature = request.temperature,
                topP = request.topP,
                maxTokens = request.maxTokens,
            ),
        )
    }

    private fun contentElement(message: LlmMessage): JsonElement {
        if (message.images.isEmpty()) return JsonPrimitive(message.content)
        return buildJsonArray {
            if (message.content.isNotBlank()) {
                add(buildJsonObject {
                    put("type", "text")
                    put("text", message.content)
                })
            }
            message.images.forEach { image ->
                add(buildJsonObject {
                    put("type", "image_url")
                    put(
                        "image_url",
                        buildJsonObject { put("url", "data:${image.mimeType};base64,${image.base64}") },
                    )
                })
            }
        }
    }

    /** Понимает и потоковые чанки (delta), и полные ответы (message), и нестандартные поля. */
    private fun extract(obj: JsonObject): List<StreamEvent> {
        val events = mutableListOf<StreamEvent>()

        val error = obj["error"]
        if (error != null) {
            val message = when (error) {
                is JsonObject -> error["message"].asStringOrNull()
                else -> error.asStringOrNull()
            }
            if (!message.isNullOrBlank()) throw IOException(message)
        }

        obj["model"].asStringOrNull()?.let { events += StreamEvent.ModelReported(it) }

        val choice = obj["choices"]?.jsonArray?.firstOrNull()?.jsonObject
        if (choice != null) {
            val delta = choice["delta"]?.jsonObject
            val message = choice["message"]?.jsonObject
            delta?.get("reasoning_content").asStringOrNull()?.let { events += StreamEvent.ReasoningDelta(it) }
            delta?.get("content").asStringOrNull()?.let { events += StreamEvent.TextDelta(it) }
            message?.get("reasoning_content").asStringOrNull()?.let { events += StreamEvent.ReasoningDelta(it) }
            message?.get("content").asStringOrNull()?.let { events += StreamEvent.TextDelta(it) }
            choice["text"].asStringOrNull()?.let { events += StreamEvent.TextDelta(it) }
        } else if (tolerant) {
            val fallback = listOf("content", "text", "response", "output_text", "answer")
                .firstNotNullOfOrNull { key -> obj[key].asStringOrNull() }
                ?: obj["message"]?.jsonObject?.get("content").asStringOrNull()
            fallback?.let { events += StreamEvent.TextDelta(it) }
        }

        obj["usage"]?.jsonObject?.let { usage ->
            events += StreamEvent.Usage(
                usage["prompt_tokens"]?.jsonPrimitive?.intOrNull,
                usage["completion_tokens"]?.jsonPrimitive?.intOrNull,
            )
        }
        return events
    }
}
