package app.antidoomscrolling.time

import app.antidoomscrolling.common.time.DayId
import app.antidoomscrolling.common.time.TrustedInstant
import app.antidoomscrolling.common.time.UptimeMs
import app.antidoomscrolling.common.time.WallMs
import java.time.ZoneId

data class TrustedClockState(
    val wallAnchor: WallMs,
    val uptimeAnchor: UptimeMs,
    val bootCount: Int,
    val lastTrusted: TrustedInstant,
    val lastAccountedUptime: UptimeMs,
    val untrustedExitTrusted: TrustedInstant?,
    val lastKnownDayId: DayId,
    val status: TimeStatus,
    val zoneId: ZoneId,
    val lastUptimeDeltaMs: Long = 0L,
)
