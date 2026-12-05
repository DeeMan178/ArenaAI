package ai.arena.app.data.remote.provider

import ai.arena.app.data.remote.HttpException
import ai.arena.app.data.remote.JSON_MEDIA_TYPE
import ai.arena.app.data.remote.ModelsApi
import ai.arena.app.data.remote.USER_AGENT
import ai.arena.app.data.remote.asStringOrNull
import ai.arena.app.data.remote.dto.GeminiContentDto
import ai.arena.app.data.remote.dto.GeminiGenerationConfigDto
import ai.arena.app.data.remote.dto.GeminiInlineDataDto
import ai.arena.app.data.remote.dto.GeminiPartDto
import ai.arena.app.data.remote.dto.GeminiRequestDto
import ai.arena.app.data.remote.sseFlow
import ai.arena.app.domain.model.ChatRequest
import ai.arena.app.domain.model.LlmProvider
import ai.arena.app.domain.model.MessageRole
import ai.arena.app.domain.model.ModelInfo
import ai.arena.app.domain.model.ProviderConfig
import ai.arena.app.domain.model.ProviderType
import ai.arena.app.domain.model.StreamEvent
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException

/** Провайдер Google Gemini API (streamGenerateContent с alt=sse). */
class GeminiProvider(
    private val client: OkHttpClient,
    private val json: Json,
    private val modelsApi: ModelsApi,
) : LlmProvider {

    override val type: ProviderType = ProviderType.GEMINI

    override fun stream(request: ChatRequest, config: ProviderConfig, apiKey: String): Flow<StreamEvent> = flow {
        val base = config.baseUrl.trim().trimEnd('/')
        val method = if (request.stream) "streamGenerateContent?alt=sse" else "generateContent"
        val httpRequest = Request.Builder()
            .url("$base/models/${request.model}:$method")
            .header("User-Agent", USER_AGENT)
            .header("x-goog-api-key", apiKey)
            .apply { config.headers.forEach { (name, value) -> header(name, value) } }
            .header("Accept", if (request.stream) "text/event-stream" else "application/json")
            .post(buildBody(request).toRequestBody(JSON_MEDIA_TYPE))
            .build()

        var reportedModel = false
        client.sseFlow(httpRequest).collect { event ->
            val data = event.data.trim()
            if (data.isEmpty()) return@collect
            val obj = runCatching { json.parseToJsonElement(data) as? JsonObject }.getOrNull() ?: return@collect

            val error = obj["error"] as? JsonObject
            if (error != null) throw IOException(error["message"].asStringOrNull() ?: "Ошибка Gemini API")

            val modelVersion = obj["modelVersion"].asStringOrNull()
            if (!reportedModel && modelVersion != null) {
                reportedModel = true
                emit(StreamEvent.ModelReported(modelVersion))
            }

            obj["candidates"]?.jsonArray?.forEach { candidate ->
                val parts = (candidate as? JsonObject)?.get("content")?.jsonObject?.get("parts")?.jsonArray
                parts?.forEach { part ->
                    (part as? JsonObject)?.get("text").asStringOrNull()?.let { emit(StreamEvent.TextDelta(it)) }
                }
            }

            obj["usageMetadata"]?.jsonObject?.let { usage ->
                emit(
                    StreamEvent.Usage(
                        usage["promptTokenCount"]?.jsonPrimitive?.intOrNull,
                        usage["candidatesTokenCount"]?.jsonPrimitive?.intOrNull,
                    ),
                )
            }
        }
        emit(StreamEvent.Completed)
    }

    override suspend fun listModels(config: ProviderConfig, apiKey: String): Result<List<ModelInfo>> = runCatching {
        val base = config.baseUrl.trim().trimEnd('/')
        val response = modelsApi.get(
            "$base/models?pageSize=200",
            mapOf("User-Agent" to USER_AGENT, "x-goog-api-key" to apiKey),
        )
        val body = response.body()?.string().orEmpty()
        if (!response.isSuccessful()) throw HttpException(response.code(), body, null)
        val models = (json.parseToJsonElement(body) as? JsonObject)?.get("models")?.jsonArray
            ?: throw IOException("Неожиданный формат списка моделей Gemini")
        models.mapNotNull { (it as? JsonObject) }.mapNotNull { model ->
            val methods = model["supportedGenerationMethods"]?.jsonArray?.mapNotNull { m -> m.asStringOrNull() }
            if (methods != null && !methods.contains("generateContent")) return@mapNotNull null
            val name = model["name"].asStringOrNull()?.removePrefix("models/") ?: return@mapNotNull null
            ModelInfo(name, model["displayName"].asStringOrNull() ?: name)
        }.distinctBy { it.id }
    }

    private fun buildBody(request: ChatRequest): String {
        val contents = request.messages.map { message ->
            GeminiContentDto(
                role = if (message.role == MessageRole.ASSISTANT) "model" else "user",
                parts = buildList {
                    if (message.content.isNotBlank()) add(GeminiPartDto(text = message.content))
                    message.images.forEach { add(GeminiPartDto(inlineData = GeminiInlineDataDto(it.mimeType, it.base64))) }
                },
            )
        }
        val system = request.systemPrompt?.takeIf { it.isNotBlank() }
            ?.let { GeminiContentDto(parts = listOf(GeminiPartDto(text = it))) }
        return json.encodeToString(
            GeminiRequestDto(
                contents = contents,
                systemInstruction = system,
                generationConfig = GeminiGenerationConfigDto(
                    temperature = request.temperature,
                    topP = request.topP,
                    maxOutputTokens = request.maxTokens,
                ),
            ),
        )
    }
}
