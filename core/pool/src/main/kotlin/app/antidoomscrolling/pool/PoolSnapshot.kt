package app.antidoomscrolling.pool

import app.antidoomscrolling.common.time.DayId

data class PoolSnapshot(
    val dayId: DayId,
    val usedMs: Long,
    val dailyLimitMs: Long,
    val remainingMs: Long,
    val verdict: LimitVerdict,
    val usageByPackageMs: Map<String, Long>,
    val hasBrowserFallback: Boolean,
)
