package app.antidoomscrolling.guard.checks

import app.antidoomscrolling.common.block.DegradationReason
import app.antidoomscrolling.guard.CheckResult
import app.antidoomscrolling.guard.EnvironmentSample
import app.antidoomscrolling.guard.IntegrityCheck

object AccessibilityCheck : IntegrityCheck {
    override fun evaluate(sample: EnvironmentSample): CheckResult = when {
        !sample.accessibilityEnabled -> CheckResult.Failed(DegradationReason.ACCESSIBILITY_OFF)
        !sample.accessibilityConnected -> CheckResult.Failed(DegradationReason.ACCESSIBILITY_DISCONNECTED)
        else -> CheckResult.Passed
    }
}
