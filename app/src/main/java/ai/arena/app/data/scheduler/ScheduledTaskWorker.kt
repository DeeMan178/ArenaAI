package ai.arena.app.data.scheduler

import ai.arena.app.ArenaApp
import ai.arena.app.data.remote.toUserMessage
import ai.arena.app.di.AppContainer
import ai.arena.app.domain.model.ChatMode
import ai.arena.app.domain.model.Message
import ai.arena.app.domain.model.MessageRole
import ai.arena.app.domain.model.ScheduleType
import ai.arena.app.domain.model.ScheduledTask
import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import java.util.UUID
import java.util.concurrent.TimeUnit

/**
 * Фоновый запуск отложенного запроса: отправляет промпт в активную модель,
 * сохраняет ответ в отдельный чат и планирует следующий запуск для регулярных задач.
 */
class ScheduledTaskWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val taskId = inputData.getString(KEY_TASK_ID) ?: return Result.failure()
        val container = (applicationContext as? ArenaApp)?.container ?: return Result.failure()
        return try {
            execute(container, taskId)
        } catch (error: Exception) {
            // Непредвиденный сбой (БД, DataStore, файлы) — повтор с экспоненциальной задержкой.
            Log.e("ArenaAI", "Сбой запланированной задачи $taskId", error)
            Result.retry()
        }
    }

    private suspend fun execute(container: AppContainer, taskId: String): Result {
        val task = container.scheduledRepository.getTask(taskId) ?: return Result.success()
        if (!task.enabled) return Result.success()

        val now = System.currentTimeMillis()
        val settings = container.settingsRepository.current()
        val notebook = task.notebookId?.let { container.notebookRepository.getNotebook(it) }
        val userMessage = Message(
            id = UUID.randomUUID().toString(),
            chatId = "",
            role = MessageRole.USER,
            content = task.prompt,
            createdAt = now,
        )
        val request = container.buildCompletionRequest(listOf(userMessage), settings, notebook, ChatMode.CHAT)

        val answer = container.chatRepository.completeOnce(request).getOrElse { error ->
            val next = nextRunAt(task, now)
            container.scheduledRepository.markRun(task.id, now, next, null)
            if (next != null) {
                container.taskScheduler.schedule(task.id, next)
            } else {
                container.scheduledRepository.setEnabled(task.id, false)
            }
            Notifier.show(
                applicationContext,
                "Задача не выполнена: ${task.title}",
                error.toUserMessage(),
            )
            return Result.success()
        }

        val chat = container.chatRepository.createChat(
            title = "⏰ ${task.title}",
            notebookId = task.notebookId,
            modelId = settings.activeConfig.model,
            mode = ChatMode.CHAT,
        )
        container.chatRepository.saveMessage(userMessage.copy(chatId = chat.id))
        container.chatRepository.saveMessage(
            Message(
                id = UUID.randomUUID().toString(),
                chatId = chat.id,
                role = MessageRole.ASSISTANT,
                content = answer,
                modelId = settings.activeConfig.model,
                createdAt = now + 1,
            ),
        )

        val next = nextRunAt(task, now)
        container.scheduledRepository.markRun(task.id, now, next, chat.id)
        if (next != null) container.taskScheduler.schedule(task.id, next)

        Notifier.show(applicationContext, "Задача выполнена: ${task.title}", answer)
        return Result.success()
    }

    private fun nextRunAt(task: ScheduledTask, now: Long): Long? = when (task.scheduleType) {
        ScheduleType.ONCE -> null
        ScheduleType.DAILY -> now + TimeUnit.DAYS.toMillis(1)
        ScheduleType.WEEKLY -> now + TimeUnit.DAYS.toMillis(7)
        ScheduleType.INTERVAL -> now + TimeUnit.HOURS.toMillis(task.intervalHours.coerceAtLeast(1).toLong())
    }

    companion object {
        const val KEY_TASK_ID = "task_id"
    }
}
