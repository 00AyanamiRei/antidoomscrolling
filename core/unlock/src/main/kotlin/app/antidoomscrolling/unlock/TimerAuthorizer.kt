package app.antidoomscrolling.unlock

import app.antidoomscrolling.common.time.UptimeMs

class TimerAuthorizer : UnlockAuthorizer {
    override fun authorize(
        request: UnlockRequest,
        windowDurationMs: Long,
        uptimeMs: UptimeMs,
        bootCount: Int,
    ): AccessWindow.Open? {
        if (request !is UnlockRequest.Ready || windowDurationMs <= 0L) {
            return null
        }
        return AccessWindow.Open(
            remainingMs = windowDurationMs,
            source = WindowSource.TIMER,
            lastUptimeMs = uptimeMs,
            bootCount = bootCount,
        )
    }
}
