package app.antidoomscrolling.testing

import app.antidoomscrolling.application.ports.UsageHistory
import app.antidoomscrolling.common.time.WallMs
import app.antidoomscrolling.pool.RawSystemEvent
import app.antidoomscrolling.pool.UsageEventSource

class FakeUsageEventSource(
    initialEvents: List<RawSystemEvent> = emptyList(),
) : UsageEventSource, UsageHistory {
    private val events = initialEvents.toMutableList()
    val requestedRanges = mutableListOf<Pair<WallMs, WallMs>>()

    fun add(event: RawSystemEvent) {
        events.add(event)
    }

    fun addAll(newEvents: List<RawSystemEvent>) {
        events.addAll(newEvents)
    }

    override fun readEventsSince(fromWall: WallMs, untilWall: WallMs): List<RawSystemEvent> {
        requestedRanges.add(fromWall to untilWall)
        return events
            .filter { it.timestamp >= fromWall && it.timestamp <= untilWall }
            .sortedBy { it.timestamp.epochMs }
    }

    override suspend fun readSince(fromWall: WallMs): List<RawSystemEvent> =
        events
            .filter { it.timestamp >= fromWall }
            .sortedBy { it.timestamp.epochMs }
}
