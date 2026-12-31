package app.antidoomscrolling.pool

data class InstalledApp(
    val packageName: String,
    val label: String,
)

interface PackageCatalog {
    fun installedApps(): List<InstalledApp>

    fun selfAppLabel(): String
}
