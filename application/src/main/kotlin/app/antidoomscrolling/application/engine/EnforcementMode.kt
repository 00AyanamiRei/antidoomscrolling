package app.antidoomscrolling.application.engine

enum class EnforcementMode(val pollIntervalMs: Long) {
    FULL(5_000L),
    MINIMAL(1_500L),
    NONE(5_000L),
}

fun resolveEnforcementMode(
    accessibilityConnected: Boolean,
    overlayAvailable: Boolean,
): EnforcementMode = when {
    accessibilityConnected -> EnforcementMode.FULL
    overlayAvailable -> EnforcementMode.MINIMAL
    else -> EnforcementMode.NONE
}
