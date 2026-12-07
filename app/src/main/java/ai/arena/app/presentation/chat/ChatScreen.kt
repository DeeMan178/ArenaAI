package ai.arena.app.presentation.chat

import ai.arena.app.domain.model.Chat
import ai.arena.app.domain.model.ChatMode
import ai.arena.app.domain.model.Message
import ai.arena.app.domain.model.MessageRole
import ai.arena.app.domain.model.Notebook
import ai.arena.app.domain.model.ProviderType
import ai.arena.app.presentation.components.ImagePreviewDialog
import ai.arena.app.presentation.drawer.DrawerContent
import ai.arena.app.presentation.drawer.DrawerViewModel
import ai.arena.app.presentation.drawer.RenameChatDialog
import ai.arena.app.presentation.icons.SparkleLogo
import ai.arena.app.presentation.icons.TemporaryChatIcon
import ai.arena.app.presentation.notebooks.NotebookDialog
import ai.arena.app.presentation.notebooks.NotebooksViewModel
import ai.arena.app.presentation.navigation.Routes
import ai.arena.app.presentation.theme.AccentBlue
import ai.arena.app.presentation.theme.AccentViolet
import ai.arena.app.presentation.theme.GlowNavy
import ai.arena.app.presentation.theme.PureBlack
import ai.arena.app.presentation.theme.SurfaceDark
import ai.arena.app.presentation.theme.TextPrimary
import ai.arena.app.presentation.theme.TextSecondary
import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import kotlinx.coroutines.launch

