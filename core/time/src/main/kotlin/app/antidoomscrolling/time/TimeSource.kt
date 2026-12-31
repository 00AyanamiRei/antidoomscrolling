package app.antidoomscrolling.time

import app.antidoomscrolling.common.time.UptimeMs
import app.antidoomscrolling.common.time.WallMs
import java.time.ZoneId

interface TimeSource {
    fun uptime(): UptimeMs

    fun wall(): WallMs

    fun bootCount(): Int

    fun isAutoTimeEnabled(): Boolean

    fun isAutoTimeZoneEnabled(): Boolean

    fun networkTimeOrNull(): WallMs?

    fun zoneId(): ZoneId
}
