package app.antidoomscrolling.application

import app.antidoomscrolling.application.engine.BlockVerdict
import app.antidoomscrolling.application.engine.EngineEvent
import app.antidoomscrolling.application.engine.EnginePhase
import app.antidoomscrolling.application.engine.EngineState
import app.antidoomscrolling.application.engine.ProtectionEngine
import app.antidoomscrolling.application.ports.PersistedState
import app.antidoomscrolling.common.block.BlockReason
import app.antidoomscrolling.common.block.DegradationReason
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
import io.kotest.common.ExperimentalKotest
import io.kotest.property.Arb
import io.kotest.property.PropTestConfig
import io.kotest.property.arbitrary.boolean
import io.kotest.property.arbitrary.list
import io.kotest.property.arbitrary.long
import io.kotest.property.checkAll
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.ZoneOffset

@OptIn(ExperimentalKotest::class)
class ProtectionEngineProperties {
    private val zone = ZoneOffset.UTC
    private val baseWall = WallMs(1_767_225_600_000L)
    private val baseDay = (DayId.of(2026, 1, 1) as DomainResult.Success).value
    private val poolPkg = "com.example.video"
    private val propConfig = PropTestConfig(seed = 20261229L, iterations = 100)

    private fun initialState(limitMs: Long = 60_000L) = EngineState(
        clock = TrustedClockState(
            wallAnchor = baseWall,
            uptimeAnchor = UptimeMs(1_000L),
            bootCount = 1,
            lastTrusted = TrustedInstant(baseWall.epochMs),
            lastAccountedUptime = UptimeMs(1_000L),
            untrustedExitTrusted = null,
            lastKnownDayId = baseDay,
            status = TimeStatus.Trusted,
            zoneId = zone,
        ),
        pool = PoolState(
            currentDayId = baseDay,
            poolPackages = setOf(poolPkg),
            dailyLimitMs = limitMs,
            cursor = UsageCursor(lastProcessedWall = baseWall, safeReplayFromWall = baseWall),
        ),
        phase = EnginePhase.ACTIVE,
    )

    private fun newEngine(limitMs: Long): ProtectionEngine {
        val state = initialState(limitMs)
        return ProtectionEngine(
            initialState = state,
            stateStore = FakeStateStore(PersistedState(state.clock, state.pool, onboardingCompleted = true)),
            notifier = FakeNotifier(),
            blockEnforcer = FakeBlockEnforcer(),
            usageHistory = FakeUsageHistory(),
        )
    }

    @Test
    fun `P-ENG-1 engine never returns Allowed when limit reached or degraded`() {
        runBlocking {
            checkAll(
                propConfig,
                Arb.long(1_000L..120_000L),
                Arb.boolean(),
            ) { extraMs, degraded ->
                val engine = newEngine(limitMs = 60_000L)
                val start = WallMs(baseWall.epochMs + 1_000L)
                val end = WallMs(start.epochMs + 60_000L + extraMs)
                engine.submit(
                    EngineEvent.Pool(
                        PoolEvent.UsageBatch(
                            events = listOf(
                                RawSystemEvent.ActivityResumed(poolPkg, "Main", start),
                                RawSystemEvent.ActivityPaused(poolPkg, "Main", end),
                            ),
                            zoneId = zone,
                        ),
                    ),
                )
                if (degraded) {
                    engine.submit(
                        EngineEvent.SignalsUpdated(
                            accessibilityConnected = false,
                            overlayAvailable = true,
                            degradedReasons = setOf(BlockReason.Degraded(DegradationReason.ACCESSIBILITY_OFF)),
                        ),
                    )
                }
                assertTrue(engine.blockPolicy.evaluate(poolPkg) is BlockVerdict.Blocked)
            }
        }
    }

    @Test
    fun `P-ENG-2 replaying same event sequence produces identical state`() {
        runBlocking {
            checkAll(propConfig, Arb.list(Arb.long(1_000L..30_000L), 1..10)) { deltas ->
                val e1 = newEngine(limitMs = 120_000L)
                val e2 = newEngine(limitMs = 120_000L)
                var uptime = 1_000L
                for (d in deltas) {
                    uptime += d
                    val ev = EngineEvent.Time(TimeEvent.Tick(bootCount = 1, uptime = UptimeMs(uptime)))
                    e1.submit(ev)
                    e2.submit(ev)
                }
                assertEquals(e1.currentState, e2.currentState)
                assertEquals(e1.snapshots.value, e2.snapshots.value)
            }
        }
    }
}
