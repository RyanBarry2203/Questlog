package com.ryanbarry.questlog.testing

import com.ryanbarry.questlog.data.local.GameEntity
import com.ryanbarry.questlog.data.local.GameStatus
import com.ryanbarry.questlog.data.local.GameSummary
import com.ryanbarry.questlog.data.local.PlaySessionEntity
import com.ryanbarry.questlog.data.local.Platform
import com.ryanbarry.questlog.data.repository.GameRepository
import com.ryanbarry.questlog.sensors.DeviceSensors
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.rules.TestWatcher
import org.junit.runner.Description

/** viewModelScope runs on Dispatchers.Main, which doesn't exist on the JVM; this swaps in a test dispatcher. */
@OptIn(ExperimentalCoroutinesApi::class)
class MainDispatcherRule(private val dispatcher: TestDispatcher = UnconfinedTestDispatcher()) : TestWatcher() {
    override fun starting(description: Description) = Dispatchers.setMain(dispatcher)
    override fun finished(description: Description) = Dispatchers.resetMain()
}

/** In-memory GameRepository. Mirrors the real duplicate rule and session totals closely enough for ViewModel tests. */
class FakeGameRepository : GameRepository {
    private val games = MutableStateFlow<List<GameEntity>>(emptyList())
    private val sessions = MutableStateFlow<List<PlaySessionEntity>>(emptyList())
    private var nextId = 1L
    var failWrites = false

    override fun observeLibrary(): Flow<List<GameSummary>> = games.map { list ->
        list.map { game ->
            val own = sessions.value.filter { it.gameId == game.id }
            GameSummary(game, own.sumOf { it.durationMinutes }, own.size, own.maxOfOrNull { it.playedAt })
        }
    }

    override fun observeGame(id: Long) = games.map { list -> list.find { it.id == id } }
    override fun observeSessions(gameId: Long) = sessions.map { list -> list.filter { it.gameId == gameId } }
    override suspend fun getGame(id: Long) = games.value.find { it.id == id }
    override suspend fun getSession(id: Long) = sessions.value.find { it.id == id }

    override suspend fun isDuplicate(title: String, platform: Platform, excludeId: Long) =
        games.value.any { it.title.equals(title.trim(), ignoreCase = true) && it.platform == platform && it.id != excludeId }

    override suspend fun saveGame(game: GameEntity): Long {
        if (failWrites) error("Simulated database failure")
        return if (game.id == 0L) {
            val saved = game.copy(id = nextId++)
            games.value = games.value + saved
            saved.id
        } else {
            games.value = games.value.map { if (it.id == game.id) game else it }
            game.id
        }
    }

    override suspend fun deleteGame(game: GameEntity) {
        games.value = games.value - game
    }

    override suspend fun saveSession(session: PlaySessionEntity): Long {
        val saved = session.copy(id = nextId++)
        sessions.value = sessions.value + saved
        return saved.id
    }

    override suspend fun deleteSession(session: PlaySessionEntity) {
        sessions.value = sessions.value - session
    }

    override suspend fun getStalePlayingGames(cutoff: Long) = emptyList<GameSummary>()

    suspend fun addGame(title: String, status: GameStatus, platform: Platform = Platform.PC, rating: Int? = null): Long =
        saveGame(GameEntity(title = title, platform = platform, status = status, rating = rating, createdAt = 0, updatedAt = 0))
}

class FakeDeviceSensors(
    override val hasAccelerometer: Boolean = true,
    override val hasLightSensor: Boolean = true,
) : DeviceSensors {
    val shakes = MutableSharedFlow<Unit>()
    override fun shakeEvents(): Flow<Unit> = shakes
    override fun lightLux(): Flow<Float> = emptyFlow()
}
