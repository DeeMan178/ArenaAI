package ai.arena.app.presentation

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private const val LOG_TAG = "ArenaAI"

/**
 * Запускает фоновую операцию ViewModel так, чтобы исключение (ошибка БД, DataStore,
 * файловой системы) не уронило приложение: оно логируется и передаётся в [onError].
 * Сетевые ошибки обрабатываются отдельно через `Result`.
 */
fun ViewModel.launchSafely(
    onError: (Throwable) -> Unit = {},
    block: suspend CoroutineScope.() -> Unit,
): Job {
    val handler = CoroutineExceptionHandler { _, throwable ->
        Log.e(LOG_TAG, "Ошибка фоновой операции", throwable)
        onError(throwable)
    }
    return viewModelScope.launch(context = handler, block = block)
}
