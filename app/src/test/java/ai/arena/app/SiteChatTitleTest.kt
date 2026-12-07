package ai.arena.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SiteChatTitleTest {

    @Test
    fun `chat title script watches and reports the current site title`() {
        val script = File("src/main/assets/arena_chat_title.js").readText()
        val viewModel = File("src/main/java/ai/arena/app/presentation/site/SiteViewModel.kt").readText()
        val screen = File("src/main/java/ai/arena/app/presentation/site/SiteScreen.kt").readText()

        assertTrue(script.contains("div.grid.min-h-14"))
        assertTrue(script.contains("display: none !important"))
        assertTrue(script.contains("MutationObserver"))
        assertTrue(script.contains("ArenaAndroid"))
        assertTrue(script.contains("setChatTitle"))
        assertTrue(viewModel.contains("fun setChatTitle(title: String)"))
        assertTrue(viewModel.contains("chatTitleSource(view)"))
        assertTrue(screen.contains("title = ui.chatTitle"))
    }

    @Test
    fun `native header forwards rename workspace and reload actions`() {
        val script = File("src/main/assets/arena_chat_title.js").readText()
        val viewModel = File("src/main/java/ai/arena/app/presentation/site/SiteViewModel.kt").readText()
        val screen = File("src/main/java/ai/arena/app/presentation/site/SiteScreen.kt").readText()
        val topBar = File("src/main/java/ai/arena/app/presentation/site/SiteTopBar.kt").readText()

        assertTrue(script.contains("openRename: openRename"))
        assertTrue(script.contains("openWorkspace: openWorkspace"))
        assertTrue(script.contains("setWorkspaceAvailable"))
        assertTrue(viewModel.contains("fun openChatRename()"))
        assertTrue(viewModel.contains("fun openWorkspace()"))
        assertTrue(screen.contains("onTitleClick = siteViewModel::openChatRename"))
        assertTrue(screen.contains("onOpenWorkspace = siteViewModel::openWorkspace"))
        assertTrue(screen.contains("onRefresh = siteViewModel::reload"))
        assertTrue(topBar.contains("Переименовать чат: \$title"))
        assertTrue(topBar.contains("Рабочая область Arena, файлы"))
        assertTrue(topBar.contains("Обновить страницу"))
    }

    @Test
    fun `app menu no longer contains website actions`() {
        val menu = File("src/main/java/ai/arena/app/presentation/site/AppMenu.kt").readText()

        listOf(
            "Разделы сайта",
            "Рейтинг моделей",
            "Обновить страницу",
            "Открыть в браузере",
            "Новый чат",
            "Создать сайт",
        ).forEach { assertFalse("В меню остался пункт $it", menu.contains(it)) }
        assertTrue(menu.contains("Приложение"))
        assertTrue(menu.contains("Настройки"))
    }
}
