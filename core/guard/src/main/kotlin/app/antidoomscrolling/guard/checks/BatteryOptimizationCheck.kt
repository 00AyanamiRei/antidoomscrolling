package app.antidoomscrolling.guard.checks

import app.antidoomscrolling.common.block.DegradationReason
import app.antidoomscrolling.guard.CheckResult
import app.antidoomscrolling.guard.EnvironmentSample
import app.antidoomscrolling.guard.IntegrityCheck

object BatteryOptimizationCheck : IntegrityCheck {
    override fun evaluate(sample: EnvironmentSample): CheckResult =
        if (sample.batteryOptimizationIgnored) {
            CheckResult.Passed
        } else {
            CheckResult.Failed(DegradationReason.BATTERY_OPTIMIZATION_ON)
        }
}
