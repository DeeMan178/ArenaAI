package ai.arena.app.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.suspendCancellableCoroutine
import ai.arena.app.domain.model.ProviderType
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

val JSON_MEDIA_TYPE: MediaType = "application/json; charset=utf-8".toMediaType()

const val USER_AGENT = "ArenaAI-Android/1.0"

/** Ленивый парсер для тел ошибок: не создаём Json на каждый вызов. */
private val ERROR_JSON = Json { ignoreUnknownKeys = true }

/** Ошибка HTTP с телом ответа — чтобы показать пользователю сообщение сервера. */
class HttpException(
    val code: Int,
    val body: String?,
    val retryAfterSec: Int?,
) : IOException("HTTP $code")

/** У провайдера нет API-ключа: интерфейс предлагает открыть сайт или ввести ключ. */
class MissingApiKeyException(val provider: ProviderType) :
    IOException("Не указан API-ключ. Откройте «Настройка» → «Подключение»")

/** Одно событие Server-Sent Events. */
data class SseEvent(val event: String, val data: String)

/** Suspend-обёртка над асинхронным вызовом OkHttp с отменой при отмене корутины. */
suspend fun Call.await(): Response = suspendCancellableCoroutine { continuation ->
    continuation.invokeOnCancellation { runCatching { cancel() } }
    enqueue(object : Callback {
        override fun onFailure(call: Call, e: IOException) {
            if (!continuation.isCancelled) continuation.resumeWithException(e)
        }

        override fun onResponse(call: Call, response: Response) {
            continuation.resume(response)
        }
    })
}

/**
 * Выполняет запрос и отдаёт события SSE.
 * Если сервер ответил обычным JSON (не text/event-stream), весь ответ приходит
 * одним событием — так корректно обрабатываются не потоковые запросы.
 */
fun OkHttpClient.sseFlow(request: Request): Flow<SseEvent> = flow {
    val call = newCall(request)
    val response = call.await()
    response.use { resp ->
        if (!resp.isSuccessful) {
            val body = runCatching { resp.body?.string() }.getOrNull()
            throw HttpException(resp.code, body, resp.header("Retry-After")?.toIntOrNull())
        }
        val contentType = resp.header("Content-Type").orEmpty()
        val source = resp.body?.source() ?: throw IOException("Пустой ответ сервера")

        if (!contentType.contains("text/event-stream")) {
            val body = source.readUtf8()
            if (body.isNotBlank()) emit(SseEvent("", body))
            return@use
        }

        var eventName = ""
        val data = StringBuilder()
        while (true) {
            currentCoroutineContext().ensureActive()
            val line = source.readUtf8Line() ?: break
            when {
                line.isEmpty() -> {
                    if (data.isNotEmpty()) emit(SseEvent(eventName, data.toString()))
                    eventName = ""
                    data.setLength(0)
                }

                line.startsWith(":") -> Unit // комментарий/keep-alive
                line.startsWith("event:") -> eventName = line.substring(6).trim()
                line.startsWith("data:") -> {
                    if (data.isNotEmpty()) data.append('\n')
                    data.append(line.substring(5).removePrefix(" "))
                }
            }
        }
        if (data.isNotEmpty()) emit(SseEvent(eventName, data.toString()))
    }
}.flowOn(Dispatchers.IO)

/** Безопасное чтение строкового поля (не падает на объектах и массивах). */
fun kotlinx.serialization.json.JsonElement?.asStringOrNull(): String? =
    (this as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotEmpty() }

/** Достаёт текст ошибки из тела ответа разных провайдеров. */
fun parseErrorMessage(body: String?): String? {
    if (body.isNullOrBlank()) return null
    return runCatching {
        val element = ERROR_JSON.parseToJsonElement(body)
        val obj = element as? JsonObject ?: return@runCatching element.asStringOrNull()
        val error = obj["error"]
        when (error) {
            is JsonObject -> error["message"].asStringOrNull() ?: error["type"].asStringOrNull()
            else -> error.asStringOrNull()
                ?: obj["message"].asStringOrNull()
                ?: obj["detail"].asStringOrNull()
        }
    }.getOrNull()?.takeIf { it.isNotBlank() }
}

/** Преобразует исключение в понятное пользователю сообщение. */
fun Throwable.toUserMessage(): String = when (this) {
    is MissingApiKeyException -> message ?: "Не указан API-ключ"
    is HttpException -> {
        val detail = parseErrorMessage(body)
        val base = when (code) {
            400 -> "Некорректный запрос (400)"
            401, 403 -> "Ошибка авторизации ($code). Проверьте API-ключ в настройках"
            404 -> "Модель или адрес API не найдены (404)"
            429 -> "Превышен лимит запросов (429)" +
                (retryAfterSec?.let { ". Повторите через $it с" } ?: "")
            in 500..599 -> "Ошибка на стороне сервера ($code)"
            else -> "Ошибка HTTP $code"
        }
        if (detail != null) "$base: $detail" else base
    }

    is UnknownHostException -> "Не удалось найти сервер. Проверьте подключение к интернету"
    is ConnectException -> "Не удалось подключиться к серверу"
    is SocketTimeoutException -> "Превышено время ожидания ответа"
    is SerializationException -> "Не удалось разобрать ответ сервера"
    else -> message ?: "Неизвестная ошибка"
}
