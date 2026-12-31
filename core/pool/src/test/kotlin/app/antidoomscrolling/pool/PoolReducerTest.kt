package app.antidoomscrolling.pool

import app.antidoomscrolling.common.result.DomainResult
import app.antidoomscrolling.common.time.DayId
import app.antidoomscrolling.common.time.TrustedInstant
import app.antidoomscrolling.common.time.WallMs
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.ZoneId

class PoolReducerTest {
    private val utc = ZoneId.of("UTC")
    private val min = 60_000L
    private val yt = "com.google.android.youtube"
    private val ig = "com.instagram.android"
    private val chrome = "com.android.chrome"
    private val other = "com.example.notes"
    private val baseMs = Instant.parse("2026-06-10T10:00:00Z").toEpochMilli()

    private fun dayId(raw: String): DayId = when (val r = DayId.parse(raw)) {
        is DomainResult.Success -> r.value
        is DomainResult.Failure -> throw AssertionError("Invalid DayId: $raw")
    }

    private fun initialState(
        poolPackages: Set<String> = setOf(yt, ig),
        knownBrowsers: Set<String> = setOf(chrome),
        dailyLimitMs: Long = 60 * min,
        day: String = "2026-06-10",
    ): PoolState = PoolState(
        currentDayId = dayId(day),
        poolPackages = poolPackages,
        knownBrowserPackages = knownBrowsers,
        dailyLimitMs = dailyLimitMs,
    )

    private fun batch(vararg events: RawSystemEvent): PoolEvent.UsageBatch =
        PoolEvent.UsageBatch(events = events.toList(), zoneId = utc)

    @Test
    @DisplayName("POOL-01: ActivityResumed for a pooled app while screen is interactive opens a session")
    fun resumedPooledAppOpensSession() {
        val next = PoolReducer.reduce(
            initialState(),
            batch(RawSystemEvent.ActivityResumed(yt, "MainActivity", WallMs(baseMs))),
        ).state

        assertNotNull(next.openSession)
        assertEquals(yt, next.openSession?.packageName)
        assertEquals(TrustedInstant(baseMs), next.openSession?.startTrusted)
    }

    @Test
    @DisplayName("POOL-02: ActivityPaused closes the open session with accurate duration")
    fun pausedClosesSessionWithCorrectDuration() {
        val next = PoolReducer.reduce(
            initialState(),
            batch(
                RawSystemEvent.ActivityResumed(yt, "MainActivity", WallMs(baseMs)),
                RawSystemEvent.ActivityPaused(yt, "MainActivity", WallMs(baseMs + 5 * min)),
            ),
        ).state

        assertNull(next.openSession)
        assertEquals(1, next.closedSessions.size)
        assertEquals(5 * min, next.closedSessions[0].durationMs)
    }

    @Test
    @DisplayName("POOL-03: ScreenOff closes the session and clears the active activity set")
    fun screenOffClosesSessionAndClearsActivities() {
        val next = PoolReducer.reduce(
            initialState(),
            batch(
                RawSystemEvent.ActivityResumed(yt, "MainActivity", WallMs(baseMs)),
                RawSystemEvent.ScreenOff(WallMs(baseMs + 3 * min)),
            ),
        ).state

        assertNull(next.openSession)
        assertTrue(next.activeActivities.isEmpty)
        assertFalse(next.isScreenInteractive)
        assertEquals(3 * min, next.usedTodayMs)
    }

    @Test
    @DisplayName("POOL-04: activity transition within the same app (RESUMED new before PAUSED old) keeps session open")
    fun activityTransitionSameAppKeepsSessionOpen() {
        val next = PoolReducer.reduce(
            initialState(),
            batch(
                RawSystemEvent.ActivityResumed(yt, "HomeActivity", WallMs(baseMs)),
                RawSystemEvent.ActivityResumed(yt, "PlayerActivity", WallMs(baseMs + 1 * min)),
                RawSystemEvent.ActivityPaused(yt, "HomeActivity", WallMs(baseMs + 1 * min + 100L)),
            ),
        ).state

        assertNotNull(next.openSession)
        assertTrue(next.closedSessions.isEmpty())
        assertEquals(1, next.activeActivities.active.size)
    }

