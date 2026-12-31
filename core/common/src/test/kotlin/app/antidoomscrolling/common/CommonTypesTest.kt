package app.antidoomscrolling.common

import app.antidoomscrolling.common.audit.AuditEvent
import app.antidoomscrolling.common.block.BlockReason
import app.antidoomscrolling.common.block.DegradationReason
import app.antidoomscrolling.common.block.toBlockReason
import app.antidoomscrolling.common.engine.Effect
import app.antidoomscrolling.common.engine.Step
import app.antidoomscrolling.common.result.DomainResult
import app.antidoomscrolling.common.time.DayId
import app.antidoomscrolling.common.time.DayIdError
import app.antidoomscrolling.common.time.DurationMs
import app.antidoomscrolling.common.time.TrustedInstant
import app.antidoomscrolling.common.time.UptimeMs
import app.antidoomscrolling.common.time.WallMs
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

class CommonTypesTest {
    @Test
    @DisplayName("CMN-01: difference of two UptimeMs yields DurationMs and adding DurationMs preserves UptimeMs")
    fun uptimeArithmeticPreservesTypes() {
        val start = UptimeMs(10_000L)
        val end = UptimeMs(25_500L)

        val delta: DurationMs = end - start
        val shifted: UptimeMs = start + delta

        assertEquals(DurationMs(15_500L), delta)
        assertEquals(end, shifted)
    }

    @Test
    @DisplayName("CMN-02: TrustedInstant, UptimeMs, and WallMs are distinct types requiring explicit conversion")
    fun timeDomainsRemainDistinctWithExplicitConversion() {
        val wall = WallMs(1_700_000_000_000L)
        val trusted: TrustedInstant = wall.toTrustedExplicit()
        val shiftedTrusted: TrustedInstant = trusted + DurationMs(5_000L)

        assertEquals(TrustedInstant(1_700_000_000_000L), trusted)
        assertEquals(DurationMs(5_000L), shiftedTrusted - trusted)
        assertEquals(WallMs(1_700_000_005_000L), wall + DurationMs(5_000L))
    }

    @Test
    @DisplayName("CMN-05: DomainResult preserves typed failure reason on invalid conversion")
    fun domainResultPreservesFailureReason() {
        val result: DomainResult<DayId, DayIdError> = DayId.parse("not-a-date")

        val failure = assertInstanceOf(DomainResult.Failure::class.java, result)
        assertEquals(DayIdError.INVALID_FORMAT, failure.error)
    }

    @Test
    @DisplayName("CMN-06: Step with an empty effects list is valid")
    fun stepWithEmptyEffectsIsValid() {
        val step = Step<Int, Effect>(state = 42, effects = emptyList())

        assertEquals(42, step.state)
        assertTrue(step.effects.isEmpty())
    }

    @Test
    @DisplayName("CMN-07: no AuditEvent subtype contains free-text String fields or url/host fields")
    fun auditEventSubtypesHaveNoFreeTextOrUrlFields() {
        val subtypes = AuditEvent::class.java.permittedSubclasses
        assertTrue(!subtypes.isNullOrEmpty(), "AuditEvent must declare sealed subtypes")

        for (subtype in subtypes) {
            val fields = subtype.declaredFields
                .filter { it.name != "INSTANCE" && !it.isSynthetic }
            for (field in fields) {
                val lowerName = field.name.lowercase()
                assertTrue(
                    !lowerName.contains("url") && !lowerName.contains("host"),
                    "${subtype.simpleName}.${field.name} must not contain url or host",
                )
                val isDayIdField = subtype == AuditEvent.DayRolled::class.java &&
                    (field.name == "previousDay" || field.name == "newDay")
                assertTrue(
                    field.type != String::class.java || isDayIdField,
                    "${subtype.simpleName}.${field.name} must not be a free-text String",
                )
            }
        }
    }

    @Test
    @DisplayName("CMN-08: every DegradationReason maps to a corresponding BlockReason alongside LimitReached")
    fun everyDegradationReasonMapsToBlockReason() {
        val mapped = DegradationReason.entries.map { it.toBlockReason() }

        assertEquals(DegradationReason.entries.size, mapped.size)
        DegradationReason.entries.zip(mapped).forEach { (reason, blockReason) ->
            assertEquals(BlockReason.Degraded(reason), blockReason)
        }
        assertInstanceOf(BlockReason.LimitReached::class.java, BlockReason.LimitReached)
    }
}
