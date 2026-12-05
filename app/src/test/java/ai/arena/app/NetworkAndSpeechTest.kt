package ai.arena.app

import ai.arena.app.data.remote.HttpException
import ai.arena.app.data.remote.parseErrorMessage
import ai.arena.app.data.remote.toUserMessage
import ai.arena.app.presentation.voice.cleanForSpeech
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.net.UnknownHostException

class NetworkErrorTest {

    @Test
    fun openAiStyleError() {
        val body = """{"error":{"message":"Invalid key","type":"invalid_request_error"}}"""
        assertEquals("Invalid key", parseErrorMessage(body))
    }

    @Test
    fun geminiStyleError() {
        val body = """{"error":{"code":404,"message":"model not found","status":"NOT_FOUND"}}"""
        assertEquals("model not found", parseErrorMessage(body))
    }

    @Test
    fun anthropicStyleError() {
        val body = """{"type":"error","error":{"type":"overloaded_error","message":"Overloaded"}}"""
        assertEquals("Overloaded", parseErrorMessage(body))
    }

    @Test
    fun detailFieldAndGarbage() {
        assertEquals("bad request", parseErrorMessage("""{"detail":"bad request"}"""))
        assertNull(parseErrorMessage("not json"))
        assertNull(parseErrorMessage(null))
    }

    @Test
    fun httpExceptionToUserMessage() {
        val error = HttpException(401, """{"error":{"message":"Incorrect API key"}}""", null)
        assertEquals(
            "Ошибка авторизации (401). Проверьте API-ключ в настройках: Incorrect API key",
            error.toUserMessage(),
        )
        assertEquals(
            "Превышен лимит запросов (429). Повторите через 12 с",
            HttpException(429, null, 12).toUserMessage(),
        )
        assertEquals(
            "Не удалось найти сервер. Проверьте подключение к интернету",
            UnknownHostException("x").toUserMessage(),
        )
    }
}

class CleanForSpeechTest {

    @Test
    fun stripsMarkdown() {
        assertEquals("Привет Код. мир", cleanForSpeech("Привет ```x=1``` мир"))
        assertEquals("жирный и курсив", cleanForSpeech("**жирный** и *курсив*"))
        assertEquals("ссылка", cleanForSpeech("[ссылка](https://example.com)"))
        assertEquals("Заголовок текст", cleanForSpeech("# Заголовок\nтекст"))
    }
}
