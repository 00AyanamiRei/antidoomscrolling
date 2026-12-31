package app.antidoomscrolling.ui.settings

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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.antidoomscrolling.ui.R

@Composable
fun DailyLimitSection(
    currentLimitMinutes: Int,
    accessWindowOpen: Boolean,
    onRequestLimitChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val safeCurrent = currentLimitMinutes.coerceIn(MIN_LIMIT_MIN, MAX_LIMIT_MIN)
    var selectedMinutes by remember(safeCurrent) { mutableIntStateOf(safeCurrent) }
    val isIncreasing = selectedMinutes > safeCurrent
    val canApply = selectedMinutes != safeCurrent && (!isIncreasing || accessWindowOpen)

    Card(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.limit_section_title),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = stringResource(R.string.limit_current_format, safeCurrent),
                style = MaterialTheme.typography.bodyLarge,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedButton(
                    onClick = { selectedMinutes = (selectedMinutes - STEP_MIN).coerceAtLeast(MIN_LIMIT_MIN) },
                ) {
                    Text(text = "-$STEP_MIN")
                }
                Text(
                    text = stringResource(R.string.limit_value_format, selectedMinutes),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                OutlinedButton(
                    onClick = { selectedMinutes = (selectedMinutes + STEP_MIN).coerceAtMost(MAX_LIMIT_MIN) },
                ) {
                    Text(text = "+$STEP_MIN")
                }
            }
            Text(
                text = stringResource(
                    when {
                        accessWindowOpen -> R.string.limit_hint_increase_unlocked
                        isIncreasing -> R.string.limit_hint_increase_locked
                        else -> R.string.limit_hint_decrease
                    },
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(
                onClick = { onRequestLimitChange(selectedMinutes) },
                enabled = canApply,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(text = stringResource(R.string.limit_apply_action, selectedMinutes))
            }
        }
    }
}

private const val MIN_LIMIT_MIN = 5
private const val MAX_LIMIT_MIN = 480
private const val STEP_MIN = 5
