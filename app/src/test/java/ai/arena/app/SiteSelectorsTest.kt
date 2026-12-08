package ai.arena.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Проверки единого конфига селекторов сайта Arena AI (`assets/arena_selectors.js`).
 *
 * Смысл: все точки соприкосновения с разметкой сайта живут в одном файле, и после
 * обновления вёрстки чинится только он. Тест ловит три типичные поломки:
 * 1. ключ, который просит код, но забыли описать в конфиге;
 * 2. ключ с одной хрупкой стратегией (только CSS-класс) — при редизайне сломается молча;
 * 3. ключ, который описали, но нигде не используем (мусор в конфиге).
 */
class SiteSelectorsTest {

    /**
     * Ключи, описанные заранее под следующие этапы (шапка, «Ещё» в панели, закреплённые,
     * приветствие). Как только этап реализован, ключ начинает использоваться и уходит отсюда.
     * Храним их, чтобы вёрстку сайта можно было описать один раз, а не по кусочку.
     */
    private val RESERVED = setOf(
        // Этап B: действия с чатом через меню строки в боковой панели.
        "renameItem",
        "archiveItem",
        "confirmDelete",
        "sidebarChatRow",
        "sidebarChatMenuButton",
        // Этап C–D: навигация боковой панели и «Ещё».
        "sidebarNewChat",
        "sidebarMore",
        "sidebarInbox",
        "sidebarRating",
        "sidebarSearch",
        // Этап E: закреплённые чаты.
        "pinItem",
        "unpinItem",
        // Этап F–G: приветствие на новом чате.
        "greeting",
        "chatArea",
    )

    private val dir = File("src/main/assets")
    private val selectors = File(dir, "arena_selectors.js")
    private val scripts = listOf(
        File(dir, "arena_gemini_skin.js"),
        File(dir, "arena_chat_title.js"),
    )
    private val kotlin = File("src/main/java/ai/arena/app/presentation/site/SiteViewModel.kt")
    private val json = Json { ignoreUnknownKeys = true }

    /** JSON-часть конфига: разбираем его как данные, а не как код. */
    private fun config(): JsonObject {
        val text = selectors.readText()
        val start = text.indexOf("var CONFIG = {")
        assertTrue("В конфиге нет блока var CONFIG", start >= 0)
        val body = text.substring(start + "var CONFIG = ".length)
        val end = body.indexOf("\n  };")
        assertTrue("Не найден конец блока CONFIG", end > 0)
        return json.parseToJsonElement(body.substring(0, end + 4)).jsonObject
    }

    private fun keys(): Map<String, JsonObject> =
        config().getValue("keys").jsonObject.mapValues { it.value.jsonObject }

    private fun list(entry: JsonObject, field: String): List<String> =
        entry[field]?.jsonArray?.map { it.jsonPrimitive.content } ?: emptyList()

    @Test
    fun `config is valid json with strategies for every key`() {
        val keys = keys()
        assertTrue("Ключей слишком мало: ${keys.size}", keys.size >= 20)
        assertEquals(2, config().getValue("version").jsonPrimitive.content.toInt())

        keys.forEach { (name, entry) ->
            val total = list(entry, "css").size + list(entry, "aria").size +
                list(entry, "text").size + list(entry, "href").size
            assertTrue("У ключа $name нет ни одной стратегии поиска", total > 0)
            listOf("css", "aria", "text", "href").forEach { field ->
                assertTrue("Ключ $name.$field должен быть массивом", entry.containsKey(field))
                list(entry, field).forEach { value ->
                    assertTrue("Ключ $name.$field: пустая строка", value.isNotBlank())
                }
            }
            // Подписи ищутся в нижнем регистре: иначе поиск по тексту не сработает.
            (list(entry, "aria") + list(entry, "text")).forEach { label ->
                assertEquals(
                    "Подпись «$label» у ключа $name должна быть в нижнем регистре",
                    label.lowercase(),
                    label,
                )
            }
        }
    }

