package app.antidoomscrolling.unlock

import app.antidoomscrolling.common.time.UptimeMs

sealed interface UnlockRequest {
    data object Idle : UnlockRequest

    data class Pending(
        val id: String,
        val remainingMs: Long,
        val readyWindowDurationMs: Long,
        val lastUptimeMs: UptimeMs,
        val bootCount: Int,
    ) : UnlockRequest

    data class Ready(
        val id: String,
        val expiresInMs: Long,
        val lastUptimeMs: UptimeMs,
        val bootCount: Int,
    ) : UnlockRequest

    data class Consumed(val id: String) : UnlockRequest

    data class Expired(val id: String) : UnlockRequest

    data class Cancelled(val id: String) : UnlockRequest
}

sealed interface UnlockRequestEvent {
    data class Create(
        val id: String,
        val delayMs: Long,
        val readyWindowDurationMs: Long,
        val uptimeMs: UptimeMs,
        val bootCount: Int,
    ) : UnlockRequestEvent

    data class Tick(
        val uptimeMs: UptimeMs,
        val bootCount: Int,
    ) : UnlockRequestEvent

    data object Consume : UnlockRequestEvent

    data object Cancel : UnlockRequestEvent
}
