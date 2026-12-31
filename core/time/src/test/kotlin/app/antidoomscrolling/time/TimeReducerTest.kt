package app.antidoomscrolling.time

import app.antidoomscrolling.common.result.DomainResult
import app.antidoomscrolling.common.time.DayId
import app.antidoomscrolling.common.time.TrustedInstant
import app.antidoomscrolling.common.time.UptimeMs
import app.antidoomscrolling.common.time.WallMs
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.ZoneId

class TimeReducerTest {
    private val min = 60_000L
    private val hour = 60 * min
    private val utc = ZoneId.of("UTC")
    private val baseEpoch = Instant.parse("2026-06-10T10:00:00Z").toEpochMilli()

    private fun requireDayId(raw: String): DayId = when (val result = DayId.parse(raw)) {
        is DomainResult.Success -> result.value
        is DomainResult.Failure -> throw AssertionError("Expected valid DayId for '$raw', got ${result.error}")
    }

    private fun initialState(
        wallAnchorMs: Long = baseEpoch,
        uptimeAnchorMs: Long = 10_000L,
        bootCount: Int = 5,
        lastTrustedMs: Long = wallAnchorMs,
        lastAccountedUptimeMs: Long = uptimeAnchorMs,
        untrustedExitTrusted: TrustedInstant? = null,
        dayId: String = "2026-06-10",
        status: TimeStatus = TimeStatus.Trusted,
    ): TrustedClockState = TrustedClockState(
        wallAnchor = WallMs(wallAnchorMs),
        uptimeAnchor = UptimeMs(uptimeAnchorMs),
        bootCount = bootCount,
        lastTrusted = TrustedInstant(lastTrustedMs),
        lastAccountedUptime = UptimeMs(lastAccountedUptimeMs),
        untrustedExitTrusted = untrustedExitTrusted,
        lastKnownDayId = requireDayId(dayId),
        status = status,
        zoneId = utc,
    )

    @Test
    @DisplayName("TIME-01: within the same boot, trusted equals wallAnchor + (uptimeNow - uptimeAnchor)")
    fun sameBootComputesTrustedFromAnchorAndUptimeDelta() {
        val state = initialState(wallAnchorMs = baseEpoch, uptimeAnchorMs = 10_000L, bootCount = 5)
        val trusted = TimeReducer.computeTrusted(state, UptimeMs(70_000L), bootCount = 5)

        assertEquals(TrustedInstant(baseEpoch + 60_000L), trusted)
    }

    @Test
    @DisplayName("TIME-02: forward system clock jump without BOOT_COUNT change and without network is ignored")
    fun forwardClockJumpSameBootWithoutNetworkIgnored() {
        val state = initialState()
        val step = TimeReducer.reduce(
            state,
            TimeEvent.TimeChanged(
                bootCount = state.bootCount,
                uptime = UptimeMs(10_000L + min),
                wall = WallMs(baseEpoch + 2 * hour),
                networkTime = null,
                autoTimeEnabled = true,
                autoTimeZoneEnabled = true,
                zoneId = utc,
            ),
        )

        assertEquals(state.wallAnchor, step.state.wallAnchor)
        assertEquals(TrustedInstant(baseEpoch + min), step.state.lastTrusted)
    }

    @Test
    @DisplayName("TIME-03: backward system clock jump without BOOT_COUNT change is ignored")
    fun backwardClockJumpSameBootIgnored() {
        val state = initialState()
        val step = TimeReducer.reduce(
            state,
            TimeEvent.TimeChanged(
                bootCount = state.bootCount,
                uptime = UptimeMs(10_000L + min),
                wall = WallMs(baseEpoch - 2 * hour),
                networkTime = null,
                autoTimeEnabled = true,
                autoTimeZoneEnabled = true,
                zoneId = utc,
            ),
        )

        assertEquals(state.wallAnchor, step.state.wallAnchor)
        assertEquals(TrustedInstant(baseEpoch + min), step.state.lastTrusted)
    }

    @Test
    @DisplayName("TIME-04: trusted is never less than lastTrusted")
    fun trustedNeverDropsBelowLastTrusted() {
        val state = initialState(
            wallAnchorMs = baseEpoch,
            uptimeAnchorMs = 10_000L,
            lastTrustedMs = baseEpoch + 5 * min,
            lastAccountedUptimeMs = 10_000L + 5 * min,
        )
        val trusted = TimeReducer.computeTrusted(state, UptimeMs(10_000L + min), bootCount = state.bootCount)

        assertTrue(trusted >= state.lastTrusted)
    }

    @Test
    @DisplayName("TIME-05: lastTrusted updates on every Tick and time event")
    fun lastTrustedUpdatesOnTickAndTimeEvent() {
        val state = initialState()
        val afterTick = TimeReducer.reduce(
            state,
            TimeEvent.Tick(bootCount = state.bootCount, uptime = UptimeMs(10_000L + min)),
        ).state
        assertEquals(TrustedInstant(baseEpoch + min), afterTick.lastTrusted)

        val afterTime = TimeReducer.reduce(
            afterTick,
            TimeEvent.TimeChanged(
                bootCount = state.bootCount,
                uptime = UptimeMs(10_000L + 2 * min),
                wall = WallMs(baseEpoch + 2 * min),
                networkTime = WallMs(baseEpoch + 2 * min),
                autoTimeEnabled = true,
                autoTimeZoneEnabled = true,
                zoneId = utc,
            ),
        ).state
        assertEquals(TrustedInstant(baseEpoch + 2 * min), afterTime.lastTrusted)
    }

