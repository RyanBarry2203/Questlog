package com.ryanbarry.questlog.domain

import com.ryanbarry.questlog.data.local.GameStatus
import com.ryanbarry.questlog.data.local.Platform
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GameValidatorTest {

    private fun input(
        title: String = "Hollow Knight",
        platform: Platform? = Platform.PC,
        status: GameStatus = GameStatus.COMPLETED,
        rating: Int? = 5,
    ) = GameInput(title, platform, status, rating)

    @Test
    fun validGame_passes() {
        assertTrue(GameValidator.validate(input()).isValid)
    }

    @Test
    fun blankTitle_isRejected() {
        val result = GameValidator.validate(input(title = "   "))
        assertEquals(GameValidator.TITLE_REQUIRED, result.titleError)
        assertFalse(result.isValid)
    }

    @Test
    fun titleAtLimit_passes_butOneOverIsRejected() {
        val atLimit = "a".repeat(GameValidator.MAX_TITLE_LENGTH)
        assertNull(GameValidator.validate(input(title = atLimit)).titleError)
        assertEquals(
            GameValidator.TITLE_TOO_LONG,
            GameValidator.validate(input(title = atLimit + "a")).titleError,
        )
    }

    @Test
    fun missingPlatform_isRejected() {
        assertEquals(GameValidator.PLATFORM_REQUIRED, GameValidator.validate(input(platform = null)).platformError)
    }

    @Test
    fun ratingOnBacklogGame_isRejected() {
        val result = GameValidator.validate(input(status = GameStatus.BACKLOG, rating = 4))
        assertEquals(GameValidator.RATING_NOT_ALLOWED, result.ratingError)
    }

    @Test
    fun noRatingOnBacklogGame_passes() {
        assertTrue(GameValidator.validate(input(status = GameStatus.BACKLOG, rating = null)).isValid)
    }

    @Test
    fun ratingOutsideOneToFive_isRejected() {
        assertEquals(GameValidator.RATING_OUT_OF_RANGE, GameValidator.validate(input(rating = 0)).ratingError)
        assertEquals(GameValidator.RATING_OUT_OF_RANGE, GameValidator.validate(input(rating = 6)).ratingError)
    }
}
