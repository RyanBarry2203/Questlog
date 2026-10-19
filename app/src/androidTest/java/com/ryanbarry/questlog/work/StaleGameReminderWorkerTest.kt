package com.ryanbarry.questlog.work

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.ListenableWorker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.testing.TestListenableWorkerBuilder
import com.ryanbarry.questlog.data.local.GameEntity
import com.ryanbarry.questlog.data.local.GameStatus
import com.ryanbarry.questlog.data.local.Platform
import com.ryanbarry.questlog.data.local.QuestlogDatabase
import com.ryanbarry.questlog.data.repository.GameRepository
import com.ryanbarry.questlog.data.repository.OfflineGameRepository
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
class StaleGameReminderWorkerTest {

    private lateinit var context: Context
    private lateinit var database: QuestlogDatabase
    private val notifier = RecordingNotifier()

    private val day = TimeUnit.DAYS.toMillis(1)
    private val now = 100 * day

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, QuestlogDatabase::class.java).allowMainThreadQueries().build()
    }

    @After
    fun tearDown() = database.close()

    private fun buildWorker(repository: GameRepository) =
        TestListenableWorkerBuilder<StaleGameReminderWorker>(context)
            .setWorkerFactory(object : WorkerFactory() {
                override fun createWorker(appContext: Context, workerClassName: String, workerParameters: WorkerParameters) =
                    StaleGameReminderWorker(appContext, workerParameters, repository, notifier) { now }
            })
            .build()

    @Test
    fun findsOnlyPlayingGamesInactiveForTwoWeeks_andNotifies() = runTest {
        // Games are saved "at" different times by changing the repository clock.
        var savedAt = now - 20 * day
        val repository = OfflineGameRepository(database) { savedAt }
        repository.saveGame(game("Elden Ring", GameStatus.PLAYING))
        repository.saveGame(game("Old backlog game", GameStatus.BACKLOG))
        savedAt = now - 2 * day
        repository.saveGame(game("Balatro", GameStatus.PLAYING))

        val result = buildWorker(repository).doWork()

        assertTrue(result is ListenableWorker.Result.Success)
        assertEquals(1, result.outputData.getInt(StaleGameReminderWorker.KEY_STALE_COUNT, -1))
        assertEquals(listOf("Elden Ring"), notifier.lastTitles)
    }

    @Test
    fun noStaleGames_succeedsWithZero() = runTest {
        val result = buildWorker(OfflineGameRepository(database) { now }).doWork()

        assertTrue(result is ListenableWorker.Result.Success)
        assertEquals(0, result.outputData.getInt(StaleGameReminderWorker.KEY_STALE_COUNT, -1))
    }

    @Test
    fun databaseError_isRetried() = runTest {
        val repository = OfflineGameRepository(database) { now }
        database.close() // Any query now throws, standing in for a storage failure.

        val result = buildWorker(repository).doWork()

        assertTrue(result is ListenableWorker.Result.Retry)
    }

    private fun game(title: String, status: GameStatus) =
        GameEntity(title = title, platform = Platform.PC, status = status, createdAt = 0, updatedAt = 0)

    private class RecordingNotifier : ReminderNotifier {
        var lastTitles: List<String>? = null
        override fun notifyStaleGames(titles: List<String>): Boolean {
            lastTitles = titles
            return titles.isNotEmpty()
        }
    }
}
