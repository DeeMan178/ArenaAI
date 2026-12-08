package ai.arena.app.presentation.site

import ai.arena.app.domain.model.Chat
import ai.arena.app.domain.model.PinnedSiteChat
import ai.arena.app.presentation.components.EmptyState
import ai.arena.app.presentation.drawer.DrawerContent
import ai.arena.app.presentation.drawer.DrawerViewModel
import ai.arena.app.presentation.drawer.RenameChatDialog
import ai.arena.app.presentation.icons.SparkleLogo
import ai.arena.app.presentation.navigation.Routes
import ai.arena.app.presentation.notebooks.NotebookDialog
import ai.arena.app.presentation.notebooks.NotebooksViewModel
import ai.arena.app.presentation.theme.AccentBlue
import ai.arena.app.presentation.theme.Graphite
import ai.arena.app.presentation.theme.SurfaceDark
import ai.arena.app.presentation.theme.SurfaceDarkElevated
import ai.arena.app.presentation.theme.TextTertiary
import ai.arena.app.presentation.theme.TextPrimary
import ai.arena.app.presentation.theme.TextSecondary
import ai.arena.app.presentation.web.openUrl
import android.Manifest
import android.annotation.SuppressLint
import android.net.Uri
import android.view.ViewGroup
import android.webkit.WebView
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import java.io.File
import kotlinx.coroutines.launch

/**
 * Главный экран: сайт Arena AI внутри приложения. Весь функционал сайта — чаты, выбор моделей,
 * генерация картинок и видео, режим агента — без API-ключа, вход по аккаунту Google или почте.
 */