/**
 * Экран чата вместе с боковым меню, диалогами и системными пикерами.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatRoute(
    chatViewModel: ChatViewModel,
    drawerViewModel: DrawerViewModel,
    notebooksViewModel: NotebooksViewModel,
    navController: NavHostController,
    onStartArenaLogin: () -> Unit,
    autoScrollToAnswer: Boolean = true,
) {
    val ui by chatViewModel.ui.collectAsStateWithLifecycle()
    val messages by chatViewModel.messages.collectAsStateWithLifecycle()
    val voiceListening by chatViewModel.voiceListening.collectAsStateWithLifecycle()
    val drawerUi by drawerViewModel.ui.collectAsStateWithLifecycle()
    val notebooks by notebooksViewModel.notebooks.collectAsStateWithLifecycle()

    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val snackbarHostState = remember { SnackbarHostState() }

    // После возврата из настроек пересчитываем, появился ли API-ключ.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) chatViewModel.refreshApiKeyState()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var showNotebookDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<Chat?>(null) }
    var previewPath by remember { mutableStateOf<String?>(null) }

    val closeDrawer: () -> Unit = { scope.launch { drawerState.close() } }

    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(5),
    ) { uris -> chatViewModel.attachUris(uris) }

    val filePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris -> chatViewModel.attachUris(uris) }

    val micPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            chatViewModel.toggleVoiceInput()
        } else {
            chatViewModel.showNotice("Доступ к микрофону не выдан")
        }
    }

    LaunchedEffect(ui.notice) {
        ui.notice?.let { notice ->
            snackbarHostState.showSnackbar(notice)
            chatViewModel.consumeNotice()
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        scrimColor = Color.Black.copy(alpha = 0.6f),
        drawerContent = {
            Surface(
                color = PureBlack,
                modifier = Modifier
                    .fillMaxWidth(0.85f)
                    .fillMaxHeight(),
            ) {
                DrawerContent(
                    state = drawerUi,
                    notebooks = notebooks,
                    onClose = closeDrawer,
                    onNewChat = {
                        chatViewModel.newChat()
                        closeDrawer()
                    },
                    onSearchActiveChange = drawerViewModel::setSearchActive,
                    onSearchQueryChange = drawerViewModel::setSearchQuery,
                    onTimeFilterChange = drawerViewModel::setTimeFilter,
                    onOpenChat = { id ->
                        chatViewModel.openChat(id)
                        closeDrawer()
                    },
                    onRenameChat = { chat -> renameTarget = chat },
                    onDeleteChat = { id ->
                        if (ui.chatId == id) chatViewModel.newChat()
                        drawerViewModel.deleteChat(id)
                    },
                    onTogglePin = drawerViewModel::togglePin,
                    onOpenSection = { route ->
                        scope.launch {
                            drawerState.close()
                            navController.navigate(route) { launchSingleTop = true }
                        }
                    },
                    onOpenInBrowser = {
                        scope.launch {
                            drawerState.close()
                            if (!navController.popBackStack(Routes.SITE, false)) {
                                navController.navigate(Routes.SITE) { launchSingleTop = true }
                            }
                        }
                    },
                    onCreateNotebook = { showNotebookDialog = true },
                    onOpenNotebook = { id ->
                        scope.launch {
                            drawerState.close()
                            navController.navigate(Routes.notebookDetail(id)) { launchSingleTop = true }
                        }
                    },
                    onOpenSettings = {
                        scope.launch {
                            drawerState.close()
                            navController.navigate(Routes.SETTINGS) { launchSingleTop = true }
                        }
                    },
                )
            }
        },
    ) {
        ChatScreen(
            ui = ui,
            messages = messages,
            voiceListening = voiceListening,
            snackbarHostState = snackbarHostState,
            onMenuClick = { scope.launch { drawerState.open() } },
            onModelSelect = chatViewModel::selectModel,
            onRefreshModels = chatViewModel::refreshModels,
            onConfigureModels = { navController.navigate(Routes.SETTINGS) { launchSingleTop = true } },
            onToggleTemporary = chatViewModel::toggleTemporary,
            onProfileClick = { navController.navigate(Routes.SETTINGS) { launchSingleTop = true } },
            autoScrollToAnswer = autoScrollToAnswer,
            onInputChange = chatViewModel::updateInput,
            onSend = chatViewModel::send,
            onStop = chatViewModel::stop,
            onModeChange = chatViewModel::setMode,
            onMicClick = {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.RECORD_AUDIO,
                ) == PackageManager.PERMISSION_GRANTED
                if (granted) {
                    chatViewModel.toggleVoiceInput()
                } else {
                    micPermission.launch(Manifest.permission.RECORD_AUDIO)
                }
            },
            onLiveClick = { navController.navigate(Routes.LIVE) { launchSingleTop = true } },
            onAttachPhoto = {
                photoPicker.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                )
            },
            onAttachFile = { filePicker.launch(arrayOf("*/*")) },
            onRemoveAttachment = chatViewModel::removeAttachment,
            onRegenerate = chatViewModel::regenerate,
            onCopy = { text ->
                clipboard.setText(AnnotatedString(text))
                chatViewModel.showNotice("Скопировано")
            },
            onDeleteMessage = chatViewModel::deleteMessage,
            onSpeak = chatViewModel::speak,
            onSaveToLibrary = chatViewModel::saveToLibrary,
            onToggleTaskStep = chatViewModel::toggleTaskStep,
            onOpenImage = { path -> previewPath = path },
            onOpenArenaSite = { navController.navigate(Routes.SITE) { launchSingleTop = true } },
            onStartArenaLogin = onStartArenaLogin,
            onDismissNeedsApiKey = chatViewModel::dismissNeedsApiKey,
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

    previewPath?.let { path ->
        ImagePreviewDialog(path = path, onDismiss = { previewPath = null })
    }
}