    @Test
    @DisplayName("TIME-06: AUTO_TIME = 0 transitions status to UNTRUSTED")
    fun autoTimeDisabledGivesUntrusted() {
        val state = initialState()
        val next = TimeReducer.reduce(
            state,
            TimeEvent.AutoTimeChanged(
                bootCount = state.bootCount,
                uptime = UptimeMs(10_000L + min),
                autoTimeEnabled = false,
                autoTimeZoneEnabled = true,
                zoneId = utc,
            ),
        ).state

        val untrusted = assertInstanceOf(TimeStatus.Untrusted::class.java, next.status)
        assertEquals(UntrustedReason.AUTO_TIME_OFF, untrusted.reason)
    }

    @Test
    @DisplayName("TIME-07: AUTO_TIME_ZONE = 0 transitions status to UNTRUSTED")
    fun autoTimeZoneDisabledGivesUntrusted() {
        val state = initialState()
        val next = TimeReducer.reduce(
            state,
            TimeEvent.AutoTimeChanged(
                bootCount = state.bootCount,
                uptime = UptimeMs(10_000L + min),
                autoTimeEnabled = true,
                autoTimeZoneEnabled = false,
                zoneId = utc,
            ),
        ).state

        val untrusted = assertInstanceOf(TimeStatus.Untrusted::class.java, next.status)
        assertEquals(UntrustedReason.AUTO_TIME_ZONE_OFF, untrusted.reason)
    }

    @Test
    @DisplayName("TIME-08: while UNTRUSTED, trusted and lastTrusted grow only from uptime")
    fun whileUntrustedClockGrowsOnlyFromUptime() {
        val state = initialState(status = TimeStatus.Untrusted(UntrustedReason.AUTO_TIME_OFF))
        val next = TimeReducer.reduce(
            state,
            TimeEvent.TimeChanged(
                bootCount = state.bootCount,
                uptime = UptimeMs(10_000L + 3 * min),
                wall = WallMs(baseEpoch + 24 * hour),
                networkTime = WallMs(baseEpoch + 24 * hour),
                autoTimeEnabled = false,
                autoTimeZoneEnabled = true,
                zoneId = utc,
            ),
        ).state

        assertEquals(TrustedInstant(baseEpoch + 3 * min), next.lastTrusted)
        assertEquals(state.wallAnchor, next.wallAnchor)
    }

    @Test
    @DisplayName("TIME-09: exiting UNTRUSTED records untrustedExitTrusted in trusted time")
    fun exitingUntrustedRecordsExitTimestamp() {
        val state = initialState(status = TimeStatus.Untrusted(UntrustedReason.AUTO_TIME_OFF))
        val next = TimeReducer.reduce(
            state,
            TimeEvent.AutoTimeChanged(
                bootCount = state.bootCount,
                uptime = UptimeMs(10_000L + 2 * min),
                autoTimeEnabled = true,
                autoTimeZoneEnabled = true,
                zoneId = utc,
            ),
        ).state

        assertEquals(TimeStatus.Trusted, next.status)
        assertNotNull(next.untrustedExitTrusted)
        assertEquals(TrustedInstant(baseEpoch + 2 * min), next.untrustedExitTrusted)
    }

    @Test
    @DisplayName("TIME-17: after reboot with nowWall < lastTrusted, anchor uses lastTrusted and extrapolates by uptime")
    fun rebootWithBackwardWallAnchorsAtLastTrusted() {
        val state = initialState(bootCount = 5, lastTrustedMs = baseEpoch + hour)
        val afterBoot = TimeReducer.reduce(
            state,
            TimeEvent.Boot(
                bootCount = 6,
                uptime = UptimeMs(30_000L),
                wall = WallMs(baseEpoch - 24 * hour),
                networkTime = null,
                autoTimeEnabled = true,
                autoTimeZoneEnabled = true,
                zoneId = utc,
            ),
        ).state

        assertEquals(WallMs(baseEpoch + hour), afterBoot.wallAnchor)
        assertEquals(TrustedInstant(baseEpoch + hour), afterBoot.lastTrusted)
    }

