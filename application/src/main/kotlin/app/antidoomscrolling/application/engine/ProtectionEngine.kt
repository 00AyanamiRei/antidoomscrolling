package app.antidoomscrolling.application.engine

import app.antidoomscrolling.application.ports.BlockEnforcer
import app.antidoomscrolling.application.ports.Notifier
import app.antidoomscrolling.application.ports.StateDelta
import app.antidoomscrolling.application.ports.StateStore
import app.antidoomscrolling.application.ports.UsageHistory
import app.antidoomscrolling.common.audit.AuditEvent
import app.antidoomscrolling.common.block.BlockReason
import app.antidoomscrolling.common.block.DegradationReason
import app.antidoomscrolling.common.block.toBlockReason
import app.antidoomscrolling.common.engine.Effect
import app.antidoomscrolling.common.engine.NotificationKind
import app.antidoomscrolling.common.result.DomainResult
import app.antidoomscrolling.guard.BlockDecision
import app.antidoomscrolling.guard.BlockDecisionPolicy
import app.antidoomscrolling.guard.GuardReducer
import app.antidoomscrolling.guard.ProtectionState
import app.antidoomscrolling.pool.LimitPolicy
import app.antidoomscrolling.pool.LimitVerdict
import app.antidoomscrolling.pool.PoolEvent
import app.antidoomscrolling.pool.PoolReducer
import app.antidoomscrolling.pool.SharedPoolPolicy
import app.antidoomscrolling.time.TimeEvent
import app.antidoomscrolling.time.TimeReducer
import app.antidoomscrolling.unlock.AccessWindow
import app.antidoomscrolling.unlock.AccessWindowReducer
import app.antidoomscrolling.unlock.UnlockRequestReducer
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class ProtectionEngine(
    initialState: EngineState,
    private val stateStore: StateStore,
    private val notifier: Notifier,
    private val blockEnforcer: BlockEnforcer,
    private val usageHistory: UsageHistory,
    private val moduleReducers: List<ModuleReducer> = emptyList(),
    private val limitPolicy: LimitPolicy = SharedPoolPolicy,
) {
    private val effectExecutor = EffectExecutor(stateStore, notifier, blockEnforcer)
    private val guardReducer = GuardReducer()
    private val unlockRequestReducer = UnlockRequestReducer()
    private val accessWindowReducer = AccessWindowReducer()
    private val mutex = Mutex()
    private val commandChannel = Channel<EngineCommand>(Channel.UNLIMITED)
    private val _executedReducerNames = mutableListOf<String>()

    private var state: EngineState = initialState

    @Volatile
    var blockPolicy: BlockPolicy = computeBlockPolicy(initialState)
        private set

    private val _snapshots = MutableStateFlow(computeSnapshot(initialState, blockPolicy))
    val snapshots: StateFlow<Snapshot> = _snapshots.asStateFlow()

    val currentState: EngineState
        get() = state

    val executedReducerNames: List<String>
        get() = _executedReducerNames.toList()

    private sealed interface EngineCommand {
        data class Process(val event: EngineEvent) : EngineCommand
        data class Drain(val signal: CompletableDeferred<Unit>) : EngineCommand
    }

    fun start(scope: CoroutineScope) {
        scope.launch {
            for (cmd in commandChannel) {
                when (cmd) {
                    is EngineCommand.Process -> processLocked(cmd.event)
                    is EngineCommand.Drain -> cmd.signal.complete(Unit)
                }
            }
        }
    }

    suspend fun startup(bootEvent: TimeEvent.Boot) {
        val loaded = stateStore.load()
        val safeReplayFrom = mutex.withLock {
            if (loaded is DomainResult.Success) {
                val persisted = loaded.value
                state = state.copy(
                    clock = persisted.clockState,
                    pool = persisted.poolState,
                    phase = if (persisted.onboardingCompleted) EnginePhase.ACTIVE else EnginePhase.ONBOARDING,
                )
                persisted.safeReplayFromWall
            } else {
                state.pool.cursor.safeReplayFromWall
            }
        }
        submit(EngineEvent.Time(bootEvent))
        val replayEvents = usageHistory.readSince(safeReplayFrom)
        if (replayEvents.isNotEmpty()) {
            submit(
                EngineEvent.Pool(
                    PoolEvent.UsageBatch(
                        events = replayEvents,
                        zoneId = bootEvent.zoneId,
                    ),
                ),
            )
        }
    }

    suspend fun submit(event: EngineEvent) {
        processLocked(event)
    }

    suspend fun enqueue(event: EngineEvent) {
        commandChannel.send(EngineCommand.Process(event))
    }

    suspend fun drain() {
        val signal = CompletableDeferred<Unit>()
        commandChannel.send(EngineCommand.Drain(signal))
        signal.await()
    }

    private suspend fun processLocked(event: EngineEvent) {
        mutex.withLock {
            val prevState = state
            val prevBlocked = blockPolicy.verdict is BlockVerdict.Blocked
            val prevDegraded = hasDegradedState(prevState)
            val effects = mutableListOf<Effect>()
            var nextState = prevState
            var clockChanged = false
            var poolChanged = false
            var onboardingChanged = false
            var unlockRequestChanged = false
            var accessWindowChanged = false
            var dailyLimitChanged: Long? = null

            try {
                when (event) {
                    is EngineEvent.Time -> {
                        val step = TimeReducer.reduce(nextState.clock, event.event)
                        nextState = nextState.copy(clock = step.state)
                        clockChanged = step.state != prevState.clock
                        effects.addAll(step.effects)

                        if (event.event is TimeEvent.Tick && nextState.internalFaultActive) {
                            nextState = nextState.copy(internalFaultActive = false)
                        }

                        if (step.state.lastKnownDayId > prevState.clock.lastKnownDayId) {
                            val poolStep = PoolReducer.reduce(
                                nextState.pool,
                                PoolEvent.DayRolled(step.state.lastKnownDayId),
                                limitPolicy,
                            )
                            nextState = nextState.copy(pool = poolStep.state)
                            poolChanged = true
                            effects.addAll(poolStep.effects)
                        }
                    }

                    is EngineEvent.Pool -> {
                        val step = PoolReducer.reduce(nextState.pool, event.event, limitPolicy)
                        nextState = nextState.copy(pool = step.state)
                        poolChanged = step.state != prevState.pool
                        effects.addAll(step.effects)
                    }

                    is EngineEvent.Guard -> {
                        val step = guardReducer.reduce(nextState.protection, event.event)
                        nextState = nextState.copy(protection = step.state)
                        effects.addAll(step.effects)
                    }

                    is EngineEvent.Unlock -> {
                        val step = unlockRequestReducer.reduce(nextState.unlockRequest, event.event)
                        nextState = nextState.copy(unlockRequest = step.state)
                        unlockRequestChanged = step.state != prevState.unlockRequest
                        effects.addAll(step.effects)
                    }

                    is EngineEvent.Window -> {
                        val step = accessWindowReducer.reduce(nextState.accessWindow, event.event)
                        nextState = nextState.copy(accessWindow = step.state)
                        accessWindowChanged = step.state != prevState.accessWindow
                        effects.addAll(step.effects)
                    }

                    is EngineEvent.ChangePolicy -> {
                        val step = PoolReducer.reduce(
                            nextState.pool,
                            PoolEvent.LimitChanged(event.newDailyLimitMs),
                            limitPolicy,
                        )
                        nextState = nextState.copy(pool = step.state)
                        poolChanged = true
                        dailyLimitChanged = event.newDailyLimitMs
                        effects.addAll(step.effects)
                    }

                    is EngineEvent.CompleteOnboarding -> {
                        nextState = nextState.copy(phase = EnginePhase.ACTIVE)
                        onboardingChanged = true
                    }

                    is EngineEvent.SignalsUpdated -> {
                        val mode = resolveEnforcementMode(
                            accessibilityConnected = event.accessibilityConnected,
                            overlayAvailable = event.overlayAvailable,
                        )
                        nextState = nextState.copy(
                            enforcementMode = mode,
                            settingsGuardWindowOpen = event.settingsGuardWindowOpen,
                            degradedReasons = event.degradedReasons,
                        )
                    }

                    is EngineEvent.Custom -> Unit
                }

                for (reducer in moduleReducers) {
                    val step = reducer.reduce(nextState, event)
                    nextState = step.state
                    effects.addAll(step.effects)
                    _executedReducerNames.add(reducer.name)
                }
            } catch (_: Throwable) {
                nextState = prevState.copy(internalFaultActive = true)
                effects.clear()
            }

            val nextDegraded = hasDegradedState(nextState)
            if (nextDegraded && !prevDegraded && !nextState.degradedNotified) {
                effects.add(Effect.Notify(NotificationKind.GUARD_DEGRADED))
                nextState = nextState.copy(degradedNotified = true)
            } else if (!nextDegraded) {
                nextState = nextState.copy(degradedNotified = false)
            }

            val candidatePolicy = computeBlockPolicy(nextState)
            val candidateVerdict = candidatePolicy.verdict
            val nextBlocked = candidateVerdict is BlockVerdict.Blocked
            if (candidateVerdict is BlockVerdict.Blocked && !prevBlocked) {
                effects.add(Effect.ShowBlock(candidateVerdict.reasons))
            } else if (!nextBlocked && prevBlocked) {
                effects.add(Effect.HideBlock)
            }

            val auditEvents = effects.filterIsInstance<Effect.Audit>().map { it.event }
            val newSessions = if (poolChanged) {
                val prevSize = prevState.pool.closedSessions.size
                if (nextState.pool.closedSessions.size > prevSize) {
                    nextState.pool.closedSessions.subList(prevSize, nextState.pool.closedSessions.size)
                } else {
                    emptyList()
                }
            } else {
                emptyList()
            }

            val delta = StateDelta(
                clockState = if (clockChanged) nextState.clock else null,
                poolState = if (poolChanged) nextState.pool else null,
                onboardingCompleted = if (onboardingChanged) true else null,
                unlockRequest = if (unlockRequestChanged) nextState.unlockRequest else null,
                accessWindow = if (accessWindowChanged) nextState.accessWindow else null,
                appendedSessions = newSessions,
                appendedAuditEvents = auditEvents,
                safeReplayFromWall = if (poolChanged) nextState.pool.cursor.safeReplayFromWall else null,
                lastDayId = if (clockChanged) nextState.clock.lastKnownDayId else null,
                dailyLimitMs = dailyLimitChanged,
                auditTimestampMs = nextState.clock.lastTrusted.epochMs,
            )

            val commitResult = effectExecutor.execute(effects, delta)
            if (commitResult is DomainResult.Failure) {
                nextState = nextState.copy(pendingCommitRetry = true)
            } else if (nextState.pendingCommitRetry && !delta.isEmpty()) {
                nextState = nextState.copy(pendingCommitRetry = false)
            }

            nextState = nextState.copy(processedEvents = prevState.processedEvents + 1L)
            state = nextState

            val finalPolicy = computeBlockPolicy(nextState)
            blockPolicy = finalPolicy
            _snapshots.value = computeSnapshot(nextState, finalPolicy)
        }
    }

    private fun hasDegradedState(s: EngineState): Boolean =
        s.internalFaultActive ||
            s.pendingCommitRetry ||
            s.degradedReasons.isNotEmpty() ||
            s.protection is ProtectionState.Degraded

    private fun computeBlockReasons(s: EngineState): Set<BlockReason> = buildSet {
        if (s.internalFaultActive) {
            add(BlockReason.Degraded(DegradationReason.INTERNAL_ERROR))
        }
        if (s.pendingCommitRetry) {
            add(BlockReason.Degraded(DegradationReason.STORE_CORRUPTED))
        }
        addAll(s.degradedReasons)
        val guardReasons = (s.protection as? ProtectionState.Degraded)?.reasons.orEmpty()
        guardReasons.forEach { add(it.toBlockReason()) }
        val poolSnapshot = s.pool.snapshot(limitPolicy)
        if (poolSnapshot.verdict is LimitVerdict.Reached) {
            add(BlockReason.LimitReached)
        }
    }

    private fun computeBlockPolicy(s: EngineState): BlockPolicy {
        val windowOpen = s.settingsGuardWindowOpen || s.accessWindow is AccessWindow.Open
        val reasons = computeBlockReasons(s)
        val poolSnapshot = s.pool.snapshot(limitPolicy)
        val verdict = when (s.phase) {
            EnginePhase.ONBOARDING -> if (s.internalFaultActive || s.pendingCommitRetry) {
                BlockVerdict.Blocked(reasons)
            } else {
                BlockVerdict.Allowed
            }
            EnginePhase.ACTIVE -> {
                val extraDegraded = reasons.filterIsInstance<BlockReason.Degraded>()
                    .map { it.reason }
                    .toSet()
                val effectiveProtection = if (extraDegraded.isEmpty()) {
                    ProtectionState.Ok
                } else {
                    ProtectionState.Degraded(extraDegraded)
                }
                when (
                    val decision = BlockDecisionPolicy.decide(
                        protection = effectiveProtection,
                        isLimitReached = poolSnapshot.verdict is LimitVerdict.Reached,
                        isAccessWindowOpen = windowOpen,
                    )
                ) {
                    BlockDecision.Allowed -> BlockVerdict.Allowed
                    is BlockDecision.Blocked -> BlockVerdict.Blocked(decision.reasons)
                }
            }
        }
        val settingsGuardActive = s.phase == EnginePhase.ACTIVE && !windowOpen
        return BlockPolicy(
            verdict = verdict,
            blockedPackages = s.pool.poolPackages,
            settingsGuardActive = settingsGuardActive,
            mode = s.enforcementMode,
        )
    }

    private fun computeSnapshot(s: EngineState, policy: BlockPolicy): Snapshot = Snapshot(
        dayId = s.clock.lastKnownDayId,
        trustedInstant = s.clock.lastTrusted,
        timeStatus = s.clock.status,
        phase = s.phase,
        pool = s.pool.snapshot(limitPolicy),
        blockReasons = computeBlockReasons(s),
        enforcementMode = s.enforcementMode,
        pollIntervalMs = s.enforcementMode.pollIntervalMs,
        settingsGuardActive = policy.settingsGuardActive,
        internalFaultActive = s.internalFaultActive,
        pendingCommitRetry = s.pendingCommitRetry,
        processedEvents = s.processedEvents,
    )
}
