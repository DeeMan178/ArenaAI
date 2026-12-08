package ai.arena.app.presentation.settings

import ai.arena.app.presentation.launchSafely
import ai.arena.app.data.remote.toUserMessage
import ai.arena.app.domain.model.AppSettings
import ai.arena.app.domain.model.ModelInfo
import ai.arena.app.domain.model.ProviderConfig
import ai.arena.app.domain.model.ProviderType
import ai.arena.app.domain.model.prettifyModelName
import ai.arena.app.domain.repository.ChatRepository
import ai.arena.app.domain.repository.SettingsRepository
import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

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
)

/** Настройки: провайдер, API-ключ, модель, параметры генерации, интерфейс. */
class SettingsViewModel(
    private val settingsRepository: SettingsRepository,
    private val chatRepository: ChatRepository,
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

    /**
     * Изменение настроек.
     *
     * Правим **актуальное** состояние из хранилища, а не показанную копию: экран настроек
     * мог быть открыт давно, и его копия не знает о переключениях, сделанных в другом
     * месте (например, в меню сайта). Иначе такой экран при сохранении откатывал чужие
     * изменения — тумблеры «не срабатывали».
     */
    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        launchSafely(onError = ::showError) {
            val current = settingsRepository.current()
            val next = transform(current)
            if (next != current) {
                // Оптимистично показываем результат: экран не должен ждать записи на диск.
                _ui.update { it.copy(settings = next) }
                settingsRepository.update { next }
            }
        }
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
