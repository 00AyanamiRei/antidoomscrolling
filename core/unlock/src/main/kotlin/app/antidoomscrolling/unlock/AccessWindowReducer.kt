package app.antidoomscrolling.unlock

import app.antidoomscrolling.common.engine.Effect
import app.antidoomscrolling.common.engine.NotificationKind
import app.antidoomscrolling.common.engine.Step

class AccessWindowReducer {
    fun reduce(state: AccessWindow, event: AccessWindowEvent): Step<AccessWindow, Effect> = when (event) {
        is AccessWindowEvent.OpenRequested -> {
            if (event.durationMs <= 0L) {
                Step(AccessWindow.Closed, emptyList())
            } else {
                Step(
                    AccessWindow.Open(
                        remainingMs = event.durationMs,
                        source = event.source,
                        lastUptimeMs = event.uptimeMs,
                        bootCount = event.bootCount,
                    ),
                    emptyList(),
                )
            }
        }
        is AccessWindowEvent.Tick -> when (state) {
            AccessWindow.Closed -> Step(state, emptyList())
            is AccessWindow.Open -> {
                val delta = if (event.bootCount == state.bootCount) {
                    (event.uptimeMs - state.lastUptimeMs).value.coerceAtLeast(0L)
                } else {
                    event.uptimeMs.value.coerceAtLeast(0L)
                }
                val nextRemaining = state.remainingMs - delta
                if (nextRemaining <= 0L) {
                    Step(AccessWindow.Closed, emptyList())
                } else {
                    val crossedWarning = state.remainingMs > WARNING_THRESHOLD_MS && nextRemaining <= WARNING_THRESHOLD_MS
                    val effects = if (crossedWarning) {
                        listOf(Effect.Notify(NotificationKind.WINDOW_EXPIRING_1M))
                    } else {
                        emptyList()
                    }
                    Step(
                        state.copy(
                            remainingMs = nextRemaining,
                            lastUptimeMs = event.uptimeMs,
                            bootCount = event.bootCount,
                        ),
                        effects,
                    )
                }
            }
        }
        AccessWindowEvent.Close -> Step(AccessWindow.Closed, emptyList())
    }

    private companion object {
        const val WARNING_THRESHOLD_MS = 60_000L
    }
}
