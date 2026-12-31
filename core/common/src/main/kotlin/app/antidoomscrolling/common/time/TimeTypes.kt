package app.antidoomscrolling.common.time

@JvmInline
value class DurationMs(val value: Long) : Comparable<DurationMs> {
    override fun compareTo(other: DurationMs): Int = value.compareTo(other.value)
}

@JvmInline
value class TrustedInstant(val epochMs: Long) : Comparable<TrustedInstant> {
    operator fun minus(other: TrustedInstant): DurationMs = DurationMs(epochMs - other.epochMs)

    operator fun plus(duration: DurationMs): TrustedInstant = TrustedInstant(epochMs + duration.value)

    operator fun minus(duration: DurationMs): TrustedInstant = TrustedInstant(epochMs - duration.value)

    override fun compareTo(other: TrustedInstant): Int = epochMs.compareTo(other.epochMs)
}

@JvmInline
value class UptimeMs(val value: Long) : Comparable<UptimeMs> {
    operator fun minus(other: UptimeMs): DurationMs = DurationMs(value - other.value)

    operator fun plus(duration: DurationMs): UptimeMs = UptimeMs(value + duration.value)

    override fun compareTo(other: UptimeMs): Int = value.compareTo(other.value)
}

@JvmInline
value class WallMs(val epochMs: Long) : Comparable<WallMs> {
    operator fun minus(other: WallMs): DurationMs = DurationMs(epochMs - other.epochMs)

    operator fun plus(duration: DurationMs): WallMs = WallMs(epochMs + duration.value)

    fun toTrustedExplicit(): TrustedInstant = TrustedInstant(epochMs)

    override fun compareTo(other: WallMs): Int = epochMs.compareTo(other.epochMs)
}
