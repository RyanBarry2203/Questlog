package com.ryanbarry.questlog.ui.stats

import com.ryanbarry.questlog.data.local.GameEntity
import com.ryanbarry.questlog.data.local.GameStatus
import com.ryanbarry.questlog.data.local.GameSummary
import com.ryanbarry.questlog.data.local.Platform
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LibraryStatsTest {

    private fun summary(title: String, status: GameStatus, rating: Int? = null, minutes: Int = 0) = GameSummary(
        game = GameEntity(title = title, platform = Platform.PC, status = status, rating = rating, createdAt = 0, updatedAt = 0),
        totalMinutes = minutes,
        sessionCount = if (minutes > 0) 1 else 0,
        lastPlayedAt = null,
    )

    @Test
    fun emptyLibrary_hasNoAveragesOrRates() {
        val stats = LibraryStats.from(emptyList())

        assertEquals(0, stats.totalGames)
        assertNull(stats.averageRating)
        assertNull(stats.completionRate)
        assertNull(stats.mostPlayed)
    }

    @Test
    fun computesTotalsRatingsAndCompletionRate() {
        val stats = LibraryStats.from(
            listOf(
                summary("A", GameStatus.COMPLETED, rating = 5, minutes = 600),
                summary("B", GameStatus.COMPLETED, rating = 3, minutes = 120),
                summary("C", GameStatus.DROPPED, rating = 1, minutes = 30),
                summary("D", GameStatus.PLAYING, minutes = 90),
                summary("E", GameStatus.BACKLOG),
            ),
        )

        assertEquals(5, stats.totalGames)
        assertEquals(840, stats.totalMinutes)
        assertEquals(3.0, stats.averageRating!!, 0.001)
        // 2 completed out of 4 started (Backlog doesn't count as started).
        assertEquals(50, stats.completionRate)
        assertEquals("A", stats.mostPlayed?.game?.title)
        assertEquals(1, stats.countByStatus[GameStatus.BACKLOG])
    }
}
