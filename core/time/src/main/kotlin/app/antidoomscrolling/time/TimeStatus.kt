package app.antidoomscrolling.time

enum class UntrustedReason {
    AUTO_TIME_OFF,
    AUTO_TIME_ZONE_OFF,
    BOTH_OFF,
}

sealed interface TimeStatus {
    data object Trusted : TimeStatus

    data class Untrusted(val reason: UntrustedReason) : TimeStatus
}
