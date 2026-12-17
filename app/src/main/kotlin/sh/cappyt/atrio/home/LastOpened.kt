package sh.cappyt.atrio.home

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** When the owner last started an app from the Hub, as the line under its name says it. */
sealed interface LastOpened {
    data object Never : LastOpened
    data object Today : LastOpened
    data object Yesterday : LastOpened
    data class DaysAgo(val days: Int) : LastOpened
    data class On(val date: LocalDate) : LastOpened
}

const val MAX_DAYS_AGO = 30

/** The form of the line for a start at [openedAtMillis], counted in calendar days of [zone] before [now]. */
fun lastOpened(openedAtMillis: Long?, now: LocalDateTime, zone: ZoneId): LastOpened {
    if (openedAtMillis == null) return LastOpened.Never
    val date = Instant.ofEpochMilli(openedAtMillis).atZone(zone).toLocalDate()
    val days = ChronoUnit.DAYS.between(date, now.toLocalDate())
    return when {
        // A start after "now" comes from a clock that went back: it counts as today.
        days <= 0 -> LastOpened.Today
        days == 1L -> LastOpened.Yesterday
        days <= MAX_DAYS_AGO -> LastOpened.DaysAgo(days.toInt())
        else -> LastOpened.On(date)
    }
}
