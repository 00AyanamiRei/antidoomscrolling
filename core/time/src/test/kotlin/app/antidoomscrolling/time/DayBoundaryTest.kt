package app.antidoomscrolling.time

import app.antidoomscrolling.common.result.DomainResult
import app.antidoomscrolling.common.time.DayId
import app.antidoomscrolling.common.time.TrustedInstant
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

class DayBoundaryTest {
    private fun trustedOf(dateTime: ZonedDateTime): TrustedInstant =
        TrustedInstant(dateTime.toInstant().toEpochMilli())

    private fun requireDayId(raw: String): DayId = when (val result = DayId.parse(raw)) {
        is DomainResult.Success -> result.value
        is DomainResult.Failure -> throw AssertionError("Expected valid DayId for '$raw', got ${result.error}")
    }

    @Test
    @DisplayName("TIME-24: day changes exactly at 00:00 trusted time in the given time zone")
    fun dayChangesExactlyAtMidnight() {
        val zone = ZoneId.of("Europe/Kyiv")
        val beforeMidnight = ZonedDateTime.of(2026, 6, 10, 23, 59, 59, 999_000_000, zone)
        val atMidnight = ZonedDateTime.of(2026, 6, 11, 0, 0, 0, 0, zone)

        assertEquals(requireDayId("2026-06-10"), DayBoundary.dayIdFor(trustedOf(beforeMidnight), zone))
        assertEquals(requireDayId("2026-06-11"), DayBoundary.dayIdFor(trustedOf(atMidnight), zone))
        assertEquals(trustedOf(atMidnight), DayBoundary.nextMidnight(trustedOf(beforeMidnight), zone))
    }

    @Test
    @DisplayName("TIME-25: DST spring-forward (23h) and fall-back (25h) transitions neither skip nor duplicate dayId")
    fun dstTransitionsPreserveConsecutiveDayIds() {
        val zone = ZoneId.of("Europe/Kyiv")
        val springBefore = ZonedDateTime.of(2026, 3, 29, 0, 0, 0, 0, zone)
        val springAfter = ZonedDateTime.of(2026, 3, 30, 0, 0, 0, 0, zone)
        assertEquals(23 * 3600 * 1000L, springAfter.toInstant().toEpochMilli() - springBefore.toInstant().toEpochMilli())
        assertEquals(requireDayId("2026-03-29"), DayBoundary.dayIdFor(trustedOf(springBefore), zone))
        assertEquals(requireDayId("2026-03-30"), DayBoundary.dayIdFor(trustedOf(springAfter), zone))

        val fallBefore = ZonedDateTime.of(2026, 10, 25, 0, 0, 0, 0, zone)
        val fallAfter = ZonedDateTime.of(2026, 10, 26, 0, 0, 0, 0, zone)
        assertEquals(25 * 3600 * 1000L, fallAfter.toInstant().toEpochMilli() - fallBefore.toInstant().toEpochMilli())
        assertEquals(requireDayId("2026-10-25"), DayBoundary.dayIdFor(trustedOf(fallBefore), zone))
        assertEquals(requireDayId("2026-10-26"), DayBoundary.dayIdFor(trustedOf(fallAfter), zone))
    }

    @Test
    @DisplayName("TIME-26: traveling west does not decrease dayId")
    fun travelingWestDoesNotDecreaseDayId() {
        val instant = TrustedInstant(Instant.parse("2026-06-10T22:30:00Z").toEpochMilli())
        val kyivDay = DayBoundary.dayIdFor(instant, ZoneId.of("Europe/Kyiv"))
        val resolvedInNewYork = DayBoundary.resolveDayId(instant, ZoneId.of("America/New_York"), kyivDay)

        assertEquals(requireDayId("2026-06-11"), kyivDay)
        assertEquals(kyivDay, resolvedInNewYork)
    }

    @Test
    @DisplayName("TIME-27: traveling east may advance dayId (documented known boundary)")
    fun travelingEastMayAdvanceDayId() {
        val instant = TrustedInstant(Instant.parse("2026-06-10T18:30:00Z").toEpochMilli())
        val londonDay = DayBoundary.dayIdFor(instant, ZoneId.of("Europe/London"))
        val resolvedInTokyo = DayBoundary.resolveDayId(instant, ZoneId.of("Asia/Tokyo"), londonDay)

        assertEquals(requireDayId("2026-06-10"), londonDay)
        assertEquals(requireDayId("2026-06-11"), resolvedInTokyo)
        assertTrue(resolvedInTokyo > londonDay)
    }

    @Test
    @DisplayName("TIME-28: handles end of month, end of year, and February 29 in leap years")
    fun handlesMonthYearAndLeapDayBoundaries() {
        val zone = ZoneId.of("UTC")
        assertEquals(
            requireDayId("2024-02-29"),
            DayBoundary.dayIdFor(trustedOf(ZonedDateTime.of(2024, 2, 29, 12, 0, 0, 0, zone)), zone),
        )
        assertEquals(
            requireDayId("2024-03-01"),
            DayBoundary.dayIdFor(trustedOf(ZonedDateTime.of(2024, 3, 1, 0, 0, 0, 0, zone)), zone),
        )
        assertEquals(
            requireDayId("2026-12-31"),
            DayBoundary.dayIdFor(trustedOf(ZonedDateTime.of(2026, 12, 31, 23, 59, 59, 0, zone)), zone),
        )
        assertEquals(
            requireDayId("2027-01-01"),
            DayBoundary.dayIdFor(trustedOf(ZonedDateTime.of(2027, 1, 1, 0, 0, 0, 0, zone)), zone),
        )
    }
}
