package app.antidoomscrolling.ui.navigation

import androidx.annotation.StringRes
import app.antidoomscrolling.ui.R

enum class MainTab(
    val route: String,
    @param:StringRes val labelRes: Int,
) {
    DASHBOARD("dashboard", R.string.tab_dashboard),
    UNLOCK("unlock", R.string.tab_unlock),
    JOURNAL("journal", R.string.tab_journal),
    SETTINGS("settings", R.string.tab_settings),
}
