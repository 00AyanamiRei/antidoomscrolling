package app.antidoomscrolling.ui.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.antidoomscrolling.application.engine.EnginePhase
import app.antidoomscrolling.application.engine.Snapshot
import app.antidoomscrolling.ui.R
import app.antidoomscrolling.ui.UnlockUiState
import app.antidoomscrolling.ui.unlock.UnlockStatusCard

@Composable
fun DashboardScreen(
    snapshot: Snapshot? = null,
    unlockState: UnlockUiState = UnlockUiState(),
    appLabels: Map<String, String> = emptyMap(),
    domainUsageMs: Map<String, Long> = emptyMap(),
    onCancelUnlockRequest: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val remainingMinutes = ((snapshot?.pool?.remainingMs ?: 0L) / 60_000L).toInt()
    val usedMinutes = ((snapshot?.pool?.usedMs ?: 0L) / 60_000L).toInt()
    val limitMinutes = ((snapshot?.pool?.dailyLimitMs ?: 3_600_000L) / 60_000L).toInt().coerceAtLeast(1)
    val progress = (usedMinutes.toFloat() / limitMinutes.toFloat()).coerceIn(0f, 1f)
    val phaseLabel = when (snapshot?.phase) {
        EnginePhase.ACTIVE -> stringResource(R.string.dashboard_phase_active)
        EnginePhase.ONBOARDING -> stringResource(R.string.dashboard_phase_onboarding)
        null -> "—"
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(R.string.dashboard_title),
            style = MaterialTheme.typography.headlineMedium,
        )
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = if (snapshot?.blockReasons.isNullOrEmpty()) {
                        stringResource(R.string.dashboard_status_ok)
                    } else {
                        stringResource(R.string.dashboard_blocked_format, snapshot.blockReasons.size)
                    },
                    style = MaterialTheme.typography.titleMedium,
                )
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = stringResource(R.string.dashboard_remaining_format, remainingMinutes),
                    style = MaterialTheme.typography.bodyLarge,
                )
                Text(
                    text = stringResource(
                        R.string.dashboard_usage_summary,
                        usedMinutes,
                        limitMinutes,
                        phaseLabel,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (snapshot?.phase == EnginePhase.ONBOARDING) {
                    Text(
                        text = stringResource(R.string.dashboard_onboarding_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
        UnlockStatusCard(
            unlockState = unlockState,
            onCancelRequest = onCancelUnlockRequest,
        )
        snapshot?.pool?.usageByPackageMs?.takeIf { it.isNotEmpty() }?.let { byPkg ->
            val sortedApps = byPkg.entries.sortedByDescending { it.value }
            val maxAppMs = sortedApps.first().value.coerceAtLeast(1L)
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.dashboard_apps_title),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    sortedApps.forEach { (pkg, ms) ->
                        val label = appLabels[pkg] ?: pkg
                        val mins = (ms / 60_000L).toInt()
                        UsageBarRow(
                            label = label,
                            minutes = mins,
                            fraction = (ms.toFloat() / maxAppMs.toFloat()).coerceIn(0f, 1f),
                        )
                    }
                }
            }
        }
        if (domainUsageMs.isNotEmpty()) {
            val sortedDomains = domainUsageMs.entries.sortedByDescending { it.value }
            val maxDomainMs = sortedDomains.first().value.coerceAtLeast(1L)
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.dashboard_sites_title),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    sortedDomains.forEach { (domain, ms) ->
                        val mins = (ms / 60_000L).toInt()
                        UsageBarRow(
                            label = domain,
                            minutes = mins,
                            fraction = (ms.toFloat() / maxDomainMs.toFloat()).coerceIn(0f, 1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun UsageBarRow(
    label: String,
    minutes: Int,
    fraction: Float,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = stringResource(R.string.limit_value_format, minutes),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        LinearProgressIndicator(
            progress = { fraction },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
