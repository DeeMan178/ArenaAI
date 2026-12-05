package ai.arena.app.data.local

import ai.arena.app.domain.model.Attachment
import androidx.room.TypeConverter
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** Конвертеры типов Room: список вложений хранится в виде JSON-строки. */
class Converters {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    @TypeConverter
    fun fromAttachments(list: List<Attachment>?): String = json.encodeToString(list ?: emptyList())

    @TypeConverter
    fun toAttachments(raw: String?): List<Attachment> = raw
        ?.takeIf { it.isNotBlank() }
        ?.let { runCatching { json.decodeFromString<List<Attachment>>(it) }.getOrNull() }
        ?: emptyList()
}
