package ai.arena.app.presentation.site

import android.content.res.AssetManager
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Стиль Gemini для сайта Arena AI: сборка скрипта, который выполняется в WebView
 * (см. `assets/arena_gemini_skin.js` и `assets/arena_gemini_skin.css`).
 *
 * Скрипт меняет только оформление сайта и блокирует горизонтальное движение при вертикальном
 * жесте. Расположение кнопок, чат, агент и выбор модели остаются как на сайте.
 */
object SiteSkin {

    private const val SCRIPT_ASSET = "arena_gemini_skin.js"
    private const val CSS_ASSET = "arena_gemini_skin.css"
    private const val MARKER = "/*__ARENA_SKIN_CSS__*/\"\""

    /** Скрипт со встроенными стилями. */
    fun script(assets: AssetManager): String = buildScript(
        assets.open(SCRIPT_ASSET).bufferedReader().use { it.readText() },
        assets.open(CSS_ASSET).bufferedReader().use { it.readText() },
    )

    /** Чистая сборка: используется в unit-тестах. */
    fun buildScript(assetJs: String, css: String): String {
        check(assetJs.contains(MARKER)) { "В $SCRIPT_ASSET нет маркера стилей" }
        return assetJs.replace(MARKER, Json.encodeToString(css))
    }
}
