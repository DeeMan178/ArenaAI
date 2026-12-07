package ai.arena.app.presentation.navigation

import ai.arena.app.di.AppContainer
import ai.arena.app.presentation.auth.ArenaLoginDialog
import ai.arena.app.presentation.auth.ArenaLoginViewModel
import ai.arena.app.presentation.chat.ChatRoute
import ai.arena.app.presentation.chat.ChatViewModel
import ai.arena.app.presentation.drawer.DrawerViewModel
import ai.arena.app.presentation.library.LibraryRoute
import ai.arena.app.presentation.library.LibraryViewModel
import ai.arena.app.presentation.live.LiveRoute
import ai.arena.app.presentation.live.LiveViewModel
import ai.arena.app.presentation.media.MediaRoute
import ai.arena.app.presentation.media.MediaViewModel
import ai.arena.app.presentation.notebooks.NotebookDetailRoute
import ai.arena.app.presentation.notebooks.NotebooksRoute
import ai.arena.app.presentation.notebooks.NotebooksViewModel
import ai.arena.app.presentation.scheduled.ScheduledRoute
import ai.arena.app.presentation.scheduled.ScheduledViewModel
import ai.arena.app.presentation.settings.SettingsRoute
import ai.arena.app.presentation.settings.SettingsViewModel
import ai.arena.app.presentation.site.SiteRoute
import ai.arena.app.presentation.site.SiteViewModel
import ai.arena.app.presentation.theme.PureBlack
import ai.arena.app.presentation.web.openUrl
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument

/**
 * Граф навигации. Все ViewModel создаются один раз на Activity и общие для всех экранов,
 * поэтому состояние чата сохраняется при переходах в настройки, библиотеку и обратно.
 */
@Composable
fun ArenaNavHost(container: AppContainer) {
    val navController = rememberNavController()
    val activity = LocalContext.current as ViewModelStoreOwner
    val factory = container.viewModelFactory
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    val siteViewModel: SiteViewModel = viewModel(factory = factory, viewModelStoreOwner = activity)
    val chatViewModel: ChatViewModel = viewModel(factory = factory, viewModelStoreOwner = activity)
    val drawerViewModel: DrawerViewModel = viewModel(factory = factory, viewModelStoreOwner = activity)
    val notebooksViewModel: NotebooksViewModel = viewModel(factory = factory, viewModelStoreOwner = activity)
    val libraryViewModel: LibraryViewModel = viewModel(factory = factory, viewModelStoreOwner = activity)
    val scheduledViewModel: ScheduledViewModel = viewModel(factory = factory, viewModelStoreOwner = activity)
    val settingsViewModel: SettingsViewModel = viewModel(factory = factory, viewModelStoreOwner = activity)
    val mediaViewModel: MediaViewModel = viewModel(factory = factory, viewModelStoreOwner = activity)
    val liveViewModel: LiveViewModel = viewModel(factory = factory, viewModelStoreOwner = activity)
    val arenaLoginViewModel: ArenaLoginViewModel = viewModel(factory = factory, viewModelStoreOwner = activity)
    val arenaLogin by arenaLoginViewModel.ui.collectAsStateWithLifecycle()
    val settingsUi by settingsViewModel.ui.collectAsStateWithLifecycle()

    // Получили код подтверждения — сразу открываем страницу входа в браузере.
    LaunchedEffect(arenaLogin.approvalUrl) {
        val url = arenaLogin.approvalUrl
        if (url != null && !arenaLogin.browserOpened) {
            arenaLoginViewModel.markBrowserOpened()
            openUrl(context, url)
        }
    }
    // Ключ получен и сохранён: обновляем состояние чата и настроек.
    LaunchedEffect(arenaLogin.approved) {
        if (arenaLogin.approved) {
            settingsViewModel.refreshKey()
            chatViewModel.refreshApiKeyState()
        }
    }

    NavHost(
        navController = navController,
        startDestination = Routes.SITE,
        modifier = Modifier
            .fillMaxSize()
            .background(PureBlack),
    ) {
        composable(Routes.SITE) {
            SiteRoute(
                siteViewModel = siteViewModel,
                drawerViewModel = drawerViewModel,
                notebooksViewModel = notebooksViewModel,
                navController = navController,
                showApiSections = settingsUi.settings.showApiSections,
                onToggleApiSections = { show ->
                    settingsViewModel.updateSettings { it.copy(showApiSections = show) }
                },
                onOpenApiChat = { id ->
                    chatViewModel.openChat(id)
                    navController.navigate(Routes.CHAT) { launchSingleTop = true }
                },
                quickChatSwitcher = settingsUi.settings.quickChatSwitcher,
            )
        }
        composable(Routes.CHAT) {
            ChatRoute(
                chatViewModel = chatViewModel,
                drawerViewModel = drawerViewModel,
                notebooksViewModel = notebooksViewModel,
                navController = navController,
                onStartArenaLogin = arenaLoginViewModel::start,
                autoScrollToAnswer = settingsUi.settings.autoScrollToAnswer,
            )
        }
        composable(Routes.NOTEBOOKS) {
            NotebooksRoute(notebooksViewModel, navController)
        }
        composable(
            route = Routes.NOTEBOOK_DETAIL,
            arguments = listOf(navArgument("id") { type = NavType.StringType }),
        ) { entry ->
            NotebookDetailRoute(
                notebookId = entry.arguments?.getString("id").orEmpty(),
                viewModel = notebooksViewModel,
                chatViewModel = chatViewModel,
                navController = navController,
            )
        }
        composable(Routes.LIBRARY) {
            LibraryRoute(libraryViewModel, chatViewModel, navController)
        }
        composable(Routes.SCHEDULED) {
            ScheduledRoute(scheduledViewModel, chatViewModel, navController)
        }
        composable(Routes.SETTINGS) {
            SettingsRoute(
                viewModel = settingsViewModel,
                navController = navController,
                onStartArenaLogin = arenaLoginViewModel::start,
            )
        }
        composable(Routes.MEDIA) {
            MediaRoute(mediaViewModel, navController)
        }
        composable(Routes.LIVE) {
            LiveRoute(liveViewModel, navController)
        }
    }

    ArenaLoginDialog(
        ui = arenaLogin,
        onOpenBrowser = { url -> openUrl(context, url) },
        onCopyLink = { url -> clipboard.setText(AnnotatedString(url)) },
        onCancel = arenaLoginViewModel::cancel,
        onRetry = arenaLoginViewModel::start,
        onDismiss = arenaLoginViewModel::dismiss,
    )
}
