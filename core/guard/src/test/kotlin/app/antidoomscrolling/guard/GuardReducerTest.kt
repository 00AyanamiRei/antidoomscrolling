package app.antidoomscrolling.guard

import app.antidoomscrolling.common.block.DegradationReason
import app.antidoomscrolling.common.engine.Effect
import app.antidoomscrolling.common.engine.NotificationKind
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class GuardReducerTest {
    private val reducer = GuardReducer()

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
    fun `all healthy sample keeps state Ok with no effects`() {
        val step = reducer.reduce(ProtectionState.Ok, GuardEvent.EnvironmentSampled(healthySample()))
        assertEquals(ProtectionState.Ok, step.state)
        assertTrue(step.effects.isEmpty())
    }

    @Test
    fun `multiple failures are all collected and trigger guard degraded notification`() {
        val sample = healthySample().copy(
            usageStatsGranted = false,
            overlayGranted = false,
            timeTrusted = false,
        )
        val step = reducer.reduce(ProtectionState.Ok, GuardEvent.EnvironmentSampled(sample))
        assertEquals(
            ProtectionState.Degraded(
                setOf(
                    DegradationReason.USAGE_STATS_REVOKED,
                    DegradationReason.OVERLAY_REVOKED,
                    DegradationReason.TIME_UNTRUSTED,
                ),
            ),
            step.state,
        )
        assertEquals(listOf(Effect.Notify(NotificationKind.GUARD_DEGRADED)), step.effects)
    }

    @Test
    fun `same degraded state does not spam notifications`() {
        val sample = healthySample().copy(deviceAdminActive = false)
        val degraded = ProtectionState.Degraded(setOf(DegradationReason.DEVICE_ADMIN_OFF))
        val step = reducer.reduce(degraded, GuardEvent.EnvironmentSampled(sample))
        assertEquals(degraded, step.state)
        assertTrue(step.effects.isEmpty())
    }

    @Test
    fun `recovering from degraded to Ok emits status updated`() {
        val degraded = ProtectionState.Degraded(setOf(DegradationReason.OVERLAY_REVOKED))
        val step = reducer.reduce(degraded, GuardEvent.EnvironmentSampled(healthySample()))
        assertEquals(ProtectionState.Ok, step.state)
        assertEquals(listOf(Effect.Notify(NotificationKind.STATUS_UPDATED)), step.effects)
    }
}
