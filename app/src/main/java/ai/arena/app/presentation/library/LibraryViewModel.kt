package ai.arena.app.presentation.library

import ai.arena.app.presentation.launchSafely
import ai.arena.app.domain.model.LibraryItem
import ai.arena.app.domain.model.LibraryItemType
import ai.arena.app.domain.repository.LibraryRepository
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

/** Библиотека: сохранённые промпты, загруженные файлы и изображения. */
class LibraryViewModel(
    private val libraryRepository: LibraryRepository,
) : ViewModel() {

    val prompts: StateFlow<List<LibraryItem>> = libraryRepository.observeItems(LibraryItemType.PROMPT)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val files: StateFlow<List<LibraryItem>> = combine(
        libraryRepository.observeItems(LibraryItemType.IMAGE),
        libraryRepository.observeItems(LibraryItemType.FILE),
    ) { images, documents ->
        (images + documents).sortedByDescending { it.createdAt }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun addPrompt(title: String, content: String) {
        if (content.isBlank()) return
        launchSafely {
            libraryRepository.addItem(
                LibraryItem(
                    id = UUID.randomUUID().toString(),
                    type = LibraryItemType.PROMPT,
                    title = title.trim().ifBlank { content.take(40) },
                    content = content.trim(),
                    path = null,
                    mimeType = null,
                    createdAt = System.currentTimeMillis(),
                ),
            )
        }
    }

    fun delete(id: String) {
        launchSafely { libraryRepository.deleteItem(id) }
    }
}
