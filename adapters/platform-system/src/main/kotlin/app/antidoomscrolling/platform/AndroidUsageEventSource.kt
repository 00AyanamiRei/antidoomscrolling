package app.antidoomscrolling.platform

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import app.antidoomscrolling.common.time.WallMs
import app.antidoomscrolling.pool.RawSystemEvent
import app.antidoomscrolling.pool.UsageEventSource

class AndroidUsageEventSource(
    context: Context,
) : UsageEventSource {
    private val usageStatsManager =
        context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager

    override fun readEventsSince(fromWall: WallMs, untilWall: WallMs): List<RawSystemEvent> {
        if (untilWall.epochMs < fromWall.epochMs) return emptyList()
        val usageEvents = usageStatsManager.queryEvents(fromWall.epochMs, untilWall.epochMs)
            ?: return emptyList()
        val event = UsageEvents.Event()
        val result = mutableListOf<RawSystemEvent>()
        while (usageEvents.hasNextEvent()) {
            usageEvents.getNextEvent(event)
            val ts = WallMs(event.timeStamp)
            val pkg = event.packageName.orEmpty()
            val cls = event.className.orEmpty()
            when (event.eventType) {
                UsageEvents.Event.ACTIVITY_RESUMED ->
                    result.add(RawSystemEvent.ActivityResumed(pkg, cls, ts))

                UsageEvents.Event.ACTIVITY_PAUSED,
                UsageEvents.Event.ACTIVITY_STOPPED,
                -> result.add(RawSystemEvent.ActivityPaused(pkg, cls, ts))

                UsageEvents.Event.SCREEN_INTERACTIVE ->
                    result.add(RawSystemEvent.ScreenOn(ts))

                UsageEvents.Event.SCREEN_NON_INTERACTIVE ->
                    result.add(RawSystemEvent.ScreenOff(ts))
            }
        }
        return result
    }
}
