package app.antidoomscrolling.guard

import app.antidoomscrolling.common.engine.Effect
import app.antidoomscrolling.common.engine.NotificationKind
import app.antidoomscrolling.common.engine.Step
import app.antidoomscrolling.guard.checks.DefaultIntegrityChecks

class GuardReducer(
    private val checks: List<IntegrityCheck> = DefaultIntegrityChecks,
) {
    fun reduce(state: ProtectionState, event: GuardEvent): Step<ProtectionState, Effect> = when (event) {
        is GuardEvent.EnvironmentSampled -> {
            val failedReasons = checks
                .mapNotNull { check -> (check.evaluate(event.sample) as? CheckResult.Failed)?.reason }
                .toSet()

            val nextState = if (failedReasons.isEmpty()) {
                ProtectionState.Ok
            } else {
                ProtectionState.Degraded(failedReasons)
            }

            val effects = when {
                nextState == state -> emptyList()
                nextState is ProtectionState.Degraded -> {
                    val previousReasons = (state as? ProtectionState.Degraded)?.reasons.orEmpty()
                    if (nextState.reasons.any { it !in previousReasons }) {
                        listOf(Effect.Notify(NotificationKind.GUARD_DEGRADED))
                    } else {
                        emptyList()
                    }
                }
                else -> listOf(Effect.Notify(NotificationKind.STATUS_UPDATED))
            }

            Step(nextState, effects)
        }
    }
}
