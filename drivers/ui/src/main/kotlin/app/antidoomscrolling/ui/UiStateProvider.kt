package app.antidoomscrolling.ui

import android.app.Activity
import app.antidoomscrolling.application.engine.Snapshot
import kotlinx.coroutines.flow.StateFlow

data class JournalEntry(
    val id: Long,
    val tsTrustedMs: Long,
    val eventType: String,
    val payloadSummary: String,
)

enum class PermissionKind {
    USAGE_STATS,
    ACCESSIBILITY,
    OVERLAY,
    DEVICE_ADMIN,
    BATTERY_OPTIMIZATION,
}

data class PermissionStatus(
    val usageStatsGranted: Boolean = false,
    val accessibilityEnabled: Boolean = false,
    val overlayGranted: Boolean = false,
    val deviceAdminActive: Boolean = false,
    val batteryOptimizationIgnored: Boolean = false,
) {
    val allGranted: Boolean
        get() = usageStatsGranted &&
            accessibilityEnabled &&
            overlayGranted &&
            deviceAdminActive &&
            batteryOptimizationIgnored
}

enum class TimerPhase {
    IDLE,
    PENDING,
    READY,
}

data class UnlockUiState(
    val outboundQrPayload: String? = null,
    val statusMessage: String? = null,
    val timerPhase: TimerPhase = TimerPhase.IDLE,
    val timerRemainingMs: Long = 0L,
    val accessWindowOpen: Boolean = false,
    val accessWindowRemainingMs: Long = 0L,
    val accessWindowSource: String? = null,
    val pendingSignRequestId: String? = null,
)

data class PoolAppItem(
    val packageName: String,
    val label: String,
    val isPooled: Boolean,
    val category: String,
)

interface UiStateProvider {
    val snapshots: StateFlow<Snapshot>
    val journalEntries: StateFlow<List<JournalEntry>>
    val permissionStatus: StateFlow<PermissionStatus>
    val unlockState: StateFlow<UnlockUiState>
    val poolApps: StateFlow<List<PoolAppItem>>
    val domainUsageMs: StateFlow<Map<String, Long>>
    fun refreshPermissions()
    fun openPermissionSettings(kind: PermissionKind)
    fun openPermissionSettingsFromActivity(kind: PermissionKind, activity: Activity) {
        openPermissionSettings(kind)
    }
    fun completeOnboarding()
    fun onBiometricVerified()
    fun cancelUnlockRequest()
    fun generateBindQr()
    fun generateRequestQr()
    fun onPartnerQrScanned(encoded: String)
    fun approvePendingPartnerRequest()
    fun dismissPendingPartnerRequest()
    fun requestDailyLimitChange(newLimitMinutes: Int)
    fun setAppPooled(packageName: String, pooled: Boolean)
}
