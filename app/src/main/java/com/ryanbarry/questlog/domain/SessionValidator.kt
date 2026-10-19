package com.ryanbarry.questlog.domain

import java.time.LocalDate

data class SessionValidation(
    val durationError: String? = null,
    val dateError: String? = null,
    val noteError: String? = null,
) {
    val isValid: Boolean
        get() = durationError == null && dateError == null && noteError == null
}

/** Pure validation rules for a play session. [today] is a parameter so tests control the date. */
object SessionValidator {
    const val MAX_MINUTES = 24 * 60
    const val MAX_NOTE_LENGTH = 280

    const val DURATION_REQUIRED = "Enter how long you played"
    const val DURATION_OUT_OF_RANGE = "A session must be between 1 minute and 24 hours"
    const val DATE_IN_FUTURE = "A session can't be in the future"
    const val NOTE_TOO_LONG = "Notes must be $MAX_NOTE_LENGTH characters or fewer"

    /**
     * @param hoursText and [minutesText] come straight from the text fields, so blank or
     * non-numeric text is handled here rather than crashing a toInt() call in the UI.
     */
    fun validate(
        hoursText: String,
        minutesText: String,
        playedOn: LocalDate,
        note: String,
        today: LocalDate,
    ): SessionValidation {
        val durationError = when (val total = totalMinutes(hoursText, minutesText)) {
            null -> DURATION_REQUIRED
            !in 1..MAX_MINUTES -> DURATION_OUT_OF_RANGE
            else -> null
        }
        val dateError = if (playedOn.isAfter(today)) DATE_IN_FUTURE else null
        val noteError = if (note.trim().length > MAX_NOTE_LENGTH) NOTE_TOO_LONG else null
        return SessionValidation(durationError, dateError, noteError)
    }

    /** Returns the total minutes, or null when both fields are blank or either is not a whole number. */
    fun totalMinutes(hoursText: String, minutesText: String): Int? {
        if (hoursText.isBlank() && minutesText.isBlank()) return null
        val hours = if (hoursText.isBlank()) 0 else hoursText.trim().toIntOrNull() ?: return null
        val minutes = if (minutesText.isBlank()) 0 else minutesText.trim().toIntOrNull() ?: return null
        if (hours < 0 || minutes < 0) return null
        return hours * 60 + minutes
    }
}
