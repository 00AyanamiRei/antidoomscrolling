package app.antidoomscrolling.application

import app.antidoomscrolling.application.engine.BlockVerdict
import app.antidoomscrolling.application.engine.EnforcementMode
import app.antidoomscrolling.application.engine.EngineEvent
import app.antidoomscrolling.application.engine.EnginePhase
import app.antidoomscrolling.application.engine.EngineState
import app.antidoomscrolling.application.engine.ModuleReducer
import app.antidoomscrolling.application.engine.ProtectionEngine
import app.antidoomscrolling.application.ports.PersistedState
import app.antidoomscrolling.common.block.BlockReason
import app.antidoomscrolling.common.block.DegradationReason
import app.antidoomscrolling.common.engine.Effect
import app.antidoomscrolling.common.engine.NotificationKind
import app.antidoomscrolling.common.engine.Step
import app.antidoomscrolling.common.result.DomainResult
import app.antidoomscrolling.common.time.DayId
import app.antidoomscrolling.common.time.TrustedInstant
import app.antidoomscrolling.common.time.UptimeMs
import app.antidoomscrolling.common.time.WallMs
import app.antidoomscrolling.pool.PoolEvent
import app.antidoomscrolling.pool.PoolState
import app.antidoomscrolling.pool.RawSystemEvent
import app.antidoomscrolling.pool.UsageCursor
import app.antidoomscrolling.time.TimeEvent
import app.antidoomscrolling.time.TimeStatus
import app.antidoomscrolling.time.TrustedClockState
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.ZoneOffset

class ProtectionEngineTest {
    private val zone = ZoneOffset.UTC
    private val baseWall = WallMs(1_767_225_600_000L) // 2026-01-01T00:00:00Z
    private val baseDay = (DayId.of(2026, 1, 1) as DomainResult.Success).value
    private val nextDay = (DayId.of(2026, 1, 2) as DomainResult.Success).value
    private val poolPkg = "com.example.video"

    private fun baseClock() = TrustedClockState(
        wallAnchor = baseWall,
        uptimeAnchor = UptimeMs(10_000L),
        bootCount = 1,
        lastTrusted = TrustedInstant(baseWall.epochMs),
        lastAccountedUptime = UptimeMs(10_000L),
        untrustedExitTrusted = null,
        lastKnownDayId = baseDay,
        status = TimeStatus.Trusted,
        zoneId = zone,
    )

    private fun basePool(limitMs: Long = 10 * 60 * 1000L) = PoolState(
        currentDayId = baseDay,
        poolPackages = setOf(poolPkg),
        dailyLimitMs = limitMs,
        cursor = UsageCursor(lastProcessedWall = baseWall, safeReplayFromWall = baseWall),
    )

    private fun baseState(
        phase: EnginePhase = EnginePhase.ACTIVE,
        limitMs: Long = 10 * 60 * 1000L,
    ) = EngineState(
        clock = baseClock(),
        pool = basePool(limitMs),
        phase = phase,
    )

    private fun createEngine(
        state: EngineState = baseState(),
        log: MutableList<String>? = null,
        history: List<RawSystemEvent> = emptyList(),
        reducers: List<ModuleReducer> = emptyList(),
    ): Triple<ProtectionEngine, FakeStateStore, Pair<FakeNotifier, FakeBlockEnforcer>> {
        val store = FakeStateStore(
            persisted = PersistedState(
                clockState = state.clock,
                poolState = state.pool,
                onboardingCompleted = state.phase == EnginePhase.ACTIVE,
                safeReplayFromWall = state.pool.cursor.safeReplayFromWall,
            ),
            log = log,
        )
        val notifier = FakeNotifier(log)
        val enforcer = FakeBlockEnforcer(log)
        val usageHistory = FakeUsageHistory(history, log)
        val engine = ProtectionEngine(
            initialState = state,
            stateStore = store,
            notifier = notifier,
            blockEnforcer = enforcer,
            usageHistory = usageHistory,
            moduleReducers = reducers,
        )
        return Triple(engine, store, notifier to enforcer)
    }

    private fun usageSession(startOffsetMs: Long, durationMs: Long): List<RawSystemEvent> {
        val start = WallMs(baseWall.epochMs + startOffsetMs)
        val end = WallMs(start.epochMs + durationMs)
        return listOf(
            RawSystemEvent.ActivityResumed(poolPkg, "MainActivity", start),
            RawSystemEvent.ActivityPaused(poolPkg, "MainActivity", end),
        )
    }

