package ai.arena.app.presentation.drawer

import ai.arena.app.presentation.launchSafely
import ai.arena.app.domain.model.Chat
import ai.arena.app.domain.repository.ChatRepository
import ai.arena.app.domain.repository.SettingsRepository
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar

enum class TimeFilter(val title: String) {
    ALL("Все"),
    TODAY("Сегодня"),
    WEEK("Последние 7 дней"),
    MONTH("Последние 30 дней"),
}

data class DrawerUiState(
    val searchQuery: String = "",
    val searchActive: Boolean = false,
    val timeFilter: TimeFilter = TimeFilter.ALL,
    val chats: List<Chat> = emptyList(),
    val userName: String = "",
    val planBadge: String = "",
)

/** Состояние бокового меню: поиск, фильтр по времени, список чатов. */
class DrawerViewModel(
    private val chatRepository: ChatRepository,
    settingsRepository: SettingsRepository,
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val searchActive = MutableStateFlow(false)
    private val timeFilter = MutableStateFlow(TimeFilter.ALL)

    val ui: StateFlow<DrawerUiState> = combine(
        chatRepository.observeChats(),
        searchQuery,
        searchActive,
        timeFilter,
        settingsRepository.settings,
    ) { chats, query, active, filter, settings ->
        val now = System.currentTimeMillis()
        val filtered = chats.filter { chat ->
            val matchesQuery = !active || query.isBlank() || chat.title.contains(query, ignoreCase = true)
            val matchesTime = when (filter) {
                TimeFilter.ALL -> true
                TimeFilter.TODAY -> chat.updatedAt >= startOfDay(now)
                TimeFilter.WEEK -> chat.updatedAt >= now - WEEK_MS
                TimeFilter.MONTH -> chat.updatedAt >= now - MONTH_MS
            }
            matchesQuery && matchesTime
        }
        DrawerUiState(
            searchQuery = query,
            searchActive = active,
            timeFilter = filter,
            chats = filtered,
            userName = settings.userName,
            planBadge = settings.planBadge,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DrawerUiState())

    fun setSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun setSearchActive(active: Boolean) {
        searchActive.value = active
        if (!active) searchQuery.value = ""
    }

    fun setTimeFilter(filter: TimeFilter) {
        timeFilter.value = filter
    }

    fun deleteChat(id: String) {
        launchSafely { chatRepository.deleteChat(id) }
    }

    fun renameChat(id: String, title: String) {
        if (title.isBlank()) return
        launchSafely { chatRepository.renameChat(id, title.trim()) }
    }

    fun togglePin(chat: Chat) {
        launchSafely { chatRepository.setPinned(chat.id, !chat.pinned) }
    }

    fun clearHistory() {
        launchSafely { chatRepository.deleteAllChats() }
    }

    private fun startOfDay(now: Long): Long = Calendar.getInstance().apply {
        timeInMillis = now
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    private companion object {
        const val WEEK_MS = 7L * 24 * 60 * 60 * 1000
        const val MONTH_MS = 30L * 24 * 60 * 60 * 1000
    }
}
