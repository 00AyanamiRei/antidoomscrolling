package app.antidoomscrolling.common.block

enum class DegradationReason {
    USAGE_STATS_REVOKED,
    ACCESSIBILITY_OFF,
    ACCESSIBILITY_DISCONNECTED,
    OVERLAY_REVOKED,
    DEVICE_ADMIN_OFF,
    BATTERY_OPTIMIZATION_ON,
    TIME_UNTRUSTED,
    STORE_CORRUPTED,
    INTERNAL_ERROR,
}

sealed interface BlockReason {
    data object LimitReached : BlockReason

    data class Degraded(val reason: DegradationReason) : BlockReason
}

fun DegradationReason.toBlockReason(): BlockReason = BlockReason.Degraded(this)
