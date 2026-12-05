package ai.arena.app.data.repository

import ai.arena.app.data.local.Converters
import ai.arena.app.data.local.dao.ChatDao
import ai.arena.app.data.local.dao.MessageDao
import ai.arena.app.data.local.toDomain
import ai.arena.app.data.local.toEntity
import ai.arena.app.data.remote.AttachmentStore
import ai.arena.app.data.remote.HttpException
import ai.arena.app.data.remote.JSON_MEDIA_TYPE
import ai.arena.app.data.remote.MissingApiKeyException
import ai.arena.app.data.remote.USER_AGENT
import ai.arena.app.data.remote.asStringOrNull
import ai.arena.app.data.remote.await
import ai.arena.app.data.remote.provider.LlmProviderFactory
import ai.arena.app.domain.model.Chat
import ai.arena.app.domain.model.ChatMode
import ai.arena.app.domain.model.ChatRequest
import ai.arena.app.domain.model.LlmMessage
import ai.arena.app.domain.model.Message
import ai.arena.app.domain.model.MessageRole
import ai.arena.app.domain.model.ModelInfo
import ai.arena.app.domain.model.ProviderType
import ai.arena.app.domain.model.StreamEvent
import ai.arena.app.domain.repository.ChatRepository
import ai.arena.app.domain.repository.SettingsRepository
import android.util.Base64
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.put
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.UUID

