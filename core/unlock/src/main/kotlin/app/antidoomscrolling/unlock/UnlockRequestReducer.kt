package app.antidoomscrolling.unlock

import app.antidoomscrolling.common.engine.Effect
import app.antidoomscrolling.common.engine.Step
import app.antidoomscrolling.common.time.UptimeMs

class UnlockRequestReducer {
    fun reduce(state: UnlockRequest, event: UnlockRequestEvent): Step<UnlockRequest, Effect> = when (event) {
        is UnlockRequestEvent.Create -> {
            if (state is UnlockRequest.Pending || state is UnlockRequest.Ready) {
                Step(state, emptyList())
            } else {
                val created = UnlockRequest.Pending(
                    id = event.id,
                    remainingMs = event.delayMs.coerceAtLeast(0L),
                    readyWindowDurationMs = event.readyWindowDurationMs.coerceAtLeast(0L),
                    lastUptimeMs = event.uptimeMs,
                    bootCount = event.bootCount,
                )
                Step(created, emptyList())
            }
        }
        is UnlockRequestEvent.Tick -> when (state) {
            is UnlockRequest.Pending -> {
                val delta = elapsedSince(state.lastUptimeMs, state.bootCount, event.uptimeMs, event.bootCount)
                val nextRemaining = state.remainingMs - delta
                val nextState = if (nextRemaining <= 0L) {
                    UnlockRequest.Ready(
                        id = state.id,
                        expiresInMs = state.readyWindowDurationMs,
                        lastUptimeMs = event.uptimeMs,
                        bootCount = event.bootCount,
                    )
                } else {
                    state.copy(
                        remainingMs = nextRemaining,
                        lastUptimeMs = event.uptimeMs,
                        bootCount = event.bootCount,
                    )
                }
                Step(nextState, emptyList())
            }
            is UnlockRequest.Ready -> {
                val delta = elapsedSince(state.lastUptimeMs, state.bootCount, event.uptimeMs, event.bootCount)
                val nextExpires = state.expiresInMs - delta
                val nextState = if (nextExpires <= 0L) {
                    UnlockRequest.Expired(state.id)
                } else {
                    state.copy(
                        expiresInMs = nextExpires,
                        lastUptimeMs = event.uptimeMs,
                        bootCount = event.bootCount,
                    )
                }
                Step(nextState, emptyList())
            }
            else -> Step(state, emptyList())
        }
        UnlockRequestEvent.Consume -> when (state) {
            is UnlockRequest.Ready -> Step(UnlockRequest.Consumed(state.id), emptyList())
            else -> Step(state, emptyList())
        }
        UnlockRequestEvent.Cancel -> when (state) {
            is UnlockRequest.Pending -> Step(UnlockRequest.Cancelled(state.id), emptyList())
            is UnlockRequest.Ready -> Step(UnlockRequest.Cancelled(state.id), emptyList())
            else -> Step(state, emptyList())
        }
    }

    private fun elapsedSince(
        lastUptime: UptimeMs,
        lastBoot: Int,
        nowUptime: UptimeMs,
        nowBoot: Int,
    ): Long = if (nowBoot == lastBoot) {
        (nowUptime - lastUptime).value.coerceAtLeast(0L)
    } else {
        nowUptime.value.coerceAtLeast(0L)
    }
}
