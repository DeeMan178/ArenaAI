package ai.arena.app.presentation.settings

import ai.arena.app.domain.model.ProviderType
import ai.arena.app.domain.model.WorkMode
import ai.arena.app.presentation.components.ArenaTextField
import ai.arena.app.presentation.components.ChoiceChip
import ai.arena.app.presentation.components.ConfirmDialog
import ai.arena.app.presentation.components.ScreenTopBar
import ai.arena.app.presentation.navigation.Routes
import ai.arena.app.presentation.web.openUrl as openInBrowser
import ai.arena.app.presentation.theme.AccentBlue
import ai.arena.app.presentation.theme.ErrorRed
import ai.arena.app.presentation.theme.Graphite
import ai.arena.app.presentation.theme.PureBlack
import ai.arena.app.presentation.theme.SuccessGreen
import ai.arena.app.presentation.theme.SurfaceDark
import ai.arena.app.presentation.theme.TextPrimary
import ai.arena.app.presentation.theme.TextSecondary
import ai.arena.app.presentation.theme.TextTertiary
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController

@Composable
fun SettingsRoute(
    viewModel: SettingsViewModel,
    navController: NavHostController,
    onStartArenaLogin: () -> Unit,
) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val settings = ui.settings
    val config = settings.activeConfig
    val snackbarHostState = remember { SnackbarHostState() }
    var showClearConfirm by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    LaunchedEffect(ui.notice) {
        ui.notice?.let { notice ->
            snackbarHostState.showSnackbar(notice)
            viewModel.consumeNotice()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PureBlack),
    ) {
        Column(Modifier.fillMaxSize()) {
            ScreenTopBar(title = "Настройка", onBack = { navController.popBackStack() })

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                item {
                    SettingsCard(
                        title = "Режим работы",
                        subtitle = "Сайт Arena AI — основной режим, ключ не нужен. Прямой API — " +
                            "расширенный: свой чат через ключ провайдера.",
                    ) {
                        WorkModeSelector(
                            selected = settings.workMode,
                            onSelect = { mode ->
                                viewModel.updateSettings {
                                    // Прячем разделы API заодно с режимом: одно действие — один результат.
                                    it.copy(workMode = mode, showApiSections = mode == WorkMode.API)
                                }
                            },
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (settings.workMode == WorkMode.SITE) {
                                "Главный экран — сайт Arena AI: чаты, выбор моделей, картинки и видео, " +
                                    "режим агента. Вход по аккаунту Google или почте."
                            } else {
                                "Главный экран по-прежнему сайт, а разделы API включены: чаты через " +
                                    "ключ, библиотека, задачи по расписанию, живой разговор."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                    }
                }

                item {
                    SettingsCard(
                        title = "Интерфейс",
                        collapsible = true,
                        initiallyExpanded = false,
                    ) {
                        SwitchRow(
                            label = "Оформление в стиле Gemini",
                            checked = settings.siteGeminiSkin,
                            onCheckedChange = { value ->
                                viewModel.updateSettings { it.copy(siteGeminiSkin = value) }
                            },
                        )
                        SwitchRow(
                            label = "Переводить интерфейс сайта на русский",
                            checked = settings.siteTranslate,
                            onCheckedChange = { value ->
                                viewModel.updateSettings { it.copy(siteTranslate = value) }
                            },
                        )
                        SwitchRow(
                            label = "Режим браузера (для входа через Google)",
                            checked = settings.siteBrowserUserAgent,
                            onCheckedChange = { value ->
                                viewModel.updateSettings { it.copy(siteBrowserUserAgent = value) }
                            },
                        )
                        SwitchRow(
                            label = "Показывать разделы API в меню",
                            checked = settings.showApiSections,
                            onCheckedChange = { value ->
                                viewModel.updateSettings { it.copy(showApiSections = value) }
                            },
                        )
                        Text(
                            text = "Разделы API работают через ключ провайдера: библиотека, задачи по " +
                                "расписанию, живой разговор. В режиме сайта они скрыты.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextTertiary,
                        )
                    }
                }

                // Провайдер и параметры генерации не имеют смысла в режиме сайта:
                // их просто нет на экране, а не «спрятаны в свёрнутый блок».
                if (settings.workMode == WorkMode.API) item {
                    SettingsCard(
                        title = "Подключение",
                        subtitle = "Ключ и адрес сервиса для прямого доступа к моделям",
                        collapsible = true,
                        initiallyExpanded = true,
                    ) {
                        ProviderType.entries.forEach { type ->
                            ProviderRow(
                                type = type,
                                selected = type == settings.activeProvider,
                                onClick = { viewModel.selectProvider(type) },
                            )
                        }

                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = providerHint(settings.activeProvider),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextTertiary,
                        )
                        Spacer(Modifier.height(8.dp))

                        if (settings.activeProvider == ProviderType.ARENA && ui.apiKey.isBlank()) {
                            Surface(
                                color = SurfaceDark,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(Modifier.padding(12.dp)) {
                                    Text(
                                        text = "Подключение без ввода ключа",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = TextPrimary,
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = "Подтвердите вход в браузере — портал Arena AI выдаст " +
                                            "API-ключ, и приложение сохранит его само. Если API недоступен, " +
                                            "общайтесь на сайте Arena AI: он работает без ключа.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary,
                                    )
                                    Spacer(Modifier.height(10.dp))
                                    Button(
                                        onClick = onStartArenaLogin,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = AccentBlue,
                                            contentColor = Color(0xFF062E6F),
                                        ),
                                        shape = RoundedCornerShape(16.dp),
                                    ) {
                                        Text("Войти через браузер")
                                    }
                                    TextButton(
                                        onClick = {
                                            navController.navigate(Routes.SITE) { launchSingleTop = true }
                                        },
                                    ) {
                                        Text("Перейти на сайт Arena AI", color = AccentBlue)
                                    }
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                        }

                        var baseUrl by remember(config.baseUrl) { mutableStateOf(config.baseUrl) }
                        ArenaTextField(
                            value = baseUrl,
                            onValueChange = { value ->
                                baseUrl = value
                                viewModel.updateConfig { it.copy(baseUrl = value.trim()) }
                            },
                            placeholder = if (settings.activeProvider == ProviderType.CUSTOM) {
                                "URL endpoint"
                            } else {
                                "Base URL"
                            },
                        )
                        Spacer(Modifier.height(8.dp))

                        ArenaTextField(
                            value = ui.apiKey,
                            onValueChange = viewModel::setApiKey,
                            placeholder = "API-ключ",
                            visualTransformation = if (ui.keyVisible) {
                                VisualTransformation.None
                            } else {
                                PasswordVisualTransformation()
                            },
                            trailingIcon = {
                                IconButton(onClick = viewModel::toggleKeyVisibility) {
                                    Icon(
                                        imageVector = if (ui.keyVisible) {
                                            Icons.Outlined.VisibilityOff
                                        } else {
                                            Icons.Outlined.Visibility
                                        },
                                        contentDescription = if (ui.keyVisible) "Скрыть ключ" else "Показать ключ",
                                        tint = TextSecondary,
                                    )
                                }
                            },
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            settings.activeProvider.keyPageUrl?.let { url ->
                                TextButton(onClick = { openInBrowser(context, url) }) {
                                    Text("Получить ключ", color = AccentBlue)
                                }
                            }
                            TextButton(
                                onClick = {
                                    clipboard.getText()?.text?.trim()?.takeIf { it.isNotEmpty() }
                                        ?.let(viewModel::setApiKey)
                                },
                            ) {
                                Text("Вставить из буфера", color = AccentBlue)
                            }
                        }
                        Spacer(Modifier.height(8.dp))

                        var model by remember(config.model) { mutableStateOf(config.model) }
                        ArenaTextField(
                            value = model,
                            onValueChange = { value ->
                                model = value
                                viewModel.updateConfig { it.copy(model = value.trim()) }
                            },
                            placeholder = "ID модели",
                        )

                        if (settings.activeProvider == ProviderType.CUSTOM) {
                            Spacer(Modifier.height(8.dp))
                            ArenaTextField(
                                value = ui.headersText,
                                onValueChange = viewModel::setCustomHeaders,
                                placeholder = "Доп. заголовки: Имя: значение",
                                singleLine = false,
                                minLines = 2,
                                maxLines = 5,
                            )
                        }

                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = viewModel::loadModels,
                                enabled = !ui.modelsLoading,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = SurfaceDark,
                                    contentColor = TextPrimary,
                                ),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                if (ui.modelsLoading) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.height(16.dp),
                                        strokeWidth = 2.dp,
                                        color = AccentBlue,
                                    )
                                } else {
                                    Text("Загрузить модели")
                                }
                            }
                            Button(
                                onClick = viewModel::testConnection,
                                enabled = !ui.testing,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = AccentBlue,
                                    contentColor = Color(0xFF062E6F),
                                ),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                if (ui.testing) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.height(16.dp),
                                        strokeWidth = 2.dp,
                                        color = Color(0xFF062E6F),
                                    )
                                } else {
                                    Text("Проверить")
                                }
                            }
                        }

                        ui.modelsError?.let { error ->
                            Spacer(Modifier.height(8.dp))
                            Text(text = error, style = MaterialTheme.typography.bodySmall, color = ErrorRed)
                        }
                        ui.testError?.let { error ->
                            Spacer(Modifier.height(8.dp))
                            Text(text = error, style = MaterialTheme.typography.bodySmall, color = ErrorRed)
                        }
                        ui.testResult?.let { result ->
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "Подключение работает. Ответ модели: $result",
                                style = MaterialTheme.typography.bodySmall,
                                color = SuccessGreen,
                            )
                        }

                        if (ui.models.isNotEmpty()) {
                            Spacer(Modifier.height(12.dp))
                            Text(
                                text = "Доступные модели",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextSecondary,
                            )
                            Spacer(Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                ui.models.forEach { info ->
                                    ChoiceChip(
                                        label = info.id,
                                        selected = info.id == config.model,
                                        onClick = { viewModel.updateConfig { it.copy(model = info.id) } },
                                    )
                                }
                            }
                        }
                    }
                }

                if (settings.workMode == WorkMode.API) item {
                    SettingsCard(
                        title = "Параметры генерации",
                        collapsible = true,
                        initiallyExpanded = true,
                    ) {
                        var systemPrompt by remember(settings.systemPrompt) { mutableStateOf(settings.systemPrompt) }
                        ArenaTextField(
                            value = systemPrompt,
                            onValueChange = { value ->
                                systemPrompt = value
                                viewModel.updateSettings { it.copy(systemPrompt = value) }
                            },
                            placeholder = "Системный промпт (общий для всех чатов)",
                            singleLine = false,
                            minLines = 3,
                            maxLines = 8,
                        )
                        Spacer(Modifier.height(12.dp))

                        SliderRow(
                            label = "Температура",
                            value = settings.temperature,
                            range = 0f..2f,
                            steps = 19,
                            valueLabel = { String.format(java.util.Locale.US, "%.2f", it) },
                            onCommit = { value -> viewModel.updateSettings { it.copy(temperature = value) } },
                        )
                        SliderRow(
                            label = "Top P",
                            value = settings.topP,
                            range = 0f..1f,
                            steps = 19,
                            valueLabel = { String.format(java.util.Locale.US, "%.2f", it) },
                            onCommit = { value -> viewModel.updateSettings { it.copy(topP = value) } },
                        )
                        SliderRow(
                            label = "Макс. токенов",
                            value = settings.maxTokens.toFloat(),
                            range = 256f..32768f,
                            steps = 0,
                            valueLabel = { it.toInt().toString() },
                            onCommit = { value -> viewModel.updateSettings { it.copy(maxTokens = value.toInt()) } },
                        )
                        SliderRow(
                            label = "Сообщений в контексте",
                            value = settings.historyLimit.toFloat(),
                            range = 4f..100f,
                            steps = 0,
                            valueLabel = { it.toInt().toString() },
                            onCommit = { value -> viewModel.updateSettings { it.copy(historyLimit = value.toInt()) } },
                        )
                        SwitchRow(
                            label = "Потоковая передача ответа (SSE)",
                            checked = settings.streaming,
                            onCheckedChange = { value -> viewModel.updateSettings { it.copy(streaming = value) } },
                        )
                    }
                }

                item {
                    SettingsCard(
                        title = "Поведение",
                        subtitle = "Клавиатура, озвучивание и прокрутка",
                        collapsible = true,
                    ) {
                        SwitchRow(
                            label = "Отправка по Enter (аппаратная клавиатура)",
                            checked = settings.sendWithEnter,
                            onCheckedChange = { value -> viewModel.updateSettings { it.copy(sendWithEnter = value) } },
                        )
                        SwitchRow(
                            label = "Озвучивать ответы модели",
                            checked = settings.speakResponses,
                            onCheckedChange = { value -> viewModel.updateSettings { it.copy(speakResponses = value) } },
                        )
                        // Пояснение под тумблером: иначе непонятно, что именно меняется.
                        SwitchRow(
                            label = "В чате перематывать к началу ответа",
                            hint = "Выключено — экран остаётся там, где вы его оставили",
                            checked = settings.autoScrollToAnswer,
                            onCheckedChange = { value ->
                                viewModel.updateSettings { it.copy(autoScrollToAnswer = value) }
                            },
                        )
                        SwitchRow(
                            label = "В режиме «агент» держать экран у последнего сообщения",
                            hint = "Выключено — экран не дёргается, пока агент печатает",
                            checked = settings.followAgentOutput,
                            onCheckedChange = { value ->
                                viewModel.updateSettings { it.copy(followAgentOutput = value) }
                            },
                        )
                    }
                }

                item {
                    SettingsCard(
                        title = "Данные и безопасность",
                        collapsible = true,
                    ) {
                        Text(
                            text = "API-ключи хранятся в зашифрованном виде (AES-256/GCM, ключ в Android Keystore) и не попадают в резервные копии.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                        Spacer(Modifier.height(12.dp))
                        Button(
                            onClick = { showClearConfirm = true },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SurfaceDark,
                                contentColor = ErrorRed,
                            ),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Очистить историю чатов")
                        }
                    }
                }

                item { Spacer(Modifier.height(24.dp).navigationBarsPadding()) }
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

    if (showClearConfirm) {
        ConfirmDialog(
            title = "Очистить историю?",
            text = "Все чаты и сообщения будут удалены без возможности восстановления. Блокноты и библиотека сохранятся.",
            confirmLabel = "Очистить",
            onConfirm = {
                viewModel.clearHistory()
                showClearConfirm = false
            },
            onDismiss = { showClearConfirm = false },
        )
    }
}