class ChatRepositoryImpl(
    private val chatDao: ChatDao,
    private val messageDao: MessageDao,
    private val settingsRepository: SettingsRepository,
    private val providerFactory: LlmProviderFactory,
    private val attachmentStore: AttachmentStore,
    private val client: OkHttpClient,
    private val json: Json,
) : ChatRepository {

    private val converters = Converters()

    // ---------- Локальное хранилище ----------

    override fun observeChats(): Flow<List<Chat>> = chatDao.observeAll().map { list -> list.map { it.toDomain() } }

    override fun observeMessages(chatId: String): Flow<List<Message>> =
        messageDao.observeByChat(chatId).map { list -> list.map { it.toDomain(converters) } }

    override suspend fun getChat(id: String): Chat? = chatDao.getById(id)?.toDomain()

    override suspend fun getMessages(chatId: String): List<Message> =
        messageDao.getByChat(chatId).map { it.toDomain(converters) }

    override suspend fun createChat(title: String, notebookId: String?, modelId: String, mode: ChatMode): Chat {
        val now = System.currentTimeMillis()
        val chat = Chat(
            id = UUID.randomUUID().toString(),
            title = title,
            notebookId = notebookId,
            modelId = modelId,
            mode = mode,
            createdAt = now,
            updatedAt = now,
            pinned = false,
        )
        chatDao.upsert(chat.toEntity())
        return chat
    }

    override suspend fun deleteChat(id: String) = chatDao.deleteById(id)

    override suspend fun renameChat(id: String, title: String) =
        chatDao.rename(id, title, System.currentTimeMillis())

    override suspend fun setPinned(id: String, pinned: Boolean) = chatDao.setPinned(id, pinned)

    override suspend fun deleteAllChats() = chatDao.deleteAll()

    override suspend fun saveMessage(message: Message) {
        val existing = messageDao.getById(message.id)
        if (existing == null) {
            messageDao.insert(message.toEntity(converters))
        } else {
            messageDao.update(message.toEntity(converters, existing.localId))
        }
        chatDao.touch(message.chatId, System.currentTimeMillis())
    }

    override suspend fun deleteMessage(id: String) = messageDao.deleteById(id)

    override suspend fun deleteMessagesFrom(chatId: String, messageId: String) {
        val localId = messageDao.localIdOf(messageId) ?: return
        messageDao.deleteFrom(chatId, localId)
    }

    // ---------- Сеть ----------

    override fun streamCompletion(request: ChatRequest): Flow<StreamEvent> = flow {
        val settings = settingsRepository.current()
        val config = settings.activeConfig
        val apiKey = settingsRepository.apiKey(settings.activeProvider)
        if (apiKey.isBlank() && settings.activeProvider.requiresApiKey) {
            throw MissingApiKeyException(settings.activeProvider)
        }
        val provider = providerFactory.get(settings.activeProvider)
        emitAll(provider.stream(request.copy(model = config.model), config, apiKey))
    }

    override suspend fun completeOnce(request: ChatRequest): Result<String> = runCatching {
        val text = StringBuilder()
        streamCompletion(request.copy(stream = false))
            .first { event ->
                if (event is StreamEvent.TextDelta) text.append(event.text)
                event is StreamEvent.Completed
            }
        text.toString().ifBlank { throw IOException("Модель вернула пустой ответ") }
    }

    override suspend fun listModels(): Result<List<ModelInfo>> = runCatching {
        val settings = settingsRepository.current()
        val apiKey = settingsRepository.apiKey(settings.activeProvider)
        if (apiKey.isBlank() && settings.activeProvider.requiresApiKey) {
            throw MissingApiKeyException(settings.activeProvider)
        }
        providerFactory.get(settings.activeProvider)
            .listModels(settings.activeConfig, apiKey)
            .getOrThrow()
    }

    override suspend fun testConnection(): Result<String> = runCatching {
        val settings = settingsRepository.current()
        val request = ChatRequest(
            messages = listOf(LlmMessage(MessageRole.USER, "Ответь одним словом: OK")),
            model = settings.activeConfig.model,
            maxTokens = 32,
            stream = false,
        )
        completeOnce(request).getOrThrow()
    }

    override suspend fun generateImage(prompt: String, model: String): Result<String> = runCatching {
        val settings = settingsRepository.current()
        if (settings.activeProvider !in IMAGE_PROVIDERS) {
            throw IOException("Генерация изображений доступна только для OpenAI-совместимых провайдеров")
        }
        val config = settings.activeConfig
        val apiKey = settingsRepository.apiKey(settings.activeProvider)
        if (apiKey.isBlank() && settings.activeProvider.requiresApiKey) {
            throw MissingApiKeyException(settings.activeProvider)
        }
        val payload = buildJsonObject {
            put("model", model)
            put("prompt", prompt)
            put("n", 1)
            put("size", "1024x1024")
            put("response_format", "b64_json")
        }
        val request = Request.Builder()
            .url(config.baseUrl.trimEnd('/') + "/images/generations")
            .header("User-Agent", USER_AGENT)
            .apply { if (apiKey.isNotBlank()) header("Authorization", "Bearer $apiKey") }
            .post(json.encodeToString(payload).toRequestBody(JSON_MEDIA_TYPE))
            .build()

        val body = client.newCall(request).await().use { response ->
            val text = response.body?.string().orEmpty()
            if (!response.isSuccessful) throw HttpException(response.code, text, null)
            text
        }
        val data = (json.parseToJsonElement(body) as? JsonObject)
            ?.get("data")?.jsonArray?.firstOrNull() as? JsonObject
            ?: throw IOException("Провайдер не вернул изображение (endpoint может не поддерживаться)")

        val bytes = when {
            data["b64_json"].asStringOrNull() != null ->
                Base64.decode(data["b64_json"].asStringOrNull(), Base64.DEFAULT)

            data["url"].asStringOrNull() != null -> download(data["url"].asStringOrNull()!!)
            else -> throw IOException("Провайдер не вернул изображение")
        }
        attachmentStore.saveImage(bytes)
    }

    private suspend fun download(url: String): ByteArray {
        val response = client.newCall(Request.Builder().url(url).build()).await()
        return response.use { resp ->
            if (!resp.isSuccessful) throw HttpException(resp.code, null, null)
            resp.body?.bytes() ?: throw IOException("Пустой ответ при загрузке изображения")
        }
    }

    private companion object {
        /** Провайдеры, которым доступна генерация изображений через OpenAI-совместимый endpoint. */
        val IMAGE_PROVIDERS = setOf(ProviderType.ARENA, ProviderType.OPENAI, ProviderType.CUSTOM)
    }
}
