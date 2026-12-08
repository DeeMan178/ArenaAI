package ai.arena.app.presentation.site

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Разбор сведений, которые скин сайта присылает через мост `ArenaAndroid.report`:
 * название текущего чата и список чатов из боковой панели. Вынесено отдельно,
 * чтобы покрыть тестами без WebView.
 */
object SiteInfoParser {

    /** Чаты из ответа `__arenaChats()`; битые строки и дубли ссылок пропускаем. */
    fun parseChats(raw: String): List<SiteChat> = runCatching {
        val root = Json.parseToJsonElement(raw).jsonObject
        val array = root["chats"] as? JsonArray ?: return emptyList()
        array.mapNotNull { element ->
            val item = element as? JsonObject ?: return@mapNotNull null
            val title = item["title"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            val href = item["href"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            if (title.isNotBlank() && href.isNotBlank()) SiteChat(title, href) else null
        }.distinctBy { it.href }.take(30)
    }.getOrElse { emptyList() }

    /**
     * Ссылка из списка сайта → абсолютный адрес. Принимаем только пути сайта и адреса
     * Arena AI: чужую ссылку страница подсунуть не может.
     */
    fun absoluteUrl(href: String): String? = when {
        href.startsWith("https://arena.ai/") -> href
        href.startsWith("/") && !href.startsWith("//") -> "https://arena.ai$href"
        else -> null
    }
}
