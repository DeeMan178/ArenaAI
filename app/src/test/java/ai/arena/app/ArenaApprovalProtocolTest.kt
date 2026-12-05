package ai.arena.app

import ai.arena.app.data.remote.ARENA_PORTAL
import ai.arena.app.data.remote.ArenaApproval
import ai.arena.app.data.remote.ArenaApprovalException
import ai.arena.app.data.remote.ArenaApprovalProtocol
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Протокол подтверждения подключения Arena AI в браузере: разбор ответов портала
 * и защита от подмены адреса подтверждения.
 */
class ArenaApprovalProtocolTest {

    private val deviceCode = "V-yy5l1uWN62BcyVS3R6RdyEEqaxI6Inh1njU0U4cXk"

    @Test
    fun `start builds approval url from the portal and the code`() {
        val session = ArenaApprovalProtocol.parseStart(
            201,
            """{"deviceCode":"$deviceCode","userCode":"K6VT-9NWW","expiresIn":600,"interval":3,
               "verificationUri":"https://evil.example/connect?code=K6VT-9NWW"}""",
        )
        assertEquals("K6VT-9NWW", session.userCode)
        assertEquals(deviceCode, session.deviceCode)
        // Адрес берём только из своего портала, а не из ответа сервера.
        assertEquals("$ARENA_PORTAL/connect?code=K6VT-9NWW", session.approvalUrl)
        assertEquals(3, session.intervalSec)
        assertEquals(600, session.expiresInSec)
    }

    @Test
    fun `start clamps interval and lifetime`() {
        val session = ArenaApprovalProtocol.parseStart(
            201,
            """{"deviceCode":"$deviceCode","userCode":"K6VT-9NWW","expiresIn":86400,"interval":1}""",
        )
        assertEquals(3, session.intervalSec)
        assertEquals(600, session.expiresInSec)
    }

    @Test
    fun `start rejects malformed codes`() {
        val error = assertThrows(ArenaApprovalException::class.java) {
            ArenaApprovalProtocol.parseStart(
                201,
                """{"deviceCode":"short","userCode":"k6vt-9nww"}""",
            )
        }
        assertTrue(error.message!!.contains("некорректный код"))
    }

    @Test
    fun `start rejects non-json body`() {
        assertThrows(ArenaApprovalException::class.java) {
            ArenaApprovalProtocol.parseStart(201, "<html>gateway error</html>")
        }
    }

    @Test
    fun `start reports rate limit`() {
        val error = assertThrows(ArenaApprovalException::class.java) {
            ArenaApprovalProtocol.parseStart(429, null)
        }
        assertTrue(error.message!!.contains("Слишком много попыток"))
    }

    @Test
    fun `start refuses redirects`() {
        val error = assertThrows(ArenaApprovalException::class.java) {
            ArenaApprovalProtocol.parseStart(302, null)
        }
        assertTrue(error.message!!.contains("перенаправил"))
    }

    @Test
    fun `start reports unexpected status`() {
        val error = assertThrows(ArenaApprovalException::class.java) {
            ArenaApprovalProtocol.parseStart(500, null)
        }
        assertTrue(error.message!!.contains("HTTP 500"))
    }

    @Test
    fun `poll keeps waiting while pending`() {
        assertEquals(ArenaApproval.Waiting, ArenaApprovalProtocol.parsePoll(202, """{"status":"pending"}"""))
        assertEquals(ArenaApproval.Waiting, ArenaApprovalProtocol.parsePoll(429, null))
        assertEquals(ArenaApproval.Waiting, ArenaApprovalProtocol.parsePoll(503, null))
    }

    @Test
    fun `poll returns the key when approved`() {
        val key = "arena_live_" + "a".repeat(40)
        val result = ArenaApprovalProtocol.parsePoll(200, """{"status":"approved","key":"$key"}""")
        assertEquals(ArenaApproval.Approved(key), result)
    }

    @Test
    fun `poll rejects an invalid key`() {
        val error = assertThrows(ArenaApprovalException::class.java) {
            ArenaApprovalProtocol.parsePoll(200, """{"status":"approved","key":"short key!"}""")
        }
        assertTrue(error.message!!.contains("некорректный ключ"))
    }

    @Test
    fun `poll rejects an unexpected status field`() {
        assertThrows(ArenaApprovalException::class.java) {
            ArenaApprovalProtocol.parsePoll(200, """{"status":"revoked"}""")
        }
    }

    @Test
    fun `poll reports cancellation`() {
        assertEquals(ArenaApproval.Cancelled, ArenaApprovalProtocol.parsePoll(403, null))
        assertEquals(ArenaApproval.Cancelled, ArenaApprovalProtocol.parsePoll(409, null))
        assertEquals(ArenaApproval.Cancelled, ArenaApprovalProtocol.parsePoll(410, null))
    }

    @Test
    fun `poll reports unexpected status`() {
        val error = assertThrows(ArenaApprovalException::class.java) {
            ArenaApprovalProtocol.parsePoll(418, null)
        }
        assertTrue(error.message!!.contains("HTTP 418"))
    }
}
