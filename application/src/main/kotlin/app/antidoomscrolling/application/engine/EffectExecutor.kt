package app.antidoomscrolling.application.engine

import app.antidoomscrolling.application.ports.BlockEnforcer
import app.antidoomscrolling.application.ports.Notifier
import app.antidoomscrolling.application.ports.StateDelta
import app.antidoomscrolling.application.ports.StateStore
import app.antidoomscrolling.common.engine.Effect
import app.antidoomscrolling.common.result.DomainResult

class EffectExecutor(
    private val stateStore: StateStore,
    private val notifier: Notifier,
    private val blockEnforcer: BlockEnforcer,
) {
    suspend fun execute(
        effects: List<Effect>,
        delta: StateDelta,
    ): DomainResult<Unit, Throwable> {
        val shouldPersist = !delta.isEmpty() || effects.any { it is Effect.PersistDelta }
        if (shouldPersist) {
            val result = stateStore.commit(delta)
            if (result is DomainResult.Failure) {
                return result
            }
        }
        for (effect in effects) {
            when (effect) {
                is Effect.PersistDelta -> Unit
                is Effect.Notify -> notifier.notify(effect.kind)
                is Effect.ShowBlock -> blockEnforcer.showBlock(effect.reasons)
                is Effect.HideBlock -> blockEnforcer.hideBlock()
                is Effect.GoHome -> blockEnforcer.goHome()
                is Effect.Audit -> Unit
            }
        }
        return DomainResult.Success(Unit)
    }
}
