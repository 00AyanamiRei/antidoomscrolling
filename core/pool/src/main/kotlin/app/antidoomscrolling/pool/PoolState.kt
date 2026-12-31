package app.antidoomscrolling.pool

import app.antidoomscrolling.common.time.DayId
import app.antidoomscrolling.common.time.TrustedInstant

data class OpenSession(
    val packageName: String,
    val startTrusted: TrustedInstant,
    val isBrowserFallback: Boolean = false,
)

data class PoolState(
    val currentDayId: DayId,
    val poolPackages: Set<String>,
    val knownBrowserPackages: Set<String> = emptySet(),
    val dailyLimitMs: Long = DEFAULT_DAILY_LIMIT_MS,
    val isScreenInteractive: Boolean = true,
    val isSplitScreen: Boolean = false,
    val activeActivities: ActivitySet = ActivitySet(),
    val openSession: OpenSession? = null,
    val closedSessions: List<UsageSession> = emptyList(),
    val cursor: UsageCursor = UsageCursor(),
    val firedThresholds: Set<LimitThreshold> = emptySet(),
    val browserContentState: BrowserContentState? = null,
) {
    val usedTodayMs: Long
        get() = closedSessions.filter { it.dayId == currentDayId }.sumOf { it.durationMs }

    fun snapshot(policy: LimitPolicy = SharedPoolPolicy): PoolSnapshot {
        val todaySessions = closedSessions.filter { it.dayId == currentDayId }
        val used = todaySessions.sumOf { it.durationMs }
        val verdict = policy.evaluate(used, dailyLimitMs)
        val remaining = when (verdict) {
            is LimitVerdict.Within -> verdict.remainingMs
            is LimitVerdict.Reached -> 0L
        }
        val byPackage = todaySessions
            .groupBy { it.packageName }
            .mapValues { (_, list) -> list.sumOf { it.durationMs } }
        val hasFallback = todaySessions.any { it.isBrowserFallback }
        return PoolSnapshot(
            dayId = currentDayId,
            usedMs = used,
            dailyLimitMs = dailyLimitMs,
            remainingMs = remaining,
            verdict = verdict,
            usageByPackageMs = byPackage,
            hasBrowserFallback = hasFallback,
        )
    }

    companion object {
        const val DEFAULT_DAILY_LIMIT_MS: Long = 60 * 60 * 1000L
    }
}
