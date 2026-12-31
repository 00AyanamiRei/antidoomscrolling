package app.antidoomscrolling.time

import app.antidoomscrolling.common.result.DomainResult
import app.antidoomscrolling.common.time.DayId
import app.antidoomscrolling.common.time.TrustedInstant
import app.antidoomscrolling.common.time.UptimeMs
import app.antidoomscrolling.common.time.WallMs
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
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.ZoneId

@OptIn(ExperimentalKotest::class)
class TimeProperties {
    private val utc = ZoneId.of("UTC")
    private val baseEpoch = Instant.parse("2026-06-10T10:00:00Z").toEpochMilli()
    private val fixedConfig = PropTestConfig(seed = 20261229L, iterations = 100)

    private fun initialState(): TrustedClockState {
        val dayId = when (val result = DayId.parse("2026-06-10")) {
            is DomainResult.Success -> result.value
            is DomainResult.Failure -> throw AssertionError("Expected valid DayId, got ${result.error}")
        }
        return TrustedClockState(
            wallAnchor = WallMs(baseEpoch),
            uptimeAnchor = UptimeMs(0L),
            bootCount = 1,
            lastTrusted = TrustedInstant(baseEpoch),
            lastAccountedUptime = UptimeMs(0L),
            untrustedExitTrusted = null,
            lastKnownDayId = dayId,
            status = TimeStatus.Trusted,
            zoneId = utc,
        )
    }

    @Test
    @DisplayName("P-TIME-1: trusted never decreases across arbitrary tick and clock-change sequences")
    fun trustedNeverDecreases() {
        runBlocking {
            checkAll(
                fixedConfig,
                Arb.list(Arb.long(0L..3_600_000L), 1..20),
                Arb.list(Arb.long(-86_400_000L..86_400_000L), 1..20),
            ) { deltas, wallShifts ->
                var state = initialState()
                var uptime = 0L
                for (i in deltas.indices) {
                    uptime += deltas[i]
                    val prevTrusted = state.lastTrusted
                    val shift = wallShifts[i % wallShifts.size]
                    state = TimeReducer.reduce(
                        state,
                        TimeEvent.TimeChanged(
                            bootCount = state.bootCount,
                            uptime = UptimeMs(uptime),
                            wall = WallMs(baseEpoch + uptime + shift),
                            networkTime = null,
                            autoTimeEnabled = true,
                            autoTimeZoneEnabled = true,
                            zoneId = utc,
                        ),
                    ).state
                    assertTrue(state.lastTrusted >= prevTrusted)
                }
            }
        }
    }

    @Test
    @DisplayName("P-TIME-2: dayId never decreases across arbitrary tick and zone/wall sequences")
    fun dayIdNeverDecreases() {
        runBlocking {
            checkAll(
                fixedConfig,
                Arb.list(Arb.long(0L..43_200_000L), 1..20),
                Arb.list(Arb.boolean(), 1..20),
            ) { deltas, useWestZone ->
                var state = initialState()
                var uptime = 0L
                for (i in deltas.indices) {
                    uptime += deltas[i]
                    val prevDay = state.lastKnownDayId
                    val zone = if (useWestZone[i % useWestZone.size]) ZoneId.of("America/New_York") else ZoneId.of("Europe/Kyiv")
                    state = TimeReducer.reduce(
                        state,
                        TimeEvent.TimeChanged(
                            bootCount = state.bootCount,
                            uptime = UptimeMs(uptime),
                            wall = WallMs(baseEpoch + uptime),
                            networkTime = WallMs(baseEpoch + uptime),
                            autoTimeEnabled = true,
                            autoTimeZoneEnabled = true,
                            zoneId = zone,
                        ),
                    ).state
                    assertTrue(state.lastKnownDayId >= prevDay)
                }
            }
        }
    }

    @Test
    @DisplayName("P-TIME-3: repeating the same Tick leaves state unchanged")
    fun repeatingTickIsIdempotent() {
        runBlocking {
            checkAll(fixedConfig, Arb.long(0L..10_000_000L)) { uptimeMs ->
                val state = initialState()
                val afterFirst = TimeReducer.reduce(state, TimeEvent.Tick(state.bootCount, UptimeMs(uptimeMs))).state
                val afterSecond = TimeReducer.reduce(afterFirst, TimeEvent.Tick(afterFirst.bootCount, UptimeMs(uptimeMs))).state
                assertEquals(afterFirst, afterSecond)
            }
        }
    }

    @Test
    @DisplayName("P-TIME-4: without network confirmation, trusted does not jump ahead of uptime extrapolation by more than 5 minutes")
    fun withoutNetworkTrustedBoundedByFiveMinutesAhead() {
        runBlocking {
            checkAll(
                fixedConfig,
                Arb.list(Arb.long(0L..600_000L), 1..10),
                Arb.long(0L..86_400_000L),
            ) { deltas, forwardWallJump ->
                var state = initialState()
                var uptime = 0L
                for (delta in deltas) {
                    uptime += delta
                    val extrapolated = baseEpoch + uptime
                    state = TimeReducer.reduce(
                        state,
                        TimeEvent.TimeChanged(
                            bootCount = state.bootCount,
                            uptime = UptimeMs(uptime),
                            wall = WallMs(extrapolated + forwardWallJump),
                            networkTime = null,
                            autoTimeEnabled = true,
                            autoTimeZoneEnabled = true,
                            zoneId = utc,
                        ),
                    ).state
                    val maxAllowed = extrapolated + ReAnchorPolicy.FORWARD_JUMP_THRESHOLD_MS
                    assertTrue(state.lastTrusted.epochMs <= maxAllowed)
                }
            }
        }
    }
}