private fun providerHint(type: ProviderType): String = when (type) {
    ProviderType.ARENA ->
        "Прямой чат через API: ключ выдаёт портал platform.arena.ai. coding-router-preview — " +
            "роутер Arena; для прямых моделей нужны средства на балансе."

    ProviderType.OPENAI -> "Любой сервис с форматом OpenAI Chat Completions: укажите Base URL с /v1."
    ProviderType.GEMINI -> "Ключ Google AI Studio. Base URL: https://generativelanguage.googleapis.com/v1beta"
    ProviderType.ANTHROPIC ->
        "Messages API. Для шлюза Arena укажите https://api.arena.ai и ключ Arena."

    ProviderType.CUSTOM -> "Полный URL endpoint. Принимаются ответы OpenAI-формата, SSE и поля content/text/response."
}

/**
 * Карточка настроек. С [collapsible] — аккордеон: заголовок и подзаголовок видны всегда,
 * содержимое раскрывается по нажатию и плавно появляется. По умолчанию свёрнуто:
 * экран настроек остаётся коротким, а нужный блок открывается одним касанием.
 */
@Composable
private fun SettingsCard(
    title: String,
    subtitle: String? = null,
    collapsible: Boolean = false,
    initiallyExpanded: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    var expanded by remember { mutableStateOf(initiallyExpanded || !collapsible) }
    val arrow by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(180),
        label = "arrow",
    )
    Surface(
        color = Graphite,
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (collapsible) {
                            Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { expanded = !expanded }
                        } else {
                            Modifier
                        },
                    )
                    .padding(vertical = if (collapsible) 2.dp else 0.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                    )
                    if (subtitle != null) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                }
                if (collapsible) {
                    Icon(
                        imageVector = Icons.Outlined.KeyboardArrowDown,
                        contentDescription = if (expanded) "Свернуть" else "Развернуть",
                        tint = TextSecondary,
                        modifier = Modifier
                            .size(22.dp)
                            .rotate(arrow),
                    )
                }
            }
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(animationSpec = tween(200)) + fadeIn(tween(160)),
                exit = shrinkVertically(animationSpec = tween(180)) + fadeOut(tween(120)),
            ) {
                Column(Modifier.padding(top = 12.dp)) { content() }
            }
        }
    }
}

