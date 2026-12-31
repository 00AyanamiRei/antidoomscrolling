package app.antidoomscrolling.accessibility

import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import app.antidoomscrolling.guard.ScreenKind
import app.antidoomscrolling.guard.ScreenSignature

class SettingsInterceptor(
    private val signatures: List<ScreenSignature> = DEFAULT_SIGNATURES,
) {
    fun intercept(
        event: AccessibilityEvent,
        selfAppLabel: String,
        rootNode: AccessibilityNodeInfo?,
    ): ScreenKind? {
        val pkg = event.packageName?.toString() ?: return null
        val className = event.className?.toString().orEmpty()
        val match = signatures.firstOrNull { sig ->
            sig.packageName == pkg && (sig.classNames.isEmpty() || className in sig.classNames)
        } ?: return null

        if (!match.requiresSelfAppLabel) {
            return match.kind
        }
        val label = selfAppLabel.trim()
        if (label.isEmpty() || rootNode == null) {
            return null
        }
        return if (containsText(rootNode, label, depth = 0)) match.kind else null
    }

    private fun containsText(
        node: AccessibilityNodeInfo,
        target: String,
        depth: Int,
    ): Boolean {
        if (depth > MAX_DEPTH) return false
        val text = node.text?.toString()
        if (text != null && text.contains(target, ignoreCase = true)) {
            return true
        }
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            val found = containsText(child, target, depth + 1)
            if (found) return true
        }
        return false
    }

    companion object {
        private const val MAX_DEPTH = 12
        private const val SETTINGS_PKG = "com.android.settings"

        val DEFAULT_SIGNATURES: List<ScreenSignature> = listOf(
            ScreenSignature(
                kind = ScreenKind.APP_INFO,
                packageName = SETTINGS_PKG,
                classNames = setOf(
                    "com.android.settings.applications.InstalledAppDetails",
                    "com.android.settings.applications.InstalledAppDetailsTop",
                    "com.android.settings.spa.app.appinfo.AppInfoSettings",
                ),
                requiresSelfAppLabel = true,
            ),
            ScreenSignature(
                kind = ScreenKind.DEVICE_ADMIN,
                packageName = SETTINGS_PKG,
                classNames = setOf(
                    "com.android.settings.applications.specialaccess.deviceadmin.DeviceAdminAdd",
                    "com.android.settings.DeviceAdminAdd",
                ),
                requiresSelfAppLabel = true,
            ),
            ScreenSignature(
                kind = ScreenKind.ACCESSIBILITY_SETTINGS,
                packageName = SETTINGS_PKG,
                classNames = setOf(
                    "com.android.settings.accessibility.AccessibilitySettings",
                    "com.android.settings.accessibility.ToggleAccessibilityServicePreferenceFragment",
                    "com.android.settings.SubSettings",
                ),
                requiresSelfAppLabel = true,
            ),
        )
    }
}
