package app.antidoomscrolling.time

import app.antidoomscrolling.common.result.DomainResult
import app.antidoomscrolling.common.time.DayId
import app.antidoomscrolling.common.time.TrustedInstant
import java.time.Instant
import java.time.ZoneId

object DayBoundary {
    fun dayIdFor(instant: TrustedInstant, zoneId: ZoneId): DayId {
        val localDate = Instant.ofEpochMilli(instant.epochMs).atZone(zoneId).toLocalDate()
        return when (val result = DayId.of(localDate.year, localDate.monthValue, localDate.dayOfMonth)) {
            is DomainResult.Success -> result.value
            is DomainResult.Failure -> error("Invalid local date derived from instant: $localDate")
        }
    }

    fun resolveDayId(
        instant: TrustedInstant,
        zoneId: ZoneId,
        lastKnownDayId: DayId,
    ): DayId = lastKnownDayId.advanceMonotonically(dayIdFor(instant, zoneId))

    fun nextMidnight(instant: TrustedInstant, zoneId: ZoneId): TrustedInstant {
        val nextDate = Instant.ofEpochMilli(instant.epochMs).atZone(zoneId).toLocalDate().plusDays(1)
        return TrustedInstant(nextDate.atStartOfDay(zoneId).toInstant().toEpochMilli())
    }
}
