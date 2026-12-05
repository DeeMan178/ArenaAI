package ai.arena.app

import ai.arena.app.presentation.site.SiteSkin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Проверки сборки скрипта оформления Gemini и правил блокировки горизонтального движения. */
class SiteSkinTest {

    private val script = File("src/main/assets/arena_gemini_skin.js")
    private val styles = File("src/main/assets/arena_gemini_skin.css")

    @Test
    fun `assets exist and script contains css marker`() {
        assertTrue("Нет файла ${script.path}", script.isFile)
        assertTrue("Нет файла ${styles.path}", styles.isFile)
        assertTrue(script.readText().contains("/*__ARENA_SKIN_CSS__*/\"\""))
    }

    @Test
    fun `script embeds styles and keeps skin logic`() {
        val built = SiteSkin.buildScript(script.readText(), styles.readText())
        assertFalse(built.contains("/*__ARENA_SKIN_CSS__*/\"\""))
        assertTrue(built.contains("__arenaGeminiSkin"))
        assertTrue(built.contains("arena-gemini-skin"))
        assertTrue(built.contains("#131314"))
        assertTrue(built.contains("MutationObserver"))
    }

    @Test(expected = IllegalStateException::class)
    fun `script without marker is rejected`() {
        SiteSkin.buildScript("alert(1)", "body{}")
    }

    @Test
    fun `script works only on arena hosts`() {
        val source = script.readText()
        assertTrue(source.contains("location.hostname"))
        assertTrue(source.contains("arena.ai"))
        assertTrue(source.contains("if (window.__arenaGeminiSkin) return;"))
    }

    @Test
    fun `vertical gesture blocks horizontal movement`() {
        val source = script.readText()
        assertTrue(source.contains("stopImmediatePropagation"))
        assertTrue(source.contains("THRESHOLD"))
        // При равенстве побеждает вертикаль: прокрутка важнее боковой панели.
        assertTrue(source.contains("gesture.axis = dy >= dx ? 'y' : 'x'"))
        // Слушатели не отменяют прокрутку браузера.
        assertTrue(source.contains("passive: true"))
        assertTrue(source.contains("capture: true"))
        // Мелкое дрожание пальца — тап, а не жест: меню выбора модели открывается.
        assertTrue(source.contains("TAP_SLOP"))
        assertTrue(source.contains("gesture.axis = 'tap'"))
        // Нажатия на кнопки поля ввода принадлежат сайту.
        assertTrue(source.contains("[role=\"combobox\"]"))
        // Пустой список моделей отличается от неоткрывшегося меню: лист на телефоне — нижняя панель.
        assertTrue(source.contains("function modelSheet()"))
        assertTrue(source.contains("[data-vaul-drawer]"))
        assertTrue(source.contains("model-empty"))
        assertTrue(source.contains("no models found"))
        // Поля ввода и диалоги не трогаем.
        assertTrue(source.contains("[contenteditable=\"true\"]"))
        assertTrue(source.contains("[role=\"dialog\"]"))
    }

    @Test
    fun `styles define gemini palette and vertical touch handling`() {
        val css = styles.readText()
        listOf(
            "--surface-primary: 240 3% 8%",
            "--surface-secondary: 210 5% 16%",
            "--text-primary: 0 0% 89%",
            "--interactive-link: 217 89% 76%",
            "border-radius: 28px",
            "border-radius: 9999px",
            "z-index: 2147483000",
            "touch-action: pan-y",
            "overscroll-behavior: contain",
            "overflow-x: hidden",
        ).forEach { rule ->
            assertTrue("В стилях нет правила «$rule»", css.contains(rule))
        }
    }

    @Test
    fun `styles hide only duplicate site chrome`() {
        val css = styles.readText()
        // Скрываются описания у подсказок на главной, вторая кнопка меню сайта и кнопки входа
        // в шапке (два правила-дубля); чат, поле ввода и выбор модели остаются.
        assertEquals(4, css.split("display: none").size - 1)
        assertTrue(css.contains("span.text-text-tertiary"))
        assertTrue(css.contains("button[data-perf-target=\"sidebar_toggle\"]"))
        assertFalse(css.contains("form.relative.w-full {\n  display: none"))
    }

    @Test
    fun `site menu and diagnostics are wired`() {
        val viewModel = File(
            "src/main/java/ai/arena/app/presentation/site/SiteViewModel.kt",
        ).readText()
        assertTrue(viewModel.contains("OPEN_SIDEBAR_JS"))
        assertTrue(viewModel.contains("[data-perf-target=\"sidebar_toggle\"]"))
        assertTrue(viewModel.contains("fun openSiteMenu("))
        assertTrue(viewModel.contains("fun refreshDiagnostics()"))
        assertTrue(viewModel.contains("fun report(kind: String, detail: String)"))
    }

    @Test
    fun `top bar has site menu on the left and app menu on the right`() {
        val screen = File("src/main/java/ai/arena/app/presentation/site/SiteScreen.kt").readText()
        val bar = File("src/main/java/ai/arena/app/presentation/site/SiteTopBar.kt").readText()
        // Строка режимов убрана: место отдано чату.
        assertFalse(screen.contains("ModeChips"))
        assertTrue(screen.contains("AppMenu("))
        assertTrue(bar.contains("Меню сайта"))
        assertTrue(bar.contains("Меню Arena AI"))
        assertEquals(1, bar.split("height(44.dp)").size - 1)
    }
}
