package app.antidoomscrolling.guard

data class EnvironmentSample(
    val usageStatsGranted: Boolean,
    val accessibilityEnabled: Boolean,
    val accessibilityConnected: Boolean,
    val overlayGranted: Boolean,
    val deviceAdminActive: Boolean,
    val batteryOptimizationIgnored: Boolean,
    val timeTrusted: Boolean,
    val storeHealthy: Boolean,
)

interface GuardEnvironment {
    fun sample(): EnvironmentSample
}
