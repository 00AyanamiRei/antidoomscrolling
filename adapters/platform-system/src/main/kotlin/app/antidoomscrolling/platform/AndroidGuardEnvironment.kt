package app.antidoomscrolling.platform

import android.app.AppOpsManager
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.os.PowerManager
import android.os.Process
import android.provider.Settings
import app.antidoomscrolling.guard.EnvironmentSample
import app.antidoomscrolling.guard.GuardEnvironment

class AndroidGuardEnvironment(
    private val context: Context,
    private val deviceAdminComponent: ComponentName,
    private val accessibilityServiceComponent: ComponentName,
    private val isAccessibilityConnected: () -> Boolean,
    private val isTimeTrusted: () -> Boolean,
    private val isStoreHealthy: () -> Boolean,
) : GuardEnvironment {
    override fun sample(): EnvironmentSample = EnvironmentSample(
        usageStatsGranted = hasUsageStatsPermission(),
        accessibilityEnabled = isAccessibilityServiceEnabled(),
        accessibilityConnected = isAccessibilityConnected(),
        overlayGranted = Settings.canDrawOverlays(context),
        deviceAdminActive = isDeviceAdminActive(),
        batteryOptimizationIgnored = isBatteryOptimizationIgnored(),
        timeTrusted = isTimeTrusted(),
        storeHealthy = isStoreHealthy(),
    )

    private fun hasUsageStatsPermission(): Boolean {
        val appOps = context.getSystemService(AppOpsManager::class.java) ?: return false
        val mode = appOps.unsafeCheckOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            Process.myUid(),
            context.packageName,
        )
        return mode == AppOpsManager.MODE_ALLOWED
    }

    private fun isAccessibilityServiceEnabled(): Boolean {
        val enabled = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
        ) ?: return false
        val flat = accessibilityServiceComponent.flattenToString()
        val short = accessibilityServiceComponent.flattenToShortString()
        return enabled.split(':').any { it.equals(flat, ignoreCase = true) || it.equals(short, ignoreCase = true) }
    }

    private fun isDeviceAdminActive(): Boolean {
        val dpm = context.getSystemService(DevicePolicyManager::class.java) ?: return false
        return dpm.isAdminActive(deviceAdminComponent)
    }

    private fun isBatteryOptimizationIgnored(): Boolean {
        val pm = context.getSystemService(PowerManager::class.java) ?: return false
        return pm.isIgnoringBatteryOptimizations(context.packageName)
    }
}
