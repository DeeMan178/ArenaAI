package ai.arena.app.data.proxy

import ai.arena.app.domain.model.ProxyScheme
import ai.arena.app.domain.model.ProxyServer
import ai.arena.app.domain.model.ProxySource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.InetSocketAddress
import java.net.Proxy
import java.util.concurrent.TimeUnit

/** Почему прокси не подошёл — короткая причина для интерфейса. */
data class ProxyCheckResult(
    val ok: Boolean,
    val title: String,
    val detail: String,
) {
    companion object {
        const val TIMEOUT_MS = 7_000L

        fun success(server: ProxyServer, millis: Long, viaProxy: Boolean) = ProxyCheckResult(
            ok = true,
            title = "Соединение с Arena AI работает",
            detail = buildString {
                append(if (viaProxy) "через прокси ${server.url}" else "напрямую, без прокси")
                append(" · ответ за ${millis} мс")
                if (!viaProxy) append(" · но сайт может быть недоступен у вашего оператора")
            },
        )

        fun failure(server: ProxyServer?, reason: String) = ProxyCheckResult(
            ok = false,
            title = "Arena AI недоступен",
            detail = buildString {
                if (server != null) append("через ${server.url}: ")
                append(reason)
            },
        )
    }
}

/**
 * Проверка прокси «по-настоящему»: открываем соединение через прокси и запрашиваем
 * главную страницу Arena AI. Зелёный результат значит, что сайт именно отдаёт ответ
 * (любой HTTP-статус — уже успех: значит, соединение проходит), а не что порт открыт.
 */
class ProxyTester {

    private val directClient = OkHttpClient.Builder()
        .connectTimeout(ProxyCheckResult.TIMEOUT_MS, TimeUnit.MILLISECONDS)
        .readTimeout(ProxyCheckResult.TIMEOUT_MS, TimeUnit.MILLISECONDS)
        .callTimeout(ProxyCheckResult.TIMEOUT_MS * 2, TimeUnit.MILLISECONDS)
        .followRedirects(true)
        .build()

    private val clients = HashMap<String, OkHttpClient>()

    suspend fun check(server: ProxyServer, testUrl: String = ProxyServer.TEST_URL): ProxyCheckResult =
        withContext(Dispatchers.IO) {
            val started = System.currentTimeMillis()
            runCatching {
                clientFor(server).newCall(requestFor(testUrl)).execute().use { response ->
                    response.body?.close()
                    ProxyCheckResult.success(server, System.currentTimeMillis() - started, viaProxy = true)
                }
            }.getOrElse { error ->
                ProxyCheckResult.failure(server, describe(error))
            }
        }

    /** Проверка без прокси: понятно, заблокирован ли сайт у оператора пользователя. */
    suspend fun checkDirect(testUrl: String = ProxyServer.TEST_URL): ProxyCheckResult =
        withContext(Dispatchers.IO) {
            val started = System.currentTimeMillis()
            runCatching {
                directClient.newCall(requestFor(testUrl)).execute().use { response ->
                    response.body?.close()
                    ProxyCheckResult.success(server = ProxyServer("direct", "напрямую", "", 0), millis = System.currentTimeMillis() - started, viaProxy = false)
                }
            }.getOrElse { error ->
                ProxyCheckResult(
                    ok = false,
                    title = "Arena AI недоступен напрямую",
                    detail = "без прокси: ${describe(error)} — включите прокси",
                )
            }
        }

    /**
     * Подбор рабочего прокси: берёт свежие адреса из публичных списков и проверяет их
     * параллельно, пока не найдутся несколько рабочих. Возвращает варианты в порядке
     * обнаружения — самые быстрые обычно в начале.
     */
    suspend fun discover(
        sources: List<ProxySource> = ProxyServer.SOURCES,
        testUrl: String = ProxyServer.TEST_URL,
        wanted: Int = 3,
        /** Сколько всего адресов проверять за один проход: остальные откладываются. */
        maxCandidates: Int = 96,
        onCandidate: (Int, Int) -> Unit = { _, _ -> },
    ): List<ProxyServer> {
        val candidates = withContext(Dispatchers.IO) {
            val collected = mutableListOf<ProxyServer>()
            for (source in sources) {
                if (collected.size >= maxCandidates) break
                val text = runCatching { fetch(source.url) }.getOrNull().orEmpty()
                if (text.isBlank()) continue
                var taken = 0
                for (line in text.lineSequence()) {
                    if (taken >= source.limit || collected.size >= maxCandidates) break
                    val server = ProxyListParser.parse(line.trim(), source.scheme, source.title) ?: continue
                    collected += server
                    taken++
                }
            }
            collected.distinctBy { it.url }.take(maxCandidates)
        }
        return testCandidates(candidates, testUrl, wanted, onCandidate)
    }

