package app.antidoomscrolling.testing

import app.antidoomscrolling.application.ports.PersistedState
import app.antidoomscrolling.application.ports.StateDelta
import app.antidoomscrolling.application.ports.StateStore
import app.antidoomscrolling.common.audit.AuditEvent
import app.antidoomscrolling.common.result.DomainResult
import app.antidoomscrolling.pool.UsageSession

class InMemoryStateStore(
    initialState: PersistedState,
    private var failNextCommit: Boolean = false,
) : StateStore {
    private var current: PersistedState = initialState
    val auditEvents = mutableListOf<AuditEvent>()
    val sessions = mutableListOf<UsageSession>()
    val commitHistory = mutableListOf<StateDelta>()

    fun failOnce() {
        failNextCommit = true
    }

    override suspend fun load(): DomainResult<PersistedState, Throwable> =
        DomainResult.Success(current)

    override suspend fun commit(delta: StateDelta): DomainResult<Unit, Throwable> {
        if (failNextCommit) {
            failNextCommit = false
            return DomainResult.Failure(IllegalStateException("injected commit failure"))
        }
        commitHistory.add(delta)
        current = current.copy(
            clockState = delta.clockState ?: current.clockState,
            poolState = delta.poolState ?: current.poolState,
            onboardingCompleted = delta.onboardingCompleted ?: current.onboardingCompleted,
            safeReplayFromWall = delta.safeReplayFromWall ?: current.safeReplayFromWall,
        )
        sessions.addAll(delta.appendedSessions)
        auditEvents.addAll(delta.appendedAuditEvents)
        return DomainResult.Success(Unit)
    }
}
