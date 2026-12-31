package app.antidoomscrolling.pool

sealed interface LimitVerdict {
    data class Within(val remainingMs: Long) : LimitVerdict

    data object Reached : LimitVerdict
}

interface LimitPolicy {
    fun evaluate(usedMs: Long, dailyLimitMs: Long): LimitVerdict
}

data object SharedPoolPolicy : LimitPolicy {
    override fun evaluate(usedMs: Long, dailyLimitMs: Long): LimitVerdict {
        val remaining = dailyLimitMs - usedMs
        return if (remaining <= 0L) LimitVerdict.Reached else LimitVerdict.Within(remaining)
    }
}

class CompositeLimitPolicy(
    private val policies: List<LimitPolicy>,
) : LimitPolicy {
    override fun evaluate(usedMs: Long, dailyLimitMs: Long): LimitVerdict {
        if (policies.isEmpty()) {
            return SharedPoolPolicy.evaluate(usedMs, dailyLimitMs)
        }
        var minRemaining = Long.MAX_VALUE
        for (policy in policies) {
            when (val verdict = policy.evaluate(usedMs, dailyLimitMs)) {
                is LimitVerdict.Reached -> return LimitVerdict.Reached
                is LimitVerdict.Within -> if (verdict.remainingMs < minRemaining) {
                    minRemaining = verdict.remainingMs
                }
            }
        }
        return LimitVerdict.Within(minRemaining)
    }
}