    @Test
    fun `ENG-01 events are processed sequentially in arrival order`() = runTest {
        val order = mutableListOf<String>()
        val recorder = object : ModuleReducer {
            override val name: String = "order-recorder"
            override fun reduce(state: EngineState, event: EngineEvent): Step<EngineState, Effect> {
                if (event is EngineEvent.Custom) {
                    order.add(event.name)
                }
                return Step(state)
            }
        }
        val (engine, _, _) = createEngine(reducers = listOf(recorder))
        engine.start(backgroundScope)
        engine.enqueue(EngineEvent.Custom("first"))
        engine.enqueue(EngineEvent.Custom("second"))
        engine.enqueue(EngineEvent.Custom("third"))
        engine.drain()
        assertEquals(listOf("first", "second", "third"), order)
    }

    @Test
    fun `ENG-02 snapshot is published after every event`() = runTest {
        val (engine, _, _) = createEngine()
        assertEquals(0L, engine.snapshots.value.processedEvents)
        engine.submit(EngineEvent.Time(TimeEvent.Tick(bootCount = 1, uptime = UptimeMs(11_000L))))
        assertEquals(1L, engine.snapshots.value.processedEvents)
        engine.submit(EngineEvent.ChangePolicy(newDailyLimitMs = 20 * 60 * 1000L))
        assertEquals(2L, engine.snapshots.value.processedEvents)
        assertEquals(20 * 60 * 1000L, engine.snapshots.value.pool.dailyLimitMs)
    }

    @Test
    fun `ENG-03 blockPolicy updates after every event and is readable synchronously`() = runTest {
        val (engine, _, _) = createEngine(state = baseState(limitMs = 60_000L))
        assertEquals(BlockVerdict.Allowed, engine.blockPolicy.evaluate(poolPkg))
        engine.submit(EngineEvent.Pool(PoolEvent.UsageBatch(usageSession(1_000L, 60_000L), zone)))
        val verdict = engine.blockPolicy.evaluate(poolPkg)
        assertTrue(verdict is BlockVerdict.Blocked)
        assertTrue((verdict as BlockVerdict.Blocked).reasons.contains(BlockReason.LimitReached))
    }

    @Test
    fun `ENG-04 pollIntervalMs adapts to enforcement mode`() = runTest {
        val (engine, _, _) = createEngine()
        engine.submit(EngineEvent.SignalsUpdated(accessibilityConnected = true, overlayAvailable = true))
        assertEquals(EnforcementMode.FULL, engine.snapshots.value.enforcementMode)
        assertEquals(5_000L, engine.snapshots.value.pollIntervalMs)

        engine.submit(EngineEvent.SignalsUpdated(accessibilityConnected = false, overlayAvailable = true))
        assertEquals(EnforcementMode.MINIMAL, engine.snapshots.value.enforcementMode)
        assertEquals(1_500L, engine.snapshots.value.pollIntervalMs)
    }

    @Test
    fun `ENG-05 repeated tick does not change clock or pool state`() = runTest {
        val (engine, _, _) = createEngine()
        val tick = EngineEvent.Time(TimeEvent.Tick(bootCount = 1, uptime = UptimeMs(15_000L)))
        engine.submit(tick)
        val afterFirstClock = engine.currentState.clock
        val afterFirstPool = engine.currentState.pool
        engine.submit(tick)
        assertEquals(afterFirstClock, engine.currentState.clock)
        assertEquals(afterFirstPool, engine.currentState.pool)
    }

    @Test
    fun `ENG-06 reducer exception triggers InternalFault degraded state and next tick clears it`() = runTest {
        var shouldThrow = true
        val flaky = object : ModuleReducer {
            override val name: String = "flaky"
            override fun reduce(state: EngineState, event: EngineEvent): Step<EngineState, Effect> {
                if (shouldThrow && event is EngineEvent.Custom) {
                    shouldThrow = false
                    throw IllegalStateException("boom")
                }
                return Step(state)
            }
        }
        val (engine, _, _) = createEngine(reducers = listOf(flaky))
        engine.submit(EngineEvent.Custom("explode"))
        assertTrue(engine.snapshots.value.internalFaultActive)
        assertTrue(
            engine.snapshots.value.blockReasons.contains(
                BlockReason.Degraded(DegradationReason.INTERNAL_ERROR),
            ),
        )
        assertTrue(engine.blockPolicy.evaluate(poolPkg) is BlockVerdict.Blocked)

        engine.submit(EngineEvent.Time(TimeEvent.Tick(bootCount = 1, uptime = UptimeMs(12_000L))))
        assertFalse(engine.snapshots.value.internalFaultActive)
        assertEquals(BlockVerdict.Allowed, engine.blockPolicy.evaluate(poolPkg))
    }

