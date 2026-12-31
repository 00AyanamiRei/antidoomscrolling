package app.antidoomscrolling.ui

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.antidoomscrolling.ui.navigation.AppNavHost
import app.antidoomscrolling.ui.theme.AntidoomscrollingTheme

class MainActivity : FragmentActivity() {
    private var stateProvider: UiStateProvider? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val provider = application as? UiStateProvider
        stateProvider = provider
        setContent {
            AntidoomscrollingTheme {
                val snapshot = provider?.snapshots?.collectAsStateWithLifecycle()?.value
                val journalEntries = provider?.journalEntries?.collectAsStateWithLifecycle()?.value.orEmpty()
                val permissionStatus = provider?.permissionStatus?.collectAsStateWithLifecycle()?.value
                    ?: PermissionStatus()
                val unlockState = provider?.unlockState?.collectAsStateWithLifecycle()?.value
                    ?: UnlockUiState()
                val poolApps = provider?.poolApps?.collectAsStateWithLifecycle()?.value.orEmpty()
                val domainUsageMs = provider?.domainUsageMs?.collectAsStateWithLifecycle()?.value.orEmpty()
                AppNavHost(
                    snapshot = snapshot,
                    journalEntries = journalEntries,
                    permissionStatus = permissionStatus,
                    unlockState = unlockState,
                    poolApps = poolApps,
                    domainUsageMs = domainUsageMs,
                    onOpenPermissionSettings = { kind ->
                        provider?.openPermissionSettingsFromActivity(kind, this@MainActivity)
                    },
                    onRefreshPermissions = { provider?.refreshPermissions() },
                    onCompleteOnboarding = { provider?.completeOnboarding() },
                    onBiometricVerified = { provider?.onBiometricVerified() },
                    onCancelUnlockRequest = { provider?.cancelUnlockRequest() },
                    onGenerateBindQr = { provider?.generateBindQr() },
                    onGenerateRequestQr = { provider?.generateRequestQr() },
                    onPartnerQrScanned = { encoded -> provider?.onPartnerQrScanned(encoded) },
                    onApprovePartnerRequest = { provider?.approvePendingPartnerRequest() },
                    onDismissPartnerRequest = { provider?.dismissPendingPartnerRequest() },
                    onRequestLimitChange = { minutes -> provider?.requestDailyLimitChange(minutes) },
                    onTogglePoolApp = { pkg, pooled -> provider?.setAppPooled(pkg, pooled) },
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        stateProvider?.refreshPermissions()
    }
}
