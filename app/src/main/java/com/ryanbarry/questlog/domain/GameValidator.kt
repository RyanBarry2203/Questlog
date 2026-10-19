package com.ryanbarry.questlog.domain

import com.ryanbarry.questlog.data.local.GameStatus
import com.ryanbarry.questlog.data.local.Platform

/** Raw values from the add/edit game form before they become a [com.ryanbarry.questlog.data.local.GameEntity]. */
data class GameInput(
    val title: String,
    val platform: Platform?,
    val status: GameStatus,
    val rating: Int?,
)

data class GameValidation(
    val titleError: String? = null,
    val platformError: String? = null,
    val ratingError: String? = null,
) {
    val isValid: Boolean
        get() = titleError == null && platformError == null && ratingError == null
}

/**
 * Pure validation rules for a game, kept out of the UI and ViewModel so they can be unit tested
 * on the JVM. The duplicate-title rule needs the database, so the ViewModel checks it separately.
 */
object GameValidator {
    const val MAX_TITLE_LENGTH = 60
    const val MIN_RATING = 1
    const val MAX_RATING = 5

    const val TITLE_REQUIRED = "Enter the game's title"
    const val TITLE_TOO_LONG = "Title must be $MAX_TITLE_LENGTH characters or fewer"
    const val PLATFORM_REQUIRED = "Choose a platform"
    const val RATING_OUT_OF_RANGE = "Rating must be between $MIN_RATING and $MAX_RATING stars"
    const val RATING_NOT_ALLOWED = "Only games you have played can be rated"
    const val DUPLICATE_TITLE = "This game is already in your library on that platform"

    fun validate(input: GameInput): GameValidation {
        val title = input.title.trim()
        val titleError = when {
            title.isEmpty() -> TITLE_REQUIRED
            title.length > MAX_TITLE_LENGTH -> TITLE_TOO_LONG
            else -> null
        }
        val platformError = if (input.platform == null) PLATFORM_REQUIRED else null
        val ratingError = when {
            input.rating == null -> null
            input.rating !in MIN_RATING..MAX_RATING -> RATING_OUT_OF_RANGE
            !input.status.canBeRated -> RATING_NOT_ALLOWED
            else -> null
        }
        return GameValidation(titleError, platformError, ratingError)
    }
}
