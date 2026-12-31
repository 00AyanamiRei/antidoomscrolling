package app.antidoomscrolling.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.antidoomscrolling.ui.PermissionKind
import app.antidoomscrolling.ui.PermissionStatus
import app.antidoomscrolling.ui.PoolAppItem
import app.antidoomscrolling.ui.R
import app.antidoomscrolling.ui.onboarding.PermissionChecklist

@Composable
fun SettingsScreen(
    permissionStatus: PermissionStatus = PermissionStatus(),
    poolApps: List<PoolAppItem> = emptyList(),
    currentLimitMinutes: Int = 60,
    accessWindowOpen: Boolean = false,
    onOpenPermissionSettings: (PermissionKind) -> Unit = {},
    onRefreshPermissions: () -> Unit = {},
    onCompleteOnboarding: (() -> Unit)? = null,
    onboardingCompleted: Boolean = false,
    onRequestLimitChange: (Int) -> Unit = {},
    onTogglePoolApp: (String, Boolean) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(R.string.settings_title),
            style = MaterialTheme.typography.headlineMedium,
        )
        Text(
            text = stringResource(R.string.settings_about),
            style = MaterialTheme.typography.bodyLarge,
        )
        LanguageSection()
        DailyLimitSection(
            currentLimitMinutes = currentLimitMinutes,
            accessWindowOpen = accessWindowOpen,
            onRequestLimitChange = onRequestLimitChange,
        )
        PermissionChecklist(
            status = permissionStatus,
            onOpenSettings = onOpenPermissionSettings,
            onRefresh = onRefreshPermissions,
            onComplete = onCompleteOnboarding,
            onboardingCompleted = onboardingCompleted,
        )
        PoolAppsSection(
            apps = poolApps,
            onToggleApp = onTogglePoolApp,
        )
    }
}