    @Test
    @DisplayName("TIME-18: when network time arrives after long shutdown, trusted catches up to real time")
    fun networkTimeCatchUpAfterLongShutdown() {
        val state = initialState(bootCount = 5, lastTrustedMs = baseEpoch)
        val afterOfflineBoot = TimeReducer.reduce(
            state,
            TimeEvent.Boot(
                bootCount = 6,
                uptime = UptimeMs(10_000L),
                wall = WallMs(baseEpoch + 48 * hour),
                networkTime = null,
                autoTimeEnabled = true,
                autoTimeZoneEnabled = true,
                zoneId = utc,
            ),
        ).state
        assertEquals(TrustedInstant(baseEpoch), afterOfflineBoot.lastTrusted)

        val realNow = WallMs(baseEpoch + 48 * hour + 5 * min)
        val afterNetwork = TimeReducer.reduce(
            afterOfflineBoot,
            TimeEvent.TimeChanged(
                bootCount = 6,
                uptime = UptimeMs(10_000L + 5 * min),
                wall = realNow,
                networkTime = realNow,
                autoTimeEnabled = true,
                autoTimeZoneEnabled = true,
                zoneId = utc,
            ),
        ).state

        assertEquals(TrustedInstant(realNow.epochMs), afterNetwork.lastTrusted)
    }

    @Test
    @DisplayName("TIME-19: bypass scenario (AUTO_TIME off, jump forward, AUTO_TIME on offline, cooldown + drift check) does not advance day")
    fun bypassScenarioOfflineJumpDoesNotAdvanceDay() {
        val lateEvening = Instant.parse("2026-06-10T23:50:00Z").toEpochMilli()
        var state = initialState(wallAnchorMs = lateEvening, dayId = "2026-06-10")

        state = TimeReducer.reduce(
            state,
            TimeEvent.AutoTimeChanged(state.bootCount, UptimeMs(10_000L + min), false, true, utc),
        ).state
        state = TimeReducer.reduce(
            state,
            TimeEvent.TimeChanged(
                state.bootCount,
                UptimeMs(10_000L + 2 * min),
                WallMs(lateEvening + 2 * hour),
                networkTime = null,
                autoTimeEnabled = false,
                autoTimeZoneEnabled = true,
                zoneId = utc,
            ),
        ).state
        state = TimeReducer.reduce(
            state,
            TimeEvent.AutoTimeChanged(state.bootCount, UptimeMs(10_000L + 3 * min), true, true, utc),
        ).state
        state = TimeReducer.reduce(
            state,
            TimeEvent.DriftCheck(
                state.bootCount,
                UptimeMs(10_000L + 6 * min),
                WallMs(lateEvening + 2 * hour + 3 * min),
                networkTime = null,
                autoTimeEnabled = true,
                autoTimeZoneEnabled = true,
                zoneId = utc,
            ),
        ).state

        assertEquals(requireDayId("2026-06-10"), state.lastKnownDayId)
    }

    @Test
    @DisplayName("TIME-20: tick delta equals uptimeNow - lastAccountedUptime")
    fun tickDeltaEqualsUptimeDifference() {
        val state = initialState(uptimeAnchorMs = 10_000L, lastAccountedUptimeMs = 10_000L)
        val next = TimeReducer.reduce(state, TimeEvent.Tick(state.bootCount, UptimeMs(70_000L))).state

        assertEquals(60_000L, next.lastUptimeDeltaMs)
        assertEquals(UptimeMs(70_000L), next.lastAccountedUptime)
    }

    @Test
    @DisplayName("TIME-21: repeated Tick with the same uptime changes nothing")
    fun repeatedTickWithSameUptimeIsIdempotent() {
        val state = initialState(uptimeAnchorMs = 10_000L, lastAccountedUptimeMs = 70_000L, lastTrustedMs = baseEpoch + min)
        val step = TimeReducer.reduce(state, TimeEvent.Tick(state.bootCount, UptimeMs(70_000L)))

        assertEquals(state, step.state)
        assertTrue(step.effects.isEmpty())
    }

    @Test
    @DisplayName("TIME-22: after reboot lastAccountedUptime resets to 0 so boot-to-first-tick uptime is counted")
    fun afterRebootLastAccountedUptimeResetsToZero() {
        val state = initialState(bootCount = 5, lastAccountedUptimeMs = 500_000L)
        val afterBoot = TimeReducer.reduce(
            state,
            TimeEvent.Boot(
                bootCount = 6,
                uptime = UptimeMs(45_000L),
                wall = WallMs(baseEpoch + min),
                networkTime = WallMs(baseEpoch + min),
                autoTimeEnabled = true,
                autoTimeZoneEnabled = true,
                zoneId = utc,
            ),
        ).state

        assertEquals(6, afterBoot.bootCount)
        assertEquals(UptimeMs(45_000L), afterBoot.lastAccountedUptime)
        assertEquals(45_000L, afterBoot.lastUptimeDeltaMs)
    }

    @Test
    @DisplayName("TIME-23: uptime from previous bootCount is never compared against current bootCount")
    fun uptimeFromPreviousBootCountIsNotCompared() {
        val state = initialState(bootCount = 5, uptimeAnchorMs = 500_000L, lastAccountedUptimeMs = 500_000L)
        val afterTick = TimeReducer.reduce(state, TimeEvent.Tick(bootCount = 6, uptime = UptimeMs(20_000L))).state

        assertEquals(state.lastTrusted, afterTick.lastTrusted)
        assertEquals(0L, afterTick.lastUptimeDeltaMs)
    }
}
