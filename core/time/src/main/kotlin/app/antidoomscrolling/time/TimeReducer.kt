package app.antidoomscrolling.time

import app.antidoomscrolling.common.audit.AuditEvent
import app.antidoomscrolling.common.audit.TimeJumpDirection
import app.antidoomscrolling.common.engine.Effect
import app.antidoomscrolling.common.engine.Step
import app.antidoomscrolling.common.time.TrustedInstant
import app.antidoomscrolling.common.time.UptimeMs
import app.antidoomscrolling.common.time.WallMs
import java.time.ZoneId

object TimeReducer {
    fun reduce(state: TrustedClockState, event: TimeEvent): Step<TrustedClockState, Effect> = when (event) {
        is TimeEvent.Tick -> handleTick(state, event)
        is TimeEvent.AutoTimeChanged -> handleAutoTimeChanged(state, event)
        is TimeEvent.Boot -> handleReAnchor(
            state = state,
            bootCount = event.bootCount,
            uptime = event.uptime,
            wall = event.wall,
            networkTime = event.networkTime,
            autoTimeEnabled = event.autoTimeEnabled,
            autoTimeZoneEnabled = event.autoTimeZoneEnabled,
            zoneId = event.zoneId,
            forceReboot = true,
        )
        is TimeEvent.TimeChanged -> handleReAnchor(
            state = state,
            bootCount = event.bootCount,
            uptime = event.uptime,
            wall = event.wall,
            networkTime = event.networkTime,
            autoTimeEnabled = event.autoTimeEnabled,
            autoTimeZoneEnabled = event.autoTimeZoneEnabled,
            zoneId = event.zoneId,
            forceReboot = false,
        )
        is TimeEvent.DriftCheck -> handleReAnchor(
            state = state,
            bootCount = event.bootCount,
            uptime = event.uptime,
            wall = event.wall,
            networkTime = event.networkTime,
            autoTimeEnabled = event.autoTimeEnabled,
            autoTimeZoneEnabled = event.autoTimeZoneEnabled,
            zoneId = event.zoneId,
            forceReboot = false,
        )
    }

    fun computeTrusted(
        state: TrustedClockState,
        uptimeNow: UptimeMs,
        bootCount: Int,
    ): TrustedInstant {
        if (bootCount != state.bootCount) {
            return state.lastTrusted
        }
        val extrapolatedMs = state.wallAnchor.epochMs + (uptimeNow.value - state.uptimeAnchor.value)
        return TrustedInstant(maxOf(state.lastTrusted.epochMs, extrapolatedMs))
    }

    private fun handleTick(
        state: TrustedClockState,
        event: TimeEvent.Tick,
    ): Step<TrustedClockState, Effect> {
        if (event.bootCount != state.bootCount) {
            return Step(state.copy(lastUptimeDeltaMs = 0L), emptyList())
        }
        if (event.uptime == state.lastAccountedUptime) {
            return Step(state, emptyList())
        }
        val deltaMs = (event.uptime.value - state.lastAccountedUptime.value).coerceAtLeast(0L)
        val trusted = computeTrusted(state, event.uptime, event.bootCount)
        val newDay = DayBoundary.resolveDayId(trusted, state.zoneId, state.lastKnownDayId)
        val effects = buildList {
            if (newDay > state.lastKnownDayId) {
                add(Effect.Audit(AuditEvent.DayRolled(state.lastKnownDayId, newDay)))
            }
        }
        val next = state.copy(
            lastTrusted = trusted,
            lastAccountedUptime = event.uptime,
            lastKnownDayId = newDay,
            lastUptimeDeltaMs = deltaMs,
        )
        return Step(next, effects)
    }

    private fun handleAutoTimeChanged(
        state: TrustedClockState,
        event: TimeEvent.AutoTimeChanged,
    ): Step<TrustedClockState, Effect> {
        val sameBoot = event.bootCount == state.bootCount
        val trusted = computeTrusted(state, event.uptime, event.bootCount)
        val deltaMs = if (sameBoot) (event.uptime.value - state.lastAccountedUptime.value).coerceAtLeast(0L) else 0L
        val newStatus = resolveStatus(event.autoTimeEnabled, event.autoTimeZoneEnabled)
        val newExit = if (state.status is TimeStatus.Untrusted && newStatus is TimeStatus.Trusted) {
            trusted
        } else {
            state.untrustedExitTrusted
        }
        val newDay = DayBoundary.resolveDayId(trusted, event.zoneId, state.lastKnownDayId)
        val effects = buildList {
            if (newDay > state.lastKnownDayId) {
                add(Effect.Audit(AuditEvent.DayRolled(state.lastKnownDayId, newDay)))
            }
        }
        val next = state.copy(
            lastTrusted = trusted,
            lastAccountedUptime = if (sameBoot) event.uptime else state.lastAccountedUptime,
            untrustedExitTrusted = newExit,
            lastKnownDayId = newDay,
            status = newStatus,
            zoneId = event.zoneId,
            lastUptimeDeltaMs = deltaMs,
        )
        return Step(next, effects)
    }

