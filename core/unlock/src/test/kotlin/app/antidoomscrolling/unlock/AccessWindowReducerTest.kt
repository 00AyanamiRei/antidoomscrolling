package app.antidoomscrolling.unlock

import app.antidoomscrolling.common.engine.Effect
import app.antidoomscrolling.common.engine.NotificationKind
import app.antidoomscrolling.common.time.UptimeMs
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class AccessWindowReducerTest {
    private val reducer = AccessWindowReducer()

    @Test
    fun `opens window ticks across reboot emits 1m warning and closes at zero`() {
        val opened = reducer.reduce(
            AccessWindow.Closed,
            AccessWindowEvent.OpenRequested(
                durationMs = 120_000L,
                source = WindowSource.TIMER,
                uptimeMs = UptimeMs(10_000L),
                bootCount = 1,
            ),
        ).state as AccessWindow.Open
        assertEquals(120_000L, opened.remainingMs)

        // Advance 40s on same boot -> 80s left (no warning yet)
        val step1 = reducer.reduce(opened, AccessWindowEvent.Tick(UptimeMs(50_000L), bootCount = 1))
        assertEquals(80_000L, (step1.state as AccessWindow.Open).remainingMs)
        assertEquals(emptyList<Effect>(), step1.effects)

        // Reboot with 30s elapsed -> 50s left (crosses 60s threshold -> WINDOW_EXPIRING_1M)
        val step2 = reducer.reduce(step1.state, AccessWindowEvent.Tick(UptimeMs(30_000L), bootCount = 2))
        assertEquals(50_000L, (step2.state as AccessWindow.Open).remainingMs)
        assertEquals(listOf(Effect.Notify(NotificationKind.WINDOW_EXPIRING_1M)), step2.effects)

        // Advance 50s -> Closed
        val step3 = reducer.reduce(step2.state, AccessWindowEvent.Tick(UptimeMs(80_000L), bootCount = 2))
        assertEquals(AccessWindow.Closed, step3.state)
    }

    @Test
    fun `explicit close closes open window`() {
        val opened = AccessWindow.Open(60_000L, WindowSource.TIMER, UptimeMs(0L), bootCount = 1)
        assertEquals(AccessWindow.Closed, reducer.reduce(opened, AccessWindowEvent.Close).state)
    }
}
