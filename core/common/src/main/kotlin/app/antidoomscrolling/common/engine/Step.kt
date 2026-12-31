package app.antidoomscrolling.common.engine

data class Step<out S, out E>(
    val state: S,
    val effects: List<E> = emptyList(),
)