    @Test
    @DisplayName("POOL-05: blank or null className produces package-only activity key")
    fun blankClassNameUsesPackageAsKey() {
        assertEquals(yt, ActivityKey.of(yt, null).storageKey)
        assertEquals(yt, ActivityKey.of(yt, "").storageKey)
        assertEquals("$yt/MainActivity", ActivityKey.of(yt, "MainActivity").storageKey)
    }

    @Test
    @DisplayName("POOL-06: app outside the pool does not open a session")
    fun nonPooledAppDoesNotOpenSession() {
        val next = PoolReducer.reduce(
            initialState(),
            batch(RawSystemEvent.ActivityResumed(other, "NotesActivity", WallMs(baseMs))),
        ).state

        assertNull(next.openSession)
        assertTrue(next.closedSessions.isEmpty())
    }

    @Test
    @DisplayName("POOL-07: two pooled apps used sequentially sum into the shared pool")
    fun sequentialPooledAppsSumIntoSharedPool() {
        val next = PoolReducer.reduce(
            initialState(),
            batch(
                RawSystemEvent.ActivityResumed(yt, "Main", WallMs(baseMs)),
                RawSystemEvent.ActivityPaused(yt, "Main", WallMs(baseMs + 10 * min)),
                RawSystemEvent.ActivityResumed(ig, "Main", WallMs(baseMs + 11 * min)),
                RawSystemEvent.ActivityPaused(ig, "Main", WallMs(baseMs + 16 * min)),
            ),
        ).state

        assertEquals(15 * min, next.usedTodayMs)
    }

    @Test
    @DisplayName("POOL-08: split screen with two active pooled apps does not double-count time")
    fun splitScreenTwoPooledAppsDoesNotDoubleCount() {
        val next = PoolReducer.reduce(
            initialState(),
            batch(
                RawSystemEvent.ActivityResumed(yt, "Main", WallMs(baseMs), isInSplitScreen = true),
                RawSystemEvent.ActivityResumed(ig, "Main", WallMs(baseMs + 2 * min), isInSplitScreen = true),
                RawSystemEvent.ActivityPaused(yt, "Main", WallMs(baseMs + 5 * min)),
                RawSystemEvent.ActivityPaused(ig, "Main", WallMs(baseMs + 10 * min)),
            ),
        ).state

        assertEquals(10 * min, next.usedTodayMs)
    }

    @Test
    @DisplayName("POOL-09: stale session closed when Accessibility reports non-pooled window (not PiP)")
    fun staleSessionClosedByExternalWindowChanged() {
        var state = PoolReducer.reduce(
            initialState(),
            batch(RawSystemEvent.ActivityResumed(yt, "Main", WallMs(baseMs))),
        ).state

        state = PoolReducer.reduce(
            state,
            PoolEvent.WindowChanged(other, TrustedInstant(baseMs + 4 * min), utc, isPictureInPicture = false),
        ).state

        assertNull(state.openSession)
        assertEquals(4 * min, state.usedTodayMs)
    }

    @Test
    @DisplayName("POOL-10: RESUMED of non-pooled app closes session outside split screen and keeps it in split screen")
    fun foreignAppResumedRespectsSplitScreen() {
        val closed = PoolReducer.reduce(
            initialState(),
            batch(
                RawSystemEvent.ActivityResumed(yt, "Main", WallMs(baseMs)),
                RawSystemEvent.ActivityResumed(other, "Main", WallMs(baseMs + 3 * min), isInSplitScreen = false),
            ),
        ).state
        assertNull(closed.openSession)
        assertEquals(3 * min, closed.usedTodayMs)

        val kept = PoolReducer.reduce(
            initialState(),
            batch(
                RawSystemEvent.ActivityResumed(yt, "Main", WallMs(baseMs), isInSplitScreen = true),
                RawSystemEvent.ActivityResumed(other, "Main", WallMs(baseMs + 3 * min), isInSplitScreen = true),
            ),
        ).state
        assertNotNull(kept.openSession)
        assertTrue(kept.closedSessions.isEmpty())
    }

