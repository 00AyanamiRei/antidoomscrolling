package app.antidoomscrolling.ui.unlock

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.antidoomscrolling.ui.R
import app.antidoomscrolling.ui.TimerPhase
import app.antidoomscrolling.ui.UnlockUiState

@Composable
fun UnlockStatusCard(
    unlockState: UnlockUiState,
    onCancelRequest: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val showTimer = unlockState.timerPhase == TimerPhase.PENDING ||
        unlockState.timerPhase == TimerPhase.READY
    val showWindow = unlockState.accessWindowOpen
    if (!showTimer && !showWindow) return

    Card(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (showWindow) {
                val sourceLabel = when (unlockState.accessWindowSource) {
                    "PARTNER" -> stringResource(R.string.unlock_source_partner)
                    else -> stringResource(R.string.unlock_source_timer)
                }
                Text(
                    text = stringResource(
                        R.string.unlock_status_window_format,
                        sourceLabel,
                        formatMmSs(unlockState.accessWindowRemainingMs),
                    ),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            if (showTimer) {
                val textRes = if (unlockState.timerPhase == TimerPhase.READY) {
                    R.string.unlock_status_ready_format
                } else {
                    R.string.unlock_status_pending_format
                }
                Text(
                    text = stringResource(textRes, formatMmSs(unlockState.timerRemainingMs)),
                    style = MaterialTheme.typography.bodyLarge,
                )
                OutlinedButton(
                    onClick = onCancelRequest,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(text = stringResource(R.string.unlock_cancel_request))
                }
            }
        }
    }
}

private fun formatMmSs(ms: Long): String {
    val totalSeconds = (ms / 1_000L).coerceAtLeast(0L)
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return "%02d:%02d".format(minutes, seconds)
}
