package app.antidoomscrolling.application.engine

import app.antidoomscrolling.common.block.BlockReason
import app.antidoomscrolling.guard.GuardEvent
import app.antidoomscrolling.pool.PoolEvent
import app.antidoomscrolling.time.TimeEvent
import app.antidoomscrolling.unlock.AccessWindowEvent
import app.antidoomscrolling.unlock.UnlockRequestEvent

sealed interface EngineEvent {
    data class Time(val event: TimeEvent) : EngineEvent

    data class Pool(val event: PoolEvent) : EngineEvent

    data class Guard(val event: GuardEvent) : EngineEvent

    data class Unlock(val event: UnlockRequestEvent) : EngineEvent

    data class Window(val event: AccessWindowEvent) : EngineEvent

    data class ChangePolicy(val newDailyLimitMs: Long) : EngineEvent

    data object CompleteOnboarding : EngineEvent

    data class SignalsUpdated(
        val accessibilityConnected: Boolean,
        val overlayAvailable: Boolean,
        val settingsGuardWindowOpen: Boolean = false,
        val degradedReasons: Set<BlockReason> = emptySet(),
    ) : EngineEvent

    data class Custom(val name: String, val payload: String = "") : EngineEvent
}
