package app.antidoomscrolling.application

import app.antidoomscrolling.application.ports.BlockEnforcer
import app.antidoomscrolling.application.ports.Notifier
import app.antidoomscrolling.application.ports.PersistedState
import app.antidoomscrolling.application.ports.StateDelta
import app.antidoomscrolling.application.ports.StateStore
import app.antidoomscrolling.application.ports.UsageHistory
import app.antidoomscrolling.common.block.BlockReason
import app.antidoomscrolling.common.engine.NotificationKind
import app.antidoomscrolling.common.result.DomainResult
import app.antidoomscrolling.common.time.WallMs
import app.antidoomscrolling.pool.RawSystemEvent

class FakeStateStore(
    var persisted: PersistedState,
    var failNextCommit: Boolean = false,
    private val log: MutableList<String>? = null,
) : StateStore {
    val commits = mutableListOf<StateDelta>()
    var loadCount = 0

    override suspend fun load(): DomainResult<PersistedState, Throwable> {
        loadCount++
        log?.add("load")
        return DomainResult.Success(persisted)
    }

    override suspend fun commit(delta: StateDelta): DomainResult<Unit, Throwable> {
        log?.add("commit")
        commits.add(delta)
        if (failNextCommit) {
            failNextCommit = false
            return DomainResult.Failure(IllegalStateException("simulated commit failure"))
        }
        persisted = persisted.copy(
            clockState = delta.clockState ?: persisted.clockState,
            poolState = delta.poolState ?: persisted.poolState,
            onboardingCompleted = delta.onboardingCompleted ?: persisted.onboardingCompleted,
            safeReplayFromWall = delta.safeReplayFromWall ?: persisted.safeReplayFromWall,
        )
        return DomainResult.Success(Unit)
    }
}

class FakeNotifier(
    private val log: MutableList<String>? = null,
) : Notifier {
    val notifications = mutableListOf<NotificationKind>()

    override fun notify(kind: NotificationKind) {
        log?.add("notify:$kind")
        notifications.add(kind)
    }
}

class FakeBlockEnforcer(
    private val log: MutableList<String>? = null,
) : BlockEnforcer {
    val shown = mutableListOf<Set<BlockReason>>()
    var hideCount = 0
    var goHomeCount = 0

    override fun showBlock(reasons: Set<BlockReason>) {
        log?.add("showBlock")
        shown.add(reasons)
    }

    override fun hideBlock() {
        log?.add("hideBlock")
        hideCount++
    }

    override fun goHome() {
        log?.add("goHome")
        goHomeCount++
    }
}

class FakeUsageHistory(
    private val events: List<RawSystemEvent> = emptyList(),
    private val log: MutableList<String>? = null,
) : UsageHistory {
    val requestedFrom = mutableListOf<WallMs>()

    override suspend fun readSince(fromWall: WallMs): List<RawSystemEvent> {
        log?.add("readSince:${fromWall.epochMs}")
        requestedFrom.add(fromWall)
        return events.filter { it.timestamp >= fromWall }
    }
}
