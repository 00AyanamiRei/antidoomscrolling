package app.antidoomscrolling.pool

import app.antidoomscrolling.common.time.WallMs

interface UsageEventSource {
    fun readEventsSince(fromWall: WallMs, untilWall: WallMs): List<RawSystemEvent>
}
