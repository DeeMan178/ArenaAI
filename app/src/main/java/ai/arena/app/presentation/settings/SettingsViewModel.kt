package ai.arena.app.presentation.settings

import ai.arena.app.data.proxy.ProxyCheckResult
import ai.arena.app.data.proxy.ProxyTester
import ai.arena.app.presentation.launchSafely
import ai.arena.app.data.remote.toUserMessage
import ai.arena.app.domain.model.AppSettings
import ai.arena.app.domain.model.ModelInfo
import ai.arena.app.domain.model.ProviderConfig
import ai.arena.app.domain.model.ProxyScheme
import ai.arena.app.domain.model.ProxyServer
import ai.arena.app.domain.model.ProxySettings
import ai.arena.app.domain.model.ProviderType
import ai.arena.app.domain.model.prettifyModelName
import ai.arena.app.domain.repository.ChatRepository
import ai.arena.app.domain.repository.SettingsRepository
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SettingsUiState(
    val settings: AppSettings = AppSettings(),
    val apiKey: String = "",
    val keyVisible: Boolean = false,
    val headersText: String = "",
    val testing: Boolean = false,
    val testResult: String? = null,
    val testError: String? = null,
    val models: List<ModelInfo> = emptyList(),
    val modelsLoading: Boolean = false,
    val modelsError: String? = null,
    val notice: String? = null,
    /** Идёт проверка прокси или подбор. */
    val proxyChecking: Boolean = false,
    /** Последняя проверка: зелёная или красная плашка в настройках. */
    val proxyResult: ProxyCheckResult? = null,
    /** Сколько адресов проверено при подборе: «проверено 24 из 96». */
    val proxyProgress: String? = null,
    /** Текст списка, вставленного пользователем (по одному адресу в строке). */
    val proxyListText: String = "",
    /** Сколько живых адресов нашлось в последнем списке. */
    val proxyListAlive: Int = 0,
    /** Результат проверки каждого адреса: id профиля → работает ли Arena AI. */
    val proxyStatuses: Map<String, Boolean> = emptyMap(),
    /** Какой адрес проверяется прямо сейчас (для спиннера в его строке). */
    val checkingServerId: String? = null,
)

