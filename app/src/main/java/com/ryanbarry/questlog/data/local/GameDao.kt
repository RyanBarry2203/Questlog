package com.ryanbarry.questlog.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface GameDao {

    // LEFT JOIN keeps games that have no sessions yet (their totals come back as 0 / null).
    @Query(
        """
        SELECT g.*,
               COALESCE(SUM(s.durationMinutes), 0) AS totalMinutes,
               COUNT(s.id) AS sessionCount,
               MAX(s.playedAt) AS lastPlayedAt
        FROM games g
        LEFT JOIN play_sessions s ON s.gameId = g.id
        GROUP BY g.id
        ORDER BY g.updatedAt DESC
        """,
    )
    fun observeSummaries(): Flow<List<GameSummary>>

    @Query("SELECT * FROM games WHERE id = :id")
    fun observeGame(id: Long): Flow<GameEntity?>

    @Query("SELECT * FROM games WHERE id = :id")
    suspend fun getGame(id: Long): GameEntity?

    /** Case-insensitive duplicate check, ignoring the game being edited. */
    @Query(
        """
        SELECT COUNT(*) FROM games
        WHERE LOWER(title) = LOWER(:title) AND platform = :platform AND id != :excludeId
        """,
    )
    suspend fun countDuplicates(title: String, platform: Platform, excludeId: Long): Int

    /**
     * Games still marked as Playing whose most recent activity (last session, or last edit if they
     * have no sessions) is older than [cutoff]. Used by the background reminder worker.
     */
    @Query(
        """
        SELECT g.*,
               COALESCE(SUM(s.durationMinutes), 0) AS totalMinutes,
               COUNT(s.id) AS sessionCount,
               MAX(s.playedAt) AS lastPlayedAt
        FROM games g
        LEFT JOIN play_sessions s ON s.gameId = g.id
        WHERE g.status = 'PLAYING'
        GROUP BY g.id
        HAVING COALESCE(MAX(s.playedAt), g.updatedAt) < :cutoff
        """,
    )
    suspend fun getStalePlayingGames(cutoff: Long): List<GameSummary>

    @Insert
    suspend fun insert(game: GameEntity): Long

    @Update
    suspend fun update(game: GameEntity)

    @Delete
    suspend fun delete(game: GameEntity)

    @Query("UPDATE games SET status = :status, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateStatus(id: Long, status: GameStatus, updatedAt: Long)
}
