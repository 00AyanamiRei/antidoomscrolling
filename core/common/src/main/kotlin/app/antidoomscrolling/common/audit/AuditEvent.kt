package app.antidoomscrolling.common.audit

import app.antidoomscrolling.common.block.DegradationReason
import app.antidoomscrolling.common.time.DayId

enum class UnlockRejectionReason {
    FORMAT,
    NO_ACTIVE_CHALLENGE,
    EXPIRED,
    REPLAY,
    SIGNATURE,
}

enum class ConfigChangeKind {
    APP_ADDED,
    APP_ADDED_AUTO_ALIAS,
    APP_REMOVED,
    LIMIT_DECREASED,
    LIMIT_INCREASED,
    PARTNER_KEY_CHANGED,
}

enum class TimeJumpDirection {
    FORWARD,
    BACKWARD,
}

enum class EngineFaultKind {
    REDUCER_EXCEPTION,
    COMMIT_FAILED,
}

sealed interface AuditEvent {
    data class GuardDegraded(val reasons: Set<DegradationReason>) : AuditEvent

    data object GuardRecovered : AuditEvent

    data object LimitWarning5m : AuditEvent

    data object LimitWarning1m : AuditEvent

    data object LimitReached : AuditEvent

    data class DayRolled(val previousDay: DayId, val newDay: DayId) : AuditEvent

    data object UnlockRequested : AuditEvent

    data object UnlockReady : AuditEvent

    data object UnlockCancelled : AuditEvent

    data object UnlockExpired : AuditEvent

    data class UnlockRejected(val reason: UnlockRejectionReason) : AuditEvent

    data object WindowOpenedTimer : AuditEvent

    data object WindowOpenedPartner : AuditEvent

    data object WindowClosed : AuditEvent

    data class ConfigChanged(val kind: ConfigChangeKind) : AuditEvent

    data object PartnerKeyBound : AuditEvent

    data object OnboardingCompleted : AuditEvent

    data class TimeJumpIgnored(val direction: TimeJumpDirection, val deltaMs: Long) : AuditEvent

    data class AnomalyLongSession(val durationMs: Long) : AuditEvent

    data class EngineFault(val kind: EngineFaultKind) : AuditEvent

    data object StoreRecovered : AuditEvent
}
