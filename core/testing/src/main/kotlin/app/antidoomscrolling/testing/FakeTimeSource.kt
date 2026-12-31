package app.antidoomscrolling.testing

import app.antidoomscrolling.common.time.UptimeMs
import app.antidoomscrolling.common.time.WallMs
import app.antidoomscrolling.time.TimeSource
import java.time.ZoneId
import java.time.ZoneOffset

class FakeTimeSource(
    private var uptimeMs: Long = 0L,
    private var wallMs: Long = 0L,
    private var bootCount: Int = 1,
    private var autoTimeEnabled: Boolean = true,
    private var autoTimeZoneEnabled: Boolean = true,
    private var networkTimeMs: Long? = null,
    private var zoneId: ZoneId = ZoneOffset.UTC,
) : TimeSource {
    override fun uptime(): UptimeMs = UptimeMs(uptimeMs)

    override fun wall(): WallMs = WallMs(wallMs)

    override fun bootCount(): Int = bootCount

    override fun isAutoTimeEnabled(): Boolean = autoTimeEnabled

    override fun isAutoTimeZoneEnabled(): Boolean = autoTimeZoneEnabled

    override fun networkTimeOrNull(): WallMs? = networkTimeMs?.let(::WallMs)

    override fun zoneId(): ZoneId = zoneId

    fun advanceBy(deltaMs: Long) {
        uptimeMs += deltaMs
        wallMs += deltaMs
        if (networkTimeMs != null) {
            networkTimeMs = networkTimeMs!! + deltaMs
        }
    }

    fun setWall(newWallMs: Long) {
        wallMs = newWallMs
    }

    fun setNetworkTime(newNetworkTimeMs: Long?) {
        networkTimeMs = newNetworkTimeMs
    }

    fun setAutoTime(enabled: Boolean, zoneEnabled: Boolean = autoTimeZoneEnabled) {
        autoTimeEnabled = enabled
        autoTimeZoneEnabled = zoneEnabled
    }

    fun setZone(newZone: ZoneId) {
        zoneId = newZone
    }

    fun reboot(newBootCount: Int = bootCount + 1, initialUptimeMs: Long = 0L) {
        bootCount = newBootCount
        uptimeMs = initialUptimeMs
    }
}
