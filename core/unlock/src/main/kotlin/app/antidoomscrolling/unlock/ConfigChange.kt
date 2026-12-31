package app.antidoomscrolling.unlock

sealed interface ConfigChange {
    data class SetDailyLimit(val dailyLimitMs: Long) : ConfigChange

    data class AddPoolApp(
        val packageName: String,
        val source: PoolSource = PoolSource.USER,
    ) : ConfigChange

    data class RemovePoolApp(val packageName: String) : ConfigChange

    data class SetPartnerKey(val publicKeyHex: String) : ConfigChange

    data object ClearPartnerKey : ConfigChange
}
