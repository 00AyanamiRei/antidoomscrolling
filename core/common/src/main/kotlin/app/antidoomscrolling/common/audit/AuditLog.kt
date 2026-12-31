package app.antidoomscrolling.common.audit

import app.antidoomscrolling.common.time.TrustedInstant

data class AuditRecord(
    val id: Long,
    val timestamp: TrustedInstant,
    val event: AuditEvent,
)

interface AuditLog {
    fun recent(limit: Int): List<AuditRecord>
}
