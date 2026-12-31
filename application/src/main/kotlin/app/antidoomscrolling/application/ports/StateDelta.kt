package app.antidoomscrolling.application.ports

import app.antidoomscrolling.common.audit.AuditEvent
import app.antidoomscrolling.common.time.DayId
import app.antidoomscrolling.common.time.WallMs
import app.antidoomscrolling.pool.PoolState
import app.antidoomscrolling.pool.UsageSession
import app.antidoomscrolling.time.TrustedClockState
import app.antidoomscrolling.unlock.AccessWindow
import app.antidoomscrolling.unlock.UnlockRequest

data class StateDelta(
    val clockState: TrustedClockState? = null,
    val poolState: PoolState? = null,
    val onboardingCompleted: Boolean? = null,
    val unlockRequest: UnlockRequest? = null,
    val accessWindow: AccessWindow? = null,
    val appendedSessions: List<UsageSession> = emptyList(),
    val appendedAuditEvents: List<AuditEvent> = emptyList(),
    val safeReplayFromWall: WallMs? = null,
    val lastDayId: DayId? = null,
    val dailyLimitMs: Long? = null,
    val auditTimestampMs: Long? = null,
) {
    fun isEmpty(): Boolean =
        clockState == null &&
            poolState == null &&
            onboardingCompleted == null &&
            unlockRequest == null &&
            accessWindow == null &&
            appendedSessions.isEmpty() &&
            appendedAuditEvents.isEmpty() &&
            safeReplayFromWall == null &&
            lastDayId == null &&
            dailyLimitMs == null
}
