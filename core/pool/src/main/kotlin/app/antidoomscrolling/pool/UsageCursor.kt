package app.antidoomscrolling.pool

import app.antidoomscrolling.common.time.WallMs

data class UsageCursor(
    val lastProcessedWall: WallMs = WallMs(0L),
    val safeReplayFromWall: WallMs = WallMs(0L),
) {
    fun advance(
        processedWall: WallMs,
        openActivitySet: ActivitySet,
    ): UsageCursor {
        val nextLast = if (processedWall > lastProcessedWall) processedWall else lastProcessedWall
        val earliestOpen = openActivitySet.earliestStart()
        val nextSafe = if (earliestOpen != null && earliestOpen < nextLast) earliestOpen else nextLast
        return UsageCursor(lastProcessedWall = nextLast, safeReplayFromWall = nextSafe)
    }
}
