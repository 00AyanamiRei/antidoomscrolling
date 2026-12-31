package app.antidoomscrolling.platform

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import app.antidoomscrolling.pool.InstalledApp
import app.antidoomscrolling.pool.PackageCatalog

class AndroidPackageCatalog(
    private val context: Context,
) : PackageCatalog {
    private val pm: PackageManager = context.packageManager

    override fun installedApps(): List<InstalledApp> {
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return pm.queryIntentActivities(launcherIntent, PackageManager.ResolveInfoFlags.of(0))
            .mapNotNull { resolveInfo ->
                val appInfo = resolveInfo.activityInfo?.applicationInfo ?: return@mapNotNull null
                InstalledApp(
                    packageName = appInfo.packageName,
                    label = pm.getApplicationLabel(appInfo).toString(),
                )
            }
            .distinctBy { it.packageName }
    }

    override fun selfAppLabel(): String {
        val info = pm.getApplicationInfo(
            context.packageName,
            PackageManager.ApplicationInfoFlags.of(0),
        )
        return pm.getApplicationLabel(info).toString()
    }
}
