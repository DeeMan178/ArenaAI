package ai.arena.app

import ai.arena.app.presentation.site.SiteChat
import ai.arena.app.presentation.site.SiteInfoParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Автоскролл к началу ответа и название/список чатов, которые приносит скин сайта. */
class SiteAnswerTest {

    private val script = File("src/main/assets/arena_gemini_skin.js")

    @Test
    fun `skin reports finished answer and scrolls to its start`() {
        val source = script.readText()
        // Подъём к началу ответа выполняет сам скрипт: ручной стрелки больше нет.
        assertTrue(source.contains("function ascendToAnswer()"))
        assertFalse(source.contains("__arenaScrollToAnswer"))
        assertTrue(source.contains("__arenaResetAutoScroll"))
        assertTrue(source.contains("STOP_TEXT"))
        assertTrue(source.contains("scrollToMessageTop"))
        // Перемотка отключается настройкой приложения и читает её в момент срабатывания.
        assertTrue(source.contains("if (!BEHAVIOR.autoScroll) return;"))
    }

    @Test
    fun `skin reports chat title and chat list`() {
        val source = script.readText()
        assertTrue(source.contains("report('title'"))
        assertTrue(source.contains("__arenaChats"))
        // Список чатов длиннее лимита журнала диагностики — идёт своим методом моста.
        assertTrue(source.contains("ArenaAndroid.chats"))
    }

    @Test
    fun `site chats parse and deduplicate`() {
        val raw = """
            {"title":"Тест","chats":[
              {"title":"Первый","href":"/c/1"},
              {"title":"Второй","href":"/c/2"},
              {"title":"Первый дубль","href":"/c/1"},
              {"title":"","href":"/c/3"},
              {"title":"Без ссылки","href":""}
            ]}
        """.trimIndent()
        val chats = SiteInfoParser.parseChats(raw)
        assertEquals(2, chats.size)
        assertEquals(SiteChat("Первый", "/c/1"), chats[0])
        assertEquals("/c/2", chats[1].href)
    }

    @Test
    fun `broken json is ignored`() {
        assertTrue(SiteInfoParser.parseChats("не json").isEmpty())
        assertTrue(SiteInfoParser.parseChats("").isEmpty())
        assertTrue(SiteInfoParser.parseChats("{\"chats\":null}").isEmpty())
    }

    @Test
    fun `only arena links are opened`() {
        assertEquals("https://arena.ai/c/123", SiteInfoParser.absoluteUrl("/c/123"))
        assertEquals("https://arena.ai/c/9", SiteInfoParser.absoluteUrl("https://arena.ai/c/9"))
        assertNull(SiteInfoParser.absoluteUrl("https://evil.example/c/1"))
        assertNull(SiteInfoParser.absoluteUrl("javascript:alert(1)"))
        // Ссылка «//evil» — не путь сайта, а чужой хост: её не открываем.
        assertNull(SiteInfoParser.absoluteUrl("//evil.example/c/1"))
    }
}
