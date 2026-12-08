package ai.arena.app.di

import ai.arena.app.BuildConfig
import ai.arena.app.data.local.ArenaDatabase
import ai.arena.app.data.prefs.SettingsRepositoryImpl
import ai.arena.app.data.remote.ArenaAuthClient
import ai.arena.app.data.remote.AttachmentStore
import ai.arena.app.data.remote.ModelsApi
import ai.arena.app.data.remote.provider.LlmProviderFactory
import ai.arena.app.data.repository.ChatRepositoryImpl
import ai.arena.app.data.repository.LibraryRepositoryImpl
import ai.arena.app.data.repository.NotebookRepositoryImpl
import ai.arena.app.data.repository.ScheduledRepositoryImpl
import ai.arena.app.data.site.PinnedSiteChatsRepositoryImpl
import ai.arena.app.data.scheduler.TaskScheduler
import ai.arena.app.data.security.SecureKeyStore
import ai.arena.app.domain.repository.ChatRepository
import ai.arena.app.domain.repository.LibraryRepository
import ai.arena.app.domain.repository.NotebookRepository
import ai.arena.app.domain.repository.PinnedSiteChatsRepository
import ai.arena.app.domain.repository.ScheduledRepository
import ai.arena.app.domain.repository.SettingsRepository
import ai.arena.app.domain.usecase.BuildCompletionRequestUseCase
import ai.arena.app.domain.usecase.GenerateChatTitleUseCase
import android.content.Context
import androidx.lifecycle.ViewModelProvider
import androidx.room.Room
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit

/**
 * Ручной DI-контейнер: собирает граф зависимостей один раз при старте приложения.
 * Слои: data (Room, DataStore, сеть) → domain (репозитории, use case) → presentation (ViewModel).
 */
class AppContainer(context: Context) {

    val appContext: Context = context.applicationContext

    val json: Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
        isLenient = true
        coerceInputValues = true
    }

    private val secureKeyStore = SecureKeyStore(appContext)

    private val database: ArenaDatabase = Room
        .databaseBuilder(appContext, ArenaDatabase::class.java, "arena.db")
        .fallbackToDestructiveMigration(dropAllTables = true)
        .build()

    val okHttp: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        // Для SSE чтение не ограничено по времени: ответ может идти минутами.
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .retryOnConnectionFailure(true)
        .addInterceptor(
            HttpLoggingInterceptor().apply {
                level = if (BuildConfig.DEBUG) {
                    HttpLoggingInterceptor.Level.BASIC
                } else {
                    HttpLoggingInterceptor.Level.NONE
                }
            },
        )
        .build()

    private val modelsApi: ModelsApi = Retrofit.Builder()
        // Базовый URL не используется: все запросы идут с абсолютным @Url.
        .baseUrl("https://api.arena.ai/v1/")
        .client(okHttp)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()
        .create(ModelsApi::class.java)

    val attachmentStore = AttachmentStore(appContext)

    /** Подключение Arena AI через подтверждение в браузере (без ручного ввода ключа). */
    val arenaAuth = ArenaAuthClient(okHttp, json)

    val settingsRepository: SettingsRepository =
        SettingsRepositoryImpl(appContext, secureKeyStore, json)

    private val providerFactory = LlmProviderFactory(okHttp, json, modelsApi)

    val chatRepository: ChatRepository = ChatRepositoryImpl(
        chatDao = database.chatDao(),
        messageDao = database.messageDao(),
        settingsRepository = settingsRepository,
        providerFactory = providerFactory,
        attachmentStore = attachmentStore,
        client = okHttp,
        json = json,
    )

    val notebookRepository: NotebookRepository =
        NotebookRepositoryImpl(database.notebookDao(), database.chatDao())

    val libraryRepository: LibraryRepository = LibraryRepositoryImpl(database.libraryDao())

    val taskScheduler = TaskScheduler(appContext)

    val scheduledRepository: ScheduledRepository =
        ScheduledRepositoryImpl(database.scheduledDao(), taskScheduler)

    /** Закреплённые чаты сайта: локальный список, сайт о нём не знает. */
    val pinnedSiteChatsRepository: PinnedSiteChatsRepository =
        PinnedSiteChatsRepositoryImpl(appContext, json)

    val buildCompletionRequest = BuildCompletionRequestUseCase(attachmentStore)

    val generateChatTitle = GenerateChatTitleUseCase()

    val viewModelFactory: ViewModelProvider.Factory = ArenaViewModelFactory(this)
}
