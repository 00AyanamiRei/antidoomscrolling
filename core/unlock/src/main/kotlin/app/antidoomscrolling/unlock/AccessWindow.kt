package app.antidoomscrolling.unlock

import app.antidoomscrolling.common.time.UptimeMs

enum class WindowSource {
    TIMER,
    PARTNER,
}

sealed interface AccessWindow {
    data object Closed : AccessWindow

    data class Open(
        val remainingMs: Long,
        val source: WindowSource,
        val lastUptimeMs: UptimeMs,
        val bootCount: Int,
    ) : AccessWindow {
        init {
            require(remainingMs > 0L) { "Open access window must have positive remainingMs." }
        }
    }
}

sealed interface AccessWindowEvent {
    data class OpenRequested(
        val durationMs: Long,
        val source: WindowSource,
        val uptimeMs: UptimeMs,
        val bootCount: Int,
    ) : AccessWindowEvent

    data class Tick(
        val uptimeMs: UptimeMs,
        val bootCount: Int,
    ) : AccessWindowEvent

    data object Close : AccessWindowEvent
}