@Composable
fun ChatScreen(
    ui: ChatUiState,
    messages: List<Message>,
    voiceListening: Boolean,
    snackbarHostState: SnackbarHostState,
    onMenuClick: () -> Unit,
    onModelSelect: (String) -> Unit,
    onRefreshModels: () -> Unit,
    onConfigureModels: () -> Unit,
    onToggleTemporary: () -> Unit,
    onProfileClick: () -> Unit,
    onInputChange: (String) -> Unit,
    onSend: () -> Unit,
    onStop: () -> Unit,
    onModeChange: (ChatMode) -> Unit,
    onMicClick: () -> Unit,
    onLiveClick: () -> Unit,
    onAttachPhoto: () -> Unit,
    onAttachFile: () -> Unit,
    onRemoveAttachment: (String) -> Unit,
    onRegenerate: () -> Unit,
    onCopy: (String) -> Unit,
    onDeleteMessage: (String) -> Unit,
    onSpeak: (String) -> Unit,
    onSaveToLibrary: (Message) -> Unit,
    onToggleTaskStep: (String, Int) -> Unit,
    onOpenImage: (String) -> Unit,
    onOpenArenaSite: () -> Unit,
    onStartArenaLogin: () -> Unit,
    onDismissNeedsApiKey: () -> Unit,
    autoScrollToAnswer: Boolean = true,
) {
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current

    // Сразу после отправки принудительно скрываем IME и сбрасываем фокус —
    // весь экран освобождается для чтения ответа.
    val sendAndHideKeyboard = {
        keyboard?.hide()
        focusManager.clearFocus()
        onSend()
    }
    val hideKeyboard = {
        keyboard?.hide()
        focusManager.clearFocus()
    }

    // Автоскролл вниз при генерации, пока пользователь не ушёл вверх по истории.
    var atBottom by remember { mutableStateOf(true) }
    LaunchedEffect(listState) {
        snapshotFlow { !listState.canScrollForward }.collect { atBottom = it }
    }
    val lastLength = messages.lastOrNull()?.let { it.content.length + (it.reasoning?.length ?: 0) } ?: 0
    val stickToBottom = remember(messages.size, lastLength) {
        atBottom || messages.lastOrNull()?.role == MessageRole.USER
    }
    var previousSize by remember { mutableIntStateOf(0) }
    LaunchedEffect(messages.size, lastLength) {
        if (messages.isNotEmpty() && stickToBottom) {
            listState.scrollToBottom(animate = messages.size != previousSize)
        }
        previousSize = messages.size
    }

    // Ответ готов — перематываем к его началу, чтобы читать с первой строки.
    val lastAssistant = messages.lastOrNull { it.role == MessageRole.ASSISTANT }
    var wasStreaming by remember { mutableStateOf(ui.isStreaming) }
    LaunchedEffect(ui.isStreaming, lastAssistant?.status) {
        val finished = wasStreaming && !ui.isStreaming
        wasStreaming = ui.isStreaming
        if (!finished || !autoScrollToAnswer) return@LaunchedEffect
        val target = messages.indexOfLast { it.id == lastAssistant?.id }
        if (target < 0) return@LaunchedEffect
        // Небольшая пауза: последний блок успевает разложиться, и начало не «уезжает».
        kotlinx.coroutines.delay(120)
        listState.animateScrollToItem(target)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PureBlack),
    ) {
        // Едва заметное тёмно-синее свечение снизу на главном экране.
        AnimatedVisibility(
            visible = messages.isEmpty(),
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(320.dp)
                    .background(Brush.verticalGradient(listOf(Color.Transparent, GlowNavy))),
            )
        }

        Column(Modifier.fillMaxSize()) {
            ChatTopBar(
                modelLabel = ui.modelLabel,
                selectedModelId = ui.modelId,
                models = ui.models,
                modelsLoading = ui.modelsLoading,
                isTemporary = ui.isTemporary,
                userName = ui.userName,
                onMenuClick = onMenuClick,
                onModelSelect = onModelSelect,
                onRefreshModels = onRefreshModels,
                onConfigureModels = onConfigureModels,
                onToggleTemporary = onToggleTemporary,
                onProfileClick = onProfileClick,
            )

            if (ui.isTemporary) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TemporaryChatIcon(
                        active = true,
                        contentDescription = null,
                        iconSize = 16.dp,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Временный чат — история не сохраняется",
                        style = MaterialTheme.typography.labelMedium,
                        color = AccentBlue,
                    )
                }
            }

            ui.notebook?.let { notebook -> NotebookChip(notebook) }

            if (ui.apiKeyMissing && messages.isEmpty()) {
                ApiKeyBanner(
                    arena = ui.activeProvider == ProviderType.ARENA,
                    onStartLogin = onStartArenaLogin,
                    onOpenSite = onOpenArenaSite,
                    onConfigure = onConfigureModels,
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                // Полная квалификация: внутри Box нельзя вызвать ColumnScope-расширение.
                androidx.compose.animation.AnimatedVisibility(
                    visible = messages.isEmpty(),
                    enter = fadeIn(),
                    exit = fadeOut(),
                ) {
                    GreetingState(userName = ui.userName, modifier = Modifier.fillMaxSize())
                }

                androidx.compose.animation.AnimatedVisibility(
                    visible = messages.isNotEmpty(),
                    enter = fadeIn(),
                    exit = fadeOut(),
                ) {
                    val lastAssistantId = messages.lastOrNull { it.role == MessageRole.ASSISTANT }?.id
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(Unit) {
                                // Тап по области сообщений скрывает клавиатуру,
                                // не мешая выделению текста (событие не потребляется).
                                awaitEachGesture {
                                    awaitFirstDown(requireUnconsumed = false)
                                    val up = waitForUpOrCancellation()
                                    if (up != null && !up.isConsumed) hideKeyboard()
                                }
                            },
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp),
                    ) {
                        items(messages, key = { it.id }) { message ->
                            MessageItem(
                                message = message,
                                isLastAssistant = message.id == lastAssistantId,
                                taskMode = ui.mode == ChatMode.TASK,
                                onCopy = onCopy,
                                onRegenerate = onRegenerate,
                                onDelete = onDeleteMessage,
                                onSpeak = onSpeak,
                                onSaveToLibrary = onSaveToLibrary,
                                onToggleTaskStep = onToggleTaskStep,
                                onOpenImage = onOpenImage,
                            )
                        }
                    }
                }

                if (!atBottom && messages.isNotEmpty()) {
                    SmallFloatingActionButton(
                        onClick = { scope.launch { listState.scrollToBottom(animate = true) } },
                        containerColor = SurfaceDark,
                        contentColor = TextPrimary,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(16.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.KeyboardArrowDown,
                            contentDescription = "К последнему сообщению",
                        )
                    }
                }

                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(16.dp),
                )
            }

            ChatInputBar(
                text = ui.input,
                mode = ui.mode,
                attachments = ui.attachments,
                isStreaming = ui.isStreaming,
                voiceListening = voiceListening,
                sendWithEnter = ui.sendWithEnter,
                onTextChange = onInputChange,
                onSend = sendAndHideKeyboard,
                onStop = onStop,
                onModeChange = onModeChange,
                onMicClick = onMicClick,
                onLiveClick = onLiveClick,
                onAttachPhoto = onAttachPhoto,
                onAttachFile = onAttachFile,
                onRemoveAttachment = onRemoveAttachment,
            )
        }
    }

    if (ui.needsApiKey) {
        val arena = ui.activeProvider == ProviderType.ARENA
        AlertDialog(
            onDismissRequest = onDismissNeedsApiKey,
            containerColor = SurfaceDark,
            shape = RoundedCornerShape(28.dp),
            title = {
                Text(
                    text = if (arena) "Подключите Arena AI" else "Нужен API-ключ",
                    color = TextPrimary,
                )
            },
            text = {
                Column {
                    Text(
                        text = if (arena) {
                            "Прямой чат через API заработает после подтверждения в браузере: " +
                                "ключ создаётся и подставляется автоматически. Без API-доступа " +
                                "можно общаться на сайте Arena AI — он работает без ключа."
                        } else {
                            "Укажите API-ключ провайдера в настройках подключения."
                        },
                        color = TextSecondary,
                    )
                    if (arena) {
                        TextButton(
                            onClick = {
                                onDismissNeedsApiKey()
                                onConfigureModels()
                            },
                            contentPadding = PaddingValues(horizontal = 4.dp),
                        ) {
                            Text("Ввести ключ вручную", color = AccentBlue)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDismissNeedsApiKey()
                        if (arena) onStartArenaLogin() else onConfigureModels()
                    },
                ) {
                    Text(if (arena) "Войти через браузер" else "Ввести ключ", color = AccentBlue)
                }
            },
            dismissButton = {
                if (arena) {
                    TextButton(
                        onClick = {
                            onDismissNeedsApiKey()
                            onOpenArenaSite()
                        },
                    ) {
                        Text("Открыть сайт", color = TextSecondary)
                    }
                } else {
                    TextButton(onClick = onDismissNeedsApiKey) {
                        Text("Отмена", color = TextSecondary)
                    }
                }
            },
        )
    }
}

