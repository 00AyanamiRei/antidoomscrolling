package app.antidoomscrolling.accessibility

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import app.antidoomscrolling.application.engine.BlockPolicy
import app.antidoomscrolling.application.engine.BlockVerdict
import app.antidoomscrolling.common.block.BlockReason
import app.antidoomscrolling.guard.ScreenKind
import app.antidoomscrolling.pool.BrowserContentState

class GuardAccessibilityService : AccessibilityService() {
    private val settingsInterceptor = SettingsInterceptor()
    private var lastReportedBrowserKey: Triple<String, BrowserContentState, String?>? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        activeInstance = this
        isConnected = true
        onConnectionChanged(true)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        if (!isSettingsGuardWindowOpen()) {
            val appLabel = applicationInfo.loadLabel(packageManager).toString()
            val intercepted = settingsInterceptor.intercept(event, appLabel, rootInActiveWindow)
            if (intercepted != null) {
                onSettingsTamperAttempt(intercepted)
                performGlobalAction(GLOBAL_ACTION_HOME)
                return
            }
        }
        val pkg = event.packageName?.toString() ?: return
        lastForegroundPackage = pkg
        if (pkg == packageName) return

        val policy = currentPolicyProvider()
        val reader = browserContentReader
        if (reader != null && reader.isKnownBrowser(pkg)) {
            val root = rootInActiveWindow
            val contentState = reader.readState(pkg, root)
            val matchedDomain = if (contentState == BrowserContentState.TARGET_DOMAIN) {
                reader.readTargetDomain(pkg, root)
            } else {
                null
            }
            lastBrowserContentState = contentState
            val key = Triple(pkg, contentState, matchedDomain)
            if (key != lastReportedBrowserKey) {
                lastReportedBrowserKey = key
                onBrowserContentChanged(pkg, contentState, matchedDomain)
            }
            val currentVerdict = policy.verdict
            if (contentState == BrowserContentState.TARGET_DOMAIN && currentVerdict is BlockVerdict.Blocked) {
                performGlobalAction(GLOBAL_ACTION_HOME)
                onBlockedAppAttempt(currentVerdict.reasons)
                return
            }
        } else if (lastReportedBrowserKey != null) {
            val prevPkg = lastReportedBrowserKey?.first
            lastReportedBrowserKey = null
            lastBrowserContentState = null
            if (prevPkg != null) {
                onBrowserContentChanged(prevPkg, BrowserContentState.OTHER_DOMAIN, null)
            }
        }

        val verdict = policy.evaluate(pkg)
        if (verdict is BlockVerdict.Blocked) {
            performGlobalAction(GLOBAL_ACTION_HOME)
            onBlockedAppAttempt(verdict.reasons)
        }
    }

    override fun onInterrupt() = Unit

    override fun onUnbind(intent: Intent?): Boolean {
        activeInstance = null
        isConnected = false
        lastReportedBrowserKey = null
        lastBrowserContentState = null
        onConnectionChanged(false)
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        activeInstance = null
        isConnected = false
        lastReportedBrowserKey = null
        lastBrowserContentState = null
        onConnectionChanged(false)
        super.onDestroy()
    }

    companion object {
        @Volatile
        var activeInstance: GuardAccessibilityService? = null
            private set

        @Volatile
        var lastForegroundPackage: String? = null
            private set

        @Volatile
        var lastBrowserContentState: BrowserContentState? = null
            private set

        @Volatile
        var browserContentReader: BrowserContentReader? = null

        @Volatile
        var onBrowserContentChanged: (String, BrowserContentState, String?) -> Unit = { _, _, _ -> }

        @Volatile
        var currentPolicyProvider: () -> BlockPolicy = { BlockPolicy() }

        @Volatile
        var isSettingsGuardWindowOpen: () -> Boolean = { false }

        @Volatile
        var onSettingsTamperAttempt: (ScreenKind) -> Unit = {}

        @Volatile
        var onBlockedAppAttempt: (Set<BlockReason>) -> Unit = {}

        @Volatile
        var isConnected: Boolean = false
            private set

        @Volatile
        var onConnectionChanged: (Boolean) -> Unit = {}
    }
}
