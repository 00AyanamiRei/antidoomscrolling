package app.antidoomscrolling.common.result

sealed interface DomainResult<out T, out E> {
    data class Success<out T>(val value: T) : DomainResult<T, Nothing>

    data class Failure<out E>(val error: E) : DomainResult<Nothing, E>
}