    @Test
    @DisplayName("POOL-11: PiP activity remains counted while screen is interactive")
    fun pipActivityRemainsCounted() {
        var state = PoolReducer.reduce(
            initialState(),
            batch(RawSystemEvent.ActivityResumed(yt, "Player", WallMs(baseMs), isPictureInPicture = true)),
        ).state
        state = PoolReducer.reduce(
            state,
            PoolEvent.WindowChanged(other, TrustedInstant(baseMs + 2 * min), utc, isPictureInPicture = true),
        ).state
        assertNotNull(state.openSession)
    }

    @Test
    @DisplayName("POOL-12: background playback with screen off is not counted")
    fun backgroundPlaybackWithScreenOffNotCounted() {
        val next = PoolReducer.reduce(
            initialState(),
            batch(
                RawSystemEvent.ScreenOff(WallMs(baseMs)),
                RawSystemEvent.ActivityResumed(yt, "Player", WallMs(baseMs + 1 * min)),
                RawSystemEvent.ActivityPaused(yt, "Player", WallMs(baseMs + 20 * min)),
            ),
        ).state

        assertNull(next.openSession)
        assertEquals(0L, next.usedTodayMs)
    }

    @Test
    @DisplayName("POOL-16: events older than cursor are ignored")
    fun eventsOlderThanCursorAreIgnored() {
        var state = PoolReducer.reduce(
            initialState(),
            batch(
                RawSystemEvent.ActivityResumed(yt, "Main", WallMs(baseMs)),
                RawSystemEvent.ActivityPaused(yt, "Main", WallMs(baseMs + 5 * min)),
            ),
        ).state

        state = PoolReducer.reduce(
            state,
            batch(
                RawSystemEvent.ActivityResumed(yt, "Main", WallMs(baseMs - 10 * min)),
                RawSystemEvent.ActivityPaused(yt, "Main", WallMs(baseMs - 5 * min)),
            ),
        ).state

        assertEquals(1, state.closedSessions.size)
        assertEquals(5 * min, state.usedTodayMs)
    }

    @Test
    @DisplayName("POOL-17: out-of-order events are sorted by timestamp before processing")
    fun outOfOrderEventsSortedBeforeProcessing() {
        val next = PoolReducer.reduce(
            initialState(),
            batch(
                RawSystemEvent.ActivityPaused(yt, "Main", WallMs(baseMs + 7 * min)),
                RawSystemEvent.ActivityResumed(yt, "Main", WallMs(baseMs)),
            ),
        ).state

        assertNull(next.openSession)
        assertEquals(7 * min, next.usedTodayMs)
    }

    @Test
    @DisplayName("POOL-18: safeReplayFrom equals min(lastProcessed, earliest active RESUMED)")
    fun safeReplayFromUsesEarliestOpenActivity() {
        val next = PoolReducer.reduce(
            initialState(),
            batch(
                RawSystemEvent.ActivityResumed(yt, "Main", WallMs(baseMs)),
                RawSystemEvent.ActivityResumed(ig, "Main", WallMs(baseMs + 2 * min)),
            ),
        ).state

        assertEquals(WallMs(baseMs + 2 * min), next.cursor.lastProcessedWall)
        assertEquals(WallMs(baseMs), next.cursor.safeReplayFromWall)
    }

    @Test
    @DisplayName("POOL-19: restart with open session replays from safeReplayFrom without losing start")
    fun restartWithOpenSessionReplaysSafely() {
        val afterFirstBatch = PoolReducer.reduce(
            initialState(),
            batch(RawSystemEvent.ActivityResumed(yt, "Main", WallMs(baseMs))),
        ).state

        val replayed = PoolReducer.reduce(
            afterFirstBatch.copy(openSession = null, activeActivities = ActivitySet()),
            batch(
                RawSystemEvent.ActivityResumed(yt, "Main", WallMs(baseMs)),
                RawSystemEvent.ActivityPaused(yt, "Main", WallMs(baseMs + 6 * min)),
            ),
        ).state

        assertEquals(6 * min, replayed.usedTodayMs)
    }