    /**
     * Проверка списка, который пользователь вставил сам (со free-proxy-list.net и подобных):
     * берём первые строки, проверяем параллельно и возвращаем живые — это и есть «известные
     * открытые прокси, через которые работает Arena AI».
     */
    suspend fun testList(
        text: String,
        scheme: ProxyScheme,
        testUrl: String = ProxyServer.TEST_URL,
        wanted: Int = 5,
        maxCandidates: Int = 120,
        onCandidate: (Int, Int) -> Unit = { _, _ -> },
    ): List<ProxyServer> {
        val candidates = text.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .mapNotNull { ProxyListParser.parse(it, scheme, "мой список") }
            .distinctBy { it.url }
            .take(maxCandidates)
            .toList()
        return testCandidates(candidates, testUrl, wanted, onCandidate)
    }

    /** Проверка кандидатов волнами по 24: быстрее поштучно и не заваливает устройство сокетами. */
    private suspend fun testCandidates(
        candidates: List<ProxyServer>,
        testUrl: String,
        wanted: Int,
        onCandidate: (Int, Int) -> Unit,
    ): List<ProxyServer> {
        val results = mutableListOf<ProxyServer>()
        var checked = 0
        for (wave in candidates.chunked(24)) {
            if (results.size >= wanted) break
            val found = coroutineScope {
                wave.map { server ->
                    async {
                        val result = check(server, testUrl)
                        checked++
                        onCandidate(checked, candidates.size)
                        server.takeIf { result.ok }?.let { it to result.detail }
                    }
                }.awaitAll()
            }.filterNotNull()
            results += found.map { (server, detail) -> server.copy(note = detail) }
        }
        return results.take(wanted)
    }

    private fun clientFor(server: ProxyServer): OkHttpClient = synchronized(clients) {
        clients.getOrPut(server.url) {
            OkHttpClient.Builder()
                .proxy(proxyFor(server))
                .connectTimeout(ProxyCheckResult.TIMEOUT_MS, TimeUnit.MILLISECONDS)
                .readTimeout(ProxyCheckResult.TIMEOUT_MS, TimeUnit.MILLISECONDS)
                .callTimeout(ProxyCheckResult.TIMEOUT_MS * 2, TimeUnit.MILLISECONDS)
                .followRedirects(true)
                .build()
        }
    }

    private fun proxyFor(server: ProxyServer): Proxy = when (server.scheme) {
        ProxyScheme.SOCKS5 -> Proxy(Proxy.Type.SOCKS, InetSocketAddress.createUnresolved(server.host, server.port))
        ProxyScheme.HTTP, ProxyScheme.HTTPS -> Proxy(Proxy.Type.HTTP, InetSocketAddress.createUnresolved(server.host, server.port))
    }

    private fun requestFor(url: String): Request = Request.Builder()
        .url(url)
        .header("User-Agent", USER_AGENT)
        .header("Accept", "text/html,application/xhtml+xml")
        .get()
        .build()

    private fun fetch(url: String): String? = directClient.newCall(requestFor(url)).execute().use { response ->
        if (!response.isSuccessful) null else response.body?.string()
    }

    /** Причина отказа понятным языком: её видно в красной плашке проверки. */
    private fun describe(error: Throwable): String = when (error) {
        is java.net.SocketTimeoutException -> "нет ответа (таймаут) — прокси умер или блокирует запросы"
        is java.net.ConnectException -> "не удалось подключиться — порт закрыт или адрес заблокирован"
        is java.net.UnknownHostException -> "адрес прокси не найден"
        is javax.net.ssl.SSLException -> "ошибка TLS — прокси не пропускает HTTPS"
        is java.io.IOException -> "сетевая ошибка: ${error.message ?: "неизвестно"}"
        else -> error.message ?: "ошибка ${error.javaClass.simpleName}"
    }

    private companion object {
        const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) " +
                "Chrome/126.0.0.0 Mobile Safari/537.36"
    }
}
