package app.antidoomscrolling.watchdog

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class PackageAddedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_PACKAGE_ADDED) return
        if (intent.getBooleanExtra(Intent.EXTRA_REPLACING, false)) return
        val packageName = intent.data?.schemeSpecificPart ?: return
        onPackageAdded(packageName)
    }

    companion object {
        @Volatile
        var onPackageAdded: (String) -> Unit = {}
    }
}
