package app.antidoomscrolling.unlock

import app.antidoomscrolling.common.time.UptimeMs
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class TimerAuthorizerTest {
    private val authorizer = TimerAuthorizer()

    @Test
    fun `authorizes only when request is Ready`() {
        val pending = UnlockRequest.Pending("r1", 10_000L, 30_000L, UptimeMs(0L), bootCount = 1)
        assertNull(authorizer.authorize(UnlockRequest.Idle, 300_000L, UptimeMs(0L), bootCount = 1))
        assertNull(authorizer.authorize(pending, 300_000L, UptimeMs(0L), bootCount = 1))

        val ready = UnlockRequest.Ready("r1", 30_000L, UptimeMs(10_000L), bootCount = 1)
        val window = authorizer.authorize(ready, 300_000L, UptimeMs(15_000L), bootCount = 1)
        assertEquals(
            AccessWindow.Open(
                remainingMs = 300_000L,
                source = WindowSource.TIMER,
                lastUptimeMs = UptimeMs(15_000L),
                bootCount = 1,
            ),
            window,
        )
    }
}
