package app.antidoomscrolling

import android.app.Activity
import android.app.Application
import app.antidoomscrolling.application.engine.Snapshot
import app.antidoomscrolling.ui.JournalEntry
import app.antidoomscrolling.ui.PermissionKind
import app.antidoomscrolling.ui.PermissionStatus
import app.antidoomscrolling.ui.PoolAppItem
import app.antidoomscrolling.ui.UiStateProvider
import app.antidoomscrolling.ui.UnlockUiState
import kotlinx.coroutines.flow.StateFlow

class App : Application(), UiStateProvider {
    lateinit var container: AppContainer
        private set

    override val snapshots: StateFlow<Snapshot>
        get() = container.engine.snapshots

    override val journalEntries: StateFlow<List<JournalEntry>>
        get() = container.journalEntries

    override val permissionStatus: StateFlow<PermissionStatus>
        get() = container.permissionStatus

    override val unlockState: StateFlow<UnlockUiState>
        get() = container.unlockState

    override val poolApps: StateFlow<List<PoolAppItem>>
        get() = container.poolApps

    override val domainUsageMs: StateFlow<Map<String, Long>>
        get() = container.domainUsageMs

    override fun refreshPermissions() {
        container.refreshPermissions()
    }

    override fun openPermissionSettings(kind: PermissionKind) {
        container.openPermissionSettings(kind)
    }

    override fun openPermissionSettingsFromActivity(kind: PermissionKind, activity: Activity) {
        container.openPermissionSettings(kind, activity)
    }

    override fun completeOnboarding() {
        container.completeOnboarding()
    }

    override fun onBiometricVerified() {
        container.onBiometricVerified()
    }

    override fun cancelUnlockRequest() {
        container.cancelUnlockRequest()
    }

    override fun generateBindQr() {
        container.generateBindQr()
    }

    override fun generateRequestQr() {
        container.generateRequestQr()
    }

    override fun onPartnerQrScanned(encoded: String) {
        container.onPartnerQrScanned(encoded)
    }

    override fun approvePendingPartnerRequest() {
        container.approvePendingPartnerRequest()
    }

    override fun dismissPendingPartnerRequest() {
        container.dismissPendingPartnerRequest()
    }

    override fun requestDailyLimitChange(newLimitMinutes: Int) {
        container.requestDailyLimitChange(newLimitMinutes)
    }

    override fun setAppPooled(packageName: String, pooled: Boolean) {
        container.setAppPooled(packageName, pooled)
    }

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.start()
    }
}
