package app.antidoomscrolling.application.engine

import app.antidoomscrolling.common.block.BlockReason
import app.antidoomscrolling.common.time.DayId
import app.antidoomscrolling.common.time.TrustedInstant
import app.antidoomscrolling.pool.PoolSnapshot
import app.antidoomscrolling.time.TimeStatus

data class Snapshot(
    val dayId: DayId,
    val trustedInstant: TrustedInstant,
    val timeStatus: TimeStatus,
    val phase: EnginePhase,
    val pool: PoolSnapshot,
    val blockReasons: Set<BlockReason>,
    val enforcementMode: EnforcementMode,
    val pollIntervalMs: Long,
    val settingsGuardActive: Boolean,
    val internalFaultActive: Boolean,
    val pendingCommitRetry: Boolean,
    val processedEvents: Long,
)
