package ai.arena.app.presentation.settings

import ai.arena.app.data.proxy.ProxyApplier
import ai.arena.app.domain.model.ProxyScheme
import ai.arena.app.domain.model.ProxyServer
import ai.arena.app.domain.model.ProxySettings
import ai.arena.app.domain.model.ProviderType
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
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Refresh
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
                    SettingsCard("Сайт Arena AI") {
                        Text(
                            text = "Главный экран приложения — это сайт Arena AI: чаты, выбор моделей, " +
                                "генерация картинок и видео, режим агента. Вход — по аккаунту Google " +
                                "или по почте, ключ не нужен.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                        Spacer(Modifier.height(8.dp))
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
                    }
                }

                item {
                    ProxyCard(viewModel = viewModel)
                }

                item {
                    SettingsCard("Подключение") {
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

                item {
                    SettingsCard("Параметры генерации") {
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
                    SettingsCard("Интерфейс") {
                        var userName by remember(settings.userName) { mutableStateOf(settings.userName) }
                        ArenaTextField(
                            value = userName,
                            onValueChange = { value ->
                                userName = value
                                viewModel.updateSettings { it.copy(userName = value) }
                            },
                            placeholder = "Имя (для приветствия)",
                        )
                        Spacer(Modifier.height(8.dp))
                        var badge by remember(settings.planBadge) { mutableStateOf(settings.planBadge) }
                        ArenaTextField(
                            value = badge,
                            onValueChange = { value ->
                                badge = value
                                viewModel.updateSettings { it.copy(planBadge = value) }
                            },
                            placeholder = "Бейдж тарифа (например, PRO)",
                        )
                        Spacer(Modifier.height(8.dp))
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
                        SwitchRow(
                            label = "После ответа перематывать к его началу",
                            checked = settings.autoScrollToAnswer,
                            onCheckedChange = { value ->
                                viewModel.updateSettings { it.copy(autoScrollToAnswer = value) }
                            },
                        )
                        SwitchRow(
                            label = "Быстрый выбор чатов по нажатию на название",
                            checked = settings.quickChatSwitcher,
                            onCheckedChange = { value ->
                                viewModel.updateSettings { it.copy(quickChatSwitcher = value) }
                            },
                        )
                    }
                }

                item {
                    SettingsCard("Данные и безопасность") {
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

@Composable
private fun SettingsCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        color = Graphite,
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                modifier = Modifier.padding(bottom = 12.dp),
            )
            content()
        }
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
private fun SwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = TextSecondary,
            modifier = Modifier.weight(1f),
        )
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

/** Прокси для сайта Arena AI: тумблер, выбор адреса, проверка и автоподбор. */
@Composable
private fun ProxyCard(viewModel: SettingsViewModel) {
    val context = LocalContext.current
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val proxy = ui.settings.proxy
    val checking = ui.proxyChecking
    val result = ui.proxyResult
    val progress = ui.proxyProgress

    SettingsCard("Прокси для Arena AI") {
        Text(
            text = "Если сайт Arena AI не открывается у вашего оператора, включите прокси — " +
                "встроенный браузер пойдёт через него. Действует только на приложение, " +
                "остальные программы телефона работают напрямую.",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
        )
        Spacer(Modifier.height(8.dp))

        SwitchRow(
            label = "Использовать прокси",
            checked = proxy.enabled,
            onCheckedChange = viewModel::setProxyEnabled,
        )
        if (proxy.enabled && !ProxyApplier.isSupported()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = "WebView на этом устройстве не поддерживает прокси. Обновите " +
                    "«Android System WebView» в Play Маркете.",
                style = MaterialTheme.typography.bodySmall,
                color = ErrorRed,
            )
        }

        if (proxy.enabled && proxy.selected() == null) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Адрес не выбран — выберите прокси из списка или введите свой.",
                style = MaterialTheme.typography.bodySmall,
                color = ErrorRed,
            )
        }

        if (proxy.enabled) {
            Spacer(Modifier.height(8.dp))
            Text("Адрес", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
            Spacer(Modifier.height(6.dp))
            // Стартовые адреса и подобранные автоматически — в одном списке без повторов.
            val saved = (ProxyServer.all + proxy.saved).distinctBy { it.host + ":" + it.port }
            saved.forEach { server ->
                ProxyRow(
                    server = server,
                    selected = proxy.serverId == server.id,
                    status = ui.proxyStatuses[server.id],
                    checkingRow = ui.checkingServerId == server.id,
                    onSelect = { viewModel.selectProxy(server.id) },
                    onCheck = { viewModel.checkProxy(server) },
                    // Удалить можно только подобранные адреса: стартовый список — подсказка.
                    onDelete = if (server.id.startsWith("auto-")) {
                        { viewModel.removeProxy(server.id) }
                    } else {
                        null
                    },
                )
            }

            Spacer(Modifier.height(8.dp))
            Text("Свой прокси", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ProxyScheme.entries.forEach { scheme ->
                    ChoiceChip(
                        label = scheme.title,
                        selected = if (proxy.serverId == ProxySettings.CUSTOM_ID) {
                            proxy.customScheme == scheme
                        } else {
                            false
                        },
                        onClick = {
                            viewModel.setCustomProxy(proxy.customHost, proxy.customPort, scheme)
                        },
                    )
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.weight(1f)) {
                    var host by remember(proxy.customHost) { mutableStateOf(proxy.customHost) }
                    ArenaTextField(
                        value = host,
                        onValueChange = { value ->
                            host = value
                            viewModel.setCustomProxy(value, proxy.customPort, proxy.customScheme)
                        },
                        placeholder = "host, например 1.2.3.4",
                    )
                }
                Box(Modifier.width(96.dp)) {
                    var port by remember(proxy.customPort) { mutableStateOf(proxy.customPort.toString()) }
                    ArenaTextField(
                        value = port,
                        onValueChange = { value ->
                            port = value.filter { it.isDigit() }.take(5)
                            viewModel.setCustomProxy(
                                proxy.customHost,
                                port.toIntOrNull() ?: 8080,
                                proxy.customScheme,
                            )
                        },
                        placeholder = "порт",
                    )
                }
            }
            Text(
                text = "Только открытые прокси: WebView не умеет прокси с логином и паролем.",
                style = MaterialTheme.typography.labelSmall,
                color = TextTertiary,
                modifier = Modifier.padding(top = 4.dp),
            )
        }

        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = viewModel::checkSelectedProxy,
                enabled = !checking,
                colors = ButtonDefaults.buttonColors(
                    containerColor = AccentBlue,
                    contentColor = Color(0xFF062E6F),
                ),
                shape = RoundedCornerShape(16.dp),
            ) {
                if (checking) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = Color(0xFF062E6F),
                    )
                } else {
                    Text("Проверить")
                }
            }
            Button(
                onClick = viewModel::checkAllProxies,
                enabled = !checking,
                colors = ButtonDefaults.buttonColors(
                    containerColor = SurfaceDark,
                    contentColor = AccentBlue,
                ),
                shape = RoundedCornerShape(16.dp),
            ) {
                Text("Проверить все")
            }
            Button(
                onClick = viewModel::discoverProxy,
                enabled = !checking,
                colors = ButtonDefaults.buttonColors(
                    containerColor = SurfaceDark,
                    contentColor = AccentBlue,
                ),
                shape = RoundedCornerShape(16.dp),
            ) {
                Text("Подобрать")
            }
        }
        progress?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                modifier = Modifier.padding(top = 6.dp),
            )
        }

        Spacer(Modifier.height(14.dp))
        Text(
            text = "Свежие прокси из интернета",
            style = MaterialTheme.typography.labelLarge,
            color = TextSecondary,
        )
        Text(
            text = "Откройте, например, free-proxy-list.net, скопируйте адреса (по одному в строке) " +
                "и вставьте сюда. Приложение проверит каждый: живые адреса сохранены, лучший включён.",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
            modifier = Modifier.padding(top = 2.dp),
        )
        Spacer(Modifier.height(6.dp))
        ArenaTextField(
            value = ui.proxyListText,
            onValueChange = viewModel::setProxyListText,
            placeholder = "1.2.3.4:8080\n5.6.7.8:3128\n…",
            singleLine = false,
            minLines = 3,
            maxLines = 8,
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(top = 8.dp),
        ) {
            Button(
                onClick = viewModel::checkProxyList,
                enabled = !checking,
                colors = ButtonDefaults.buttonColors(
                    containerColor = AccentBlue,
                    contentColor = Color(0xFF062E6F),
                ),
                shape = RoundedCornerShape(16.dp),
            ) {
                Text("Проверить список")
            }
            TextButton(onClick = { openInBrowser(context, ProxyServer.LIST_PAGE_URL) }) {
                Text("Где взять адреса", color = AccentBlue)
            }
            TextButton(
                onClick = {
                    val clip = context.getSystemService(android.content.ClipboardManager::class.java)
                    val text = clip?.primaryClip?.takeIf { it.itemCount > 0 }
                        ?.getItemAt(0)?.coerceToText(context)?.toString()
                    if (!text.isNullOrBlank()) viewModel.setProxyListText(text)
                },
            ) {
                Text("Вставить из буфера", color = AccentBlue)
            }
        }
        result?.let { check ->
            Spacer(Modifier.height(8.dp))
            Surface(
                color = if (check.ok) Color(0xFF12301F) else Color(0xFF3A1414),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Icon(
                        imageVector = if (check.ok) Icons.Outlined.CheckCircle else Icons.Outlined.ErrorOutline,
                        contentDescription = null,
                        tint = if (check.ok) SuccessGreen else ErrorRed,
                        modifier = Modifier
                            .padding(top = 1.dp)
                            .size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(
                            text = check.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = if (check.ok) SuccessGreen else ErrorRed,
                        )
                        Text(
                            text = check.detail,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                    }
                }
            }
        }
        Text(
            text = ProxyServer.SMART_DNS_NOTE,
            style = MaterialTheme.typography.labelSmall,
            color = TextTertiary,
            modifier = Modifier.padding(top = 8.dp),
        )
        Text(
            text = "Публичные прокси бесплатны, но недолговечны и небезопасны: не входите " +
                "через них в банки. Если ничего не подошло — прогоните список ещё раз " +
                "или возьмите свой прокси у провайдера.",
            style = MaterialTheme.typography.labelSmall,
            color = TextTertiary,
            modifier = Modifier.padding(top = 6.dp),
        )
        if (proxy.saved.isNotEmpty()) {
            TextButton(onClick = viewModel::clearSavedProxies) {
                Text("Удалить сохранённые адреса", color = TextSecondary)
            }
        }
    }
}

