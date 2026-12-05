package ai.arena.app.data.repository

import ai.arena.app.data.local.dao.ScheduledDao
import ai.arena.app.data.local.toDomain
import ai.arena.app.data.local.toEntity
import ai.arena.app.data.scheduler.TaskScheduler
import ai.arena.app.domain.model.ScheduledTask
import ai.arena.app.domain.repository.ScheduledRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class ScheduledRepositoryImpl(
    private val scheduledDao: ScheduledDao,
    private val scheduler: TaskScheduler,
) : ScheduledRepository {

    override fun observeTasks(): Flow<List<ScheduledTask>> =
        scheduledDao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun getTask(id: String): ScheduledTask? = scheduledDao.getById(id)?.toDomain()

    override suspend fun saveTask(task: ScheduledTask) {
        scheduledDao.upsert(task.toEntity())
        if (task.enabled) scheduler.schedule(task.id, task.nextRunAt) else scheduler.cancel(task.id)
    }

    override suspend fun deleteTask(id: String) {
        scheduler.cancel(id)
        scheduledDao.deleteById(id)
    }

    override suspend fun setEnabled(id: String, enabled: Boolean) {
        val task = getTask(id) ?: return
        scheduledDao.setEnabled(id, enabled)
        if (enabled) scheduler.schedule(id, task.nextRunAt) else scheduler.cancel(id)
    }

    override suspend fun markRun(id: String, ranAt: Long, nextRunAt: Long?, resultChatId: String?) {
        scheduledDao.updateRun(id, ranAt, nextRunAt ?: ranAt, resultChatId)
    }

    /** Восстанавливает расписание после перезапуска устройства или приложения. */
    override suspend fun rescheduleAll() {
        scheduledDao.getEnabled().forEach { task -> scheduler.schedule(task.id, task.nextRunAt) }
    }
}
