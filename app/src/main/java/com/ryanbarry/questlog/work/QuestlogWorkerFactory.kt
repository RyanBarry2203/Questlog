package com.ryanbarry.questlog.work

import android.content.Context
import androidx.work.ListenableWorker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import com.ryanbarry.questlog.data.repository.GameRepository

/**
 * WorkManager normally builds workers with only (Context, WorkerParameters). This factory lets
 * the worker receive the app's repository and notifier instead of reaching for globals.
 */
class QuestlogWorkerFactory(
    private val repository: GameRepository,
    private val notifier: ReminderNotifier,
) : WorkerFactory() {

    override fun createWorker(
        appContext: Context,
        workerClassName: String,
        workerParameters: WorkerParameters,
    ): ListenableWorker? = when (workerClassName) {
        StaleGameReminderWorker::class.java.name ->
            StaleGameReminderWorker(appContext, workerParameters, repository, notifier)
        // Returning null lets WorkManager fall back to its default behaviour for anything else.
        else -> null
    }
}
