package app.antidoomscrolling.pool

import app.antidoomscrolling.common.audit.AuditEvent
import app.antidoomscrolling.common.audit.ConfigChangeKind
import app.antidoomscrolling.common.block.BlockReason
import app.antidoomscrolling.common.engine.Effect
import app.antidoomscrolling.common.engine.Step
import app.antidoomscrolling.common.time.TrustedInstant
import app.antidoomscrolling.common.time.WallMs
import java.time.ZoneId

object PoolReducer {
    fun reduce(
        state: PoolState,
        event: PoolEvent,
        policy: LimitPolicy = SharedPoolPolicy,
    ): Step<PoolState, Effect> = when (event) {
        is PoolEvent.UsageBatch -> handleUsageBatch(state, event, policy)
        is PoolEvent.BrowserContent -> handleBrowserContent(state, event, policy)
        is PoolEvent.WindowChanged -> handleWindowChanged(state, event, policy)
        is PoolEvent.DayRolled -> handleDayRolled(state, event)
        is PoolEvent.LimitChanged -> handleLimitChanged(state, event, policy)
        is PoolEvent.PoolPackagesChanged -> handlePoolPackagesChanged(state, event)
    }

    fun reconcileDuration(
        usageEventsDurationMs: Long,
        liveMonotonicDurationMs: Long,
    ): Long = maxOf(usageEventsDurationMs, liveMonotonicDurationMs)

    fun sessionKey(packageName: String, startTrusted: TrustedInstant): Pair<String, TrustedInstant> =
        packageName to startTrusted

    private fun handleUsageBatch(
        initial: PoolState,
        batch: PoolEvent.UsageBatch,
        policy: LimitPolicy,
    ): Step<PoolState, Effect> {
        val sorted = batch.events
            .filter { it.timestamp >= initial.cursor.safeReplayFromWall }
            .sortedBy { it.timestamp.epochMs }
        var state = initial
        val effects = mutableListOf<Effect>()
        var lastProcessed = initial.cursor.lastProcessedWall

        for (raw in sorted) {
            val trusted = TrustedInstant(raw.timestamp.epochMs + batch.wallToTrustedOffsetMs)
            when (raw) {
                is RawSystemEvent.ScreenOn -> {
                    state = state.copy(isScreenInteractive = true)
                }
                is RawSystemEvent.ScreenOff -> {
                    state = closeOpenSession(state, trusted, batch.zoneId, effects)
                        .copy(
                            isScreenInteractive = false,
                            activeActivities = state.activeActivities.clear(),
                            isSplitScreen = false,
                        )
                }
                is RawSystemEvent.ActivityResumed -> {
                    if (raw.isInSplitScreen) {
                        state = state.copy(isSplitScreen = true)
                    }
                    if (!state.isScreenInteractive) {
                        // Background playback with screen off is not counted.
                    } else if (raw.packageName in state.poolPackages) {
                        val key = ActivityKey.of(raw.packageName, raw.className)
                        val activities = state.activeActivities.add(key, raw.timestamp)
                        val open = state.openSession ?: OpenSession(
                            packageName = raw.packageName,
                            startTrusted = trusted,
                            isBrowserFallback = false,
                        )
                        state = state.copy(
                            activeActivities = activities,
                            openSession = open,
                        )
                    } else if (!raw.isInSplitScreen && !state.isSplitScreen) {
                        state = closeOpenSession(state, trusted, batch.zoneId, effects)
                            .copy(activeActivities = state.activeActivities.clear())
                    }
                }
                is RawSystemEvent.ActivityPaused -> {
                    if (raw.packageName in state.poolPackages) {
                        val key = ActivityKey.of(raw.packageName, raw.className)
                        val activities = state.activeActivities.remove(key)
                        state = state.copy(activeActivities = activities)
                        if (activities.isEmpty) {
                            state = closeOpenSession(state, trusted, batch.zoneId, effects)
                        }
                    }
                }
            }
            if (raw.timestamp > lastProcessed) {
                lastProcessed = raw.timestamp
            }
        }

        val nextCursor = state.cursor.advance(lastProcessed, state.activeActivities)
        state = state.copy(cursor = nextCursor)
        state = evaluateThresholds(state, policy, effects)
        return Step(state, effects)
    }

    private fun handleBrowserContent(
        state: PoolState,
        event: PoolEvent.BrowserContent,
        policy: LimitPolicy,
    ): Step<PoolState, Effect> {
        if (event.packageName !in state.knownBrowserPackages) {
            return Step(state, emptyList())
        }
        val effects = mutableListOf<Effect>()
        var next = state.copy(browserContentState = event.contentState)
        when (event.contentState) {
            BrowserContentState.TARGET_DOMAIN -> {
                if (next.isScreenInteractive && next.openSession == null) {
                    next = next.copy(
                        openSession = OpenSession(
                            packageName = event.packageName,
                            startTrusted = event.timestamp,
                            isBrowserFallback = false,
                        ),
                    )
                }
            }
            BrowserContentState.URL_UNREADABLE -> {
                if (next.isScreenInteractive && next.openSession == null) {
                    next = next.copy(
                        openSession = OpenSession(
                            packageName = event.packageName,
                            startTrusted = event.timestamp,
                            isBrowserFallback = true,
                        ),
                    )
                }
            }
            BrowserContentState.OTHER_DOMAIN -> {
                if (next.openSession?.packageName == event.packageName) {
                    next = closeOpenSession(next, event.timestamp, event.zoneId, effects)
                }
            }
        }
        next = evaluateThresholds(next, policy, effects)
        return Step(next, effects)
    }

