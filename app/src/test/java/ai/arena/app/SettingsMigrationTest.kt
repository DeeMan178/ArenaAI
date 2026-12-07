package ai.arena.app

import ai.arena.app.domain.model.AppSettings
import ai.arena.app.domain.model.ProxySettings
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
        assertFalse(settings.proxy.enabled)
        assertTrue(settings.autoScrollToAnswer)
        assertTrue(settings.quickChatSwitcher)
    }

    @Test
    fun `settings round trip keeps proxy`() {
        val original = AppSettings().copy(
            proxy = ProxySettings(
                enabled = true,
                serverId = "auto-1.2.3.4-8080",
                saved = emptyList(),
            ),
        )
        val restored = json.decodeFromString<AppSettings>(json.encodeToString(original))
        assertEquals(original.proxy, restored.proxy)
        assertTrue(restored.proxy.enabled)
    }

    @Test
    fun `unknown future fields do not break`() {
        // Удалённые профильные поля из старых версий и незнакомые поля новых версий не мешают.
        val future = """{"userName":"Аня","newFieldFromNewerVersion":{"x":1},"proxy":{"enabled":false}}"""
        val settings = json.decodeFromString<AppSettings>(future)
        assertFalse(settings.proxy.enabled)
        assertEquals(AppSettings().historyLimit, settings.historyLimit)
    }
}
