package ai.arena.app.data.proxy

import ai.arena.app.domain.model.ProxyScheme
import ai.arena.app.domain.model.ProxyServer

/**
 * Разбор строк публичных списков прокси. Форматов несколько:
 * `1.2.3.4:8080`, `socks5://1.2.3.4:1080`, `1.2.3.4,8000`, `host:port#комментарий`.
 * Вынесено из [ProxyTester], чтобы покрыть тестами без сети.
 */
object ProxyListParser {

    /** Одна строка списка → профиль. Негодные строки и комментарии — null. */
    fun parse(raw: String, scheme: ProxyScheme, source: String = "список"): ProxyServer? {
        val clean = raw.substringBefore('#').trim()
        if (clean.isEmpty() || clean.startsWith("//")) return null

        var host = ""
        var port = 0
        runCatching {
            val withScheme = if (clean.contains("://")) clean else "${scheme.prefix}://$clean"
            val uri = java.net.URI(withScheme)
            host = uri.host.orEmpty()
            port = if (uri.port > 0) uri.port else defaultPort(scheme)
        }.onFailure {
            val parts = clean.replace("/", "").split(':', ',')
            if (parts.size >= 2) {
                host = parts[0].trim()
                port = parts[1].trim().toIntOrNull() ?: 0
            }
        }

        val server = ProxyServer(
            id = "auto-${host}-$port",
            title = "Авто · $host",
            host = host,
            port = port,
            scheme = scheme,
            note = "из списка $source",
        )
        return server.takeIf { it.isValid() }
    }

    private fun defaultPort(scheme: ProxyScheme): Int = when (scheme) {
        ProxyScheme.HTTP -> 80
        ProxyScheme.HTTPS -> 443
        ProxyScheme.SOCKS5 -> 1080
    }
}