    @Test
    fun `critical keys do not rely on one fragile css class`() {
        // Эти точки ломаются первыми при редизайне сайта: у каждой должен быть
        // устойчивый признак (data-, aria-, role-, id) помимо классов.
        val critical = listOf(
            "header",
            "sidebar",
            "sidebarToggle",
            "sidebarChatRow",
            "sidebarChatMenuButton",
            "menu",
            "menuItems",
            "renameItem",
            "deleteItem",
            "pinItem",
            "unpinItem",
            "greeting",
            "inputForm",
            "stopScope",
        )
        val keys = keys()
        val stable = Regex("""(data-|aria-|role=|#|\[href|\[title)""")
        critical.forEach { name ->
            val entry = keys[name]
            assertTrue("В конфиге нет ключа $name", entry != null)
            val candidates = list(entry!!, "css")
            val labels = list(entry, "aria") + list(entry, "text") + list(entry, "href")
            assertTrue(
                "У ключа $name только хрупкие CSS-классы: добавьте data-/aria-/role-признак",
                candidates.any { stable.containsMatchIn(it) } || labels.isNotEmpty(),
            )
        }
    }

    @Test
    fun `every key the code asks for is described in the config`() {
        val described = keys().keys
        val asked = mutableSetOf<String>()

        // Обращения из JS: selCss('key'…), selLabels('key'…), selFind('key'…), selQuery(scope, 'key'…)
        val helper = Regex("""(?:selCss|selLabels|selFind|selQuery|selClosest)\(\s*(?:[\w.]+\s*,\s*)?['"]([A-Za-z]+)['"]""")
        // Обращения из Kotlin: ArenaSelectors.find('key')
        val bridge = Regex("""\bfind\('([A-Za-z]+)'\)""")

        (scripts + kotlin).forEach { file ->
            val source = file.readText()
            helper.findAll(source).forEach { asked += it.groupValues[1] }
            if (file.extension == "kt") bridge.findAll(source).forEach { asked += it.groupValues[1] }
        }

        assertTrue("Не нашлось ни одного обращения к конфигу", asked.isNotEmpty())
        val unknown = asked - described
        assertTrue("Код просит ключи, которых нет в конфиге: $unknown", unknown.isEmpty())

        // Обратное: описанные ключи должны кем-то использоваться, иначе конфиг гниёт.
        val unused = described - asked - RESERVED
        assertTrue("В конфиге есть неиспользуемые ключи: $unused", unused.isEmpty())
    }

    @Test
    fun `selector config is loaded and reported by the app`() {
        val viewModel = kotlin.readText()
        assertTrue(viewModel.contains("SELECTORS_ASSET = \"arena_selectors.js\""))
        // Конфиг выполняется первым: скин и шапка читают селекторы из него.
        assertTrue(viewModel.contains("add(selectorsSource(view))"))
        // Отчёт виден в «Проверке сайта» — по нему понятно, что сломалось после редизайна.
        assertTrue(viewModel.contains("SELECTORS_JS"))
        assertTrue(viewModel.contains("describeSelectors"))
        assertTrue(selectors.readText().contains("window.__arenaSelectorsReport"))
        // Название чата можно получить сразу, без ожидания наблюдателя: шапка → список панели
        // → заголовок страницы. Метод есть и в скине, и в скрипте шапки (кто загрузится первым).
        listOf("arena_chat_title.js", "arena_gemini_skin.js").forEach { name ->
            val source = File(dir, name).readText()
            assertTrue("В $name нет __arenaChatTitleNow", source.contains("window.__arenaChatTitleNow"))
            assertTrue("В $name нет запасного пути через список чатов", source.contains("chatFromList"))
        }
    }

    @Test
    fun `scripts still degrade gracefully without the config`() {
        // Если конфиг не загрузился (старая страница, ошибка), скрипты работают на запасных
        // списках — сайт не должен ломаться из-за отсутствия конфига.
        scripts.forEach { file ->
            val source = file.readText()
            assertTrue("В ${file.name} нет доступа к конфигу", source.contains("window.ArenaSelectors"))
            assertTrue("В ${file.name} нет запасных селекторов", source.contains("fallback"))
        }
        assertFalse(selectors.readText().contains("import "))
    }
}
