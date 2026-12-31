package app.antidoomscrolling.accessibility

import android.view.accessibility.AccessibilityNodeInfo
import app.antidoomscrolling.pool.BrowserContentState
import app.antidoomscrolling.pool.BrowserProfile
import app.antidoomscrolling.pool.DomainClassifier

class BrowserContentReader(
    private val profiles: Map<String, BrowserProfile>,
) {
    fun isKnownBrowser(packageName: String): Boolean = packageName in profiles

    fun readState(
        packageName: String,
        rootNode: AccessibilityNodeInfo?,
    ): BrowserContentState {
        val candidate = readAddressBarText(packageName, rootNode)
            ?: return BrowserContentState.URL_UNREADABLE
        return DomainClassifier.classify(candidate)
    }

    fun readTargetDomain(
        packageName: String,
        rootNode: AccessibilityNodeInfo?,
    ): String? {
        val candidate = readAddressBarText(packageName, rootNode) ?: return null
        return DomainClassifier.extractTargetDomain(candidate)
    }

    private fun readAddressBarText(
        packageName: String,
        rootNode: AccessibilityNodeInfo?,
    ): String? {
        val profile = profiles[packageName] ?: return null
        if (rootNode == null) return null
        for (viewId in profile.addressBarViewIds) {
            val nodes = rootNode.findAccessibilityNodeInfosByViewId(viewId)
            val candidate = nodes?.firstOrNull()?.text?.toString()
            if (!candidate.isNullOrBlank()) {
                return candidate
            }
        }
        return null
    }
}
