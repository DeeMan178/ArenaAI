package ai.arena.app

import ai.arena.app.data.proxy.ProxyListParser
import ai.arena.app.domain.model.ProxyScheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProxyListParserTest {

    @Test
    fun `host and port`() {
        val server = ProxyListParser.parse("1.2.3.4:8080", ProxyScheme.HTTP)
        assertEquals("1.2.3.4", server?.host)
        assertEquals(8080, server?.port)
    }

    @Test
    fun `socks scheme and comment`() {
        val server = ProxyListParser.parse("socks5://5.6.7.8:1080#быстрый", ProxyScheme.SOCKS5)
        assertEquals("socks5://5.6.7.8:1080", server?.url)
    }

    @Test
    fun `comma separator and hostname`() {
        val server = ProxyListParser.parse("proxy.example.org,3128", ProxyScheme.HTTP)
        assertEquals("proxy.example.org", server?.host)
        assertEquals(3128, server?.port)
    }

    @Test
    fun `bad lines are skipped`() {
        assertNull(ProxyListParser.parse("", ProxyScheme.HTTP))
        assertNull(ProxyListParser.parse("# комментарий", ProxyScheme.HTTP))
        assertNull(ProxyListParser.parse("только-хост", ProxyScheme.HTTP))
        assertNull(ProxyListParser.parse("1.2.3.4:0", ProxyScheme.HTTP))
        assertNull(ProxyListParser.parse("плохой хост:8080", ProxyScheme.HTTP))
    }

    @Test
    fun `default port by scheme`() {
        assertEquals(1080, ProxyListParser.parse("10.0.0.1", ProxyScheme.SOCKS5)?.port)
        assertEquals(443, ProxyListParser.parse("10.0.0.1", ProxyScheme.HTTPS)?.port)
    }
}
