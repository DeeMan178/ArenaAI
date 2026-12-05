package ai.arena.app.data.remote.provider

import ai.arena.app.data.remote.ModelsApi
import ai.arena.app.domain.model.LlmProvider
import ai.arena.app.domain.model.ProviderType
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient

/** Возвращает реализацию провайдера по его типу. */
class LlmProviderFactory(
    client: OkHttpClient,
    json: Json,
    modelsApi: ModelsApi,
) {
    private val openAi = OpenAiCompatibleProvider(client, json, modelsApi, tolerant = false)
    private val custom = OpenAiCompatibleProvider(client, json, modelsApi, tolerant = true)
    private val anthropic = AnthropicProvider(client, json, modelsApi)
    private val gemini = GeminiProvider(client, json, modelsApi)

    fun get(type: ProviderType): LlmProvider = when (type) {
        // Arena AI официально поддерживает формат OpenAI Chat Completions
        ProviderType.ARENA, ProviderType.OPENAI -> openAi
        ProviderType.CUSTOM -> custom
        ProviderType.ANTHROPIC -> anthropic
        ProviderType.GEMINI -> gemini
    }
}