@Composable
private fun ProxyRow(
    server: ProxyServer,
    selected: Boolean,
    status: Boolean?,
    checkingRow: Boolean,
    onSelect: () -> Unit,
    onCheck: () -> Unit,
    onDelete: (() -> Unit)?,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onSelect)
            .padding(vertical = 6.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(
            selected = selected,
            onClick = onSelect,
            colors = RadioButtonDefaults.colors(
                selectedColor = AccentBlue,
                unselectedColor = TextTertiary,
            ),
        )
        Column(Modifier.weight(1f)) {
            Text(
                text = server.title,
                style = MaterialTheme.typography.bodyMedium,
                color = TextPrimary,
            )
            Text(
                text = "${server.scheme.title} · ${server.host}:${server.port}",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
            )
            if (server.note.isNotBlank()) {
                Text(
                    text = server.note,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextTertiary,
                    maxLines = 2,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                )
            }
        }
        if (checkingRow) {
            CircularProgressIndicator(
                modifier = Modifier
                    .padding(horizontal = 8.dp)
                    .size(16.dp),
                strokeWidth = 2.dp,
                color = AccentBlue,
            )
        } else {
            // Зелёная точка — Arena AI отвечает через этот прокси, красная — нет.
            if (status != null) {
                Box(
                    modifier = Modifier
                        .padding(horizontal = 6.dp)
                        .size(9.dp)
                        .background(
                            if (status) SuccessGreen else ErrorRed,
                            RoundedCornerShape(50),
                        ),
                )
            }
            IconButton(onClick = onCheck) {
                Icon(
                    imageVector = Icons.Outlined.Refresh,
                    contentDescription = "Проверить этот прокси",
                    tint = TextTertiary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        if (onDelete != null) {
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Outlined.Delete,
                    contentDescription = "Удалить прокси",
                    tint = TextTertiary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}