/** Плашка на главном экране: ключа нет — предлагаем подключение через браузер или сайт. */
@Composable
private fun ApiKeyBanner(
    arena: Boolean,
    onStartLogin: () -> Unit,
    onOpenSite: () -> Unit,
    onConfigure: () -> Unit,
) {
    Surface(
        color = SurfaceDark,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(
                text = if (arena) "Arena AI: подключите аккаунт" else "Не задан API-ключ провайдера",
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (arena) {
                    "Подтвердите вход в браузере — API-ключ создастся и подставится сам. " +
                        "Без API-доступа общайтесь на сайте Arena AI: чат, сравнение моделей, " +
                        "генерация изображений."
                } else {
                    "Укажите ключ в настройках подключения."
                },
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
            )
            Spacer(Modifier.height(10.dp))
            if (arena) {
                Button(
                    onClick = onStartLogin,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AccentBlue,
                        contentColor = Color(0xFF062E6F),
                    ),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Text("Войти через браузер")
                }
                Row {
                    TextButton(onClick = onOpenSite) {
                        Text("Открыть сайт Arena AI", color = AccentBlue)
                    }
                    TextButton(onClick = onConfigure) {
                        Text("Ввести ключ", color = AccentBlue)
                    }
                }
            } else {
                TextButton(onClick = onConfigure) {
                    Text("Ввести ключ", color = AccentBlue)
                }
            }
        }
    }
}

