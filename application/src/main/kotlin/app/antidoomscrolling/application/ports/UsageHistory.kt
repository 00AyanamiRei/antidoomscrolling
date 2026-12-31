package app.antidoomscrolling.application.ports

import app.antidoomscrolling.common.time.WallMs
import app.antidoomscrolling.pool.RawSystemEvent

interface UsageHistory {
    suspend fun readSince(fromWall: WallMs): List<RawSystemEvent>
}
