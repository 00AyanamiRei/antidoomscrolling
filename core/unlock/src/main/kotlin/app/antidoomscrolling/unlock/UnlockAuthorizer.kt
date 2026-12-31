package app.antidoomscrolling.unlock

import app.antidoomscrolling.common.time.UptimeMs

interface UnlockAuthorizer {
    fun authorize(
        request: UnlockRequest,
        windowDurationMs: Long,
        uptimeMs: UptimeMs,
        bootCount: Int,
    ): AccessWindow.Open?
}
