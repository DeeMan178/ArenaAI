package ai.arena.app

import ai.arena.app.data.prefs.removeLegacyProfileValuesFromJson
import ai.arena.app.domain.model.AppSettings
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsProfileMigrationTest {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    @Test
    fun `migration removes saved profile fields and preserves other settings`() {
        val legacy = """
            {
              "userName": "Дмитрий",
              "planBadge": "PRO",
              "streaming": false,
              "historyLimit": 17,
              "futureSetting": true
            }
        """.trimIndent()

        val migrated = removeLegacyProfileValuesFromJson(legacy, json)
        val settings = json.decodeFromString<AppSettings>(migrated)

        assertFalse(migrated.contains("userName"))
        assertFalse(migrated.contains("planBadge"))
        assertTrue(migrated.contains("futureSetting"))
        assertEquals(false, settings.streaming)
        assertEquals(17, settings.historyLimit)
    }

    @Test
    fun `migration leaves malformed data unchanged for normal fallback handling`() {
        val malformed = "{not valid json"

        assertEquals(malformed, removeLegacyProfileValuesFromJson(malformed, json))
    }
}
