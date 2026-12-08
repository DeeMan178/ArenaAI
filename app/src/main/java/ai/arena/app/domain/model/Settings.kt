package ai.arena.app.domain.model

import kotlinx.serialization.Serializable

/**
 * Поддерживаемые типы провайдеров.
 * Arena AI — официальный API platform.arena.ai (OpenAI-совместимый формат).
 */
enum class ProviderType(val title: String, val subtitle: String) {
    ARENA("Arena AI", "Официальный API platform.arena.ai"),
    OPENAI("OpenAI-совместимый", "OpenAI, OpenRouter, Ollama, vLLM, LM Studio…"),
    GEMINI("Google Gemini", "generativelanguage.googleapis.com"),
    ANTHROPIC("Anthropic-совместимый", "Messages API: Anthropic или шлюз Arena"),
    CUSTOM("Свой endpoint", "Произвольный URL с JSON/SSE-ответом"),
    ;

    /**
     * Локальным OpenAI-совместимым серверам (Ollama, LM Studio) и своему endpoint ключ не обязателен.
     * Arena AI, Gemini и Anthropic без ключа не работают.
     */
    val requiresApiKey: Boolean
        get() = this == ARENA || this == GEMINI || this == ANTHROPIC

    /** Страница, где выпускают API-ключ. */
    val keyPageUrl: String?
        get() = when (this) {
            ARENA -> "https://platform.arena.ai/dashboard/keys"
            OPENAI -> "https://platform.openai.com/api-keys"
            GEMINI -> "https://aistudio.google.com/apikey"
            ANTHROPIC -> "https://console.anthropic.com/settings/keys"
            CUSTOM -> null
        }
}

/** Настройки подключения к одному провайдеру. API-ключ хранится отдельно (шифрованно). */
@Serializable
data class ProviderConfig(
    val type: ProviderType,
    val baseUrl: String,
    val model: String,
    val knownModels: List<String> = emptyList(),
    val headers: Map<String, String> = emptyMap(),
)

/**
 * Режим работы приложения.
 *
 * [SITE] — основной: сайт Arena AI внутри приложения, ключ не нужен.
 * [API] — расширенный: свой чат через API-ключ (Arena, OpenAI, Gemini, Anthropic).
 * В режиме сайта настройки API скрыты: экран остаётся чистым.
 */
@Serializable
enum class WorkMode { SITE, API }

@Serializable
data class AppSettings(
    val activeProvider: ProviderType = ProviderType.ARENA,
    val providers: Map<ProviderType, ProviderConfig> = defaultProviders(),
    val systemPrompt: String = "",
    val temperature: Float = 0.7f,
    val topP: Float = 0.95f,
    val maxTokens: Int = 4096,
    val streaming: Boolean = true,
    val historyLimit: Int = 40,
    val sendWithEnter: Boolean = true,
    val speakResponses: Boolean = false,
    /** Переводить интерфейс сайта Arena AI на русский внутри приложения. */
    val siteTranslate: Boolean = true,
    /** Представляться сайту обычным мобильным браузером (нужно для входа через Google). */
    val siteBrowserUserAgent: Boolean = true,
    /** Оформление сайта в стиле Gemini (цвета, шрифты, формы). */
    val siteGeminiSkin: Boolean = true,
    /**
     * Режим работы: сайт или прямой API. Заменяет старый тумблер «Показывать API-разделы» —
     * место правды теперь одно, в настройках.
     */
    val workMode: WorkMode = WorkMode.SITE,

    /** Показывать в меню разделы, которые работают через API-ключ (следствие [workMode]). */
    val showApiSections: Boolean = false,
    /** После ответа модели перематывать экран к началу ответа (режим чата). */
    val autoScrollToAnswer: Boolean = true,
    /** В режиме «агент» держать экран у последнего сообщения, пока агент работает. */
    val followAgentOutput: Boolean = true,
) {
    val activeConfig: ProviderConfig
        get() = providers[activeProvider] ?: defaultProviders().getValue(activeProvider)
}

fun defaultProviders(): Map<ProviderType, ProviderConfig> = mapOf(
    ProviderType.ARENA to ProviderConfig(
        type = ProviderType.ARENA,
        baseUrl = "https://api.arena.ai/v1",
        model = "coding-router-preview",
        knownModels = listOf("coding-router-preview"),
    ),
    ProviderType.OPENAI to ProviderConfig(
        type = ProviderType.OPENAI,
        baseUrl = "https://api.openai.com/v1",
        model = "gpt-4o-mini",
    ),
    ProviderType.GEMINI to ProviderConfig(
        type = ProviderType.GEMINI,
        baseUrl = "https://generativelanguage.googleapis.com/v1beta",
        model = "gemini-2.0-flash",
    ),
    ProviderType.ANTHROPIC to ProviderConfig(
        type = ProviderType.ANTHROPIC,
        baseUrl = "https://api.anthropic.com",
        model = "claude-3-5-sonnet-latest",
    ),
    ProviderType.CUSTOM to ProviderConfig(
        type = ProviderType.CUSTOM,
        baseUrl = "https://example.com/chat",
        model = "default",
    ),
)

/** Человекочитаемое имя модели. */
fun prettifyModelName(id: String): String = when (id) {
    "coding-router-preview" -> "Arena Router"
    else -> id
}
