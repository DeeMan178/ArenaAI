package ai.arena.app.data.prefs

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject

/** Removes retired profile fields from old settings JSON without touching the remaining settings. */
internal fun removeLegacyProfileValuesFromJson(raw: String, json: Json): String {
    val settings = runCatching { json.parseToJsonElement(raw) as? JsonObject }.getOrNull() ?: return raw
    val cleaned = JsonObject(settings.toMutableMap().apply {
        remove("userName")
        remove("planBadge")
    })
    return if (cleaned == settings) raw else json.encodeToString(cleaned)
}
