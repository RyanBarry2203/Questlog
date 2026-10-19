package com.ryanbarry.questlog.data.repository

import androidx.room.withTransaction
import com.ryanbarry.questlog.data.local.GameEntity
import com.ryanbarry.questlog.data.local.GameStatus
import com.ryanbarry.questlog.data.local.GameSummary
import com.ryanbarry.questlog.data.local.PlaySessionEntity
import com.ryanbarry.questlog.data.local.Platform
import com.ryanbarry.questlog.data.local.QuestlogDatabase
import kotlinx.coroutines.flow.Flow

/** Room-backed repository. [clock] is injectable so tests can control timestamps. */
class OfflineGameRepository(
    private val database: QuestlogDatabase,
    private val clock: () -> Long = System::currentTimeMillis,
) : GameRepository {

    private val gameDao = database.gameDao()
    private val sessionDao = database.playSessionDao()

    override fun observeLibrary(): Flow<List<GameSummary>> = gameDao.observeSummaries()

    override fun observeGame(id: Long): Flow<GameEntity?> = gameDao.observeGame(id)

    override fun observeSessions(gameId: Long): Flow<List<PlaySessionEntity>> =
        sessionDao.observeSessionsForGame(gameId)

    override suspend fun getGame(id: Long): GameEntity? = gameDao.getGame(id)

    override suspend fun getSession(id: Long): PlaySessionEntity? = sessionDao.getSession(id)

    override suspend fun isDuplicate(title: String, platform: Platform, excludeId: Long): Boolean =
        gameDao.countDuplicates(title.trim(), platform, excludeId) > 0

    override suspend fun saveGame(game: GameEntity): Long {
        val now = clock()
        return if (game.id == 0L) {
            gameDao.insert(game.copy(createdAt = now, updatedAt = now))
        } else {
            gameDao.update(game.copy(updatedAt = now))
            game.id
        }
    }

    override suspend fun deleteGame(game: GameEntity) = gameDao.delete(game)

    // Both writes happen in one transaction so the session and the game's status never disagree.
    override suspend fun saveSession(session: PlaySessionEntity): Long = database.withTransaction {
        val game = requireNotNull(gameDao.getGame(session.gameId)) { "Game ${session.gameId} no longer exists" }
        val id = if (session.id == 0L) {
            sessionDao.insert(session)
        } else {
            sessionDao.update(session)
            session.id
        }
        val newStatus = if (game.status.isUnstarted) GameStatus.PLAYING else game.status
        gameDao.updateStatus(game.id, newStatus, clock())
        id
    }

    override suspend fun deleteSession(session: PlaySessionEntity) = sessionDao.delete(session)

    override suspend fun getStalePlayingGames(cutoff: Long): List<GameSummary> =
        gameDao.getStalePlayingGames(cutoff)
}
