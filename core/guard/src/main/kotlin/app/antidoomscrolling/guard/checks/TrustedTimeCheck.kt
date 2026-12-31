package app.antidoomscrolling.guard.checks

import app.antidoomscrolling.common.block.DegradationReason
import app.antidoomscrolling.guard.CheckResult
import app.antidoomscrolling.guard.EnvironmentSample
import app.antidoomscrolling.guard.IntegrityCheck

object TrustedTimeCheck : IntegrityCheck {
    override fun evaluate(sample: EnvironmentSample): CheckResult =
        if (sample.timeTrusted) {
            CheckResult.Passed
        } else {
            CheckResult.Failed(DegradationReason.TIME_UNTRUSTED)
        }
}
