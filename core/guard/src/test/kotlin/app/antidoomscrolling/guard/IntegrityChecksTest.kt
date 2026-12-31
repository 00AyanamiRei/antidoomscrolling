package app.antidoomscrolling.guard

import app.antidoomscrolling.common.block.DegradationReason
import app.antidoomscrolling.guard.checks.AccessibilityCheck
import app.antidoomscrolling.guard.checks.BatteryOptimizationCheck
import app.antidoomscrolling.guard.checks.DeviceAdminCheck
import app.antidoomscrolling.guard.checks.OverlayCheck
import app.antidoomscrolling.guard.checks.StoreHealthCheck
import app.antidoomscrolling.guard.checks.TrustedTimeCheck
import app.antidoomscrolling.guard.checks.UsageStatsCheck
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class IntegrityChecksTest {
    private fun healthySample(): EnvironmentSample = EnvironmentSample(
        usageStatsGranted = true,
        accessibilityEnabled = true,
        accessibilityConnected = true,
        overlayGranted = true,
        deviceAdminActive = true,
        batteryOptimizationIgnored = true,
        timeTrusted = true,
        storeHealthy = true,
    )

    @Test
    fun `healthy sample passes every check`() {
        val sample = healthySample()
        assertEquals(CheckResult.Passed, UsageStatsCheck.evaluate(sample))
        assertEquals(CheckResult.Passed, AccessibilityCheck.evaluate(sample))
        assertEquals(CheckResult.Passed, OverlayCheck.evaluate(sample))
        assertEquals(CheckResult.Passed, DeviceAdminCheck.evaluate(sample))
        assertEquals(CheckResult.Passed, BatteryOptimizationCheck.evaluate(sample))
        assertEquals(CheckResult.Passed, TrustedTimeCheck.evaluate(sample))
        assertEquals(CheckResult.Passed, StoreHealthCheck.evaluate(sample))
    }

    @Test
    fun `accessibility check distinguishes off from disconnected`() {
        assertEquals(
            CheckResult.Failed(DegradationReason.ACCESSIBILITY_OFF),
            AccessibilityCheck.evaluate(healthySample().copy(accessibilityEnabled = false, accessibilityConnected = false)),
        )
        assertEquals(
            CheckResult.Failed(DegradationReason.ACCESSIBILITY_DISCONNECTED),
            AccessibilityCheck.evaluate(healthySample().copy(accessibilityEnabled = true, accessibilityConnected = false)),
        )
    }

    @Test
    fun `each failed flag maps to expected degradation reason`() {
        assertEquals(
            CheckResult.Failed(DegradationReason.USAGE_STATS_REVOKED),
            UsageStatsCheck.evaluate(healthySample().copy(usageStatsGranted = false)),
        )
        assertEquals(
            CheckResult.Failed(DegradationReason.OVERLAY_REVOKED),
            OverlayCheck.evaluate(healthySample().copy(overlayGranted = false)),
        )
        assertEquals(
            CheckResult.Failed(DegradationReason.DEVICE_ADMIN_OFF),
            DeviceAdminCheck.evaluate(healthySample().copy(deviceAdminActive = false)),
        )
        assertEquals(
            CheckResult.Failed(DegradationReason.BATTERY_OPTIMIZATION_ON),
            BatteryOptimizationCheck.evaluate(healthySample().copy(batteryOptimizationIgnored = false)),
        )
        assertEquals(
            CheckResult.Failed(DegradationReason.TIME_UNTRUSTED),
            TrustedTimeCheck.evaluate(healthySample().copy(timeTrusted = false)),
        )
        assertEquals(
            CheckResult.Failed(DegradationReason.STORE_CORRUPTED),
            StoreHealthCheck.evaluate(healthySample().copy(storeHealthy = false)),
        )
    }
}
