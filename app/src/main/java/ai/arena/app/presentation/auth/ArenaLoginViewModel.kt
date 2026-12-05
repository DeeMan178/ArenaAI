package ai.arena.app.presentation.auth

import ai.arena.app.data.remote.ArenaApproval
import ai.arena.app.data.remote.ArenaApprovalException
import ai.arena.app.data.remote.ArenaAuthClient
import ai.arena.app.data.remote.toUserMessage
import ai.arena.app.domain.model.ProviderType
import ai.arena.app.domain.repository.SettingsRepository
import ai.arena.app.presentation.launchSafely
import android.os.SystemClock
import androidx.lifecycle.ViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.io.IOException

data class ArenaLoginUiState(
    val starting: Boolean = false,
    val userCode: String? = null,
    val approvalUrl: String? = null,
    /** Страница подтверждения уже открывалась — при повороте экрана браузер не открываем снова. */
    val browserOpened: Boolean = false,
    val secondsLeft: Int = 0,
    val approved: Boolean = false,
    val error: String? = null,
) {
    /** Диалог подключения показывается, пока идёт процесс или есть результат. */
    val visible: Boolean get() = starting || userCode != null || approved || error != null
}

/**
 * Подключение Arena AI без ручного ввода ключа: пользователь подтверждает вход в браузере,
 * портал отдаёт API-ключ, приложение сохраняет его в защищённое хранилище.
 */
class ArenaLoginViewModel(
    private val arenaAuth: ArenaAuthClient,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    private val _ui = MutableStateFlow(ArenaLoginUiState())
    val ui: StateFlow<ArenaLoginUiState> = _ui.asStateFlow()

    private var job: Job? = null

    fun start() {
        if (job?.isActive == true) return
        _ui.value = ArenaLoginUiState(starting = true)
        job = launchSafely(onError = { error ->
            _ui.value = ArenaLoginUiState(error = error.toUserMessage())
        }) {
            val session = arenaAuth.start()
            _ui.value = ArenaLoginUiState(
                userCode = session.userCode,
                approvalUrl = session.approvalUrl,
                secondsLeft = session.expiresInSec,
            )
            val deadline = SystemClock.elapsedRealtime() + session.expiresInSec * 1000L
            while (SystemClock.elapsedRealtime() < deadline) {
                delay(session.intervalSec * 1000L)
                val result = try {
                    arenaAuth.poll(session.deviceCode)
                } catch (error: ArenaApprovalException) {
                    _ui.value = ArenaLoginUiState(
                        error = error.message ?: "Не удалось проверить подтверждение",
                    )
                    return@launchSafely
                } catch (error: IOException) {
                    // Связь прервалась — опрашиваем дальше до истечения срока.
                    null
                }
                when (result) {
                    is ArenaApproval.Approved -> {
                        settingsRepository.setApiKey(ProviderType.ARENA, result.key)
                        arenaAuth.acknowledge(session.deviceCode)
                        _ui.value = ArenaLoginUiState(approved = true)
                        return@launchSafely
                    }

                    ArenaApproval.Cancelled -> {
                        _ui.value = ArenaLoginUiState(
                            error = "Подтверждение отменено или истекло. Запустите подключение заново",
                        )
                        return@launchSafely
                    }

                    else -> Unit
                }
                val left = ((deadline - SystemClock.elapsedRealtime()) / 1000L).toInt().coerceAtLeast(0)
                _ui.update { it.copy(secondsLeft = left) }
            }
            _ui.value = ArenaLoginUiState(
                error = "Время ожидания истекло. Запустите подключение заново",
            )
        }
    }

    fun markBrowserOpened() = _ui.update { it.copy(browserOpened = true) }

    fun cancel() {
        job?.cancel()
        job = null
        _ui.value = ArenaLoginUiState()
    }

    fun dismiss() {
        _ui.value = ArenaLoginUiState()
    }
}