@SuppressLint("SetJavaScriptEnabled")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SiteRoute(
    siteViewModel: SiteViewModel,
    drawerViewModel: DrawerViewModel,
    notebooksViewModel: NotebooksViewModel,
    navController: NavHostController,
    showApiSections: Boolean,
    onToggleApiSections: (Boolean) -> Unit,
    onOpenApiChat: (String) -> Unit,
) {
    val ui by siteViewModel.ui.collectAsStateWithLifecycle()
    val customView by siteViewModel.customView.collectAsStateWithLifecycle()
    val popupView by siteViewModel.popupView.collectAsStateWithLifecycle()
    val popupError by siteViewModel.popupError.collectAsStateWithLifecycle()
    val diagnostics by siteViewModel.diagnostics.collectAsStateWithLifecycle()
    val drawerUi by drawerViewModel.ui.collectAsStateWithLifecycle()
    val notebooks by notebooksViewModel.notebooks.collectAsStateWithLifecycle()
    val canRenameActiveChat = isArenaChatPage(ui.url) && ui.chatTitle.isNotBlank()
    // Закрепление возможно только для конкретного чата, а не для главной сайта.
    val isPinnedNow = ui.pinnedChats.any { it.key == PinnedSiteChat.pathOf(ui.url) }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val snackbarHostState = remember { SnackbarHostState() }
    var renameTarget by remember { mutableStateOf<Chat?>(null) }
    var showNotebookDialog by remember { mutableStateOf(false) }
    var showLogoutConfirm by remember { mutableStateOf(false) }
    var chooserTypes by remember { mutableStateOf<Array<String>?>(null) }
    var cameraUri by remember { mutableStateOf<Uri?>(null) }
    var appMenuExpanded by remember { mutableStateOf(false) }
    var showDiagnostics by remember { mutableStateOf(false) }

    val webView = remember { siteViewModel.webView(context) }
    val container = remember { FrameLayout(context) }

    val filePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris -> siteViewModel.onFilesPicked(uris) }
    // Стандартная галерея: системный выбор фото без файлового менеджера, сразу несколько.
    val galleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(MAX_GALLERY_PICKS),
    ) { uris ->
        if (uris.isNotEmpty()) {
            siteViewModel.onFilesPicked(uris)
        } else {
            siteViewModel.onFileChooserCancelled()
        }
    }
    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture(),
    ) { success ->
        val uri = cameraUri
        cameraUri = null
        if (success && uri != null) siteViewModel.onFilesPicked(listOf(uri)) else siteViewModel.onFileChooserCancelled()
    }
    val micPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted -> siteViewModel.onMicPermissionResult(granted) }

    // WebView добавляется в контейнер на время показа экрана и не уничтожается при уходе.
    DisposableEffect(webView, container) {
        (webView.parent as? ViewGroup)?.removeView(webView)
        container.addView(
            webView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
            ),
        )
        siteViewModel.onFileChooser = { accept -> chooserTypes = accept }
        siteViewModel.onMicPermission = { micPermission.launch(Manifest.permission.RECORD_AUDIO) }
        onDispose {
            siteViewModel.onFileChooser = null
            siteViewModel.onMicPermission = null
            container.removeView(webView)
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, webView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    siteViewModel.onResume()
                    siteViewModel.startScrollWatcher()
                }
                Lifecycle.Event.ON_PAUSE -> {
                    siteViewModel.onPause()
                    siteViewModel.stopScrollWatcher()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(ui.notice) {
        ui.notice?.let { notice ->
            snackbarHostState.showSnackbar(notice)
            siteViewModel.consumeNotice()
        }
    }

    BackHandler(enabled = popupView != null || customView != null || ui.canGoBack) {
        when {
            popupView != null -> siteViewModel.closePopup()
            customView != null -> siteViewModel.hideCustomView()
            else -> siteViewModel.goBack()
        }
    }

    val closeDrawer: () -> Unit = { scope.launch { drawerState.close() } }
    val navigate: (String) -> Unit = { route ->
        scope.launch {
            drawerState.close()
            navController.navigate(route) { launchSingleTop = true }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Graphite),
    ) {
        ModalNavigationDrawer(
            drawerState = drawerState,
            // Запасное меню приложения: если меню сайта недоступно. Свайпом не открывается,
            // чтобы вертикальный скролл ответа не тянул панель.
            gesturesEnabled = false,
            scrimColor = Color.Black.copy(alpha = 0.6f),
            drawerContent = {
                Surface(
                    color = SurfaceDark,
                    modifier = Modifier
                        .fillMaxWidth(0.85f)
                        .fillMaxHeight(),
                ) {
                    DrawerContent(
                        state = drawerUi,
                        notebooks = notebooks,
                        showApiSections = showApiSections,
                        onClose = closeDrawer,
                        onNewChat = {
                            siteViewModel.newChat()
                            closeDrawer()
                        },
                        onReloadSite = {
                            siteViewModel.reload()
                            closeDrawer()
                        },
                        onOpenSiteRoute = { url ->
                            siteViewModel.open(url)
                            closeDrawer()
                        },
                        onLogoutSite = {
                            closeDrawer()
                            showLogoutConfirm = true
                        },
                        onOpenInBrowser = {
                            closeDrawer()
                            openUrl(context, ui.url)
                        },
                        onSearchActiveChange = drawerViewModel::setSearchActive,
                        onSearchQueryChange = drawerViewModel::setSearchQuery,
                        onTimeFilterChange = drawerViewModel::setTimeFilter,
                        onOpenChat = { id ->
                            closeDrawer()
                            onOpenApiChat(id)
                        },
                        onRenameChat = { chat -> renameTarget = chat },
                        onDeleteChat = drawerViewModel::deleteChat,
                        onTogglePin = drawerViewModel::togglePin,
                        onOpenSection = navigate,
                        onCreateNotebook = { showNotebookDialog = true },
                        onOpenNotebook = { id -> navigate(Routes.notebookDetail(id)) },
                        onOpenSettings = { navigate(Routes.SETTINGS) },
                        onToggleApiSections = onToggleApiSections,
                        pinnedChats = ui.pinnedChats,
                        onOpenPinned = { chat ->
                            closeDrawer()
                            siteViewModel.openPinned(chat.url)
                        },
                        onUnpin = siteViewModel::unpin,
                    )
                }
            },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Graphite),
            ) {
                SiteTopBar(
                    title = ui.chatTitle.ifBlank { "Arena AI" },
                    pinned = isPinnedNow,
                    onTogglePin = siteViewModel::togglePinCurrentChat,
                    titleClickable = canRenameActiveChat,
                    workspaceAvailable = ui.workspaceAvailable || isArenaAgentPage(ui.url),
                    drawerOpen = drawerState.isOpen,
                    // Основная кнопка меню — меню сайта; меню приложения — справа, в той же строке.
                    onMenu = { siteViewModel.openSiteMenu { scope.launch { drawerState.open() } } },
                    onRename = siteViewModel::openChatRename,
                    onDelete = siteViewModel::deleteCurrentChat,
                    onOpenWorkspace = siteViewModel::openWorkspace,
                    onRefresh = siteViewModel::reload,
                    onNewChat = siteViewModel::newChat,
                    onAppMenu = { appMenuExpanded = true },
                )

                // Меню приложения: функции клиента и разделы, работающие через API-ключ.
                AppMenu(
                    expanded = appMenuExpanded,
                    onDismiss = { appMenuExpanded = false },
                    showApiSections = showApiSections,
                    onSettings = {
                        appMenuExpanded = false
                        navigate(Routes.SETTINGS)
                    },
                    onLibrary = {
                        appMenuExpanded = false
                        navigate(Routes.LIBRARY)
                    },
                    onScheduled = {
                        appMenuExpanded = false
                        navigate(Routes.SCHEDULED)
                    },
                    onNotebooks = {
                        appMenuExpanded = false
                        showNotebookDialog = true
                    },
                    onLogout = {
                        appMenuExpanded = false
                        showLogoutConfirm = true
                    },
                    onDiagnostics = {
                        appMenuExpanded = false
                        showDiagnostics = true
                    },
                    onScrollToAnswer = {
                        appMenuExpanded = false
                        siteViewModel.scrollToAnswerStart()
                    },
                )

                if (ui.loading && !ui.firstLoad) {
                    // Полоса загрузки — тонкая линия, а не отдельная строка: место нужно чату.
                    LinearProgressIndicator(
                        progress = { ui.progress / 100f },
                        color = AccentBlue,
                        trackColor = Color.Transparent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp),
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .imePadding(),
                ) {
                    AndroidView(factory = { container }, modifier = Modifier.fillMaxSize())

                    if (ui.firstLoad && ui.loading) {
                        SiteLoading()
                    }
                    if (ui.error) {
                        SiteError(
                            onRetry = siteViewModel::reload,
                            onOpenInBrowser = { openUrl(context, ui.url) },
                        )
                    }
                    // Стрелки навигации: живут в приложении, а не в странице, поэтому
                    // не зависят от разметки сайта и не перекрывают текст ответа.
                    ScrollNavButtons(
                        canScrollUp = ui.canScrollUp,
                        canScrollDown = ui.canScrollDown,
                        onUp = siteViewModel::scrollToAnswerStart,
                        onDown = siteViewModel::scrollToEnd,
                    )
                }
            }
        }

        // Полноэкранное видео или превью сайта — поверх всего, включая системные панели.
        customView?.let { view ->
            key(view) {
                AndroidView(
                    factory = { ctx ->
                        FrameLayout(ctx).apply {
                            addView(
                                view,
                                FrameLayout.LayoutParams(
                                    FrameLayout.LayoutParams.MATCH_PARENT,
                                    FrameLayout.LayoutParams.MATCH_PARENT,
                                ),
                            )
                        }
                    },
                    onRelease = { holder ->
                        holder.removeAllViews()
                        siteViewModel.customViewHidden()
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black),
                )
            }
        }

        // Всплывающее окно: выбор аккаунта Google или ссылка, открытая в новой вкладке.
        popupView?.let { popup ->
            key(popup) {
                PopupOverlay(
                    view = popup,
                    error = popupError,
                    onOpenInBrowser = siteViewModel::openPopupInBrowser,
                    onClose = siteViewModel::closePopup,
                )
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(16.dp),
        )
    }

    LaunchedEffect(showDiagnostics) {
        if (showDiagnostics) siteViewModel.refreshDiagnostics()
    }

    if (showDiagnostics) {
        AlertDialog(
            onDismissRequest = { showDiagnostics = false },
            containerColor = SurfaceDark,
            shape = RoundedCornerShape(28.dp),
            title = { Text("Проверка сайта", color = TextPrimary) },
            text = {
                Text(
                    text = diagnostics.ifBlank { "Страница ещё загружается." },
                    color = TextSecondary,
                    style = MaterialTheme.typography.bodySmall,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDiagnostics = false
                        siteViewModel.copyDiagnosticsToClipboard()
                    },
                ) {
                    Text("Скопировать", color = AccentBlue)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiagnostics = false }) {
                    Text("Закрыть", color = TextSecondary)
                }
            },
        )
    }

    if (ui.googleBlocked) {
        AlertDialog(
            onDismissRequest = siteViewModel::dismissGoogleBlocked,
            containerColor = SurfaceDark,
            shape = RoundedCornerShape(28.dp),
            title = { Text("Вход через Google недоступен", color = TextPrimary) },
            text = {
                Text(
                    text = "Google не разрешил вход во встроенном браузере. Войдите на сайт по почте и " +
                        "паролю — тогда чаты, модели, генерация картинок и видео и режим агента будут " +
                        "доступны прямо в приложении. Либо откройте сайт в браузере.",
                    color = TextSecondary,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        siteViewModel.dismissGoogleBlocked()
                        siteViewModel.closePopup()
                        openUrl(context, SiteRoutes.CHAT)
                    },
                ) {
                    Text("Открыть в браузере", color = AccentBlue)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        siteViewModel.dismissGoogleBlocked()
                        siteViewModel.closePopup()
                    },
                ) {
                    Text("Войти по почте", color = TextSecondary)
                }
            },
        )
    }

    if (showLogoutConfirm) {
        AlertDialog(
            onDismissRequest = { showLogoutConfirm = false },
            containerColor = SurfaceDark,
            shape = RoundedCornerShape(28.dp),
            title = { Text("Выйти из аккаунта?", color = TextPrimary) },
            text = {
                Text(
                    text = "Сессия на сайте Arena AI будет завершена. При следующем входе " +
                        "потребуется снова войти в аккаунт.",
                    color = TextSecondary,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLogoutConfirm = false
                        siteViewModel.logout()
                    },
                ) {
                    Text("Выйти", color = AccentBlue)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutConfirm = false }) {
                    Text("Отмена", color = TextSecondary)
                }
            },
        )
    }

    // Выбор источника файла — нижняя шторка в стиле Gemini: три круглые кнопки с подписями.
    chooserTypes?.let { types ->
        FileChooserSheet(
            allowPhoto = types.any { it == "*/*" || it.startsWith("image/") },
            onDismiss = {
                chooserTypes = null
                siteViewModel.onFileChooserCancelled()
            },
            onFiles = {
                chooserTypes = null
                filePicker.launch(types)
            },
            onGallery = {
                chooserTypes = null
                runCatching {
                    galleryLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                    )
                }.onFailure { siteViewModel.onFileChooserCancelled() }
            },
            onCamera = {
                chooserTypes = null
                val file = File(File(context.cacheDir, "camera").apply { mkdirs() }, "capture.jpg")
                val uri = runCatching {
                    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                }.getOrNull()
                if (uri == null) {
                    siteViewModel.onFileChooserCancelled()
                } else {
                    cameraUri = uri
                    runCatching { cameraLauncher.launch(uri) }
                        .onFailure { siteViewModel.onFileChooserCancelled() }
                }
            },
        )
    }

    if (showNotebookDialog) {
        NotebookDialog(
            initial = null,
            onDismiss = { showNotebookDialog = false },
            onSave = { name, emoji, description, systemPrompt ->
                notebooksViewModel.saveNotebook(name, emoji, description, systemPrompt)
                showNotebookDialog = false
            },
        )
    }

    renameTarget?.let { chat ->
        RenameChatDialog(
            chat = chat,
            onDismiss = { renameTarget = null },
            onConfirm = { title ->
                drawerViewModel.renameChat(chat.id, title)
                renameTarget = null
            },
        )
    }
}

