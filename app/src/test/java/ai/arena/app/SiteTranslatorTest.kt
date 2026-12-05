package ai.arena.app

import ai.arena.app.presentation.site.SiteTranslator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Проверки словаря и сборки скрипта перевода интерфейса сайта на русский. */
class SiteTranslatorTest {

    private val asset = File("src/main/assets/arena_translate.js")

    @Test
    fun `asset exists and contains dictionary marker`() {
        assertTrue("Нет файла ${asset.path}", asset.isFile)
        assertTrue(asset.readText().contains("/*__ARENA_DICT__*/null"))
    }

    @Test
    fun `script embeds dictionary and keeps translator logic`() {
        val script = SiteTranslator.buildScript(asset.readText())
        assertFalse(script.contains("/*__ARENA_DICT__*/null"))
        assertTrue(script.contains("Новый чат"))
        assertTrue(script.contains("__arenaRuTranslator"))
        assertTrue(script.contains("MutationObserver"))
    }

    @Test(expected = IllegalStateException::class)
    fun `script without marker is rejected`() {
        SiteTranslator.buildScript("alert(1)")
    }

    @Test
    fun `dictionary entries are clean`() {
        val dictionary = SiteTranslator.dictionary
        assertTrue(dictionary.size > 150)
        dictionary.forEach { (key, value) ->
            assertTrue("Пустой ключ", key.isNotBlank())
            assertTrue("Пустой перевод для «$key»", value.isNotBlank())
            assertEquals("Пробелы по краям ключа «$key»", key.trim(), key)
            assertEquals("Пробелы по краям перевода «$key»", value.trim(), value)
        }
    }

    @Test
    fun `translations never equal another key`() {
        val dictionary = SiteTranslator.dictionary
        dictionary.values.forEach { value ->
            assertFalse("Перевод «$value» совпадает с другим ключом и зациклит перевод", dictionary.containsKey(value))
        }
    }

    @Test
    fun `dictionary covers main site sections`() {
        val dictionary = SiteTranslator.dictionary
        listOf(
            "New Chat",
            "Leaderboard",
            "Search",
            "Log in",
            "Sign up for free",
            "Chat",
            "Agent",
            "Model",
            "Build a website",
            "Generate images",
            "Security Verification",
        ).forEach { key ->
            assertTrue("Нет перевода для «$key»", dictionary.containsKey(key))
        }
        assertEquals("Новый чат", dictionary["New Chat"])
        assertEquals("Рейтинг", dictionary["Leaderboard"])
    }

    @Test
    fun `single words are limited to controls`() {
        // Отдельные слова переводятся только в кнопках и ссылках, иначе пострадают сообщения чатов.
        val script = SiteTranslator.buildScript(asset.readText())
        assertTrue(script.contains("hasControlAncestor"))
        assertTrue(script.contains("CONTROL_TAGS"))
    }
}
