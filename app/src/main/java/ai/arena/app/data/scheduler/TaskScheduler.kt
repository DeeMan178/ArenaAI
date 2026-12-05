package ai.arena.app.data.scheduler

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import java.util.concurrent.TimeUnit

/** Планировщик отложенных запросов поверх WorkManager. */
class TaskScheduler(private val context: Context) {

    fun schedule(taskId: String, runAt: Long) {
        val delay = (runAt - System.currentTimeMillis()).coerceAtLeast(0L)
        val request = OneTimeWorkRequestBuilder<ScheduledTaskWorker>()
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .setInputData(workDataOf(ScheduledTaskWorker.KEY_TASK_ID to taskId))
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(context)
            .enqueueUniqueWork("arena_task_$taskId", ExistingWorkPolicy.REPLACE, request)
    }

    fun cancel(taskId: String) {
        WorkManager.getInstance(context).cancelUniqueWork("arena_task_$taskId")
    }
}
