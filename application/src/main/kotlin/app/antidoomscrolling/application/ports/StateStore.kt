package app.antidoomscrolling.application.ports

import app.antidoomscrolling.common.result.DomainResult

interface StateStore {
    suspend fun load(): DomainResult<PersistedState, Throwable>

    suspend fun commit(delta: StateDelta): DomainResult<Unit, Throwable>
}
