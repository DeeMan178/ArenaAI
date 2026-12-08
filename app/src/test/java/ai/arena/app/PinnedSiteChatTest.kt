package ai.arena.app

import ai.arena.app.domain.model.PinnedSiteChat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Ключ закреплённого чата. От него зависят сравнение, дедупликация и сопоставление
 * названий со списком сайта: ошибка здесь тихо ломает закрепление, поэтому проверяем
 * все встречающиеся формы адресов.
 */
class PinnedSiteChatTest {

    @Test
    fun `path is the same for absolute and relative chat urls`() {
        assertEquals("/c/123", PinnedSiteChat.pathOf("https://arena.ai/c/123"))
        assertEquals("/c/123", PinnedSiteChat.pathOf("https://www.arena.ai/c/123"))
        assertEquals("/c/123", PinnedSiteChat.pathOf("/c/123"))
        assertEquals("/c/123", PinnedSiteChat.pathOf("https://arena.ai/c/123/"))
    }

    @Test
    fun `query and anchor do not change the key`() {
        assertEquals("/chat/abc", PinnedSiteChat.pathOf("https://arena.ai/chat/abc?model=1"))
        assertEquals("/chat/abc", PinnedSiteChat.pathOf("https://arena.ai/chat/abc#bottom"))
        assertEquals("/chat/abc", PinnedSiteChat.pathOf("https://arena.ai/chat/abc/?ref=sidebar"))
    }

    @Test
    fun `from url keeps a usable chat`() {
        val chat = PinnedSiteChat.fromUrl("https://arena.ai/c/777?x=1", "  Мой чат ", 42L)
        assertEquals("/c/777", chat?.key)
        assertEquals("777", chat?.id)
        assertEquals("Мой чат", chat?.title)
        assertEquals(42L, chat?.pinnedAt)
        assertEquals("https://arena.ai/c/777", chat?.url)
    }

    @Test
    fun `from url rejects the home page`() {
        assertNull(PinnedSiteChat.fromUrl("https://arena.ai/", "Главная", 1L))
        assertNull(PinnedSiteChat.fromUrl("https://arena.ai", "", 1L))
        assertNull(PinnedSiteChat.fromUrl("", "", 1L))
    }

    /** Релятивный адрес превращается в абсолютный: ссылку открывает WebView. */
    @Test
    fun `relative url becomes absolute`() {
        val chat = PinnedSiteChat.fromUrl("/c/9", "Чат", 1L)
        assertTrue(chat!!.url.startsWith("https://arena.ai/"))
        assertEquals("/c/9", chat.key)
    }
}
