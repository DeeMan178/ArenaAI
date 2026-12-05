package ai.arena.app.presentation.notebooks

import ai.arena.app.presentation.launchSafely
import ai.arena.app.domain.model.Chat
import ai.arena.app.domain.model.Notebook
import ai.arena.app.domain.repository.ChatRepository
import ai.arena.app.domain.repository.NotebookRepository
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

/** Блокноты (проекты/папки) со своим системным промптом. */
class NotebooksViewModel(
    private val notebookRepository: NotebookRepository,
    private val chatRepository: ChatRepository,
) : ViewModel() {

    val notebooks: StateFlow<List<Notebook>> = notebookRepository.observeNotebooks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun chatsIn(notebookId: String): Flow<List<Chat>> = chatRepository.observeChats()
        .map { chats -> chats.filter { it.notebookId == notebookId } }

    fun saveNotebook(
        name: String,
        emoji: String,
        description: String,
        systemPrompt: String,
        existing: Notebook? = null,
    ) {
        if (name.isBlank()) return
        launchSafely {
            val now = System.currentTimeMillis()
            notebookRepository.saveNotebook(
                Notebook(
                    id = existing?.id ?: UUID.randomUUID().toString(),
                    name = name.trim(),
                    emoji = emoji.ifBlank { "📓" },
                    description = description.trim(),
                    systemPrompt = systemPrompt.trim(),
                    createdAt = existing?.createdAt ?: now,
                    updatedAt = now,
                ),
            )
        }
    }

    fun deleteNotebook(id: String) {
        launchSafely { notebookRepository.deleteNotebook(id) }
    }
}