@Composable
private fun PopupOverlay(
    view: WebView,
    error: String?,
    onOpenInBrowser: () -> Unit,
    onClose: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Graphite),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .height(56.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onClose) {
                Icon(Icons.Outlined.Close, contentDescription = "Закрыть окно", tint = TextPrimary)
            }
            Text(
                text = "Arena AI",
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 4.dp),
            )
            TextButton(onClick = onOpenInBrowser) {
                Text("В браузере", color = AccentBlue)
            }
        }
        Box(modifier = Modifier.weight(1f)) {
            AndroidView(
                factory = { ctx ->
                    FrameLayout(ctx).apply {
                        addView(
                            view,
                            FrameLayout.LayoutParams(
                                FrameLayout.LayoutParams.MATCH_PARENT,
                                FrameLayout.LayoutParams.MATCH_PARENT,
                            ),
                        )
                    }
                },
                onRelease = { holder -> holder.removeAllViews() },
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding()
                    .imePadding(),
            )
            // Окно не открылось (коннектор, сбой страницы) — говорим причину и даём выход.
            error?.let { message ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Graphite)
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CloudOff,
                        contentDescription = null,
                        tint = TextSecondary,
                        modifier = Modifier.size(40.dp),
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                    )
                    Spacer(Modifier.height(16.dp))
                    Button(
                        onClick = onOpenInBrowser,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AccentBlue,
                            contentColor = Color(0xFF062E6F),
                        ),
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Text("Открыть в браузере")
                    }
                }
            }
        }
    }
}

