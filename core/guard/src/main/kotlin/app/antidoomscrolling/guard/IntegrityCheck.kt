package app.antidoomscrolling.guard

import app.antidoomscrolling.common.block.DegradationReason

sealed interface CheckResult {
    data object Passed : CheckResult

    data class Failed(val reason: DegradationReason) : CheckResult
}

interface IntegrityCheck {
    fun evaluate(sample: EnvironmentSample): CheckResult
}
