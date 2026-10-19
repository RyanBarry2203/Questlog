package com.ryanbarry.questlog.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface PlaySessionDao {

    @Query("SELECT * FROM play_sessions WHERE gameId = :gameId ORDER BY playedAt DESC, id DESC")
    fun observeSessionsForGame(gameId: Long): Flow<List<PlaySessionEntity>>

    @Query("SELECT * FROM play_sessions WHERE id = :id")
    suspend fun getSession(id: Long): PlaySessionEntity?

    @Insert
    suspend fun insert(session: PlaySessionEntity): Long

    @Update
    suspend fun update(session: PlaySessionEntity)

    @Delete
    suspend fun delete(session: PlaySessionEntity)
}
