package app.antidoomscrolling.data

import app.antidoomscrolling.common.result.DomainResult
import app.antidoomscrolling.common.time.DayId
import app.antidoomscrolling.common.time.TrustedInstant
import app.antidoomscrolling.common.time.UptimeMs
import app.antidoomscrolling.common.time.WallMs
import app.antidoomscrolling.data.db.EnumCodes
import app.antidoomscrolling.data.db.entities.TrustedClockEntity
import app.antidoomscrolling.data.db.entities.UsageCursorEntity
import app.antidoomscrolling.data.db.entities.UsageSessionEntity
import app.antidoomscrolling.pool.UsageCursor
import app.antidoomscrolling.pool.UsageSession
import app.antidoomscrolling.time.TrustedClockState
import java.time.ZoneId

fun TrustedClockState.toEntity(): TrustedClockEntity = TrustedClockEntity(
    id = TrustedClockEntity.SINGLETON_ID,
    wallAnchorMs = wallAnchor.epochMs,
    uptimeAnchorMs = uptimeAnchor.value,
    bootCount = bootCount,
    lastTrustedMs = lastTrusted.epochMs,
    lastAccountedUptimeMs = lastAccountedUptime.value,
    untrustedExitTrustedMs = untrustedExitTrusted?.epochMs,
    lastKnownDayId = lastKnownDayId.value,
    statusCode = EnumCodes.encodeTimeStatus(status),
    zoneId = zoneId.id,
)

fun TrustedClockEntity.toDomain(): TrustedClockState {
    val parsedDay = when (val res = DayId.parse(lastKnownDayId)) {
        is DomainResult.Success -> res.value
        is DomainResult.Failure -> error("Corrupted last_known_day_id in DB: $lastKnownDayId")
    }
    return TrustedClockState(
        wallAnchor = WallMs(wallAnchorMs),
        uptimeAnchor = UptimeMs(uptimeAnchorMs),
        bootCount = bootCount,
        lastTrusted = TrustedInstant(lastTrustedMs),
        lastAccountedUptime = UptimeMs(lastAccountedUptimeMs),
        untrustedExitTrusted = untrustedExitTrustedMs?.let(::TrustedInstant),
        lastKnownDayId = parsedDay,
        status = EnumCodes.decodeTimeStatus(statusCode),
        zoneId = ZoneId.of(zoneId),
    )
}

fun UsageCursor.toEntity(): UsageCursorEntity = UsageCursorEntity(
    id = UsageCursorEntity.SINGLETON_ID,
    lastProcessedWallMs = lastProcessedWall.epochMs,
    safeReplayFromWallMs = safeReplayFromWall.epochMs,
)

fun UsageCursorEntity.toDomain(): UsageCursor = UsageCursor(
    lastProcessedWall = WallMs(lastProcessedWallMs),
    safeReplayFromWall = WallMs(safeReplayFromWallMs),
)

fun UsageSession.toEntity(): UsageSessionEntity = UsageSessionEntity(
    dayId = dayId.value,
    packageName = packageName,
    startTrustedMs = startTrusted.epochMs,
    durationMs = durationMs,
    isBrowserFallback = if (isBrowserFallback) 1 else 0,
    isAnomaly = if (isAnomaly) 1 else 0,
)

fun UsageSessionEntity.toDomain(): UsageSession {
    val parsedDay = when (val res = DayId.parse(dayId)) {
        is DomainResult.Success -> res.value
        is DomainResult.Failure -> error("Corrupted day_id in DB: $dayId")
    }
    return UsageSession(
        dayId = parsedDay,
        packageName = packageName,
        startTrusted = TrustedInstant(startTrustedMs),
        durationMs = durationMs,
        isBrowserFallback = isBrowserFallback != 0,
        isAnomaly = isAnomaly != 0,
    )
}
