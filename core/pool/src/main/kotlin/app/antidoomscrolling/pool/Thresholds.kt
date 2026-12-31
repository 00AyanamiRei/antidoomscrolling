package app.antidoomscrolling.pool

import app.antidoomscrolling.common.audit.AuditEvent
import app.antidoomscrolling.common.engine.NotificationKind

enum class LimitThreshold(
    val remainingThresholdMs: Long,
    val notificationKind: NotificationKind,
    val auditEvent: AuditEvent,
) {
    WARNING_5M(5 * 60 * 1000L, NotificationKind.LIMIT_WARNING_5M, AuditEvent.LimitWarning5m),
    WARNING_1M(1 * 60 * 1000L, NotificationKind.LIMIT_WARNING_1M, AuditEvent.LimitWarning1m),
    REACHED_0M(0L, NotificationKind.LIMIT_REACHED, AuditEvent.LimitReached),
}

object Thresholds {
    fun triggered(
        remainingMs: Long,
        alreadyFired: Set<LimitThreshold>,
    ): List<LimitThreshold> {
        val candidate = when {
            remainingMs <= LimitThreshold.REACHED_0M.remainingThresholdMs -> LimitThreshold.REACHED_0M
            remainingMs <= LimitThreshold.WARNING_1M.remainingThresholdMs -> LimitThreshold.WARNING_1M
            remainingMs <= LimitThreshold.WARNING_5M.remainingThresholdMs -> LimitThreshold.WARNING_5M
            else -> null
        } ?: return emptyList()
        return if (candidate in alreadyFired) emptyList() else listOf(candidate)
    }
}