    @Test
    @DisplayName("POOL-20: replaying already-closed session events does not duplicate sessions")
    fun replayingEventsDoesNotDuplicateSessions() {
        val events = batch(
            RawSystemEvent.ActivityResumed(yt, "Main", WallMs(baseMs)),
            RawSystemEvent.ActivityPaused(yt, "Main", WallMs(baseMs + 5 * min)),
        )
        val first = PoolReducer.reduce(initialState(), events).state
        val second = PoolReducer.reduce(first, events).state

        assertEquals(1, second.closedSessions.size)
        assertEquals(5 * min, second.usedTodayMs)
    }

    @Test
    @DisplayName("POOL-21: cursor never advances past closed session end timestamp")
    fun cursorDoesNotAdvancePastClosedSessions() {
        val state = PoolReducer.reduce(
            initialState(),
            batch(
                RawSystemEvent.ActivityResumed(yt, "Main", WallMs(baseMs)),
                RawSystemEvent.ActivityPaused(yt, "Main", WallMs(baseMs + 5 * min)),
            ),
        ).state

        assertEquals(WallMs(baseMs + 5 * min), state.cursor.lastProcessedWall)
        assertEquals(WallMs(baseMs + 5 * min), state.cursor.safeReplayFromWall)
    }

    @Test
    @DisplayName("POOL-22: reconciling UsageEvents and live monotonic duration chooses the larger value")
    fun reconcileDurationChoosesConservativeMaximum() {
        assertEquals(12 * min, PoolReducer.reconcileDuration(10 * min, 12 * min))
        assertEquals(15 * min, PoolReducer.reconcileDuration(15 * min, 12 * min))
    }

    @Test
    @DisplayName("POOL-23: browser TARGET_DOMAIN counts, OTHER_DOMAIN closes, URL_UNREADABLE counts with fallback")
    fun browserStatesHandledCorrectly() {
        var state = PoolReducer.reduce(
            initialState(),
            PoolEvent.BrowserContent(chrome, BrowserContentState.TARGET_DOMAIN, TrustedInstant(baseMs), utc),
        ).state
        assertNotNull(state.openSession)
        assertFalse(state.openSession!!.isBrowserFallback)

        state = PoolReducer.reduce(
            state,
            PoolEvent.BrowserContent(chrome, BrowserContentState.OTHER_DOMAIN, TrustedInstant(baseMs + 3 * min), utc),
        ).state
        assertNull(state.openSession)
        assertEquals(3 * min, state.usedTodayMs)

        state = PoolReducer.reduce(
            state,
            PoolEvent.BrowserContent(chrome, BrowserContentState.URL_UNREADABLE, TrustedInstant(baseMs + 4 * min), utc),
        ).state
        assertNotNull(state.openSession)
        assertTrue(state.openSession!!.isBrowserFallback)
    }

    @Test
    @DisplayName("POOL-24: unknown browser package is not tracked or blocked")
    fun unknownBrowserIsIgnored() {
        val state = PoolReducer.reduce(
            initialState(),
            PoolEvent.BrowserContent("com.unknown.browser", BrowserContentState.TARGET_DOMAIN, TrustedInstant(baseMs), utc),
        ).state

        assertNull(state.openSession)
        assertEquals(0L, state.usedTodayMs)
    }

    @Test
    @DisplayName("POOL-27: remaining equals dailyLimit minus usedToday")
    fun remainingEqualsLimitMinusUsed() {
        val state = PoolReducer.reduce(
            initialState(dailyLimitMs = 60 * min),
            batch(
                RawSystemEvent.ActivityResumed(yt, "Main", WallMs(baseMs)),
                RawSystemEvent.ActivityPaused(yt, "Main", WallMs(baseMs + 18 * min)),
            ),
        ).state

        assertEquals(42 * min, state.snapshot().remainingMs)
    }

