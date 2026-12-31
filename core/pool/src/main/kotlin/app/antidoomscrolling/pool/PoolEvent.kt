package app.antidoomscrolling.pool

import app.antidoomscrolling.common.time.DayId
import app.antidoomscrolling.common.time.TrustedInstant
import java.time.ZoneId

sealed interface PoolEvent {
    data class UsageBatch(
        val events: List<RawSystemEvent>,
        val zoneId: ZoneId,
        val wallToTrustedOffsetMs: Long = 0L,
    ) : PoolEvent

    data class BrowserContent(
        val packageName: String,
        val contentState: BrowserContentState,
        val timestamp: TrustedInstant,
        val zoneId: ZoneId,
    ) : PoolEvent

    data class WindowChanged(
        val packageName: String,
        val timestamp: TrustedInstant,
        val zoneId: ZoneId,
        val isPictureInPicture: Boolean = false,
    ) : PoolEvent

    data class DayRolled(
        val newDayId: DayId,
    ) : PoolEvent

    data class LimitChanged(
        val newDailyLimitMs: Long,
    ) : PoolEvent

    data class PoolPackagesChanged(
        val packages: Set<String>,
    ) : PoolEvent
}
