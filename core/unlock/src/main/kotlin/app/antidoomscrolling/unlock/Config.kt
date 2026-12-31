package app.antidoomscrolling.unlock

enum class PoolSource {
    USER,
    AUTO_INSTALLED,
}

data class PoolEntry(
    val packageName: String,
    val source: PoolSource,
)

data class Config(
    val dailyLimitMs: Long,
    val pool: Set<PoolEntry>,
    val partnerPublicKeyHex: String? = null,
) {
    init {
        require(dailyLimitMs > 0L) { "dailyLimitMs must be positive." }
    }

    fun containsPackage(packageName: String): Boolean =
        pool.any { it.packageName == packageName }
}
