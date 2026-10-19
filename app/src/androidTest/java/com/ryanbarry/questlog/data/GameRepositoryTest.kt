package com.ryanbarry.questlog.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.ryanbarry.questlog.data.local.GameEntity
import com.ryanbarry.questlog.data.local.GameStatus
import com.ryanbarry.questlog.data.local.PlaySessionEntity
import com.ryanbarry.questlog.data.local.Platform
import com.ryanbarry.questlog.data.local.QuestlogDatabase
import com.ryanbarry.questlog.data.repository.OfflineGameRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Runs against a real Room database held in memory, so the SQL, foreign keys and
 * transactions are exercised exactly as on a device, but nothing is written to disk.
 */
@RunWith(AndroidJUnit4::class)
class GameRepositoryTest {

    private lateinit var database: QuestlogDatabase
    private lateinit var repository: OfflineGameRepository
    private var now = 1_000_000L

    @Before
    fun createDatabase() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, QuestlogDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = OfflineGameRepository(database) { now }
    }

    @After
    fun closeDatabase() = database.close()

    private fun game(title: String = "Celeste", status: GameStatus = GameStatus.BACKLOG) =
        GameEntity(title = title, platform = Platform.SWITCH, status = status, createdAt = 0, updatedAt = 0)

    @Test
    fun createReadUpdateDelete_game() = runTest {
        val id = repository.saveGame(game())
        assertEquals("Celeste", repository.getGame(id)?.title)

        repository.saveGame(repository.getGame(id)!!.copy(title = "Celeste (2018)"))
        assertEquals("Celeste (2018)", repository.observeGame(id).first()?.title)

        repository.deleteGame(repository.getGame(id)!!)
        assertNull(repository.getGame(id))
    }

    @Test
    fun deletingGame_cascadesToItsSessions() = runTest {
        val id = repository.saveGame(game())
        val sessionId = repository.saveSession(PlaySessionEntity(gameId = id, playedAt = now, durationMinutes = 30))

        repository.deleteGame(repository.getGame(id)!!)

        assertNull(repository.getSession(sessionId))
    }

    @Test
    fun summary_totalsSessionMinutes() = runTest {
        val id = repository.saveGame(game())
        repository.saveSession(PlaySessionEntity(gameId = id, playedAt = 10, durationMinutes = 30))
        repository.saveSession(PlaySessionEntity(gameId = id, playedAt = 20, durationMinutes = 45))

        val summary = repository.observeLibrary().first().single()

        assertEquals(75, summary.totalMinutes)
        assertEquals(2, summary.sessionCount)
        assertEquals(20L, summary.lastPlayedAt)
    }

    @Test
    fun loggingSession_movesBacklogGameToPlaying() = runTest {
        val id = repository.saveGame(game(status = GameStatus.BACKLOG))

        repository.saveSession(PlaySessionEntity(gameId = id, playedAt = now, durationMinutes = 60))

        assertEquals(GameStatus.PLAYING, repository.getGame(id)?.status)
    }

    @Test
    fun loggingSession_keepsCompletedGameCompleted() = runTest {
        val id = repository.saveGame(game(status = GameStatus.COMPLETED))

        repository.saveSession(PlaySessionEntity(gameId = id, playedAt = now, durationMinutes = 60))

        assertEquals(GameStatus.COMPLETED, repository.getGame(id)?.status)
    }

    @Test
    fun duplicateCheck_isCaseInsensitive_andIgnoresTheGameBeingEdited() = runTest {
        val id = repository.saveGame(game(title = "Hades"))

        assertTrue(repository.isDuplicate("hades", Platform.SWITCH, excludeId = 0))
        assertFalse(repository.isDuplicate("Hades", Platform.SWITCH, excludeId = id))
        assertFalse(repository.isDuplicate("Hades", Platform.PC, excludeId = 0))
    }

    @Test
    fun stalePlayingGames_onlyReturnsPlayingGamesInactiveBeforeCutoff() = runTest {
        now = 100
        val staleId = repository.saveGame(game(title = "Stale", status = GameStatus.PLAYING))
        repository.saveGame(game(title = "Backlog", status = GameStatus.BACKLOG))
        now = 500
        repository.saveGame(game(title = "Fresh", status = GameStatus.PLAYING))

        val stale = repository.getStalePlayingGames(cutoff = 300)

        assertEquals(listOf(staleId), stale.map { it.game.id })
    }
}
