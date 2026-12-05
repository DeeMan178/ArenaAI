package ai.arena.app

import ai.arena.app.di.AppContainer
import android.app.Application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class ArenaApp : Application() {

    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        // Восстанавливаем расписание отложенных задач после запуска приложения.
        appScope.launch { runCatching { container.scheduledRepository.rescheduleAll() } }
    }
}
