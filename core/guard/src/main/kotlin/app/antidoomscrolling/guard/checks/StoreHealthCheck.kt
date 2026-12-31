package app.antidoomscrolling.guard.checks

import app.antidoomscrolling.common.block.DegradationReason
import app.antidoomscrolling.guard.CheckResult
import app.antidoomscrolling.guard.EnvironmentSample
import app.antidoomscrolling.guard.IntegrityCheck

object StoreHealthCheck : IntegrityCheck {
    override fun evaluate(sample: EnvironmentSample): CheckResult =
        if (sample.storeHealthy) {
            CheckResult.Passed
        } else {
            CheckResult.Failed(DegradationReason.STORE_CORRUPTED)
        }
}

val DefaultIntegrityChecks: List<IntegrityCheck> = listOf(
    UsageStatsCheck,
    AccessibilityCheck,
    OverlayCheck,
    DeviceAdminCheck,
    BatteryOptimizationCheck,
    TrustedTimeCheck,
    StoreHealthCheck,
)
