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
    val userName: String = "Дмитрий",
    val planBadge: String = "PRO",
    val sendWithEnter: Boolean = true,
    val speakResponses: Boolean = false,
    /** Переводить интерфейс сайта Arena AI на русский внутри приложения. */
    val siteTranslate: Boolean = true,
    /** Представляться сайту обычным мобильным браузером (нужно для входа через Google). */
    val siteBrowserUserAgent: Boolean = true,
    /** Оформление сайта в стиле Gemini (цвета, шрифты, формы). */
    val siteGeminiSkin: Boolean = true,
    /** Показывать в меню разделы, которые работают через API-ключ. */
    val showApiSections: Boolean = false,
    /** Прокси для сайта Arena AI (встроенного браузера). Выключен — соединение прямое. */
    val proxy: ProxySettings = ProxySettings(),
    /** После ответа модели перематывать экран к началу ответа. */
    val autoScrollToAnswer: Boolean = true,
    /** Клик по названию чата в шапке открывает быстрый выбор последних чатов. */
    val quickChatSwitcher: Boolean = true,
) {
    val activeConfig: ProviderConfig
        get() = providers[activeProvider] ?: defaultProviders().getValue(activeProvider)
}

/**
 * Настройки прокси. WebView не умеет прокси с логином и паролем (Chromium не проходит
 * авторизацию прокси), поэтому поддерживаются только открытые прокси: HTTP/HTTPS/SOCKS5.
 */
@Serializable
data class ProxySettings(
    val enabled: Boolean = false,
    /** ID выбранного профиля из [saved]; "custom" — свой адрес из [customHost]/[customPort]. */
    val serverId: String = "",
    val customHost: String = "",
    val customPort: Int = 8080,
    val customScheme: ProxyScheme = ProxyScheme.HTTP,
    /** Профили прокси: добавленные вручную и подобранные автоматически. */
    val saved: List<ProxyServer> = emptyList(),
) {
    /** Выбранный профиль: из сохранённых или свой адрес. */
    fun selected(): ProxyServer? {
        if (serverId == CUSTOM_ID) {
            return ProxyServer(
                id = CUSTOM_ID,
                title = "Свой прокси",
                host = customHost.trim(),
                port = customPort,
                scheme = customScheme,
                note = "адрес, указанный вручную",
            ).takeIf { it.host.isNotBlank() && it.isValid() }
        }
        if (serverId.isBlank()) return null
        return saved.firstOrNull { it.id == serverId }
    }

    companion object {
        const val CUSTOM_ID = "custom"
    }
}

@Serializable
enum class ProxyScheme(val title: String, val prefix: String) {
    HTTP("HTTP", "http"),
    HTTPS("HTTPS", "https"),
    SOCKS5("SOCKS5", "socks5"),
}

/**
 * Профиль прокси. У бесплатных открытых прокси нет гарантий: адрес живёт от часов до дней,
 * поэтому список — это лишь стартовые точки, а проверить и заменить адрес можно в настройках.
 */
@Serializable
data class ProxyServer(
    val id: String,
    val title: String,
    val host: String,
    val port: Int,
    val scheme: ProxyScheme = ProxyScheme.HTTP,
    val note: String = "",
) {
    /** Строка для ProxyConfig WebView: scheme://host:port */
    val url: String
        get() = "${scheme.prefix}://$host:$port"

    fun isValid(): Boolean =
        host.isNotBlank() &&
            !host.contains(' ') &&
            port in 1..65535 &&
            Regex("^[A-Za-z0-9.\\-:]+$").matches(host)

    companion object {
        /**
         * Стартовые адреса, с которых удобно начать. Публичные открытые прокси недолговечны:
         * перед использованием проверяйте их кнопкой «Проверить», а свежие адреса подбирайте
         * кнопкой «Подобрать прокси» (список публичных источников — в [SOURCES]).
         */
        val all: List<ProxyServer> = listOf(
            ProxyServer(
                id = "eu-http",
                title = "Стартовый · Европа, HTTP",
                host = "proxy.fineproxy.org",
                port = 8000,
                scheme = ProxyScheme.HTTP,
                note = "пример открытого адреса; он может быть уже мёртвым — жмите «Проверить» и берите живые адреса из своего списка",
            ),
            ProxyServer(
                id = "eu-socks",
                title = "Стартовый · Европа, SOCKS5",
                host = "socks.fineproxy.org",
                port = 1080,
                scheme = ProxyScheme.SOCKS5,
                note = "SOCKS5 не добавляет заголовков к трафику и обычно устойчивее HTTP-прокси",
            ),
            ProxyServer(
                id = "us-http",
                title = "Стартовый · США, HTTP",
                host = "proxy.proxyscrape.com",
                port = 8080,
                scheme = ProxyScheme.HTTP,
                note = "выход в США — если сайт капризничает с европейскими адресами",
            ),
        )

        /** Публичные списки прокси, из которых приложение само подбирает рабочий. */
        val SOURCES = listOf(
            ProxySource("http · TheSpeedX", "https://raw.githubusercontent.com/TheSpeedX/PROXY-List/master/http.txt", ProxyScheme.HTTP, 400),
            ProxySource("socks5 · TheSpeedX", "https://raw.githubusercontent.com/TheSpeedX/PROXY-List/master/socks5.txt", ProxyScheme.SOCKS5, 400),
            ProxySource("http · proxifly", "https://raw.githubusercontent.com/proxifly/free-proxy-list/main/proxies/protocols/http/data.txt", ProxyScheme.HTTP, 300),
            ProxySource("socks5 · proxifly", "https://raw.githubusercontent.com/proxifly/free-proxy-list/main/proxies/protocols/socks5/data.txt", ProxyScheme.SOCKS5, 300),
            ProxySource("http · monosans", "https://raw.githubusercontent.com/monosans/proxy-list/main/proxies/http.txt", ProxyScheme.HTTP, 300),
            ProxySource("socks5 · monosans", "https://raw.githubusercontent.com/monosans/proxy-list/main/proxies/socks5.txt", ProxyScheme.SOCKS5, 300),
        )

        /** Что именно проверяем при проверке прокси: сам сайт Arena AI. */
        const val TEST_URL = "https://arena.ai/"

        /** Где брать свежие открытые прокси: эти списки обновляются ежечасно. */
        const val LIST_PAGE_URL = "https://free-proxy-list.net/"

        /**
         * Smart DNS вроде «Xbox DNS» — не прокси, а специальные DNS-серверы: они работают
         * через системные настройки телефона и тайно перенаправляют трафик. Android не даёт
         * приложению подменить DNS для своего WebView (это разрешения device owner/VpnService),
         * поэтому такие сервисы вне приложения настраиваются в системе, а не здесь.
         */
        const val SMART_DNS_NOTE =
            "«Xbox DNS» и подобные — это Smart DNS, а не прокси: они меняют DNS всего телефона " +
                "и приложением не настраиваются. Здесь работают только открытые HTTP/HTTPS/SOCKS5-прокси."
    }
}

/** Источник списка открытых прокси. */
data class ProxySource(
    val title: String,
    val url: String,
    val scheme: ProxyScheme,
    /** Сколько адресов из списка проверять: перебор всех — это минуты ожидания. */
    val limit: Int,
)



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
