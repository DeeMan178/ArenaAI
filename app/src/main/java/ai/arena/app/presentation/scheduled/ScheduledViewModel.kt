package ai.arena.app.presentation.scheduled

import ai.arena.app.presentation.launchSafely
import ai.arena.app.domain.model.Notebook
import ai.arena.app.domain.model.ScheduleType
import ai.arena.app.domain.model.ScheduledTask
import ai.arena.app.domain.repository.NotebookRepository
import ai.arena.app.domain.repository.ScheduledRepository
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

data class ScheduledUiState(
    val tasks: List<ScheduledTask> = emptyList(),
    val notebooks: List<Notebook> = emptyList(),
)

/** Отложенные и регулярные запросы к модели. */
class ScheduledViewModel(
    private val scheduledRepository: ScheduledRepository,
    notebookRepository: NotebookRepository,
) : ViewModel() {

    val ui: StateFlow<ScheduledUiState> = combine(
        scheduledRepository.observeTasks(),
        notebookRepository.observeNotebooks(),
    ) { tasks, notebooks ->
        ScheduledUiState(tasks, notebooks)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ScheduledUiState())

    fun createTask(
        title: String,
        prompt: String,
        type: ScheduleType,
        intervalHours: Int,
        delayMillis: Long,
        notebookId: String?,
    ) {
        if (title.isBlank() || prompt.isBlank()) return
        launchSafely {
            val now = System.currentTimeMillis()
            scheduledRepository.saveTask(
                ScheduledTask(
                    id = UUID.randomUUID().toString(),
                    title = title.trim(),
                    prompt = prompt.trim(),
                    scheduleType = type,
                    intervalHours = intervalHours.coerceAtLeast(1),
                    nextRunAt = now + delayMillis.coerceAtLeast(0L),
                    enabled = true,
                    notebookId = notebookId,
                    lastRunAt = null,
                    lastResultChatId = null,
                ),
            )
        }
    }

    fun setEnabled(id: String, enabled: Boolean) {
        launchSafely { scheduledRepository.setEnabled(id, enabled) }
    }

    fun delete(id: String) {
        launchSafely { scheduledRepository.deleteTask(id) }
    }
}
