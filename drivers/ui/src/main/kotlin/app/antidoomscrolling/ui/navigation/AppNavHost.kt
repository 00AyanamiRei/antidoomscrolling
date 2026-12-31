package app.antidoomscrolling.ui.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import app.antidoomscrolling.application.engine.EnginePhase
import app.antidoomscrolling.application.engine.Snapshot
import app.antidoomscrolling.ui.JournalEntry
import app.antidoomscrolling.ui.PermissionKind
import app.antidoomscrolling.ui.PermissionStatus
import app.antidoomscrolling.ui.PoolAppItem
import app.antidoomscrolling.ui.UnlockUiState
import app.antidoomscrolling.ui.dashboard.DashboardScreen
import app.antidoomscrolling.ui.journal.JournalScreen
import app.antidoomscrolling.ui.settings.SettingsScreen
import app.antidoomscrolling.ui.unlock.UnlockScreen

@Composable
fun AppNavHost(
    snapshot: Snapshot? = null,
    journalEntries: List<JournalEntry> = emptyList(),
    permissionStatus: PermissionStatus = PermissionStatus(),
    unlockState: UnlockUiState = UnlockUiState(),
    poolApps: List<PoolAppItem> = emptyList(),
    domainUsageMs: Map<String, Long> = emptyMap(),
    onOpenPermissionSettings: (PermissionKind) -> Unit = {},
    onRefreshPermissions: () -> Unit = {},
    onCompleteOnboarding: (() -> Unit)? = null,
    onBiometricVerified: () -> Unit = {},
    onCancelUnlockRequest: () -> Unit = {},
    onGenerateBindQr: () -> Unit = {},
    onGenerateRequestQr: () -> Unit = {},
    onPartnerQrScanned: (String) -> Unit = {},
    onApprovePartnerRequest: () -> Unit = {},
    onDismissPartnerRequest: () -> Unit = {},
    onRequestLimitChange: (Int) -> Unit = {},
    onTogglePoolApp: (String, Boolean) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier,
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    Scaffold(
        modifier = modifier,
        bottomBar = {
            NavigationBar {
                MainTab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = currentRoute == tab.route,
                        onClick = {
                            navController.navigate(tab.route) {
                                popUpTo(MainTab.DASHBOARD.route) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = {},
                        label = { Text(text = stringResource(tab.labelRes)) },
                    )
                }
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = MainTab.DASHBOARD.route,
            modifier = Modifier.padding(innerPadding),
        ) {
            composable(MainTab.DASHBOARD.route) {
                DashboardScreen(
                    snapshot = snapshot,
                    unlockState = unlockState,
                    appLabels = poolApps.associate { it.packageName to it.label },
                    domainUsageMs = domainUsageMs,
                    onCancelUnlockRequest = onCancelUnlockRequest,
                )
            }
            composable(MainTab.UNLOCK.route) {
                UnlockScreen(
                    unlockState = unlockState,
                    onBiometricVerified = onBiometricVerified,
                    onCancelUnlockRequest = onCancelUnlockRequest,
                    onGenerateBindQr = onGenerateBindQr,
                    onGenerateRequestQr = onGenerateRequestQr,
                    onQrScanned = onPartnerQrScanned,
                    onApprovePartnerRequest = onApprovePartnerRequest,
                    onDismissPartnerRequest = onDismissPartnerRequest,
                )
            }
            composable(MainTab.JOURNAL.route) {
                JournalScreen(
                    snapshot = snapshot,
                    journalEntries = journalEntries,
                    appLabels = poolApps.associate { it.packageName to it.label },
                )
            }
            composable(MainTab.SETTINGS.route) {
                val limitMinutes = ((snapshot?.pool?.dailyLimitMs ?: 3_600_000L) / 60_000L).toInt()
                SettingsScreen(
                    permissionStatus = permissionStatus,
                    poolApps = poolApps,
                    currentLimitMinutes = limitMinutes,
                    accessWindowOpen = unlockState.accessWindowOpen,
                    onOpenPermissionSettings = onOpenPermissionSettings,
                    onRefreshPermissions = onRefreshPermissions,
                    onCompleteOnboarding = onCompleteOnboarding,
                    onboardingCompleted = snapshot?.phase == EnginePhase.ACTIVE,
                    onRequestLimitChange = onRequestLimitChange,
                    onTogglePoolApp = onTogglePoolApp,
                )
            }
        }
    }
}
