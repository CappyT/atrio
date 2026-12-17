package sh.cappyt.atrio.home

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals

class LastOpenedTest {
    private val zone = ZoneId.of("Europe/Rome")
    private val now = LocalDateTime.of(2026, 12, 17, 19, 0)

    private fun at(time: LocalDateTime): Long = time.atZone(zone).toInstant().toEpochMilli()

    private fun line(opened: LocalDateTime?) = lastOpened(opened?.let(::at), now, zone)

    @Test
    fun anAppWithNoStartIsNotOpenedYet() {
        assertEquals(LastOpened.Never, line(null))
    }

    @Test
    fun aStartOnTheSameDayIsToday() {
        assertEquals(LastOpened.Today, line(now.minusMinutes(1)))
        assertEquals(LastOpened.Today, line(LocalDateTime.of(2026, 12, 17, 0, 0)))
    }

    @Test
    fun aStartAfterNowIsToday() {
        assertEquals(LastOpened.Today, line(now.plusDays(2)))
    }

    @Test
    fun theDayBeforeIsYesterdayAlsoOneMinuteBeforeMidnight() {
        assertEquals(LastOpened.Yesterday, line(LocalDateTime.of(2026, 12, 16, 23, 59)))
        assertEquals(LastOpened.Yesterday, line(LocalDateTime.of(2026, 12, 16, 0, 0)))
        assertEquals(LastOpened.Yesterday, lastOpened(at(LocalDateTime.of(2026, 12, 16, 23, 59)), LocalDateTime.of(2026, 12, 17, 0, 1), zone))
    }

    @Test
    fun twoToThirtyDaysGiveTheNumberOfDays() {
        assertEquals(LastOpened.DaysAgo(2), line(LocalDateTime.of(2026, 12, 15, 23, 59)))
        assertEquals(LastOpened.DaysAgo(30), line(LocalDateTime.of(2026, 11, 17, 8, 0)))
    }

    @Test
    fun moreThanThirtyDaysGiveTheDate() {
        assertEquals(LastOpened.On(LocalDate.of(2026, 11, 16)), line(LocalDateTime.of(2026, 11, 16, 23, 59)))
        assertEquals(LastOpened.On(LocalDate.of(2025, 3, 2)), line(LocalDateTime.of(2025, 3, 2, 12, 0)))
    }

    @Test
    fun theDayComesFromTheZone() {
        // 23:30 UTC on the 16th is 00:30 on the 17th in Rome.
        val opened = LocalDateTime.of(2026, 12, 16, 23, 30).atZone(ZoneId.of("UTC")).toInstant().toEpochMilli()
        assertEquals(LastOpened.Today, lastOpened(opened, now, zone))
        assertEquals(LastOpened.Yesterday, lastOpened(opened, now, ZoneId.of("UTC")))
    }
}