    @Test
    fun `ENG-07 critical changes are persisted before notify and showBlock effects`() = runTest {
        val log = mutableListOf<String>()
        val (engine, _, _) = createEngine(state = baseState(limitMs = 60_000L), log = log)
        engine.submit(EngineEvent.Pool(PoolEvent.UsageBatch(usageSession(1_000L, 60_000L), zone)))
        val commitIdx = log.indexOf("commit")
        val notifyIdx = log.indexOfFirst { it.startsWith("notify:") }
        val blockIdx = log.indexOf("showBlock")
        assertTrue(commitIdx >= 0, "Expected commit to be logged")
        assertTrue(notifyIdx > commitIdx, "Expected notify after commit, log=$log")
        assertTrue(blockIdx > commitIdx, "Expected showBlock after commit, log=$log")
    }

    @Test
    fun `ENG-08 one event produces one commit containing all changes`() = runTest {
        val (engine, store, _) = createEngine(state = baseState(limitMs = 60_000L))
        engine.submit(EngineEvent.Pool(PoolEvent.UsageBatch(usageSession(1_000L, 60_000L), zone)))
        assertEquals(1, store.commits.size)
        assertTrue(store.commits.single().poolState != null)
    }

    @Test
    fun `ENG-09 commit failure triggers fail-closed policy and marks retry`() = runTest {
        val (engine, store, _) = createEngine(state = baseState(limitMs = 60_000L))
        store.failNextCommit = true
        engine.submit(EngineEvent.Pool(PoolEvent.UsageBatch(usageSession(1_000L, 10_000L), zone)))
        assertTrue(engine.snapshots.value.pendingCommitRetry)
        assertTrue(engine.blockPolicy.evaluate(poolPkg) is BlockVerdict.Blocked)
        assertTrue(
            engine.snapshots.value.blockReasons.contains(
                BlockReason.Degraded(DegradationReason.STORE_CORRUPTED),
            ),
        )
    }

    @Test
    fun `ENG-10 startup runs load then boot then replays usage history`() = runTest {
        val log = mutableListOf<String>()
        val history = usageSession(startOffsetMs = 1_000L, durationMs = 30_000L)
        val (engine, store, _) = createEngine(log = log, history = history)
        engine.startup(
            TimeEvent.Boot(
                bootCount = 2,
                uptime = UptimeMs(5_000L),
                wall = WallMs(baseWall.epochMs + 60_000L),
                networkTime = WallMs(baseWall.epochMs + 60_000L),
                autoTimeEnabled = true,
                autoTimeZoneEnabled = true,
                zoneId = zone,
            ),
        )
        assertEquals(1, store.loadCount)
        assertEquals("load", log.first())
        assertTrue(log.any { it.startsWith("readSince:") })
        assertEquals(2, engine.currentState.clock.bootCount)
        assertEquals(30_000L, engine.snapshots.value.pool.usedMs)
    }

    @Test
    fun `ENG-11 and ENG-12 custom ModuleReducer plugs in and executes deterministically`() = runTest {
        val trace = mutableListOf<String>()
        val first = object : ModuleReducer {
            override val name: String = "alpha"
            override fun reduce(state: EngineState, event: EngineEvent): Step<EngineState, Effect> {
                trace.add(name)
                return Step(state)
            }
        }
        val second = object : ModuleReducer {
            override val name: String = "beta"
            override fun reduce(state: EngineState, event: EngineEvent): Step<EngineState, Effect> {
                trace.add(name)
                return Step(state)
            }
        }
        val (engine, _, _) = createEngine(reducers = listOf(first, second))
        engine.submit(EngineEvent.Custom("ping"))
        assertEquals(listOf("alpha", "beta"), trace)
        assertEquals(listOf("alpha", "beta"), engine.executedReducerNames)
    }

    @Test
    fun `ENG-13 ChangePolicy updates daily limit through engine`() = runTest {
        val (engine, store, _) = createEngine(state = baseState(limitMs = 60_000L))
        engine.submit(EngineEvent.ChangePolicy(newDailyLimitMs = 120_000L))
        assertEquals(120_000L, engine.currentState.pool.dailyLimitMs)
        assertEquals(120_000L, store.commits.last().dailyLimitMs)
    }

