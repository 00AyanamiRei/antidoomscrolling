package app.antidoomscrolling.pool

import app.antidoomscrolling.common.result.DomainResult
import app.antidoomscrolling.common.time.DayId
import app.antidoomscrolling.common.time.TrustedInstant
import app.antidoomscrolling.common.time.WallMs
import io.kotest.common.ExperimentalKotest
import io.kotest.property.Arb
import io.kotest.property.PropTestConfig
import io.kotest.property.arbitrary.list
import io.kotest.property.arbitrary.long
import io.kotest.property.checkAll
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.ZoneId

@OptIn(ExperimentalKotest::class)
class PoolProperties {
    private val utc = ZoneId.of("UTC")
    private val yt = "com.google.android.youtube"
    private val baseMs = Instant.parse("2026-06-10T10:00:00Z").toEpochMilli()
    private val fixedConfig = PropTestConfig(seed = 20261229L, iterations = 100)

    private fun initialState(): PoolState {
        val day = when (val r = DayId.parse("2026-06-10")) {
            is DomainResult.Success -> r.value
            is DomainResult.Failure -> throw AssertionError("Invalid DayId")
        }
        return PoolState(currentDayId = day, poolPackages = setOf(yt))
    }

    @Test
    @DisplayName("P-POOL-1: sum of closed sessions equals pool usage")
    fun sumOfClosedSessionsEqualsUsedToday() {
        runBlocking {
            checkAll(fixedConfig, Arb.list(Arb.long(1_000L..600_000L), 1..15)) { durations ->
                val events = mutableListOf<RawSystemEvent>()
                var cursor = baseMs
                for (d in durations) {
                    events.add(RawSystemEvent.ActivityResumed(yt, "Main", WallMs(cursor)))
                    cursor += d
                    events.add(RawSystemEvent.ActivityPaused(yt, "Main", WallMs(cursor)))
                    cursor += 1_000L
                }
                val state = PoolReducer.reduce(initialState(), PoolEvent.UsageBatch(events, utc)).state
                assertEquals(state.closedSessions.sumOf { it.durationMs }, state.usedTodayMs)
                assertEquals(durations.sum(), state.usedTodayMs)
            }
        }
    }

    @Test
    @DisplayName("P-POOL-2: event order inside a batch does not affect result after sorting")
    fun batchOrderDoesNotAffectResult() {
        runBlocking {
            checkAll(fixedConfig, Arb.list(Arb.long(1_000L..300_000L), 1..10)) { durations ->
                val ordered = mutableListOf<RawSystemEvent>()
                var cursor = baseMs
                for (d in durations) {
                    ordered.add(RawSystemEvent.ActivityResumed(yt, "Main", WallMs(cursor)))
                    cursor += d
                    ordered.add(RawSystemEvent.ActivityPaused(yt, "Main", WallMs(cursor)))
                    cursor += 500L
                }
                val reversed = ordered.asReversed()
                val s1 = PoolReducer.reduce(initialState(), PoolEvent.UsageBatch(ordered, utc)).state
                val s2 = PoolReducer.reduce(initialState(), PoolEvent.UsageBatch(reversed, utc)).state
                assertEquals(s1.usedTodayMs, s2.usedTodayMs)
                assertEquals(s1.closedSessions, s2.closedSessions)
            }
        }
    }

    @Test
    @DisplayName("P-POOL-3: applying the same UsageBatch twice is idempotent")
    fun reapplyingBatchIsIdempotent() {
        runBlocking {
            checkAll(fixedConfig, Arb.list(Arb.long(1_000L..300_000L), 1..10)) { durations ->
                val events = mutableListOf<RawSystemEvent>()
                var cursor = baseMs
                for (d in durations) {
                    events.add(RawSystemEvent.ActivityResumed(yt, "Main", WallMs(cursor)))
                    cursor += d
                    events.add(RawSystemEvent.ActivityPaused(yt, "Main", WallMs(cursor)))
                    cursor += 500L
                }
                val batch = PoolEvent.UsageBatch(events, utc)
                val first = PoolReducer.reduce(initialState(), batch).state
                val second = PoolReducer.reduce(first, batch).state
                assertEquals(first.closedSessions, second.closedSessions)
                assertEquals(first.usedTodayMs, second.usedTodayMs)
            }
        }
    }

    @Test
    @DisplayName("P-POOL-4: no normalized session ever has negative duration")
    fun noSessionHasNegativeDuration() {
        runBlocking {
            checkAll(fixedConfig, Arb.long(-86_400_000L..86_400_000L)) { deltaMs ->
                val start = TrustedInstant(baseMs)
                val end = TrustedInstant(baseMs + deltaMs)
                val sessions = SessionSplitter.splitAndNormalize(yt, start, end, utc)
                assertTrue(sessions.all { it.durationMs >= 0L })
            }
        }
    }
}
