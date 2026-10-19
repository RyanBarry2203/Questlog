package com.ryanbarry.questlog.work

import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.concurrent.TimeUnit

/** What the most recent "Check now" run did, for the Stats screen. */
sealed interface ReminderCheckStatus {
    data object Running : ReminderCheckStatus
    data class Finished(val staleTitles: List<String>, val notified: Boolean) : ReminderCheckStatus
    data object Failed : ReminderCheckStatus
}

/**
 * Starts, stops and observes the reminder work. Unique work names mean pressing the switch or
 * the button repeatedly never creates duplicate workers.
 */
class ReminderScheduler(private val workManager: WorkManager) {

    /** True while the daily periodic check is scheduled. WorkManager itself is the source of truth. */
    val remindersEnabled: Flow<Boolean> = workManager.getWorkInfosForUniqueWorkFlow(PERIODIC_WORK_NAME)
        .map { infos -> infos.any { !it.state.isFinished } }

    val lastManualCheck: Flow<ReminderCheckStatus?> = workManager.getWorkInfosForUniqueWorkFlow(ONE_TIME_WORK_NAME)
        .map { infos -> infos.firstOrNull()?.toStatus() }

    fun enableDailyReminders() {
        val request = PeriodicWorkRequestBuilder<StaleGameReminderWorker>(1, TimeUnit.DAYS)
            // A once-a-day nudge isn't urgent, so don't spend a low battery on it.
            .setConstraints(Constraints.Builder().setRequiresBatteryNotLow(true).build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()
        // KEEP: if it's already scheduled, leave the existing schedule alone.
        workManager.enqueueUniquePeriodicWork(PERIODIC_WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    fun disableDailyReminders() {
        workManager.cancelUniqueWork(PERIODIC_WORK_NAME)
    }

    /** Runs the same check immediately. REPLACE cancels any check still in progress first. */
    fun runCheckNow() {
        val request = OneTimeWorkRequestBuilder<StaleGameReminderWorker>()
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 10, TimeUnit.SECONDS)
            .build()
        workManager.enqueueUniqueWork(ONE_TIME_WORK_NAME, ExistingWorkPolicy.REPLACE, request)
    }

    private fun WorkInfo.toStatus(): ReminderCheckStatus = when (state) {
        WorkInfo.State.SUCCEEDED -> ReminderCheckStatus.Finished(
            staleTitles = outputData.getStringArray(StaleGameReminderWorker.KEY_STALE_TITLES)?.toList().orEmpty(),
            notified = outputData.getBoolean(StaleGameReminderWorker.KEY_NOTIFIED, false),
        )
        WorkInfo.State.FAILED, WorkInfo.State.CANCELLED -> ReminderCheckStatus.Failed
        else -> ReminderCheckStatus.Running
    }

    companion object {
        const val PERIODIC_WORK_NAME = "stale-game-reminder-daily"
        const val ONE_TIME_WORK_NAME = "stale-game-reminder-now"
    }
}