    @Test
    @DisplayName("POOL-28 & POOL-29: thresholds 5m, 1m, 0m trigger once per day and do not repeat")
    fun thresholdsFireOncePerDay() {
        val first = Thresholds.triggered(4 * min, emptySet())
        assertEquals(listOf(LimitThreshold.WARNING_5M), first)

        val repeat = Thresholds.triggered(3 * min, first.toSet())
        assertTrue(repeat.isEmpty())

        val atZero = Thresholds.triggered(0L, setOf(LimitThreshold.WARNING_5M, LimitThreshold.WARNING_1M))
        assertEquals(listOf(LimitThreshold.REACHED_0M), atZero)

        val afterRestart = Thresholds.triggered(0L, setOf(LimitThreshold.WARNING_5M, LimitThreshold.WARNING_1M, LimitThreshold.REACHED_0M))
        assertTrue(afterRestart.isEmpty())
    }

    @Test
    @DisplayName("POOL-30: lowering limit below used time immediately yields Reached")
    fun loweringLimitBelowUsedYieldsReached() {
        var state = PoolReducer.reduce(
            initialState(dailyLimitMs = 60 * min),
            batch(
                RawSystemEvent.ActivityResumed(yt, "Main", WallMs(baseMs)),
                RawSystemEvent.ActivityPaused(yt, "Main", WallMs(baseMs + 35 * min)),
            ),
        ).state

        state = PoolReducer.reduce(state, PoolEvent.LimitChanged(30 * min)).state

        assertEquals(LimitVerdict.Reached, state.snapshot().verdict)
        assertEquals(0L, state.snapshot().remainingMs)
    }

    @Test
    @DisplayName("POOL-31: DayRolled resets daily usage and fired thresholds")
    fun dayRolledResetsCounterAndThresholds() {
        var state = PoolReducer.reduce(
            initialState(dailyLimitMs = 30 * min),
            batch(
                RawSystemEvent.ActivityResumed(yt, "Main", WallMs(baseMs)),
                RawSystemEvent.ActivityPaused(yt, "Main", WallMs(baseMs + 30 * min)),
            ),
        ).state
        assertEquals(LimitVerdict.Reached, state.snapshot().verdict)

        state = PoolReducer.reduce(state, PoolEvent.DayRolled(dayId("2026-06-11"))).state
        assertEquals(0L, state.usedTodayMs)
        assertTrue(state.firedThresholds.isEmpty())
        assertEquals(LimitVerdict.Within(30 * min), state.snapshot().verdict)
    }

    @Test
    @DisplayName("POOL-32: CompositeLimitPolicy returns the strictest verdict")
    fun compositePolicyReturnsStrictestVerdict() {
        val strictPolicy = object : LimitPolicy {
            override fun evaluate(usedMs: Long, dailyLimitMs: Long): LimitVerdict = LimitVerdict.Reached
        }
        val composite = CompositeLimitPolicy(listOf(SharedPoolPolicy, strictPolicy))
        assertEquals(LimitVerdict.Reached, composite.evaluate(10 * min, 60 * min))
    }

    @Test
    @DisplayName("POOL-33: PoolSnapshot exposes per-package breakdown and browser fallback flag")
    fun snapshotExposesBreakdownAndFallbackFlag() {
        var state = PoolReducer.reduce(
            initialState(),
            batch(
                RawSystemEvent.ActivityResumed(yt, "Main", WallMs(baseMs)),
                RawSystemEvent.ActivityPaused(yt, "Main", WallMs(baseMs + 10 * min)),
            ),
        ).state
        state = PoolReducer.reduce(
            state,
            PoolEvent.BrowserContent(chrome, BrowserContentState.URL_UNREADABLE, TrustedInstant(baseMs + 11 * min), utc),
        ).state
        state = PoolReducer.reduce(
            state,
            PoolEvent.BrowserContent(chrome, BrowserContentState.OTHER_DOMAIN, TrustedInstant(baseMs + 15 * min), utc),
        ).state

        val snapshot = state.snapshot()
        assertEquals(14 * min, snapshot.usedMs)
        assertEquals(10 * min, snapshot.usageByPackageMs[yt])
        assertEquals(4 * min, snapshot.usageByPackageMs[chrome])
        assertTrue(snapshot.hasBrowserFallback)
    }
}
