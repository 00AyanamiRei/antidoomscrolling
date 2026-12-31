package app.antidoomscrolling.pool

import app.antidoomscrolling.common.result.DomainResult
import app.antidoomscrolling.common.time.DayId
import app.antidoomscrolling.common.time.TrustedInstant
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.ZoneId

class SessionSplitterTest {
    private val utc = ZoneId.of("UTC")

    private fun dayId(raw: String): DayId = when (val r = DayId.parse(raw)) {
        is DomainResult.Success -> r.value
        is DomainResult.Failure -> throw AssertionError("Invalid DayId: $raw")
    }

    @Test
    @DisplayName("POOL-13: session crossing 00:00 splits into two records with different dayIds summing to total duration")
    fun sessionCrossingMidnightSplitsIntoTwoDays() {
        val start = TrustedInstant(Instant.parse("2026-06-10T23:45:00Z").toEpochMilli())
        val end = TrustedInstant(Instant.parse("2026-06-11T00:25:00Z").toEpochMilli())

        val sessions = SessionSplitter.splitAndNormalize("com.google.android.youtube", start, end, utc)

        assertEquals(2, sessions.size)
        assertEquals(dayId("2026-06-10"), sessions[0].dayId)
        assertEquals(15 * 60_000L, sessions[0].durationMs)
        assertEquals(dayId("2026-06-11"), sessions[1].dayId)
        assertEquals(25 * 60_000L, sessions[1].durationMs)
        assertEquals(end.epochMs - start.epochMs, sessions.sumOf { it.durationMs })
    }

    @Test
    @DisplayName("POOL-14: negative duration is clamped to zero")
    fun negativeDurationIsClampedToZero() {
        val start = TrustedInstant(Instant.parse("2026-06-10T12:10:00Z").toEpochMilli())
        val end = TrustedInstant(Instant.parse("2026-06-10T12:00:00Z").toEpochMilli())

        val sessions = SessionSplitter.splitAndNormalize("com.instagram.android", start, end, utc)

        assertEquals(1, sessions.size)
        assertEquals(0L, sessions[0].durationMs)
    }

    @Test
    @DisplayName("POOL-15: session longer than 6 hours is flagged as anomaly")
    fun sessionLongerThanSixHoursIsFlaggedAsAnomaly() {
        val start = TrustedInstant(Instant.parse("2026-06-10T08:00:00Z").toEpochMilli())
        val end = TrustedInstant(Instant.parse("2026-06-10T14:01:00Z").toEpochMilli())

        val sessions = SessionSplitter.splitAndNormalize("com.zhiliaoapp.musically", start, end, utc)

        assertEquals(1, sessions.size)
        assertTrue(sessions[0].isAnomaly)
    }
}