    private fun handleReAnchor(
        state: TrustedClockState,
        bootCount: Int,
        uptime: UptimeMs,
        wall: WallMs,
        networkTime: WallMs?,
        autoTimeEnabled: Boolean,
        autoTimeZoneEnabled: Boolean,
        zoneId: ZoneId,
        forceReboot: Boolean,
    ): Step<TrustedClockState, Effect> {
        val isReboot = forceReboot || bootCount != state.bootCount
        val extrapolated = if (isReboot) state.lastTrusted else computeTrusted(state, uptime, bootCount)
        val deltaMs = if (isReboot) {
            uptime.value.coerceAtLeast(0L)
        } else {
            (uptime.value - state.lastAccountedUptime.value).coerceAtLeast(0L)
        }
        val newStatus = resolveStatus(autoTimeEnabled, autoTimeZoneEnabled)
        val newExit = if (state.status is TimeStatus.Untrusted && newStatus is TimeStatus.Trusted) {
            extrapolated
        } else {
            state.untrustedExitTrusted
        }

        val decision = ReAnchorPolicy.evaluate(
            extrapolatedTrusted = extrapolated,
            lastTrusted = state.lastTrusted,
            candidateWall = wall,
            networkTime = networkTime,
            autoTimeEnabled = autoTimeEnabled,
            autoTimeZoneEnabled = autoTimeZoneEnabled,
            untrustedExitTrusted = newExit,
            isReboot = isReboot,
        )

        val effects = mutableListOf<Effect>()
        val newWallAnchor: WallMs
        val newUptimeAnchor: UptimeMs
        val newTrusted: TrustedInstant

        when (decision) {
            is ReAnchorDecision.Accept -> {
                if (!isReboot && wall.epochMs < extrapolated.epochMs) {
                    newWallAnchor = state.wallAnchor
                    newUptimeAnchor = state.uptimeAnchor
                    newTrusted = extrapolated
                    effects.add(
                        Effect.Audit(
                            AuditEvent.TimeJumpIgnored(
                                TimeJumpDirection.BACKWARD,
                                extrapolated.epochMs - wall.epochMs,
                            ),
                        ),
                    )
                } else {
                    newWallAnchor = decision.newWallAnchor
                    newUptimeAnchor = uptime
                    newTrusted = TrustedInstant(maxOf(state.lastTrusted.epochMs, newWallAnchor.epochMs))
                }
            }
            is ReAnchorDecision.Reject -> {
                if (isReboot) {
                    newWallAnchor = WallMs(state.lastTrusted.epochMs)
                    newUptimeAnchor = uptime
                } else {
                    newWallAnchor = state.wallAnchor
                    newUptimeAnchor = state.uptimeAnchor
                }
                newTrusted = extrapolated
                val rawDelta = wall.epochMs - extrapolated.epochMs
                val direction = if (rawDelta >= 0L) TimeJumpDirection.FORWARD else TimeJumpDirection.BACKWARD
                effects.add(Effect.Audit(AuditEvent.TimeJumpIgnored(direction, kotlin.math.abs(rawDelta))))
            }
        }

        val newDay = DayBoundary.resolveDayId(newTrusted, zoneId, state.lastKnownDayId)
        if (newDay > state.lastKnownDayId) {
            effects.add(Effect.Audit(AuditEvent.DayRolled(state.lastKnownDayId, newDay)))
        }

        val next = state.copy(
            wallAnchor = newWallAnchor,
            uptimeAnchor = newUptimeAnchor,
            bootCount = bootCount,
            lastTrusted = newTrusted,
            lastAccountedUptime = uptime,
            untrustedExitTrusted = newExit,
            lastKnownDayId = newDay,
            status = newStatus,
            zoneId = zoneId,
            lastUptimeDeltaMs = deltaMs,
        )
        return Step(next, effects)
    }

    private fun resolveStatus(autoTimeEnabled: Boolean, autoTimeZoneEnabled: Boolean): TimeStatus = when {
        autoTimeEnabled && autoTimeZoneEnabled -> TimeStatus.Trusted
        !autoTimeEnabled && !autoTimeZoneEnabled -> TimeStatus.Untrusted(UntrustedReason.BOTH_OFF)
        !autoTimeEnabled -> TimeStatus.Untrusted(UntrustedReason.AUTO_TIME_OFF)
        else -> TimeStatus.Untrusted(UntrustedReason.AUTO_TIME_ZONE_OFF)
    }
}