/** Настройки: провайдер, API-ключ, модель, параметры генерации, интерфейс. */
class SettingsViewModel(
    private val settingsRepository: SettingsRepository,
    private val chatRepository: ChatRepository,
    private val proxyTester: ProxyTester = ProxyTester(),
) : ViewModel() {

    private val _ui = MutableStateFlow(SettingsUiState())
    val ui: StateFlow<SettingsUiState> = _ui.asStateFlow()

    init {
        launchSafely(onError = ::showError) {
            settingsRepository.settings.collect { settings ->
                val config = settings.activeConfig
                val key = settingsRepository.apiKey(settings.activeProvider)
                _ui.update {
                    it.copy(
                        settings = settings,
                        apiKey = key,
                        headersText = formatHeaders(config.headers),
                        models = config.knownModels.map { id -> ModelInfo(id, prettifyModelName(id)) },
                        testResult = null,
                        testError = null,
                        modelsError = null,
                    )
                }
            }
        }
    }

    fun selectProvider(type: ProviderType) {
        launchSafely(onError = ::showError) { settingsRepository.update { it.copy(activeProvider = type) } }
    }

    fun updateConfig(transform: (ProviderConfig) -> ProviderConfig) {
        launchSafely(onError = ::showError) {
            settingsRepository.update { settings ->
                val config = settings.activeConfig
                settings.copy(
                    providers = settings.providers + (settings.activeProvider to transform(config)),
                )
            }
        }
    }

    fun setApiKey(key: String) {
        _ui.update { it.copy(apiKey = key) }
        launchSafely(onError = ::showError) {
            settingsRepository.setApiKey(_ui.value.settings.activeProvider, key.trim())
        }
    }

    /** Перечитывает ключ из защищённого хранилища (после подключения через браузер). */
    fun refreshKey() {
        launchSafely(onError = ::showError) {
            val key = settingsRepository.apiKey(_ui.value.settings.activeProvider)
            _ui.update { it.copy(apiKey = key) }
        }
    }

    /** Дополнительные заголовки для «своего endpoint» в формате "Имя: значение" по одному на строку. */
    fun setCustomHeaders(text: String) {
        _ui.update { it.copy(headersText = text) }
        updateConfig { config -> config.copy(headers = parseHeaders(text)) }
    }

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        launchSafely(onError = ::showError) { settingsRepository.update(transform) }
    }

    fun toggleKeyVisibility() = _ui.update { it.copy(keyVisible = !it.keyVisible) }

    fun loadModels() {
        launchSafely(onError = ::showError) {
            _ui.update { it.copy(modelsLoading = true, modelsError = null) }
            chatRepository.listModels()
                .onSuccess { list ->
                    updateConfig { config ->
                        config.copy(knownModels = (listOf(config.model) + list.map { it.id }).distinct())
                    }
                    _ui.update { it.copy(modelsLoading = false, notice = "Загружено моделей: ${list.size}") }
                }
                .onFailure { error ->
                    _ui.update { it.copy(modelsLoading = false, modelsError = error.toUserMessage()) }
                }
        }
    }

    fun testConnection() {
        launchSafely(onError = ::showError) {
            _ui.update { it.copy(testing = true, testResult = null, testError = null) }
            chatRepository.testConnection()
                .onSuccess { answer ->
                    _ui.update { it.copy(testing = false, testResult = answer.take(80)) }
                }
                .onFailure { error ->
                    _ui.update { it.copy(testing = false, testError = error.toUserMessage()) }
                }
        }
    }

    fun clearHistory() {
        launchSafely(onError = ::showError) {
            chatRepository.deleteAllChats()
            _ui.update { it.copy(notice = "История чатов очищена") }
        }
    }

    // ---------- Прокси ----------

    /** Включить или выключить прокси для сайта Arena AI. */
    fun setProxyEnabled(enabled: Boolean) {
        launchSafely(onError = ::showError) {
            settingsRepository.update { current ->
                // Если адрес ещё не выбран, включаем первый профиль из списка.
                val proxy = current.proxy
                // Включаем первый профиль, если адрес ещё не выбран: понятно, что пойдёт по прокси.
                val saved = if (proxy.serverId.isBlank() && proxy.saved.isEmpty()) ProxyServer.all else proxy.saved
                val serverId = proxy.serverId.ifBlank { saved.firstOrNull()?.id.orEmpty() }
                current.copy(
                    proxy = proxy.copy(enabled = enabled, serverId = serverId, saved = saved),
                )
            }
            _ui.update { it.copy(proxyResult = null) }
        }
    }

    /** Выбрать профиль прокси: адрес из списка или свой. */
    fun selectProxy(serverId: String) {
        _ui.update { it.copy(proxyResult = null) }
        updateProxy { it.copy(serverId = serverId) }
    }

    fun setCustomProxy(host: String, port: Int, scheme: ProxyScheme) {
        _ui.update { it.copy(proxyResult = null) }
        updateProxy {
            it.copy(
                customHost = host.trim(),
                customPort = port,
                customScheme = scheme,
                serverId = ProxySettings.CUSTOM_ID,
            )
        }
    }

    /** Сохранить профиль, подобранный автоматически, и перейти на него. */
    fun saveProxy(server: ProxyServer) {
        updateProxy { proxy ->
            val exists = proxy.saved.any { it.id == server.id }
            proxy.copy(
                saved = (proxy.saved.filterNot { it.id == server.id } + server).takeLast(20),
                serverId = server.id,
                enabled = true,
            )
        }
    }

    fun removeProxy(serverId: String) {
        updateProxy { proxy ->
            proxy.copy(
                saved = proxy.saved.filterNot { it.id == serverId },
                serverId = if (proxy.serverId == serverId) "" else proxy.serverId,
            )
        }
    }

    /** Проверка одного адреса: зелёная отметка у него появится по результату. */
    fun checkProxy(server: ProxyServer) {
        launchSafely(onError = ::showError) {
            _ui.update { it.copy(checkingServerId = server.id) }
            val result = proxyTester.check(server)
            _ui.update {
                it.copy(
                    checkingServerId = null,
                    proxyStatuses = it.proxyStatuses + (server.id to result.ok),
                    proxyResult = result,
                )
            }
        }
    }

    /** Проверить все сохранённые адреса подряд: видно, какие ещё живые. */
    fun checkAllProxies() {
        launchSafely(onError = ::showError) {
            val settings = _ui.value.settings
            val servers = (ProxyServer.all + settings.proxy.saved).distinctBy { it.host + ":" + it.port }
            if (servers.isEmpty()) return@launchSafely
            _ui.update { it.copy(proxyChecking = true, proxyStatuses = emptyMap()) }
            var alive = 0
            servers.forEachIndexed { index, server ->
                _ui.update {
                    it.copy(
                        checkingServerId = server.id,
                        proxyProgress = "проверено ${index} из ${servers.size}",
                    )
                }
                val result = proxyTester.check(server)
                if (result.ok) alive++
                _ui.update {
                    it.copy(proxyStatuses = it.proxyStatuses + (server.id to result.ok))
                }
            }
            _ui.update {
                it.copy(
                    proxyChecking = false,
                    checkingServerId = null,
                    proxyProgress = null,
                    proxyResult = ProxyCheckResult(
                        ok = alive > 0,
                        title = if (alive > 0) {
                            "Работают $alive из ${servers.size}"
                        } else {
                            "Ни один адрес не пропускает к Arena AI"
                        },
                        detail = if (alive > 0) {
                            "Живые отмечены зелёным — выберите любой из них."
                        } else {
                            "Возьмите свежие адреса из списка в интернете и проверьте их ниже."
                        },
                    ),
                )
            }
        }
    }

    /** Проверка выбранного прокси настоящим запросом к Arena AI. */
    fun checkSelectedProxy() {
        launchSafely(onError = ::showError) {
            val current = _ui.value.settings.proxy
            _ui.update { it.copy(proxyChecking = true, proxyResult = null, proxyProgress = null) }
            val result = if (current.enabled) {
                val server = current.selected()
                if (server == null) {
                    ProxyCheckResult(
                        ok = false,
                        title = "Прокси не выбран",
                        detail = "Выберите адрес из списка, введите свой или подберите рабочий.",
                    )
                } else {
                    proxyTester.check(server)
                }
            } else {
                // Прокси выключен: показываем, доступен ли сайт напрямую.
                proxyTester.checkDirect()
            }
            _ui.update { it.copy(proxyChecking = false, proxyResult = result) }
        }
    }

    /**
     * Подбор рабочего прокси из публичных списков. Проверяется именно доступ к Arena AI,
     * а найденные адреса сохраняются профилями и сразу включаются.
     */
    fun discoverProxy() {
        launchSafely(onError = ::showError) {
            _ui.update {
                it.copy(proxyChecking = true, proxyResult = null, proxyProgress = "читаю списки прокси…")
            }
            val outcome = runCatching {
                proxyTester.discover(
                    wanted = 3,
                    onCandidate = { checked, total ->
                        _ui.update { it.copy(proxyProgress = "проверено $checked из $total") }
                    },
                )
            }
            val found = outcome.getOrNull()
            if (found.isNullOrEmpty()) {
                // Сеть не дала списков или рабочие адреса не попались — показываем причину.
                val failure = outcome.exceptionOrNull()
                _ui.update {
                    it.copy(
                        proxyChecking = false,
                        proxyProgress = null,
                        proxyResult = ProxyCheckResult(
                            ok = false,
                            title = if (failure != null) "Не удалось подобрать прокси" else "Рабочих прокси не нашлось",
                            detail = failure?.message
                                ?: "Публичные адреса меняются каждый час — попробуйте ещё раз или введите свой прокси.",
                        ),
                    )
                }
                return@launchSafely
            }
            val best = found.first()
            updateProxy { proxy ->
                val merged = (proxy.saved + found).distinctBy { it.host + ":" + it.port }.takeLast(20)
                proxy.copy(saved = merged, serverId = best.id, enabled = true)
            }
            _ui.update {
                it.copy(
                    proxyChecking = false,
                    proxyProgress = null,
                    proxyResult = ProxyCheckResult(
                        ok = true,
                        title = "Найдено рабочих прокси: ${found.size}",
                        detail = "Выбран ${best.url} — ${best.note.ifBlank { "готов к работе" }}",
                    ),
                )
            }
        }
    }

    fun clearProxyResult() = _ui.update { it.copy(proxyResult = null, proxyProgress = null) }

    /** Текст списка открытых прокси, скопированного из интернета. */
    fun setProxyListText(text: String) = _ui.update { it.copy(proxyListText = text) }

    /**
     * Проверка своего списка: приложение проходит по вставленным адресам и проверяет,
     * у каких именно открывается Arena AI. Живые адреса сохраняются профилями.
     */
    fun checkProxyList() {
        launchSafely(onError = ::showError) {
            val text = _ui.value.proxyListText
            if (text.isBlank()) {
                _ui.update {
                    it.copy(
                        proxyResult = ProxyCheckResult(
                            ok = false,
                            title = "Список пуст",
                            detail = "Вставьте адреса по одному в строке: 1.2.3.4:8080",
                        ),
                    )
                }
                return@launchSafely
            }
            _ui.update { it.copy(proxyChecking = true, proxyResult = null, proxyProgress = "проверяю список…") }
            val scheme = _ui.value.settings.proxy.customScheme
            val found = runCatching {
                proxyTester.testList(
                    text = text,
                    scheme = scheme,
                    onCandidate = { checked, total ->
                        _ui.update { it.copy(proxyProgress = "проверено $checked из $total") }
                    },
                )
            }.getOrElse { error ->
                _ui.update {
                    it.copy(
                        proxyChecking = false,
                        proxyProgress = null,
                        proxyResult = ProxyCheckResult(
                            ok = false,
                            title = "Не удалось проверить список",
                            detail = error.message ?: "проверьте подключение к интернету",
                        ),
                    )
                }
                emptyList()
            }
            if (found.isEmpty()) {
                _ui.update {
                    it.copy(
                        proxyChecking = false,
                        proxyProgress = null,
                        proxyListAlive = 0,
                        proxyResult = ProxyCheckResult(
                            ok = false,
                            title = "Arena AI не открылся ни через один адрес",
                            detail = "Из списка ни один прокси не пропускает к сайту. Публичные списки " +
                                "быстро устаревают — возьмите свежие адреса или прогоните список ещё раз.",
                        ),
                    )
                }
                return@launchSafely
            }
            val best = found.first()
            updateProxy { proxy ->
                proxy.copy(
                    saved = (proxy.saved + found).distinctBy { it.host + ":" + it.port }.takeLast(30),
                    serverId = best.id,
                    enabled = true,
                )
            }
            _ui.update {
                it.copy(
                    proxyChecking = false,
                    proxyProgress = null,
                    proxyListAlive = found.size,
                    proxyResult = ProxyCheckResult(
                        ok = true,
                        title = "Рабочих прокси из списка: ${found.size}",
                        detail = "Выбран ${best.url} — ${best.note.ifBlank { "Arena AI отвечает" }}. " +
                            "Остальные живые адреса сохранены в списке.",
                    ),
                )
            }
        }
    }

    /** Удалить все сохранённые и подобранные профили: остаются только стартовые. */
    fun clearSavedProxies() {
        updateProxy { it.copy(saved = emptyList(), serverId = "", enabled = false) }
        _ui.update { it.copy(proxyResult = null, proxyListAlive = 0) }
    }

    private fun updateProxy(transform: (ProxySettings) -> ProxySettings) {
        launchSafely(onError = ::showError) {
            settingsRepository.update { it.copy(proxy = transform(it.proxy)) }
        }
    }

    fun consumeNotice() = _ui.update { it.copy(notice = null) }

    private fun showError(error: Throwable) = _ui.update {
        it.copy(testing = false, modelsLoading = false, testError = error.toUserMessage())
    }

    private fun formatHeaders(headers: Map<String, String>): String =
        headers.entries.joinToString("\n") { "${it.key}: ${it.value}" }

    private fun parseHeaders(text: String): Map<String, String> = text.lines()
        .mapNotNull { line ->
            val separator = line.indexOf(':')
            if (separator <= 0) {
                null
            } else {
                line.substring(0, separator).trim() to line.substring(separator + 1).trim()
            }
        }
        .filter { it.first.isNotEmpty() && it.second.isNotEmpty() }
        .toMap()
}
