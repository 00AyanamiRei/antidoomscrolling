package app.antidoomscrolling.guard

import app.antidoomscrolling.common.block.BlockReason
import app.antidoomscrolling.common.block.toBlockReason

sealed interface BlockDecision {
    data object Allowed : BlockDecision

    data class Blocked(val reasons: Set<BlockReason>) : BlockDecision {
        init {
            require(reasons.isNotEmpty()) { "Blocked decision must contain at least one reason." }
        }
    }
}

object BlockDecisionPolicy {
    fun decide(
        protection: ProtectionState,
        isLimitReached: Boolean,
        isAccessWindowOpen: Boolean,
    ): BlockDecision {
        if (isAccessWindowOpen) {
            return BlockDecision.Allowed
        }

        val reasons = buildSet {
            if (isLimitReached) {
                add(BlockReason.LimitReached)
            }
            if (protection is ProtectionState.Degraded) {
                protection.reasons.forEach { add(it.toBlockReason()) }
            }
        }

        return if (reasons.isEmpty()) {
            BlockDecision.Allowed
        } else {
            BlockDecision.Blocked(reasons)
        }
    }
}
