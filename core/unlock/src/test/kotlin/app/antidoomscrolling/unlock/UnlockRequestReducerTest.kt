package app.antidoomscrolling.unlock

import app.antidoomscrolling.common.time.UptimeMs
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class UnlockRequestReducerTest {
    private val reducer = UnlockRequestReducer()

    @Test
    fun `creates only one active request at a time`() {
        val first = reducer.reduce(
            UnlockRequest.Idle,
            UnlockRequestEvent.Create("r1", delayMs = 60_000L, readyWindowDurationMs = 30_000L, UptimeMs(1_000L), bootCount = 1),
        ).state
        assertTrue(first is UnlockRequest.Pending)

        val secondAttempt = reducer.reduce(
            first,
            UnlockRequestEvent.Create("r2", delayMs = 60_000L, readyWindowDurationMs = 30_000L, UptimeMs(2_000L), bootCount = 1),
        ).state
        assertEquals(first, secondAttempt)
    }

    @Test
    fun `pending transitions to ready and survives reboot without resetting`() {
        val created = reducer.reduce(
            UnlockRequest.Idle,
            UnlockRequestEvent.Create("r1", delayMs = 60_000L, readyWindowDurationMs = 30_000L, UptimeMs(10_000L), bootCount = 1),
        ).state

        val afterSameBoot = reducer.reduce(
            created,
            UnlockRequestEvent.Tick(UptimeMs(35_000L), bootCount = 1),
        ).state as UnlockRequest.Pending
        assertEquals(35_000L, afterSameBoot.remainingMs)

        // Rebooted with 40s elapsed on new boot -> exceeds remaining 35s -> Ready
        val afterReboot = reducer.reduce(
            afterSameBoot,
            UnlockRequestEvent.Tick(UptimeMs(40_000L), bootCount = 2),
        ).state as UnlockRequest.Ready
        assertEquals("r1", afterReboot.id)
        assertEquals(30_000L, afterReboot.expiresInMs)
        assertEquals(2, afterReboot.bootCount)
    }

    @Test
    fun `ready expires when ready window elapses or can be consumed`() {
        val ready = UnlockRequest.Ready(
            id = "r1",
            expiresInMs = 20_000L,
            lastUptimeMs = UptimeMs(5_000L),
            bootCount = 1,
        )
        assertEquals(
            UnlockRequest.Expired("r1"),
            reducer.reduce(ready, UnlockRequestEvent.Tick(UptimeMs(25_000L), bootCount = 1)).state,
        )
        assertEquals(
            UnlockRequest.Consumed("r1"),
            reducer.reduce(ready, UnlockRequestEvent.Consume).state,
        )
    }

    @Test
    fun `cancel transitions pending or ready to cancelled`() {
        val pending = UnlockRequest.Pending("r1", 50_000L, 20_000L, UptimeMs(0L), bootCount = 1)
        val ready = UnlockRequest.Ready("r1", 20_000L, UptimeMs(50_000L), bootCount = 1)
        assertEquals(UnlockRequest.Cancelled("r1"), reducer.reduce(pending, UnlockRequestEvent.Cancel).state)
        assertEquals(UnlockRequest.Cancelled("r1"), reducer.reduce(ready, UnlockRequestEvent.Cancel).state)
    }
}
