package app.antidoomscrolling.pool

import app.antidoomscrolling.common.time.WallMs

data class ActivityKey(
    val packageName: String,
    val className: String?,
) {
    val storageKey: String
        get() = if (className.isNullOrBlank()) packageName else "$packageName/$className"

    companion object {
        fun of(packageName: String, className: String?): ActivityKey =
            ActivityKey(packageName = packageName, className = className?.takeIf { it.isNotBlank() })
    }
}

data class ActivitySet(
    val active: Map<ActivityKey, WallMs> = emptyMap(),
) {
    val isEmpty: Boolean
        get() = active.isEmpty()

    val isNotEmpty: Boolean
        get() = active.isNotEmpty()

    fun add(key: ActivityKey, startedAt: WallMs): ActivitySet {
        val existing = active[key]
        val earliest = if (existing != null && existing < startedAt) existing else startedAt
        return copy(active = active + (key to earliest))
    }

    fun remove(key: ActivityKey): ActivitySet = copy(active = active - key)

    fun removePackage(packageName: String): ActivitySet =
        copy(active = active.filterKeys { it.packageName != packageName })

    fun clear(): ActivitySet = ActivitySet()

    fun earliestStart(): WallMs? = active.values.minOrNull()
}
