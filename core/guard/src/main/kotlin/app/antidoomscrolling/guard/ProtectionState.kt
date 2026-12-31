package app.antidoomscrolling.guard

import app.antidoomscrolling.common.block.DegradationReason

sealed interface ProtectionState {
    data object Ok : ProtectionState

    data class Degraded(val reasons: Set<DegradationReason>) : ProtectionState {
        init {
            require(reasons.isNotEmpty()) { "Degraded state must contain at least one reason." }
        }
    }
}
