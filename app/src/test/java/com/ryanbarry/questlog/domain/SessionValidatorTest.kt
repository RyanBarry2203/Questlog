package com.ryanbarry.questlog.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class SessionValidatorTest {

    private val today = LocalDate.of(2026, 10, 19)

    private fun validate(
        hours: String = "1",
        minutes: String = "30",
        playedOn: LocalDate = today,
        note: String = "",
    ) = SessionValidator.validate(hours, minutes, playedOn, note, today)

    @Test
    fun validSession_passes() {
        assertTrue(validate().isValid)
    }

    @Test
    fun totalMinutes_combinesHoursAndMinutes() {
        assertEquals(90, SessionValidator.totalMinutes("1", "30"))
        assertEquals(45, SessionValidator.totalMinutes("", "45"))
        assertEquals(120, SessionValidator.totalMinutes("2", ""))
    }

    @Test
    fun totalMinutes_rejectsNonNumbersAndNegatives() {
        assertNull(SessionValidator.totalMinutes("abc", "10"))
        assertNull(SessionValidator.totalMinutes("-1", "0"))
        assertNull(SessionValidator.totalMinutes("", ""))
    }

    @Test
    fun blankDuration_isRejected() {
        assertEquals(SessionValidator.DURATION_REQUIRED, validate(hours = "", minutes = "").durationError)
    }

    @Test
    fun zeroMinutes_isRejected() {
        assertEquals(SessionValidator.DURATION_OUT_OF_RANGE, validate(hours = "0", minutes = "0").durationError)
    }

    @Test
    fun exactly24Hours_passes_butMoreIsRejected() {
        assertNull(validate(hours = "24", minutes = "0").durationError)
        assertEquals(SessionValidator.DURATION_OUT_OF_RANGE, validate(hours = "24", minutes = "1").durationError)
    }

    @Test
    fun futureDate_isRejected() {
        assertEquals(SessionValidator.DATE_IN_FUTURE, validate(playedOn = today.plusDays(1)).dateError)
    }

    @Test
    fun overlongNote_isRejected() {
        val note = "x".repeat(SessionValidator.MAX_NOTE_LENGTH + 1)
        assertEquals(SessionValidator.NOTE_TOO_LONG, validate(note = note).noteError)
    }
}
