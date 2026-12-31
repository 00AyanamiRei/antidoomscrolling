package app.antidoomscrolling.data

import app.antidoomscrolling.application.ports.UsageHistory
import app.antidoomscrolling.common.time.WallMs
import app.antidoomscrolling.pool.RawSystemEvent

class RoomUsageHistory : UsageHistory {
    override suspend fun readSince(fromWall: WallMs): List<RawSystemEvent> = emptyList()
}
