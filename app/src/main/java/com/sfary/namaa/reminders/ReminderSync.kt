package com.sfary.namaa.reminders

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.sfary.namaa.NamaaApp
import com.sfary.namaa.core.TimeProvider
import com.sfary.namaa.data.settings.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.TimeUnit

/** Keeps AlarmManager in step with the database. */
class ReminderSync(
    private val planner: ReminderPlanner,
    private val scheduler: AlarmScheduler,
    private val settings: SettingsRepository,
    private val time: TimeProvider,
    private val scope: CoroutineScope,
) {
    private val mutex = Mutex()
    private var pending: Job? = null

    /** Last result, for diagnostics in Settings → Notifications. */
    @Volatile var lastScheduledCount: Int = -1
        private set

    suspend fun syncNow(): Int = mutex.withLock {
        val planned = planner.plan(time.now(), settings.current())
        scheduler.apply(planned).also { lastScheduledCount = it }
    }

    /** Debounced re-plan after edits (several quick writes cause one sync). */
    fun request() {
        pending?.cancel()
        pending = scope.launch {
            delay(800)
            runCatching { syncNow() }
        }
    }

    companion object {
        private const val ONE_TIME = "namaa-reminder-sync"
        private const val PERIODIC = "namaa-reminder-daily"

        fun enqueue(context: Context, replaceAll: Boolean = false) {
            runCatching {
                WorkManager.getInstance(context).enqueueUniqueWork(
                    ONE_TIME, if (replaceAll) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP,
                    OneTimeWorkRequestBuilder<ReminderSyncWorker>().build(),
                )
            }
        }

        /** Daily safety net: re-plans even if the app is not opened (horizon is 14 days). */
        fun schedulePeriodic(context: Context) {
            runCatching {
                WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                    PERIODIC, ExistingPeriodicWorkPolicy.KEEP, PeriodicWorkRequestBuilder<ReminderSyncWorker>(1, TimeUnit.DAYS).build(),
                )
            }
        }
    }
}

class ReminderSyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = try {
        (applicationContext as NamaaApp).container.reminderSync.syncNow()
        Result.success()
    } catch (e: Exception) {
        Result.retry()
    }
}
