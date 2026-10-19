package com.ryanbarry.questlog.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * A game in the player's library. The unique index on (title, platform) backs the
 * "no duplicate game on the same platform" rule at the database level as well as in the validator.
 */
@Entity(
    tableName = "games",
    indices = [Index(value = ["title", "platform"], unique = true)],
)
data class GameEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val platform: Platform,
    val status: GameStatus,
    /** 1 to 5 stars, or null when unrated. */
    val rating: Int? = null,
    /** Absolute path of a cover photo taken with the in-app camera, stored in app-private storage. */
    val coverPhotoPath: String? = null,
    val createdAt: Long,
    val updatedAt: Long,
)
