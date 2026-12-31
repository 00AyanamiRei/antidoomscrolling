package app.antidoomscrolling.ui.settings

import android.app.LocaleManager
import android.os.LocaleList
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.antidoomscrolling.ui.R

@Composable
fun LanguageSection(
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val localeManager = remember(context) { context.getSystemService(LocaleManager::class.java) }
    val currentTag = remember(localeManager) {
        val tags = localeManager?.applicationLocales?.toLanguageTags().orEmpty()
        when {
            tags.startsWith("uk") -> "uk"
            tags.startsWith("en") -> "en"
            else -> ""
        }
    }

    Card(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.language_section_title),
                style = MaterialTheme.typography.titleMedium,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LanguageChip(
                    label = stringResource(R.string.language_system),
                    selected = currentTag.isEmpty(),
                    onClick = { localeManager?.applicationLocales = LocaleList.getEmptyLocaleList() },
                )
                LanguageChip(
                    label = stringResource(R.string.language_english),
                    selected = currentTag == "en",
                    onClick = { localeManager?.applicationLocales = LocaleList.forLanguageTags("en") },
                )
                LanguageChip(
                    label = stringResource(R.string.language_ukrainian),
                    selected = currentTag == "uk",
                    onClick = { localeManager?.applicationLocales = LocaleList.forLanguageTags("uk") },
                )
            }
        }
    }
}

@Composable
private fun LanguageChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(text = label) },
    )
}
