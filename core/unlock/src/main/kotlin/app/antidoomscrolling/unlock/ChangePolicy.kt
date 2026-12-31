package app.antidoomscrolling.unlock

enum class ChangeDirection {
    STRENGTHENING,
    WEAKENING,
    NEUTRAL,
}

sealed interface ChangeVerdict {
    data object Allowed : ChangeVerdict

    data object RequiresOpenWindow : ChangeVerdict
}

object ChangePolicy {
    fun classify(current: Config, change: ConfigChange): ChangeDirection = when (change) {
        is ConfigChange.SetDailyLimit -> when {
            change.dailyLimitMs < current.dailyLimitMs -> ChangeDirection.STRENGTHENING
            change.dailyLimitMs > current.dailyLimitMs -> ChangeDirection.WEAKENING
            else -> ChangeDirection.NEUTRAL
        }
        is ConfigChange.AddPoolApp ->
            if (current.containsPackage(change.packageName)) {
                ChangeDirection.NEUTRAL
            } else {
                ChangeDirection.STRENGTHENING
            }
        is ConfigChange.RemovePoolApp ->
            if (current.containsPackage(change.packageName)) {
                ChangeDirection.WEAKENING
            } else {
                ChangeDirection.NEUTRAL
            }
        is ConfigChange.SetPartnerKey -> when {
            current.partnerPublicKeyHex == null -> ChangeDirection.STRENGTHENING
            current.partnerPublicKeyHex == change.publicKeyHex -> ChangeDirection.NEUTRAL
            else -> ChangeDirection.WEAKENING
        }
        ConfigChange.ClearPartnerKey ->
            if (current.partnerPublicKeyHex == null) {
                ChangeDirection.NEUTRAL
            } else {
                ChangeDirection.WEAKENING
            }
    }

    fun evaluate(
        current: Config,
        change: ConfigChange,
        window: AccessWindow,
    ): ChangeVerdict = when (classify(current, change)) {
        ChangeDirection.STRENGTHENING,
        ChangeDirection.NEUTRAL,
        -> ChangeVerdict.Allowed
        ChangeDirection.WEAKENING ->
            if (window is AccessWindow.Open) {
                ChangeVerdict.Allowed
            } else {
                ChangeVerdict.RequiresOpenWindow
            }
    }
}
