package app.antidoomscrolling.unlock

import app.antidoomscrolling.common.time.UptimeMs
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class ChangePolicyTest {
    private val baseConfig = Config(
        dailyLimitMs = 60 * 60_000L,
        pool = setOf(PoolEntry("com.instagram.android", PoolSource.USER)),
        partnerPublicKeyHex = "aabbccdd",
    )

    private val openWindow = AccessWindow.Open(
        remainingMs = 5 * 60_000L,
        source = WindowSource.TIMER,
        lastUptimeMs = UptimeMs(10_000L),
        bootCount = 1,
    )

    @Test
    fun `lowering limit and adding app are strengthening and allowed while closed`() {
        val lower = ConfigChange.SetDailyLimit(30 * 60_000L)
        val add = ConfigChange.AddPoolApp("com.tiktok.android")
        assertEquals(ChangeDirection.STRENGTHENING, ChangePolicy.classify(baseConfig, lower))
        assertEquals(ChangeDirection.STRENGTHENING, ChangePolicy.classify(baseConfig, add))
        assertEquals(ChangeVerdict.Allowed, ChangePolicy.evaluate(baseConfig, lower, AccessWindow.Closed))
        assertEquals(ChangeVerdict.Allowed, ChangePolicy.evaluate(baseConfig, add, AccessWindow.Closed))
    }

    @Test
    fun `raising limit removing app and clearing partner key require open window`() {
        val raise = ConfigChange.SetDailyLimit(90 * 60_000L)
        val remove = ConfigChange.RemovePoolApp("com.instagram.android")
        val clearKey = ConfigChange.ClearPartnerKey

        assertEquals(ChangeDirection.WEAKENING, ChangePolicy.classify(baseConfig, raise))
        assertEquals(ChangeDirection.WEAKENING, ChangePolicy.classify(baseConfig, remove))
        assertEquals(ChangeDirection.WEAKENING, ChangePolicy.classify(baseConfig, clearKey))

        assertEquals(ChangeVerdict.RequiresOpenWindow, ChangePolicy.evaluate(baseConfig, raise, AccessWindow.Closed))
        assertEquals(ChangeVerdict.RequiresOpenWindow, ChangePolicy.evaluate(baseConfig, remove, AccessWindow.Closed))
        assertEquals(ChangeVerdict.RequiresOpenWindow, ChangePolicy.evaluate(baseConfig, clearKey, AccessWindow.Closed))

        assertEquals(ChangeVerdict.Allowed, ChangePolicy.evaluate(baseConfig, raise, openWindow))
        assertEquals(ChangeVerdict.Allowed, ChangePolicy.evaluate(baseConfig, remove, openWindow))
        assertEquals(ChangeVerdict.Allowed, ChangePolicy.evaluate(baseConfig, clearKey, openWindow))
    }

    @Test
    fun `unchanged limit or adding existing app is neutral and allowed`() {
        val sameLimit = ConfigChange.SetDailyLimit(baseConfig.dailyLimitMs)
        val sameApp = ConfigChange.AddPoolApp("com.instagram.android")
        val removeMissing = ConfigChange.RemovePoolApp("com.example.missing")

        assertEquals(ChangeDirection.NEUTRAL, ChangePolicy.classify(baseConfig, sameLimit))
        assertEquals(ChangeDirection.NEUTRAL, ChangePolicy.classify(baseConfig, sameApp))
        assertEquals(ChangeDirection.NEUTRAL, ChangePolicy.classify(baseConfig, removeMissing))
        assertEquals(ChangeVerdict.Allowed, ChangePolicy.evaluate(baseConfig, sameLimit, AccessWindow.Closed))
    }

    @Test
    fun `setting partner key when absent is strengthening and replacing existing key is weakening`() {
        val noKeyConfig = baseConfig.copy(partnerPublicKeyHex = null)
        assertEquals(
            ChangeDirection.STRENGTHENING,
            ChangePolicy.classify(noKeyConfig, ConfigChange.SetPartnerKey("1122")),
        )
        assertEquals(
            ChangeDirection.WEAKENING,
            ChangePolicy.classify(baseConfig, ConfigChange.SetPartnerKey("1122")),
        )
        assertEquals(
            ChangeDirection.NEUTRAL,
            ChangePolicy.classify(baseConfig, ConfigChange.SetPartnerKey("aabbccdd")),
        )
    }
}
