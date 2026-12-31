package app.antidoomscrolling.guard

sealed interface GuardEvent {
    data class EnvironmentSampled(val sample: EnvironmentSample) : GuardEvent
}
