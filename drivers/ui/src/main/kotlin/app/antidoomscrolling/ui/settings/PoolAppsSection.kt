package app.antidoomscrolling.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.antidoomscrolling.ui.PoolAppItem
import app.antidoomscrolling.ui.R

@Composable
fun PoolAppsSection(
    apps: List<PoolAppItem>,
    onToggleApp: (String, Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val selectedCount = apps.count { it.isPooled }
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(R.string.pool_section_title),
            style = MaterialTheme.typography.titleLarge,
        )
        Text(
            text = stringResource(R.string.pool_section_summary, selectedCount, apps.size),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (apps.isEmpty()) {
            Text(
                text = stringResource(R.string.pool_section_empty),
                style = MaterialTheme.typography.bodyMedium,
            )
        } else {
            apps.forEach { item ->
                val categoryText = when (item.category) {
                    "SOCIAL_OR_VIDEO" -> stringResource(R.string.pool_category_social)
                    "BROWSER" -> stringResource(R.string.pool_category_browser)
                    else -> stringResource(R.string.pool_category_other)
                }
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.bodyLarge,
                            )
                            Text(
                                text = "$categoryText · ${item.packageName}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = item.isPooled,
                            onCheckedChange = { checked -> onToggleApp(item.packageName, checked) },
                        )
                    }
                }
            }
        }
    }
}