/**
 * Плавающие стрелки у правого края поверх сайта: вверх — к началу ответа (повторные
 * нажатия ведут выше), вниз — к концу чата. Полупрозрачные и с мягкой тенью, чтобы
 * не мешать читать; появляются только когда листать действительно есть куда.
 */
@Composable
private fun ScrollNavButtons(
    canScrollUp: Boolean,
    canScrollDown: Boolean,
    onUp: () -> Unit,
    onDown: () -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        // Вверх: к началу ответа, повторные нажатия ведут выше.
        NavArrow(
            icon = Icons.Outlined.KeyboardArrowUp,
            label = "К началу ответа",
            visible = canScrollUp,
            onClick = onUp,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 10.dp, end = 8.dp),
        )
        // Вниз: к концу переписки, как кнопка сайта. Появляется только когда есть
        // куда листать — и на странице чата, и в режиме «агент».
        NavArrow(
            icon = Icons.Outlined.KeyboardArrowDown,
            label = "В конец чата",
            visible = canScrollDown,
            onClick = onDown,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(bottom = 12.dp, end = 8.dp),
        )
    }
}

@Composable
private fun NavArrow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    visible: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val alpha by animateFloatAsState(
        targetValue = if (visible) 0.6f else 0f,
        animationSpec = tween(220),
        label = "arrow",
    )
    if (alpha <= 0.01f) return
    Box(
        modifier = modifier
            .size(40.dp)
            .graphicsLayer { this.alpha = alpha }
            .background(Color(0x8C202124), RoundedCornerShape(50))
            .border(1.dp, Color(0x24FFFFFF), RoundedCornerShape(50))
            .clip(RoundedCornerShape(50))
            .clickable(onClickLabel = label, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color(0xEBEBECF0),
            modifier = Modifier.size(22.dp),
        )
    }
}

