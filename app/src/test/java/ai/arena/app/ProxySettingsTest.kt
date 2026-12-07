package ai.arena.app

import ai.arena.app.domain.model.ProxyScheme
import ai.arena.app.domain.model.ProxyServer
import ai.arena.app.domain.model.ProxySettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProxySettingsTest {

    @Test
    fun defaultIsOffAndHasNoSelection() {
        val proxy = ProxySettings()
        assertFalse(proxy.enabled)
        assertNull(proxy.selected())
    }

    @Test
    fun selectedReturnsSavedProfile() {
        val server = ProxyServer("a", "Тест", "1.2.3.4", 8080, ProxyScheme.HTTP)
        val proxy = ProxySettings(enabled = true, serverId = "a", saved = listOf(server))
        assertEquals(server, proxy.selected())
    }

    @Test
    fun customProfileRequiresHostAndPort() {
        val empty = ProxySettings(serverId = ProxySettings.CUSTOM_ID, customHost = "", customPort = 0)
        assertNull(empty.selected())

        val valid = ProxySettings(
            serverId = ProxySettings.CUSTOM_ID,
            customHost = "proxy.example.org",
            customPort = 3128,
            customScheme = ProxyScheme.SOCKS5,
        )
        assertEquals("socks5://proxy.example.org:3128", valid.selected()?.url)
    }

    @Test
    fun validationRejectsSpacesAndBadPorts() {
        assertFalse(ProxyServer("x", "x", "bad host", 80).isValid())
        assertFalse(ProxyServer("x", "x", "1.2.3.4", 0).isValid())
        assertFalse(ProxyServer("x", "x", "1.2.3.4", 70000).isValid())
        assertTrue(ProxyServer("x", "x", "1.2.3.4", 8080).isValid())
        assertTrue(ProxyServer("x", "x", "proxy.example.org", 443, ProxyScheme.HTTPS).isValid())
    }

    @Test
    fun urlUsesSchemeAndPort() {
        assertEquals("http://1.2.3.4:8080", ProxyServer("x", "x", "1.2.3.4", 8080).url)
        assertEquals("https://1.2.3.4:443", ProxyServer("x", "x", "1.2.3.4", 443, ProxyScheme.HTTPS).url)
    }
}