    @Test
    fun `ENG-14 and ENG-15 onboarding phase ticks without blocking until CompleteOnboarding`() = runTest {
        val (engine, store, _) = createEngine(state = baseState(phase = EnginePhase.ONBOARDING, limitMs = 60_000L))
        engine.submit(EngineEvent.Pool(PoolEvent.UsageBatch(usageSession(1_000L, 60_000L), zone)))
        engine.submit(EngineEvent.Time(TimeEvent.Tick(bootCount = 1, uptime = UptimeMs(12_000L))))
        assertEquals(EnginePhase.ONBOARDING, engine.snapshots.value.phase)
        assertEquals(BlockVerdict.Allowed, engine.blockPolicy.evaluate(poolPkg))

        engine.submit(EngineEvent.CompleteOnboarding)
        assertEquals(EnginePhase.ACTIVE, engine.snapshots.value.phase)
        assertEquals(true, store.commits.last().onboardingCompleted)
        assertTrue(engine.blockPolicy.evaluate(poolPkg) is BlockVerdict.Blocked)
    }

    @Test
    fun `ENG-16 settingsGuardActive is false before onboarding and during open window`() = runTest {
        val (engine, _, _) = createEngine(state = baseState(phase = EnginePhase.ONBOARDING))
        assertFalse(engine.blockPolicy.settingsGuardActive)

        engine.submit(EngineEvent.CompleteOnboarding)
        assertTrue(engine.blockPolicy.settingsGuardActive)

        engine.submit(
            EngineEvent.SignalsUpdated(
                accessibilityConnected = true,
                overlayAvailable = true,
                settingsGuardWindowOpen = true,
            ),
        )
        assertFalse(engine.blockPolicy.settingsGuardActive)
    }

    @Test
    fun `ENG-17 enforcement mode resolves FULL MINIMAL NONE from signals`() = runTest {
        val (engine, _, _) = createEngine()
        engine.submit(EngineEvent.SignalsUpdated(accessibilityConnected = true, overlayAvailable = false))
        assertEquals(EnforcementMode.FULL, engine.blockPolicy.mode)

        engine.submit(EngineEvent.SignalsUpdated(accessibilityConnected = false, overlayAvailable = true))
        assertEquals(EnforcementMode.MINIMAL, engine.blockPolicy.mode)

        engine.submit(EngineEvent.SignalsUpdated(accessibilityConnected = false, overlayAvailable = false))
        assertEquals(EnforcementMode.NONE, engine.blockPolicy.mode)
    }

    @Test
    fun `ENG-18 threshold and degraded notifications fire once`() = runTest {
        val (engine, _, ports) = createEngine(state = baseState(limitMs = 60_000L))
        val notifier = ports.first
        engine.submit(EngineEvent.Pool(PoolEvent.UsageBatch(usageSession(1_000L, 60_000L), zone)))
        engine.submit(EngineEvent.Pool(PoolEvent.UsageBatch(emptyList(), zone)))
        assertEquals(1, notifier.notifications.count { it == NotificationKind.LIMIT_REACHED })

        val degraded = setOf(BlockReason.Degraded(DegradationReason.ACCESSIBILITY_OFF))
        engine.submit(EngineEvent.SignalsUpdated(accessibilityConnected = false, overlayAvailable = true, degradedReasons = degraded))
        engine.submit(EngineEvent.SignalsUpdated(accessibilityConnected = false, overlayAvailable = true, degradedReasons = degraded))
        assertEquals(1, notifier.notifications.count { it == NotificationKind.GUARD_DEGRADED })
    }

    @Test
    fun `ENG-19 day rollover hides block overlay and resets daily counter`() = runTest {
        val (engine, _, ports) = createEngine(state = baseState(limitMs = 60_000L))
        val enforcer = ports.second
        engine.submit(EngineEvent.Pool(PoolEvent.UsageBatch(usageSession(1_000L, 60_000L), zone)))
        assertTrue(engine.blockPolicy.evaluate(poolPkg) is BlockVerdict.Blocked)

        engine.submit(EngineEvent.Pool(PoolEvent.DayRolled(nextDay)))
        assertEquals(0L, engine.snapshots.value.pool.usedMs)
        assertEquals(BlockVerdict.Allowed, engine.blockPolicy.evaluate(poolPkg))
        assertTrue(enforcer.hideCount >= 1)
    }
}