/** Сколько фото можно выбрать из галереи за один раз. */
private const val MAX_GALLERY_PICKS = 10

private fun isArenaChatPage(url: String): Boolean {
    val path = SiteRoutes.pathOf(url)
    return path == "/chat" || path.startsWith("/chat/") || isArenaAgentPage(url)
}

private fun isArenaAgentPage(url: String): Boolean {
    val path = SiteRoutes.pathOf(url)
    return path == "/agent" || path.startsWith("/agent/")
}

@Composable
private fun SiteLoading() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Graphite),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        SparkleLogo(Modifier.size(56.dp))
        Spacer(Modifier.height(24.dp))
        CircularProgressIndicator(
            modifier = Modifier.size(28.dp),
            strokeWidth = 3.dp,
            color = AccentBlue,
        )
        Spacer(Modifier.height(16.dp))
        Text(
            text = "Загружаем Arena AI…",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
        )
    }
}

@Composable
private fun SiteError(
    onRetry: () -> Unit,
    onOpenInBrowser: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Graphite)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        EmptyState(
            icon = Icons.Outlined.CloudOff,
            title = "Не удалось загрузить сайт",
            subtitle = "Проверьте подключение к интернету и попробуйте ещё раз. " +
                "Если сайт Arena AI не открывается у оператора, попробуйте мобильный интернет " +
                "или другую сеть.",
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(
                onClick = onRetry,
                colors = ButtonDefaults.buttonColors(
                    containerColor = AccentBlue,
                    contentColor = Color(0xFF062E6F),
                ),
                shape = RoundedCornerShape(16.dp),
            ) {
                Text("Повторить")
            }
            Button(
                onClick = onOpenInBrowser,
                colors = ButtonDefaults.buttonColors(
                    containerColor = SurfaceDark,
                    contentColor = TextPrimary,
                ),
                shape = RoundedCornerShape(16.dp),
            ) {
                Text("Открыть в браузере")
            }
        }
    }
}

