package app.antidoomscrolling.common.time

import app.antidoomscrolling.common.result.DomainResult
import java.time.DateTimeException
import java.time.LocalDate

enum class DayIdError {
    INVALID_FORMAT,
    INVALID_DATE,
}

@JvmInline
value class DayId internal constructor(val value: String) : Comparable<DayId> {
    override fun compareTo(other: DayId): Int = value.compareTo(other.value)

    fun advanceMonotonically(candidate: DayId): DayId = if (candidate > this) candidate else this

    override fun toString(): String = value

    companion object {
        private val FORMAT_REGEX = Regex("""^\d{4}-\d{2}-\d{2}$""")

        fun parse(raw: String): DomainResult<DayId, DayIdError> {
            if (!FORMAT_REGEX.matches(raw)) {
                return DomainResult.Failure(DayIdError.INVALID_FORMAT)
            }
            val year = raw.substring(0, 4).toInt()
            val month = raw.substring(5, 7).toInt()
            val day = raw.substring(8, 10).toInt()
            return of(year, month, day)
        }

        fun of(year: Int, month: Int, day: Int): DomainResult<DayId, DayIdError> {
            return try {
                val date = LocalDate.of(year, month, day)
                DomainResult.Success(DayId(date.toString()))
            } catch (_: DateTimeException) {
                DomainResult.Failure(DayIdError.INVALID_DATE)
            }
        }
    }
}
