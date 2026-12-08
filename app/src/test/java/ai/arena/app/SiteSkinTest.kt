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
    fun `styles hide only secondary prompt descriptions`() {
        val css = styles.readText()
        assertEquals(1, css.split("display: none").size - 1)
        assertTrue(css.contains("span.text-text-tertiary"))
        assertFalse(css.contains("div.grid.min-h-14 {"))
        assertFalse(css.contains("form.relative.w-full {\n  display: none"))
    }

    @Test
    fun `scroll arrows live in compose and report state from the page`() {
        val source = script.readText()
        val screen = File("src/main/java/ai/arena/app/presentation/site/SiteScreen.kt").readText()
        val viewModel = File(
            "src/main/java/ai/arena/app/presentation/site/SiteViewModel.kt",
        ).readText()

        // Кнопку рисует приложение: полупрозрачная, появляется по состоянию со страницы.
        assertTrue(screen.contains("ScrollNavButtons("))
        assertTrue(screen.contains("NavArrow("))
        // Стрелки вверх больше нет: она оказалась неэффективной, подъём делает автоскролл.
        assertFalse(screen.contains("KeyboardArrowUp"))
        assertFalse(screen.contains("canScrollUp"))
        // Нижняя стрелка есть на всех страницах: и в чате, и в режиме «агент».
        assertTrue(screen.contains("KeyboardArrowDown"))
        assertTrue(screen.contains("canScrollDown = ui.canScrollDown"))
        assertTrue(screen.contains("Alignment.BottomEnd"))
        assertTrue(screen.contains("0x8C202124"))
        // Прозрачность плавно меняется, а не прыгает.
        assertTrue(screen.contains("animateFloatAsState"))
        // Страница отдаёт состояние, приложение опрашивает его само (мост не обязателен).
        assertTrue(source.contains("window.__arenaScrollState"))
        assertTrue(viewModel.contains("fun setScrollState("))
        assertTrue(viewModel.contains("SCROLL_STATE_JS"))
        assertTrue(viewModel.contains("fun startScrollWatcher()"))
        assertTrue(viewModel.contains("canScrollDown"))
        // Прыжок вниз остался в странице; ручного подъёма больше нет.
        assertFalse(screen.contains("Alignment.TopEnd"))
        assertTrue(source.contains("function ascendToAnswer()"))
        assertFalse(source.contains("__arenaScrollToAnswer"))
        assertTrue(source.contains("window.__arenaScrollToEnd"))
        assertTrue(source.contains("function scrollToMessageTop("))
    }

    @Test
    fun `message lookup does not depend on one outdated selector`() {
        val source = script.readText()
        assertTrue(source.contains("var TURN_SELECTORS"))
        assertTrue(source.contains("[data-message-author-role]"))
        assertTrue(source.contains("function chatScroller()"))
        assertTrue(source.contains("function scrollContainers(node)"))
        assertTrue(source.contains("window.__arenaScrollInfo"))
    }

    @Test
    fun `agent mode follows the last message instead of scrolling to answer`() {
        val source = script.readText()
        val viewModel = File(
            "src/main/java/ai/arena/app/presentation/site/SiteViewModel.kt",
        ).readText()
        assertTrue(source.contains("function isAgentMode()"))
        assertTrue(source.contains("path === '/agent'"))
        assertTrue(source.contains("window.__arenaFollowAgent"))
        assertTrue(source.contains("function keepAgentBottom()"))
        assertTrue(viewModel.contains("followAgentOutput"))
        assertTrue(viewModel.contains("__arenaFollowAgent"))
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

    @Test
    fun `every helper the skin calls is defined`() {
        val source = script.readText()
        val defined = Regex("""function\s+([A-Za-z_$][\w$]*)\s*\(\s*""")
            .findAll(source).map { it.groupValues[1] }.toSet()
        // Функции, потерянные при правках, дают «Script error» каждые полсекунды.
        listOf(
            "stopButton",
            "setAutoScrolling",
            "isAgentMode",
            "keepAgentBottom",
            "chatScroller",
            "scrollRemaining",
            "atTop",
            "visibleTop",
            "turnNodes",
            "outerOnly",
            "ascendToAnswer",
            "resetAscent",
            "readTitle",
        ).forEach { name ->
            assertTrue("В скине нет функции $name", name in defined)
        }
    }

    @Test
    fun `answering steps over turns and not over paragraphs`() {
        val source = script.readText()
        val viewModel = File(
            "src/main/java/ai/arena/app/presentation/site/SiteViewModel.kt",
        ).readText()
        // Подъём идёт по репликам диалога, иначе шаг — три строки абзаца.
        assertTrue(source.contains("function turnNodes()"))
        assertTrue(source.contains("var nodes = turnNodes();"))
        // Шаг подъёма — не меньше пятой части экрана, иначе «по строчке».
        assertTrue(source.contains("var minStep = Math.max(120, window.innerHeight * 0.2)"))
        // Точные признаки сообщения важнее эвристики.
        assertTrue(source.contains("[data-testid=\"message\"]"))
        assertTrue(source.contains("function turnScan()"))
        // Лента должна включать обе стороны диалога, а не только сообщения пользователя.
        assertTrue(source.contains("function conversationListing("))
        assertTrue(source.contains("function turnReport()"))
        // Стрелка вниз доступна при любой прокрутке, а не только больше 120 px.
        assertTrue(source.contains("down: scrollRemaining() > 8"))
        assertTrue(source.contains("up: !atTop()"))
        // Никаких уведомлений «это верхний ответ».
        assertFalse(viewModel.contains("Выше ответов нет"))
    }

    @Test
    fun `scrolling is smooth and message list has one source of truth`() {
        val source = script.readText()
        // Плавный скролл: свой аниматор, а не рывок.
        assertTrue(source.contains("function animateScroll("))
        assertTrue(source.contains("function easeOut(t)"))
        assertTrue(source.contains("requestAnimationFrame(step)"))
        // Один и тот же скан используют стрелка и диагностика.
        assertTrue(source.contains("function turnScan()"))
        // Лента должна включать обе стороны диалога, а не только сообщения пользователя.
        assertTrue(source.contains("function conversationListing("))
        assertTrue(source.contains("function turnNodes()"))
        assertTrue(source.contains("turnReport()"))
        assertTrue(source.contains("var TURN_SELECTORS"))
    }
}
