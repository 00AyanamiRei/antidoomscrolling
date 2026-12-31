package app.antidoomscrolling.testing

import app.antidoomscrolling.application.engine.BlockVerdict
import app.antidoomscrolling.application.engine.EngineEvent
import app.antidoomscrolling.application.engine.EnginePhase
import app.antidoomscrolling.application.engine.EngineState
import app.antidoomscrolling.application.engine.ProtectionEngine
import app.antidoomscrolling.application.engine.Snapshot
import app.antidoomscrolling.application.ports.PersistedState
import app.antidoomscrolling.common.result.DomainResult
import app.antidoomscrolling.common.time.DayId
import app.antidoomscrolling.common.time.TrustedInstant
import app.antidoomscrolling.common.time.UptimeMs
import app.antidoomscrolling.common.time.WallMs
import app.antidoomscrolling.pool.PoolEvent
import app.antidoomscrolling.pool.PoolState
import app.antidoomscrolling.pool.RawSystemEvent
import app.antidoomscrolling.pool.UsageCursor
import app.antidoomscrolling.time.TimeEvent
import app.antidoomscrolling.time.TimeStatus
import app.antidoomscrolling.time.TrustedClockState
import kotlinx.serialization.json.Json
import java.time.ZoneId

data class ScenarioRunResult(
    val scenario: ScenarioDto,
    val snapshot: Snapshot,
    val blockVerdict: BlockVerdict,
    val effects: RecordingEffects,
)

object ScenarioRunner {
    private val json = Json {
        ignoreUnknownKeys = false
        classDiscriminator = "type"
    }

    fun parse(rawJson: String): ScenarioDto = json.decodeFromString(rawJson)

    suspend fun run(rawJson: String): ScenarioRunResult = run(parse(rawJson))

    suspend fun run(scenario: ScenarioDto): ScenarioRunResult {
        val zone = ZoneId.of(scenario.zoneId)
        val baseWall = WallMs(scenario.baseWallMs)
        val baseDay = parseDayId(scenario.dayId)
        val phase = EnginePhase.valueOf(scenario.phase)

        val clock = TrustedClockState(
            wallAnchor = baseWall,
            uptimeAnchor = UptimeMs(scenario.baseUptimeMs),
            bootCount = scenario.bootCount,
            lastTrusted = TrustedInstant(baseWall.epochMs),
            lastAccountedUptime = UptimeMs(scenario.baseUptimeMs),
            untrustedExitTrusted = null,
            lastKnownDayId = baseDay,
            status = TimeStatus.Trusted,
            zoneId = zone,
        )
        val pool = PoolState(
            currentDayId = baseDay,
            poolPackages = scenario.poolPackages.toSet(),
            dailyLimitMs = scenario.dailyLimitMs,
            cursor = UsageCursor(lastProcessedWall = baseWall, safeReplayFromWall = baseWall),
        )
        val initial = EngineState(clock = clock, pool = pool, phase = phase)
        val store = InMemoryStateStore(
            PersistedState(
                clockState = clock,
                poolState = pool,
                onboardingCompleted = phase == EnginePhase.ACTIVE,
                safeReplayFromWall = baseWall,
            ),
        )
        val effects = RecordingEffects()
        val history = FakeUsageEventSource()
        val engine = ProtectionEngine(
            initialState = initial,
            stateStore = store,
            notifier = effects,
            blockEnforcer = effects,
            usageHistory = history,
        )

        for (event in scenario.events) {
            engine.submit(event.toEngineEvent(baseWall, zone))
        }

        val targetPkg = scenario.poolPackages.firstOrNull().orEmpty()
        return ScenarioRunResult(
            scenario = scenario,
            snapshot = engine.snapshots.value,
            blockVerdict = engine.blockPolicy.evaluate(targetPkg),
            effects = effects,
        )
    }

    private fun ScenarioEventDto.toEngineEvent(baseWall: WallMs, zone: ZoneId): EngineEvent =
        when (this) {
            is ScenarioEventDto.Tick ->
                EngineEvent.Time(TimeEvent.Tick(bootCount = bootCount, uptime = UptimeMs(uptimeMs)))

            is ScenarioEventDto.UsageSession -> {
                val start = WallMs(baseWall.epochMs + startOffsetMs)
                val end = WallMs(start.epochMs + durationMs)
                EngineEvent.Pool(
                    PoolEvent.UsageBatch(
                        events = listOf(
                            RawSystemEvent.ActivityResumed(packageName, className, start),
                            RawSystemEvent.ActivityPaused(packageName, className, end),
                        ),
                        zoneId = zone,
                    ),
                )
            }

            is ScenarioEventDto.ChangePolicy ->
                EngineEvent.ChangePolicy(newDailyLimitMs = newDailyLimitMs)

            is ScenarioEventDto.CompleteOnboarding ->
                EngineEvent.CompleteOnboarding

            is ScenarioEventDto.DayRolled ->
                EngineEvent.Pool(PoolEvent.DayRolled(parseDayId(newDayId)))

            is ScenarioEventDto.Signals ->
                EngineEvent.SignalsUpdated(
                    accessibilityConnected = accessibilityConnected,
                    overlayAvailable = overlayAvailable,
                    settingsGuardWindowOpen = settingsGuardWindowOpen,
                )
        }

    private fun parseDayId(raw: String): DayId =
        when (val res = DayId.parse(raw)) {
            is DomainResult.Success -> res.value
            is DomainResult.Failure -> error("Invalid DayId in scenario: $raw (${res.error})")
        }
}
