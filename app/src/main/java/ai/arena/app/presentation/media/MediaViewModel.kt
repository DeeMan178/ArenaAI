package ai.arena.app.presentation.media

import ai.arena.app.presentation.launchSafely
import ai.arena.app.data.remote.toUserMessage
import ai.arena.app.domain.model.LibraryItem
import ai.arena.app.domain.model.LibraryItemType
import ai.arena.app.domain.repository.ChatRepository
import ai.arena.app.domain.repository.LibraryRepository
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

data class MediaUiState(
    val images: List<LibraryItem> = emptyList(),
    val prompt: String = "",
    val model: String = "dall-e-3",
    val generating: Boolean = false,
    val error: String? = null,
    val notice: String? = null,
)

/** Медиатека: все изображения из чатов и генерация новых через OpenAI-совместимый endpoint. */
class MediaViewModel(
    private val libraryRepository: LibraryRepository,
    private val chatRepository: ChatRepository,
) : ViewModel() {

    private val _ui = MutableStateFlow(MediaUiState())
    val ui: StateFlow<MediaUiState> = _ui.asStateFlow()

    init {
        launchSafely(onError = ::showError) {
            libraryRepository.observeItems(LibraryItemType.IMAGE).collect { images ->
                _ui.update { it.copy(images = images) }
            }
        }
    }

    fun setPrompt(text: String) = _ui.update { it.copy(prompt = text) }

    fun setModel(text: String) = _ui.update { it.copy(model = text) }

    fun consumeNotice() = _ui.update { it.copy(notice = null) }

    private fun showError(error: Throwable) =
        _ui.update { it.copy(generating = false, error = error.toUserMessage()) }

    fun generate() {
        val prompt = _ui.value.prompt.trim()
        if (prompt.isEmpty() || _ui.value.generating) return
        launchSafely(onError = ::showError) {
            _ui.update { it.copy(generating = true, error = null) }
            chatRepository.generateImage(prompt, _ui.value.model.trim())
                .onSuccess { path ->
                    libraryRepository.addItem(
                        LibraryItem(
                            id = UUID.randomUUID().toString(),
                            type = LibraryItemType.IMAGE,
                            title = prompt.take(48),
                            content = prompt,
                            path = path,
                            mimeType = "image/jpeg",
                            createdAt = System.currentTimeMillis(),
                        ),
                    )
                    _ui.update { it.copy(generating = false, prompt = "", notice = "Изображение создано") }
                }
                .onFailure { error ->
                    _ui.update { it.copy(generating = false, error = error.toUserMessage()) }
                }
        }
    }

    fun delete(id: String) {
        launchSafely(onError = ::showError) { libraryRepository.deleteItem(id) }
    }
}
