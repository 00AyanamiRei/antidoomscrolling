package app.antidoomscrolling.common.engine

import app.antidoomscrolling.common.audit.AuditEvent
import app.antidoomscrolling.common.block.BlockReason

enum class NotificationKind {
    STATUS_UPDATED,
    LIMIT_WARNING_5M,
    LIMIT_WARNING_1M,
    LIMIT_REACHED,
    GUARD_DEGRADED,
    WINDOW_EXPIRING_1M,
}

sealed interface Effect {
    data object PersistDelta : Effect

    data class Notify(val kind: NotificationKind) : Effect

    data class ShowBlock(val reasons: Set<BlockReason>) : Effect

    data object GoHome : Effect

    data object HideBlock : Effect

    data class Audit(val event: AuditEvent) : Effect
}
