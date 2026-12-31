package app.antidoomscrolling.testing

import app.antidoomscrolling.application.engine.BlockVerdict
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.DynamicTest
import org.junit.jupiter.api.TestFactory
import java.io.File

class ScenarioTest {
    private val scenarioFiles = listOf(
        "scenarios/limit_reached.json",
        "scenarios/day_rollover.json",
        "scenarios/onboarding_to_active.json",
    )

    @TestFactory
    fun `json scenarios match expected snapshots and effects`(): List<DynamicTest> =
        scenarioFiles.map { resourcePath ->
            val raw = checkNotNull(javaClass.classLoader.getResource(resourcePath)) {
                "Missing scenario resource: $resourcePath"
            }.readText()
            val scenario = ScenarioRunner.parse(raw)
            DynamicTest.dynamicTest(scenario.name) {
                runTest {
                    val result = ScenarioRunner.run(scenario)
                    val expect = scenario.expect
                    assertEquals(expect.usedMs, result.snapshot.pool.usedMs)
                    if (expect.dailyLimitMs != null) {
                        assertEquals(expect.dailyLimitMs, result.snapshot.pool.dailyLimitMs)
                    }
                    assertEquals(expect.blocked, result.blockVerdict is BlockVerdict.Blocked)
                    assertEquals(expect.phase, result.snapshot.phase.name)
                    if (expect.dayId != null) {
                        assertEquals(expect.dayId, result.snapshot.dayId.value)
                    }
                    if (expect.enforcementMode != null) {
                        assertEquals(expect.enforcementMode, result.snapshot.enforcementMode.name)
                    }
                    for (expectedNotification in expect.notifications) {
                        assertTrue(
                            result.effects.notifications.any { it.name == expectedNotification },
                            "Expected notification $expectedNotification in ${result.effects.notifications}",
                        )
                    }
                }
            }
        }
}