    private fun handleWindowChanged(
        state: PoolState,
        event: PoolEvent.WindowChanged,
        policy: LimitPolicy,
    ): Step<PoolState, Effect> {
        if (event.isPictureInPicture) {
            return Step(state, emptyList())
        }
        val effects = mutableListOf<Effect>()
        val isPooled = event.packageName in state.poolPackages
        val isKnownBrowser = event.packageName in state.knownBrowserPackages
        var next = state
        if (!isPooled && !isKnownBrowser && !state.isSplitScreen) {
            next = closeOpenSession(state, event.timestamp, event.zoneId, effects)
                .copy(activeActivities = state.activeActivities.clear())
        }
        next = evaluateThresholds(next, policy, effects)
        return Step(next, effects)
    }

    private fun handleDayRolled(
        state: PoolState,
        event: PoolEvent.DayRolled,
    ): Step<PoolState, Effect> {
        if (event.newDayId <= state.currentDayId) {
            return Step(state, emptyList())
        }
        val next = state.copy(
            currentDayId = event.newDayId,
            firedThresholds = emptySet(),
        )
        return Step(
            next,
            listOf(
                Effect.HideBlock,
                Effect.Audit(AuditEvent.DayRolled(state.currentDayId, event.newDayId)),
                Effect.PersistDelta,
            ),
        )
    }

    private fun handleLimitChanged(
        state: PoolState,
        event: PoolEvent.LimitChanged,
        policy: LimitPolicy,
    ): Step<PoolState, Effect> {
        val effects = mutableListOf<Effect>()
        val clamped = event.newDailyLimitMs.coerceAtLeast(0L)
        if (clamped != state.dailyLimitMs) {
            val kind = if (clamped > state.dailyLimitMs) {
                ConfigChangeKind.LIMIT_INCREASED
            } else {
                ConfigChangeKind.LIMIT_DECREASED
            }
            effects.add(Effect.Audit(AuditEvent.ConfigChanged(kind)))
        }
        var next = state.copy(dailyLimitMs = clamped)
        next = evaluateThresholds(next, policy, effects)
        effects.add(Effect.PersistDelta)
        return Step(next, effects)
    }

    private fun handlePoolPackagesChanged(
        state: PoolState,
        event: PoolEvent.PoolPackagesChanged,
    ): Step<PoolState, Effect> {
        if (event.packages == state.poolPackages) {
            return Step(state, emptyList())
        }
        return Step(
            state = state.copy(poolPackages = event.packages),
            effects = listOf(Effect.PersistDelta),
        )
    }

    private fun closeOpenSession(
        state: PoolState,
        endTrusted: TrustedInstant,
        zoneId: ZoneId,
        effects: MutableList<Effect>,
    ): PoolState {
        val open = state.openSession ?: return state
        val segments = SessionSplitter.splitAndNormalize(
            packageName = open.packageName,
            startTrusted = open.startTrusted,
            endTrusted = endTrusted,
            zoneId = zoneId,
            isBrowserFallback = open.isBrowserFallback,
        )
        val existingKeys = state.closedSessions.mapTo(mutableSetOf()) {
            sessionKey(it.packageName, it.startTrusted)
        }
        val newSegments = segments.filter { sessionKey(it.packageName, it.startTrusted) !in existingKeys }
        if (newSegments.any { it.isAnomaly }) {
            val maxDuration = newSegments.filter { it.isAnomaly }.maxOf { it.durationMs }
            effects.add(Effect.Audit(AuditEvent.AnomalyLongSession(maxDuration)))
        }
        if (newSegments.isNotEmpty()) {
            effects.add(Effect.PersistDelta)
        }
        return state.copy(
            openSession = null,
            closedSessions = state.closedSessions + newSegments,
        )
    }

    private fun evaluateThresholds(
        state: PoolState,
        policy: LimitPolicy,
        effects: MutableList<Effect>,
    ): PoolState {
        val snapshot = state.snapshot(policy)
        val fired = Thresholds.triggered(snapshot.remainingMs, state.firedThresholds)
        if (fired.isEmpty()) {
            return state
        }
        for (threshold in fired) {
            effects.add(Effect.Notify(threshold.notificationKind))
            effects.add(Effect.Audit(threshold.auditEvent))
            if (threshold == LimitThreshold.REACHED_0M) {
                effects.add(Effect.GoHome)
                effects.add(Effect.ShowBlock(setOf(BlockReason.LimitReached)))
            }
        }
        return state.copy(firedThresholds = state.firedThresholds + fired)
    }
}
