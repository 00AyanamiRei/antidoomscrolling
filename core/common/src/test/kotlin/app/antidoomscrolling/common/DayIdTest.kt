package app.antidoomscrolling.common

import app.antidoomscrolling.common.result.DomainResult
import app.antidoomscrolling.common.time.DayId
import app.antidoomscrolling.common.time.DayIdError
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

class DayIdTest {
    private fun requireDayId(raw: String): DayId = when (val result = DayId.parse(raw)) {
        is DomainResult.Success -> result.value
        is DomainResult.Failure -> throw AssertionError("Expected valid DayId for '$raw', got ${result.error}")
    }

    @Test
    @DisplayName("CMN-03: DayId enforces YYYY-MM-DD format and compares chronologically across month, year, and leap day")
    fun dayIdFormatAndCalendarComparison() {
        val jan31 = requireDayId("2024-01-31")
        val feb28 = requireDayId("2024-02-28")
        val feb29 = requireDayId("2024-02-29")
        val mar01 = requireDayId("2024-03-01")
        val dec31 = requireDayId("2024-12-31")
        val nextJan01 = requireDayId("2025-01-01")

        assertTrue(jan31 < feb28)
        assertTrue(feb28 < feb29)
        assertTrue(feb29 < mar01)
        assertTrue(dec31 < nextJan01)
        assertEquals("2024-02-29", feb29.value)

        val invalidLeap = DayId.parse("2025-02-29")
        assertEquals(DayIdError.INVALID_DATE, assertInstanceOf(DomainResult.Failure::class.java, invalidLeap).error)

        val invalidFormat = DayId.parse("29-02-2024")
        assertEquals(DayIdError.INVALID_FORMAT, assertInstanceOf(DomainResult.Failure::class.java, invalidFormat).error)
    }

    @Test
    @DisplayName("CMN-04: advancing DayId selects the greater date and ignores smaller or equal candidates")
    fun dayIdAdvancesMonotonically() {
        val current = requireDayId("2026-06-15")
        val earlier = requireDayId("2026-06-14")
        val same = requireDayId("2026-06-15")
        val later = requireDayId("2026-06-16")

        assertEquals(current, current.advanceMonotonically(earlier))
        assertEquals(current, current.advanceMonotonically(same))
        assertEquals(later, current.advanceMonotonically(later))
    }
}
