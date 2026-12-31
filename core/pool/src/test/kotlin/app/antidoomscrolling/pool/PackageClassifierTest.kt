package app.antidoomscrolling.pool

import app.antidoomscrolling.common.result.DomainResult
import app.antidoomscrolling.common.time.DayId
import app.antidoomscrolling.common.engine.Effect
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class PackageClassifierTest {
    @Test
    fun `classifies known social and video apps as SOCIAL_OR_VIDEO`() {
        assertEquals(PackageCategory.SOCIAL_OR_VIDEO, PackageClassifier.classify("com.instagram.android"))
        assertEquals(PackageCategory.SOCIAL_OR_VIDEO, PackageClassifier.classify("com.zhiliaoapp.musically"))
        assertTrue(PackageClassifier.shouldAutoPool("com.google.android.youtube"))
        assertTrue(PackageClassifier.shouldAutoPool("com.example.myreels"))
    }

    @Test
    fun `classifies known browsers as BROWSER and does not auto-pool them`() {
        val browsers = setOf("com.android.chrome")
        assertEquals(PackageCategory.BROWSER, PackageClassifier.classify("com.android.chrome", browsers))
        assertFalse(PackageClassifier.shouldAutoPool("com.android.chrome", browsers))
    }

    @Test
    fun `classifies unrelated apps as OTHER`() {
        assertEquals(PackageCategory.OTHER, PackageClassifier.classify("com.android.calculator2"))
        assertFalse(PackageClassifier.shouldAutoPool("com.android.calculator2"))
    }

    @Test
    fun `PoolPackagesChanged updates pool set and emits PersistDelta`() {
        val state = PoolState(currentDayId = (DayId.of(2026, 12, 29) as DomainResult.Success).value, poolPackages = setOf("a"))
        val step = PoolReducer.reduce(state, PoolEvent.PoolPackagesChanged(setOf("a", "b")))
        assertEquals(setOf("a", "b"), step.state.poolPackages)
        assertTrue(Effect.PersistDelta in step.effects)
    }

    @Test
    fun `PoolPackagesChanged with identical set is a no-op`() {
        val state = PoolState(currentDayId = (DayId.of(2026, 12, 29) as DomainResult.Success).value, poolPackages = setOf("a"))
        val step = PoolReducer.reduce(state, PoolEvent.PoolPackagesChanged(setOf("a")))
        assertTrue(step.effects.isEmpty())
    }
}
