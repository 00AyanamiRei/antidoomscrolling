package app.antidoomscrolling.testing

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ScenarioDto(
    val name: String,
    val baseWallMs: Long,
    val baseUptimeMs: Long = 10_000L,
    val bootCount: Int = 1,
    val zoneId: String = "UTC",
    val dayId: String = "2026-01-01",
    val poolPackages: List<String>,
    val dailyLimitMs: Long,
    val phase: String = "ACTIVE",
    val events: List<ScenarioEventDto>,
    val expect: ScenarioExpectDto,
)

@Serializable
sealed interface ScenarioEventDto {
    @Serializable
    @SerialName("tick")
    data class Tick(
        val bootCount: Int = 1,
        val uptimeMs: Long,
    ) : ScenarioEventDto

    @Serializable
    @SerialName("usage_session")
    data class UsageSession(
        val packageName: String,
        val className: String = "MainActivity",
        val startOffsetMs: Long,
        val durationMs: Long,
    ) : ScenarioEventDto

    @Serializable
    @SerialName("change_policy")
    data class ChangePolicy(
        val newDailyLimitMs: Long,
    ) : ScenarioEventDto

    @Serializable
    @SerialName("complete_onboarding")
    data object CompleteOnboarding : ScenarioEventDto

    @Serializable
    @SerialName("day_rolled")
    data class DayRolled(
        val newDayId: String,
    ) : ScenarioEventDto

    @Serializable
    @SerialName("signals")
    data class Signals(
        val accessibilityConnected: Boolean = true,
        val overlayAvailable: Boolean = true,
        val settingsGuardWindowOpen: Boolean = false,
    ) : ScenarioEventDto
}

@Serializable
data class ScenarioExpectDto(
    val usedMs: Long,
    val dailyLimitMs: Long? = null,
    val blocked: Boolean,
    val phase: String = "ACTIVE",
    val dayId: String? = null,
    val enforcementMode: String? = null,
    val notifications: List<String> = emptyList(),
)
