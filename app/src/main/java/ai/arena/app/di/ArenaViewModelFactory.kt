package ai.arena.app.di

import ai.arena.app.presentation.auth.ArenaLoginViewModel
import ai.arena.app.presentation.chat.ChatViewModel
import ai.arena.app.presentation.drawer.DrawerViewModel
import ai.arena.app.presentation.library.LibraryViewModel
import ai.arena.app.presentation.live.LiveViewModel
import ai.arena.app.presentation.media.MediaViewModel
import ai.arena.app.presentation.notebooks.NotebooksViewModel
import ai.arena.app.presentation.scheduled.ScheduledViewModel
import ai.arena.app.presentation.settings.SettingsViewModel
import ai.arena.app.presentation.site.SiteViewModel
import ai.arena.app.presentation.voice.Speaker
import ai.arena.app.presentation.voice.VoiceInputController
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider

/** Фабрика ViewModel: все экраны получают зависимости из AppContainer. */
class ArenaViewModelFactory(private val container: AppContainer) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = when {
        modelClass.isAssignableFrom(ArenaLoginViewModel::class.java) -> ArenaLoginViewModel(
            arenaAuth = container.arenaAuth,
            settingsRepository = container.settingsRepository,
        ) as T

        modelClass.isAssignableFrom(SiteViewModel::class.java) -> SiteViewModel(
            settingsRepository = container.settingsRepository,
            pinnedRepository = container.pinnedSiteChatsRepository,
        ) as T

        modelClass.isAssignableFrom(ChatViewModel::class.java) -> ChatViewModel(
            chatRepository = container.chatRepository,
            settingsRepository = container.settingsRepository,
            notebookRepository = container.notebookRepository,
            libraryRepository = container.libraryRepository,
            attachmentStore = container.attachmentStore,
            buildCompletionRequest = container.buildCompletionRequest,
            generateChatTitle = container.generateChatTitle,
            voiceInput = VoiceInputController(container.appContext),
            speaker = Speaker(container.appContext),
        ) as T

        modelClass.isAssignableFrom(DrawerViewModel::class.java) -> DrawerViewModel(
            chatRepository = container.chatRepository,
        ) as T

        modelClass.isAssignableFrom(NotebooksViewModel::class.java) -> NotebooksViewModel(
            notebookRepository = container.notebookRepository,
            chatRepository = container.chatRepository,
        ) as T

        modelClass.isAssignableFrom(LibraryViewModel::class.java) ->
            LibraryViewModel(container.libraryRepository) as T

        modelClass.isAssignableFrom(ScheduledViewModel::class.java) -> ScheduledViewModel(
            scheduledRepository = container.scheduledRepository,
            notebookRepository = container.notebookRepository,
        ) as T

        modelClass.isAssignableFrom(SettingsViewModel::class.java) -> SettingsViewModel(
            settingsRepository = container.settingsRepository,
            chatRepository = container.chatRepository,
        ) as T

        modelClass.isAssignableFrom(MediaViewModel::class.java) -> MediaViewModel(
            libraryRepository = container.libraryRepository,
            chatRepository = container.chatRepository,
        ) as T

        modelClass.isAssignableFrom(LiveViewModel::class.java) -> LiveViewModel(
            chatRepository = container.chatRepository,
            settingsRepository = container.settingsRepository,
            buildCompletionRequest = container.buildCompletionRequest,
            voiceInput = VoiceInputController(container.appContext),
            speaker = Speaker(container.appContext),
        ) as T

        else -> throw IllegalArgumentException("Неизвестный ViewModel: ${modelClass.name}")
    }
}
