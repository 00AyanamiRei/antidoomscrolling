package app.antidoomscrolling.time

import app.antidoomscrolling.common.time.UptimeMs
import app.antidoomscrolling.common.time.WallMs
import java.time.ZoneId

sealed interface TimeEvent {
    val bootCount: Int
    val uptime: UptimeMs

    data class Boot(
        override val bootCount: Int,
        override val uptime: UptimeMs,
        val wall: WallMs,
        val networkTime: WallMs?,
        val autoTimeEnabled: Boolean,
        val autoTimeZoneEnabled: Boolean,
        val zoneId: ZoneId,
    ) : TimeEvent

    data class Tick(
        override val bootCount: Int,
        override val uptime: UptimeMs,
    ) : TimeEvent

    data class TimeChanged(
        override val bootCount: Int,
        override val uptime: UptimeMs,
        val wall: WallMs,
        val networkTime: WallMs?,
        val autoTimeEnabled: Boolean,
        val autoTimeZoneEnabled: Boolean,
        val zoneId: ZoneId,
    ) : TimeEvent

    data class AutoTimeChanged(
        override val bootCount: Int,
        override val uptime: UptimeMs,
        val autoTimeEnabled: Boolean,
        val autoTimeZoneEnabled: Boolean,
        val zoneId: ZoneId,
    ) : TimeEvent

    data class DriftCheck(
        override val bootCount: Int,
        override val uptime: UptimeMs,
        val wall: WallMs,
        val networkTime: WallMs?,
        val autoTimeEnabled: Boolean,
        val autoTimeZoneEnabled: Boolean,
        val zoneId: ZoneId,
    ) : TimeEvent
}
