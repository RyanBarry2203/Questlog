package com.ryanbarry.questlog.work

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.ryanbarry.questlog.data.repository.GameRepository
import java.util.concurrent.TimeUnit

/**
 * Background check for games you're "Playing" but haven't logged a session for in
 * [STALE_AFTER_DAYS] days. Posts one reminder notification listing them and returns the result
 * as output data, so the Stats screen can show what the last run found.
 *
 * Dependencies come in through the constructor (see QuestlogWorkerFactory) so tests can pass
 * an in-memory repository, a fake notifier and a fixed clock.
 */
class StaleGameReminderWorker(
    context: Context,
    params: WorkerParameters,
    private val repository: GameRepository,
    private val notifier: ReminderNotifier,
    private val clock: () -> Long = System::currentTimeMillis,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result = try {
        val cutoff = clock() - TimeUnit.DAYS.toMillis(STALE_AFTER_DAYS.toLong())
        val titles = repository.getStalePlayingGames(cutoff).map { it.game.title }
        val notified = notifier.notifyStaleGames(titles)
        Log.i(TAG, "Stale game check: ${titles.size} found, notification posted = $notified")
        Result.success(
            workDataOf(
                KEY_STALE_COUNT to titles.size,
                KEY_STALE_TITLES to titles.toTypedArray(),
                KEY_NOTIFIED to notified,
            ),
        )
    } catch (e: Exception) {
        // A database error is usually temporary, so retry with WorkManager's backoff a few times
        // before giving up for this run. A periodic request still runs again the next day.
        Log.w(TAG, "Stale game check failed on attempt ${runAttemptCount + 1}", e)
        if (runAttemptCount < MAX_RETRIES) {
            Result.retry()
        } else {
            Result.failure(workDataOf(KEY_ERROR to (e.message ?: "Unknown error")))
        }
    }

    companion object {
        const val STALE_AFTER_DAYS = 14
        const val MAX_RETRIES = 3
        const val KEY_STALE_COUNT = "staleCount"
        const val KEY_STALE_TITLES = "staleTitles"
        const val KEY_NOTIFIED = "notified"
        const val KEY_ERROR = "error"
        private const val TAG = "StaleGameReminder"
    }
}
