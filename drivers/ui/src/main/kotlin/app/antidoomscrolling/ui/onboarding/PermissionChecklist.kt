package app.antidoomscrolling.ui.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.antidoomscrolling.ui.PermissionKind
import app.antidoomscrolling.ui.PermissionStatus
import app.antidoomscrolling.ui.R

@Composable
fun PermissionChecklist(
    status: PermissionStatus,
    onOpenSettings: (PermissionKind) -> Unit,
    onRefresh: () -> Unit,
    onComplete: (() -> Unit)? = null,
    onboardingCompleted: Boolean = false,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(R.string.onboarding_title),
            style = MaterialTheme.typography.titleLarge,
        )
        Text(
            text = stringResource(R.string.onboarding_subtitle),
            style = MaterialTheme.typography.bodyMedium,
        )
        PermissionRow(
            title = stringResource(R.string.perm_usage_stats),
            granted = status.usageStatsGranted,
            onOpenSettings = { onOpenSettings(PermissionKind.USAGE_STATS) },
        )
        PermissionRow(
            title = stringResource(R.string.perm_accessibility),
            granted = status.accessibilityEnabled,
            onOpenSettings = { onOpenSettings(PermissionKind.ACCESSIBILITY) },
        )
        PermissionRow(
            title = stringResource(R.string.perm_overlay),
            granted = status.overlayGranted,
            onOpenSettings = { onOpenSettings(PermissionKind.OVERLAY) },
        )
        PermissionRow(
            title = stringResource(R.string.perm_device_admin),
            granted = status.deviceAdminActive,
            onOpenSettings = { onOpenSettings(PermissionKind.DEVICE_ADMIN) },
        )
        PermissionRow(
            title = stringResource(R.string.perm_battery),
            granted = status.batteryOptimizationIgnored,
            onOpenSettings = { onOpenSettings(PermissionKind.BATTERY_OPTIMIZATION) },
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = onRefresh,
                modifier = Modifier.weight(1f),
            ) {
                Text(text = stringResource(R.string.perm_action_refresh))
            }
            if (onboardingCompleted) {
                Text(
                    text = stringResource(R.string.onboarding_completed_status),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .weight(1f)
                        .align(Alignment.CenterVertically),
                )
            } else if (onComplete != null) {
                Button(
                    onClick = onComplete,
                    enabled = status.allGranted,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(text = stringResource(R.string.onboarding_complete))
                }
            }
        }
    }
}

@Composable
private fun PermissionRow(
    title: String,
    granted: Boolean,
    onOpenSettings: () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    text = stringResource(
                        if (granted) R.string.perm_status_granted else R.string.perm_status_missing,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (granted) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.error
                    },
                )
            }
            if (!granted) {
                OutlinedButton(onClick = onOpenSettings) {
                    Text(text = stringResource(R.string.perm_action_grant))
                }
            }
        }
    }
}
