package app.antidoomscrolling.guard

enum class ScreenKind {
    APP_INFO,
    DEVICE_ADMIN,
    ACCESSIBILITY_SETTINGS,
}

data class ScreenSignature(
    val kind: ScreenKind,
    val packageName: String,
    val classNames: Set<String> = emptySet(),
    val viewIds: Set<String> = emptySet(),
    val requiresSelfAppLabel: Boolean = true,
)