/** Пустое состояние: логотип ИИ и приветствие в три строки. */
@Composable
private fun GreetingState(userName: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.padding(horizontal = 24.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        SparkleLogo(Modifier.size(44.dp))
        Spacer(Modifier.height(20.dp))
        val style = MaterialTheme.typography.displaySmall.copy(
            brush = Brush.linearGradient(listOf(AccentBlue, AccentViolet)),
        )
        Text(text = "Привет, $userName!", style = style, textAlign = TextAlign.Center)
        Text(text = "Что вас", style = style, textAlign = TextAlign.Center)
        Text(text = "интересует?", style = style, textAlign = TextAlign.Center)
    }
}

@Composable
private fun NotebookChip(notebook: Notebook) {
    Row(
        modifier = Modifier
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .background(SurfaceDark, RoundedCornerShape(50))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Outlined.Folder,
            contentDescription = null,
            tint = AccentBlue,
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = "${notebook.emoji} ${notebook.name}",
            style = MaterialTheme.typography.labelMedium,
            color = TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Прокрутка к самому низу списка с учётом нижнего отступа. */
private suspend fun LazyListState.scrollToBottom(animate: Boolean) {
    val info = layoutInfo
    val target = (info.totalItemsCount - 1).coerceAtLeast(0)
    if (info.visibleItemsInfo.lastOrNull()?.index != target) {
        if (animate) animateScrollToItem(target) else scrollToItem(target)
    }
    val last = layoutInfo.visibleItemsInfo.lastOrNull() ?: return
    val viewportEnd = layoutInfo.viewportEndOffset - layoutInfo.afterContentPadding
    val delta = (last.offset + last.size) - viewportEnd
    if (delta > 0) scrollBy(delta.toFloat())
}
