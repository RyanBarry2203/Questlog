package com.ryanbarry.questlog.ui.common

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

private const val MILLIS_PER_DAY = 86_400_000L

// Session dates are stored as UTC midnight of the chosen day. Material 3's DatePicker also works
// in UTC midnight, so storing the same value avoids off-by-one-day bugs across time zones.
fun LocalDate.toEpochMillisUtc(): Long = toEpochDay() * MILLIS_PER_DAY

fun Long.toLocalDateUtc(): LocalDate = LocalDate.ofEpochDay(Math.floorDiv(this, MILLIS_PER_DAY))

private val dateFormatter = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)

fun LocalDate.formatForDisplay(): String = format(dateFormatter)

/** 0 -> "0m", 45 -> "45m", 90 -> "1h 30m", 120 -> "2h". */
fun formatPlayTime(totalMinutes: Int): String {
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60
    return when {
        hours == 0 -> "${minutes}m"
        minutes == 0 -> "${hours}h"
        else -> "${hours}h ${minutes}m"
    }
}
