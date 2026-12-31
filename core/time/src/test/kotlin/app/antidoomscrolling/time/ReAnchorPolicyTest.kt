package app.antidoomscrolling.time

import app.antidoomscrolling.common.time.TrustedInstant
import app.antidoomscrolling.common.time.WallMs
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

class ReAnchorPolicyTest {
    private val min = 60_000L
    private val baseMs = 1_750_000_000_000L

    @Test
    @DisplayName("TIME-10: after reboot with normal clock, anchor is set to max(lastTrusted, nowWall)")
    fun rebootWithNormalClockAnchorsAtMaxOfLastTrustedAndWall() {
        val lastTrusted = TrustedInstant(baseMs)
        val extrapolated = TrustedInstant(baseMs + 10_000L)
        val candidateWall = WallMs(baseMs + 2 * min)

        val decision = ReAnchorPolicy.evaluate(
            extrapolatedTrusted = extrapolated,
            lastTrusted = lastTrusted,
            candidateWall = candidateWall,
            networkTime = candidateWall,
            autoTimeEnabled = true,
            autoTimeZoneEnabled = true,
            untrustedExitTrusted = null,
            isReboot = true,
        )

        val accept = assertInstanceOf(ReAnchorDecision.Accept::class.java, decision)
        assertEquals(candidateWall, accept.newWallAnchor)
    }

    @Test
    @DisplayName("TIME-11: forward jump over 5 minutes without network time is rejected")
    fun forwardJumpOverFiveMinutesWithoutNetworkIsRejected() {
        val base = TrustedInstant(baseMs)
        val candidateWall = WallMs(baseMs + 6 * min)

        val decision = ReAnchorPolicy.evaluate(
            extrapolatedTrusted = base,
            lastTrusted = base,
            candidateWall = candidateWall,
            networkTime = null,
            autoTimeEnabled = true,
            autoTimeZoneEnabled = true,
            untrustedExitTrusted = null,
            isReboot = false,
        )

        val reject = assertInstanceOf(ReAnchorDecision.Reject::class.java, decision)
        assertEquals(ReAnchorRejectReason.NETWORK_TIME_MISSING, reject.reason)
    }

    @Test
    @DisplayName("TIME-12: forward jump over 5 minutes with network time within 2 minutes tolerance is accepted")
    fun forwardJumpOverFiveMinutesWithMatchingNetworkIsAccepted() {
        val base = TrustedInstant(baseMs)
        val candidateWall = WallMs(baseMs + 15 * min)
        val networkTime = WallMs(baseMs + 15 * min - 90_000L)

        val decision = ReAnchorPolicy.evaluate(
            extrapolatedTrusted = base,
            lastTrusted = base,
            candidateWall = candidateWall,
            networkTime = networkTime,
            autoTimeEnabled = true,
            autoTimeZoneEnabled = true,
            untrustedExitTrusted = null,
            isReboot = false,
        )

        val accept = assertInstanceOf(ReAnchorDecision.Accept::class.java, decision)
        assertEquals(candidateWall, accept.newWallAnchor)
    }

    @Test
    @DisplayName("TIME-13: forward jump over 5 minutes with network mismatch over 2 minutes is rejected")
    fun forwardJumpOverFiveMinutesWithMismatchedNetworkIsRejected() {
        val base = TrustedInstant(baseMs)
        val candidateWall = WallMs(baseMs + 15 * min)
        val networkTime = WallMs(baseMs + 12 * min)

        val decision = ReAnchorPolicy.evaluate(
            extrapolatedTrusted = base,
            lastTrusted = base,
            candidateWall = candidateWall,
            networkTime = networkTime,
            autoTimeEnabled = true,
            autoTimeZoneEnabled = true,
            untrustedExitTrusted = null,
            isReboot = false,
        )

        val reject = assertInstanceOf(ReAnchorDecision.Reject::class.java, decision)
        assertEquals(ReAnchorRejectReason.NETWORK_TIME_MISMATCH, reject.reason)
    }

    @Test
    @DisplayName("TIME-14: small shift up to 5 minutes (NTP drift) is accepted without network confirmation")
    fun smallShiftUpToFiveMinutesAcceptedWithoutNetwork() {
        val base = TrustedInstant(baseMs)
        val candidateWall = WallMs(baseMs + 4 * min)

        val decision = ReAnchorPolicy.evaluate(
            extrapolatedTrusted = base,
            lastTrusted = base,
            candidateWall = candidateWall,
            networkTime = null,
            autoTimeEnabled = true,
            autoTimeZoneEnabled = true,
            untrustedExitTrusted = null,
            isReboot = false,
        )

        val accept = assertInstanceOf(ReAnchorDecision.Accept::class.java, decision)
        assertEquals(candidateWall, accept.newWallAnchor)
    }

    @Test
    @DisplayName("TIME-15: re-anchor is blocked during the 2-minute cooldown after leaving UNTRUSTED")
    fun reAnchorBlockedDuringUntrustedCooldown() {
        val exitTrusted = TrustedInstant(baseMs)
        val extrapolated = TrustedInstant(baseMs + 1 * min)
        val candidateWall = WallMs(baseMs + 2 * min)

        val decision = ReAnchorPolicy.evaluate(
            extrapolatedTrusted = extrapolated,
            lastTrusted = extrapolated,
            candidateWall = candidateWall,
            networkTime = candidateWall,
            autoTimeEnabled = true,
            autoTimeZoneEnabled = true,
            untrustedExitTrusted = exitTrusted,
            isReboot = false,
        )

        val reject = assertInstanceOf(ReAnchorDecision.Reject::class.java, decision)
        assertEquals(ReAnchorRejectReason.COOLDOWN_ACTIVE, reject.reason)
    }

    @Test
    @DisplayName("TIME-16: re-anchor is rejected when AUTO_TIME or AUTO_TIME_ZONE is disabled")
    fun reAnchorRejectedWhenAutoTimeOrZoneDisabled() {
        val base = TrustedInstant(baseMs)
        val candidateWall = WallMs(baseMs + 1 * min)

        val autoTimeOff = ReAnchorPolicy.evaluate(
            extrapolatedTrusted = base,
            lastTrusted = base,
            candidateWall = candidateWall,
            networkTime = candidateWall,
            autoTimeEnabled = false,
            autoTimeZoneEnabled = true,
            untrustedExitTrusted = null,
            isReboot = false,
        )
        assertEquals(
            ReAnchorRejectReason.AUTO_TIME_DISABLED,
            assertInstanceOf(ReAnchorDecision.Reject::class.java, autoTimeOff).reason,
        )

        val autoZoneOff = ReAnchorPolicy.evaluate(
            extrapolatedTrusted = base,
            lastTrusted = base,
            candidateWall = candidateWall,
            networkTime = candidateWall,
            autoTimeEnabled = true,
            autoTimeZoneEnabled = false,
            untrustedExitTrusted = null,
            isReboot = false,
        )
        assertEquals(
            ReAnchorRejectReason.AUTO_TIME_ZONE_DISABLED,
            assertInstanceOf(ReAnchorDecision.Reject::class.java, autoZoneOff).reason,
        )
    }
}
