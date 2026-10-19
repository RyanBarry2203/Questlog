package com.ryanbarry.questlog.data.local

import androidx.room.Embedded

/**
 * A game plus values computed from its sessions in a single SQL query, so list screens
 * never have to load every session just to show a total.
 */
data class GameSummary(
    @Embedded val game: GameEntity,
    val totalMinutes: Int,
    val sessionCount: Int,
    val lastPlayedAt: Long?,
)
