package com.ryanbarry.questlog.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * One logged play session for a game (one game has many sessions).
 * CASCADE means deleting a game removes its sessions too, so no orphan rows are left behind.
 */
@Entity(
    tableName = "play_sessions",
    foreignKeys = [
        ForeignKey(
            entity = GameEntity::class,
            parentColumns = ["id"],
            childColumns = ["gameId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("gameId")],
)
data class PlaySessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val gameId: Long,
    /** Epoch millis of the day the session was played. */
    val playedAt: Long,
    val durationMinutes: Int,
    val note: String = "",
)
