package com.ryanbarry.questlog.data.repository

import com.ryanbarry.questlog.data.local.GameEntity
import com.ryanbarry.questlog.data.local.GameSummary
import com.ryanbarry.questlog.data.local.PlaySessionEntity
import com.ryanbarry.questlog.data.local.Platform
import kotlinx.coroutines.flow.Flow

/**
 * The single entry point ViewModels and the worker use for game data. Being an interface lets
 * unit tests swap in an in-memory fake instead of a real Room database.
 */
interface GameRepository {
    fun observeLibrary(): Flow<List<GameSummary>>
    fun observeGame(id: Long): Flow<GameEntity?>
    fun observeSessions(gameId: Long): Flow<List<PlaySessionEntity>>

    suspend fun getGame(id: Long): GameEntity?
    suspend fun getSession(id: Long): PlaySessionEntity?
    suspend fun isDuplicate(title: String, platform: Platform, excludeId: Long): Boolean

    /** Inserts when [GameEntity.id] is 0, otherwise updates. Returns the game's id. */
    suspend fun saveGame(game: GameEntity): Long
    suspend fun deleteGame(game: GameEntity)

    /**
     * Inserts or updates a session. Also marks the game as recently active, and moves a
     * Backlog or Wishlist game to Playing, because logging play time means you've started it.
     */
    suspend fun saveSession(session: PlaySessionEntity): Long
    suspend fun deleteSession(session: PlaySessionEntity)

    suspend fun getStalePlayingGames(cutoff: Long): List<GameSummary>
}
