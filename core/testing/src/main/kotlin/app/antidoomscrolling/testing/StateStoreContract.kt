package app.antidoomscrolling.testing

import app.antidoomscrolling.application.ports.PersistedState
import app.antidoomscrolling.application.ports.StateDelta
import app.antidoomscrolling.application.ports.StateStore
import app.antidoomscrolling.common.result.DomainResult
import app.antidoomscrolling.common.time.DayId
import app.antidoomscrolling.common.time.TrustedInstant
import app.antidoomscrolling.common.time.UptimeMs
import app.antidoomscrolling.common.time.WallMs
import app.antidoomscrolling.pool.PoolState
import app.antidoomscrolling.pool.UsageCursor
import app.antidoomscrolling.time.TimeStatus
import app.antidoomscrolling.time.TrustedClockState
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.ZoneOffset

abstract class StateStoreContract {
    protected abstract fun createStore(initial: PersistedState): StateStore

    protected fun sampleState(): PersistedState {
        val baseWall = WallMs(1_767_225_600_000L)
        val day = (DayId.of(2026, 1, 1) as DomainResult.Success).value
        val clock = TrustedClockState(
            wallAnchor = baseWall,
            uptimeAnchor = UptimeMs(1_000L),
            bootCount = 1,
            lastTrusted = TrustedInstant(baseWall.epochMs),
            lastAccountedUptime = UptimeMs(1_000L),
            untrustedExitTrusted = null,
            lastKnownDayId = day,
            status = TimeStatus.Trusted,
            zoneId = ZoneOffset.UTC,
        )
        val pool = PoolState(
            currentDayId = day,
            poolPackages = setOf("com.example.video"),
            dailyLimitMs = 60_000L,
            cursor = UsageCursor(lastProcessedWall = baseWall, safeReplayFromWall = baseWall),
        )
        return PersistedState(
            clockState = clock,
            poolState = pool,
            onboardingCompleted = false,
            safeReplayFromWall = baseWall,
        )
    }

    @Test
    fun `load returns initial persisted state`() = runTest {
        val initial = sampleState()
        val store = createStore(initial)
        val loaded = store.load()
        assertTrue(loaded is DomainResult.Success)
        assertEquals(initial, (loaded as DomainResult.Success).value)
    }

    @Test
    fun `commit persists onboarding and updated pool state atomically`() = runTest {
        val initial = sampleState()
        val store = createStore(initial)
        val updatedPool = initial.poolState.copy(dailyLimitMs = 120_000L)
        val delta = StateDelta(
            poolState = updatedPool,
            onboardingCompleted = true,
            dailyLimitMs = 120_000L,
        )
        assertTrue(store.commit(delta) is DomainResult.Success)
        val reloaded = (store.load() as DomainResult.Success).value
        assertEquals(true, reloaded.onboardingCompleted)
        assertEquals(120_000L, reloaded.poolState.dailyLimitMs)
    }
}
