package app.antidoomscrolling.application.engine

import app.antidoomscrolling.common.block.BlockReason
import app.antidoomscrolling.guard.ProtectionState
import app.antidoomscrolling.pool.PoolState
import app.antidoomscrolling.time.TrustedClockState
import app.antidoomscrolling.unlock.AccessWindow
import app.antidoomscrolling.unlock.UnlockRequest

data class EngineState(
    val clock: TrustedClockState,
    val pool: PoolState,
    val phase: EnginePhase = EnginePhase.ONBOARDING,
    val enforcementMode: EnforcementMode = EnforcementMode.FULL,
    val settingsGuardWindowOpen: Boolean = false,
    val protection: ProtectionState = ProtectionState.Ok,
    val unlockRequest: UnlockRequest = UnlockRequest.Idle,
    val accessWindow: AccessWindow = AccessWindow.Closed,
    val degradedReasons: Set<BlockReason> = emptySet(),
    val internalFaultActive: Boolean = false,
    val pendingCommitRetry: Boolean = false,
    val degradedNotified: Boolean = false,
    val processedEvents: Long = 0L,
    val extensions: Map<String, String> = emptyMap(),
)
