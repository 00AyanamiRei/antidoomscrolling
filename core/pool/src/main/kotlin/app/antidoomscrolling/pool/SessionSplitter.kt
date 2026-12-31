package app.antidoomscrolling.pool

import app.antidoomscrolling.common.time.DayId
import app.antidoomscrolling.common.time.TrustedInstant
import app.antidoomscrolling.time.DayBoundary
import java.time.ZoneId

data class UsageSession(
    val dayId: DayId,
    val packageName: String,
    val startTrusted: TrustedInstant,
    val durationMs: Long,
    val isBrowserFallback: Boolean = false,
    val isAnomaly: Boolean = false,
)

object SessionSplitter {
    const val ANOMALY_DURATION_THRESHOLD_MS: Long = 6 * 60 * 60 * 1000L

    fun splitAndNormalize(
        packageName: String,
        startTrusted: TrustedInstant,
        endTrusted: TrustedInstant,
        zoneId: ZoneId,
        isBrowserFallback: Boolean = false,
    ): List<UsageSession> {
        val totalDuration = endTrusted.epochMs - startTrusted.epochMs
        if (totalDuration <= 0L) {
            return listOf(
                UsageSession(
                    dayId = DayBoundary.dayIdFor(startTrusted, zoneId),
                    packageName = packageName,
                    startTrusted = startTrusted,
                    durationMs = 0L,
                    isBrowserFallback = isBrowserFallback,
                    isAnomaly = false,
                ),
            )
        }
        val isAnomaly = totalDuration > ANOMALY_DURATION_THRESHOLD_MS
        val result = mutableListOf<UsageSession>()
        var cursor = startTrusted
        while (cursor.epochMs < endTrusted.epochMs) {
            val nextMidnight = DayBoundary.nextMidnight(cursor, zoneId)
            val segmentEnd = if (nextMidnight.epochMs < endTrusted.epochMs) nextMidnight else endTrusted
            val segmentDuration = (segmentEnd.epochMs - cursor.epochMs).coerceAtLeast(0L)
            result.add(
                UsageSession(
                    dayId = DayBoundary.dayIdFor(cursor, zoneId),
                    packageName = packageName,
                    startTrusted = cursor,
                    durationMs = segmentDuration,
                    isBrowserFallback = isBrowserFallback,
                    isAnomaly = isAnomaly,
                ),
            )
            cursor = segmentEnd
        }
        return result
    }
}
