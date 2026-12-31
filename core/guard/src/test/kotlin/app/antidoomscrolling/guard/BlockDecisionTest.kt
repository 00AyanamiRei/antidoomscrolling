package app.antidoomscrolling.guard

import app.antidoomscrolling.common.block.BlockReason
import app.antidoomscrolling.common.block.DegradationReason
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class BlockDecisionTest {
    @Test
    fun `ok and within limit is allowed`() {
        assertEquals(
            BlockDecision.Allowed,
            BlockDecisionPolicy.decide(ProtectionState.Ok, isLimitReached = false, isAccessWindowOpen = false),
        )
    }

    @Test
    fun `limit reached blocks with LimitReached`() {
        assertEquals(
            BlockDecision.Blocked(setOf(BlockReason.LimitReached)),
            BlockDecisionPolicy.decide(ProtectionState.Ok, isLimitReached = true, isAccessWindowOpen = false),
        )
    }

    @Test
    fun `degraded and limit reached combines all reasons`() {
        val decision = BlockDecisionPolicy.decide(
            protection = ProtectionState.Degraded(
                setOf(DegradationReason.USAGE_STATS_REVOKED, DegradationReason.TIME_UNTRUSTED),
            ),
            isLimitReached = true,
            isAccessWindowOpen = false,
        )
        assertEquals(
            BlockDecision.Blocked(
                setOf(
                    BlockReason.LimitReached,
                    BlockReason.Degraded(DegradationReason.USAGE_STATS_REVOKED),
                    BlockReason.Degraded(DegradationReason.TIME_UNTRUSTED),
                ),
            ),
            decision,
        )
    }

    @Test
    fun `open access window allows even when degraded or limit reached`() {
        val decision = BlockDecisionPolicy.decide(
            protection = ProtectionState.Degraded(setOf(DegradationReason.OVERLAY_REVOKED)),
            isLimitReached = true,
            isAccessWindowOpen = true,
        )
        assertEquals(BlockDecision.Allowed, decision)
    }
}
