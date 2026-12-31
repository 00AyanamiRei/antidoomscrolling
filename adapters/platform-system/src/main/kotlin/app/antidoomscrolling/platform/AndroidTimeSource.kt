package app.antidoomscrolling.platform

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import app.antidoomscrolling.common.time.UptimeMs
import app.antidoomscrolling.common.time.WallMs
import app.antidoomscrolling.time.TimeSource
import java.time.ZoneId

class AndroidTimeSource(
    private val context: Context,
) : TimeSource {
    override fun uptime(): UptimeMs = UptimeMs(SystemClock.elapsedRealtime())

    override fun wall(): WallMs = WallMs(System.currentTimeMillis())

    override fun bootCount(): Int =
        Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, 0)

    override fun isAutoTimeEnabled(): Boolean =
        Settings.Global.getInt(context.contentResolver, Settings.Global.AUTO_TIME, 0) == 1

    override fun isAutoTimeZoneEnabled(): Boolean =
        Settings.Global.getInt(context.contentResolver, Settings.Global.AUTO_TIME_ZONE, 0) == 1

    override fun networkTimeOrNull(): WallMs? = try {
        WallMs(SystemClock.currentNetworkTimeClock().millis())
    } catch (_: Throwable) {
        null
    }

    override fun zoneId(): ZoneId = ZoneId.systemDefault()
}