/**
 * Переключатель режима работы: «Сайт Arena AI» (основной) и «Прямой API» (расширенный).
 * Оформлен как сегменты, а не как радио-список: выбор должен читаться за полсекунды.
 */
@Composable
private fun WorkModeSelector(selected: WorkMode, onSelect: (WorkMode) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(9999.dp))
            .background(SurfaceDark)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        ModeSegment(
            label = "Сайт Arena AI",
            hint = "без ключа",
            active = selected == WorkMode.SITE,
            onClick = { onSelect(WorkMode.SITE) },
        )
        ModeSegment(
            label = "Прямой API",
            hint = "с ключом",
            active = selected == WorkMode.API,
            onClick = { onSelect(WorkMode.API) },
        )
    }
}

@Composable
private fun RowScope.ModeSegment(
    label: String,
    hint: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .weight(1f)
            .clip(RoundedCornerShape(9999.dp))
            .background(if (active) AccentBlue else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            color = if (active) Color.White else TextPrimary,
        )
        Text(
            text = hint,
            style = MaterialTheme.typography.labelSmall,
            color = if (active) Color.White.copy(alpha = 0.8f) else TextSecondary,
        )
    }
}

@Composable
private fun ProviderRow(type: ProviderType, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) SurfaceDark else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(
            selected = selected,
            onClick = onClick,
            colors = RadioButtonDefaults.colors(
                selectedColor = AccentBlue,
                unselectedColor = TextSecondary,
            ),
        )
        Spacer(Modifier.width(6.dp))
        Column(Modifier.weight(1f)) {
            Text(text = type.title, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
            Text(text = type.subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }
    }
}

@Composable
private fun SliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int,
    valueLabel: (Float) -> String,
    onCommit: (Float) -> Unit,
) {
    var local by remember(value) { mutableFloatStateOf(value) }
    Column(Modifier.padding(vertical = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = TextSecondary,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = valueLabel(local),
                style = MaterialTheme.typography.labelLarge,
                color = TextPrimary,
            )
        }
        Slider(
            value = local,
            onValueChange = { local = it },
            valueRange = range,
            steps = steps,
            onValueChangeFinished = { onCommit(local) },
        )
    }
}

@Composable
private fun SwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    hint: String? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = TextSecondary,
            )
            if (hint != null) {
                Text(
                    text = hint,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextTertiary,
                )
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color(0xFF062E6F),
                checkedTrackColor = AccentBlue,
                uncheckedThumbColor = TextSecondary,
                uncheckedTrackColor = SurfaceDark,
                uncheckedBorderColor = TextTertiary,
            ),
        )
    }
}
