package ai.arena.app.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException

/** Портал Arena AI: на нём создаются ключи и подтверждается подключение. */
const val ARENA_PORTAL = "https://platform.arena.ai"

/** Состояние подтверждения подключения в браузере. */
sealed interface ArenaApproval {
    /** Сессия создана: пользователь должен открыть [approvalUrl] и подтвердить [userCode]. */
    data class Session(
        val userCode: String,
        val deviceCode: String,
        val approvalUrl: String,
        val intervalSec: Int,
        val expiresInSec: Int,
    ) : ArenaApproval

    /** Подтверждения пока нет — продолжаем опрос. */
    data object Waiting : ArenaApproval

    /** Подключение подтверждено: [key] — готовый API-ключ. */
    data class Approved(val key: String) : ArenaApproval

    /** Подтверждение отменено или истекло. */
    data object Cancelled : ArenaApproval
}

/** Ответ портала не соответствует протоколу подтверждения. */
class ArenaApprovalException(message: String) : IOException(message)

/**
 * Разбор ответов портала при подтверждении подключения — тот же протокол, что использует
 * официальный `setup.sh` из platform.arena.ai (`/api/setup/connect` и `/api/setup/connect/poll`).
 * Чистые функции без сети, их покрывают unit-тесты.
 *
 * Адрес подтверждения собирается только из [ARENA_PORTAL] и кода: ответ сервера не может
 * увести пользователя на другой сайт.
 */
object ArenaApprovalProtocol {

    private val USER_CODE = Regex("[A-Z2-9]{4}-[A-Z2-9]{4}")
    private val DEVICE_CODE = Regex("[A-Za-z0-9_-]{43}")
    private val KEY = Regex("[A-Za-z0-9_-]{16,512}")
    private val JSON = Json { ignoreUnknownKeys = true }

    fun approvalUrl(userCode: String): String = "$ARENA_PORTAL/connect?code=$userCode"

    /** Ответ на создание сессии: HTTP 201 и коды в теле. */
    fun parseStart(status: Int, body: String?): ArenaApproval.Session {
        when (status) {
            201 -> Unit
            429 -> throw ArenaApprovalException("Слишком много попыток. Подождите минуту и попробуйте снова")
            in 300..399 -> throw ArenaApprovalException("Портал Arena AI перенаправил запрос. Попробуйте позже")
            else -> throw ArenaApprovalException("Не удалось начать подключение (HTTP $status)")
        }
        val root = parseObject(body)
        val userCode = root.string("userCode")
        val deviceCode = root.string("deviceCode")
        if (!USER_CODE.matches(userCode) || !DEVICE_CODE.matches(deviceCode)) {
            throw ArenaApprovalException("Портал вернул некорректный код подтверждения")
        }
        return ArenaApproval.Session(
            userCode = userCode,
            deviceCode = deviceCode,
            approvalUrl = approvalUrl(userCode),
            intervalSec = root.int("interval")?.coerceIn(3, 10) ?: 3,
            expiresInSec = root.int("expiresIn")?.coerceIn(60, 600) ?: 600,
        )
    }

    /** Ответ на опрос: 202 — ждём, 200 + approved — ключ, 403/409/410 — отмена. */
    fun parsePoll(status: Int, body: String?): ArenaApproval = when (status) {
        202, 429, 503 -> ArenaApproval.Waiting
        200 -> {
            val root = parseObject(body)
            if (root.string("status") != "approved") {
                throw ArenaApprovalException("Портал вернул неожиданный статус подтверждения")
            }
            val key = root.string("key")
            if (!KEY.matches(key)) throw ArenaApprovalException("Портал вернул некорректный ключ")
            ArenaApproval.Approved(key)
        }

        403, 409, 410 -> ArenaApproval.Cancelled
        else -> throw ArenaApprovalException("Проверка подтверждения недоступна (HTTP $status)")
    }

    private fun parseObject(body: String?): JsonObject {
        val element = try {
            JSON.parseToJsonElement(body.orEmpty())
        } catch (error: SerializationException) {
            throw ArenaApprovalException("Портал вернул ответ не в формате JSON")
        }
        return element as? JsonObject
            ?: throw ArenaApprovalException("Портал вернул неожиданный ответ")
    }

    private fun JsonObject.string(name: String): String =
        (this[name] as? JsonPrimitive)?.contentOrNull.orEmpty()

    private fun JsonObject.int(name: String): Int? =
        (this[name] as? JsonPrimitive)?.contentOrNull?.toIntOrNull()
}

/**
 * Подключение Arena AI через подтверждение в браузере: приложение запрашивает сессию,
 * пользователь входит в свой аккаунт на портале и подтверждает код, после чего портал
 * отдаёт готовый API-ключ. Вводить ключ вручную не нужно.
 */
class ArenaAuthClient(baseClient: OkHttpClient, private val json: Json) {

    // Перенаправления запрещены: портал не должен уводить запрос на другой адрес.
    private val client: OkHttpClient = baseClient.newBuilder()
        .followRedirects(false)
        .followSslRedirects(false)
        .build()

    suspend fun start(): ArenaApproval.Session = withContext(Dispatchers.IO) {
        val response = post(
            "/api/setup/connect",
            buildJsonObject {
                put("computerName", "Android")
                put("clientName", "Arena AI для Android")
            },
        )
        ArenaApprovalProtocol.parseStart(response.code, response.body)
    }

    suspend fun poll(deviceCode: String): ArenaApproval = withContext(Dispatchers.IO) {
        val response = post("/api/setup/connect/poll", buildJsonObject { put("deviceCode", deviceCode) })
        ArenaApprovalProtocol.parsePoll(response.code, response.body)
    }

    /** Сообщаем порталу, что ключ доставлен и сохранён (необязательно, ошибки игнорируем). */
    suspend fun acknowledge(deviceCode: String) {
        withContext(Dispatchers.IO) {
            runCatching {
                post(
                    "/api/setup/connect/poll",
                    buildJsonObject {
                        put("deviceCode", deviceCode)
                        put("acknowledge", true)
                    },
                )
            }
        }
    }

    private suspend fun post(path: String, body: JsonObject): HttpResult {
        val request = Request.Builder()
            .url(ARENA_PORTAL + path)
            .header("User-Agent", USER_AGENT)
            .post(json.encodeToString(body).toRequestBody(JSON_MEDIA_TYPE))
            .build()
        return client.newCall(request).await().use { response ->
            HttpResult(response.code, response.body?.string()?.take(MAX_BODY_CHARS))
        }
    }

    private data class HttpResult(val code: Int, val body: String?)

    private companion object {
        const val MAX_BODY_CHARS = 65_536
    }
}
