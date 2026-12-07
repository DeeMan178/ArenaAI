package ai.arena.app

import ai.arena.app.domain.model.AppSettings
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Старые настройки пользователя обязаны читаться: DataStore хранит один JSON, и новые
 * поля должны получать значения по умолчанию, а не ломать декодирование.
 */
class SettingsMigrationTest {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
        isLenient = true
        coerceInputValues = true
    }

    @Test
    fun `old settings json reads with defaults`() {
        val old = """
            {"activeProvider":"ARENA","temperature":0.5,"userName":"Дмитрий",
             "siteGeminiSkin":true,"siteTranslate":false}
        """.trimIndent()
        val settings = json.decodeFromString<AppSettings>(old)
        assertEquals(0.5f, settings.temperature)
        assertTrue(settings.autoScrollToAnswer)
        assertTrue(settings.quickChatSwitcher)
    }

    @Test
    fun `settings round trip keeps custom values`() {
        val original = AppSettings().copy(temperature = 0.3f, historyLimit = 12, autoScrollToAnswer = false)
        val restored = json.decodeFromString<AppSettings>(json.encodeToString(original))
        assertEquals(original, restored)
        assertEquals(0.3f, restored.temperature)
        assertFalse(restored.autoScrollToAnswer)
    }

    @Test
    fun `unknown future fields do not break`() {
        // Удалённые поля из старых версий (профиль, прокси) и незнакомые поля новых версий не мешают.
        val future = """{"userName":"Аня","newFieldFromNewerVersion":{"x":1},"proxy":{"enabled":true}}"""
        val settings = json.decodeFromString<AppSettings>(future)
        assertTrue(settings.autoScrollToAnswer)
        assertEquals(AppSettings().historyLimit, settings.historyLimit)
    }
}