/**
 * Нижняя шторка «Добавить файл» в стиле Gemini: круглые кнопки-иконки в один ряд
 * с подписями под ними. Пользователь выбирает источник одним касанием.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FileChooserSheet(
    allowPhoto: Boolean,
    onDismiss: () -> Unit,
    onFiles: () -> Unit,
    onGallery: () -> Unit,
    onCamera: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SurfaceDark,
        scrimColor = Color.Black.copy(alpha = 0.6f),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = {
            Box(
                Modifier
                    .padding(top = 10.dp, bottom = 4.dp)
                    .width(36.dp)
                    .height(4.dp)
                    .background(TextTertiary, RoundedCornerShape(999.dp)),
            )
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
        ) {
            Text(
                text = "Добавить файл",
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                modifier = Modifier.padding(bottom = 18.dp),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                if (allowPhoto) {
                    FileSourceButton(
                        icon = Icons.Outlined.PhotoCamera,
                        label = "Камера",
                        onClick = onCamera,
                    )
                    FileSourceButton(
                        icon = Icons.Outlined.PhotoLibrary,
                        label = "Галерея",
                        onClick = onGallery,
                    )
                }
                FileSourceButton(
                    icon = Icons.Outlined.AttachFile,
                    label = "Файлы",
                    onClick = onFiles,
                )
            }
            Spacer(Modifier.height(6.dp))
        }
    }
}

/** Круглая кнопка источника файла с подписью под ней. */
@Composable
private fun FileSourceButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(SurfaceDarkElevated)
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = AccentBlue,
                modifier = Modifier.size(26.dp),
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = TextSecondary,
        )
    }
}
