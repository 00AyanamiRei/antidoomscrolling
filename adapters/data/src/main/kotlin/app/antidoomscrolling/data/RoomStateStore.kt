package app.antidoomscrolling.data

import androidx.room.withTransaction
import app.antidoomscrolling.application.ports.PersistedState
import app.antidoomscrolling.application.ports.StateDelta
import app.antidoomscrolling.application.ports.StateStore
import app.antidoomscrolling.common.audit.AuditEvent
import app.antidoomscrolling.common.result.DomainResult
import app.antidoomscrolling.data.db.AppDatabase
import app.antidoomscrolling.data.db.entities.EventLogEntity
import app.antidoomscrolling.data.db.entities.PoolAppEntity
import app.antidoomscrolling.data.db.entities.SettingsEntity
import app.antidoomscrolling.pool.PoolState
import app.antidoomscrolling.pool.UsageCursor
import app.antidoomscrolling.unlock.AccessWindow
import app.antidoomscrolling.unlock.UnlockRequest

class RoomStateStore(
    private val database: AppDatabase,
) : StateStore {
    override suspend fun load(): DomainResult<PersistedState, Throwable> = try {
        val state = database.withTransaction {
            val clockEntity = database.trustedClockDao().get()
                ?: return@withTransaction null
            val cursor = database.usageCursorDao().get()?.toDomain() ?: UsageCursor()
            val settings = database.settingsDao().get() ?: SettingsEntity()
            val poolApps = database.poolAppDao().getAll().map { it.packageName }.toSet()
            val unlockRequest = database.unlockRequestDao().get()?.toDomain() ?: UnlockRequest.Idle
            val accessWindow = database.accessWindowDao().get()?.toDomain() ?: AccessWindow.Closed
            val clock = clockEntity.toDomain()
            val sessions = database.usageSessionDao().getByDay(clock.lastKnownDayId.value).map { it.toDomain() }
            val pool = PoolState(
                currentDayId = clock.lastKnownDayId,
                poolPackages = poolApps,
                dailyLimitMs = settings.dailyLimitMinutes * 60_000L,
                closedSessions = sessions,
                cursor = cursor,
            )
            PersistedState(
                clockState = clock,
                poolState = pool,
                onboardingCompleted = settings.isOnboardingCompleted != 0,
                unlockRequest = unlockRequest,
                accessWindow = accessWindow,
                safeReplayFromWall = cursor.safeReplayFromWall,
            )
        }
        if (state != null) {
            DomainResult.Success(state)
        } else {
            DomainResult.Failure(IllegalStateException("Database is not initialized yet"))
        }
    } catch (t: Throwable) {
        DomainResult.Failure(t)
    }

    override suspend fun commit(delta: StateDelta): DomainResult<Unit, Throwable> = try {
        database.withTransaction {
            delta.clockState?.let { database.trustedClockDao().upsert(it.toEntity()) }
            delta.unlockRequest?.let { database.unlockRequestDao().upsert(it.toEntity()) }
            delta.accessWindow?.let { database.accessWindowDao().upsert(it.toEntity()) }
            delta.poolState?.let { pool ->
                database.usageCursorDao().upsert(pool.cursor.toEntity())
                val existing = database.poolAppDao().getAll().map { it.packageName }.toSet()
                val toRemove = existing - pool.poolPackages
                toRemove.forEach { pkg -> database.poolAppDao().delete(pkg) }
                val toAdd = pool.poolPackages - existing
                if (toAdd.isNotEmpty()) {
                    val nowMs = delta.clockState?.lastTrusted?.epochMs ?: 0L
                    database.poolAppDao().insertAll(
                        toAdd.map { pkg ->
                            PoolAppEntity(
                                packageName = pkg,
                                addedAtTrustedMs = nowMs,
                                addedSource = PoolAppEntity.SOURCE_USER,
                            )
                        },
                    )
                }
            }
            if (delta.appendedSessions.isNotEmpty()) {
                database.usageSessionDao().insertAll(delta.appendedSessions.map { it.toEntity() })
            }
            if (delta.onboardingCompleted != null || delta.dailyLimitMs != null) {
                val existing = database.settingsDao().get() ?: SettingsEntity()
                val updated = existing.copy(
                    isOnboardingCompleted = delta.onboardingCompleted?.let { if (it) 1 else 0 }
                        ?: existing.isOnboardingCompleted,
                    dailyLimitMinutes = delta.dailyLimitMs?.let { (it / 60_000L).toInt().coerceAtLeast(1) }
                        ?: existing.dailyLimitMinutes,
                )
                database.settingsDao().upsert(updated)
            }
            if (delta.appendedAuditEvents.isNotEmpty()) {
                val ts = delta.auditTimestampMs ?: delta.clockState?.lastTrusted?.epochMs ?: 0L
                database.eventLogDao().insertAll(
                    delta.appendedAuditEvents.map { event ->
                        EventLogEntity(
                            tsTrustedMs = ts,
                            eventType = event::class.simpleName ?: "UNKNOWN",
                            schemaVersion = 1,
                            payloadJson = event.toPayloadJson(),
                        )
                    },
                )
            }
        }
        DomainResult.Success(Unit)
    } catch (t: Throwable) {
        DomainResult.Failure(t)
    }

    private fun AuditEvent.toPayloadJson(): String = when (this) {
        is AuditEvent.GuardDegraded ->
            """{"reasons":[${reasons.joinToString(",") { """"${it.name}"""" }}]}"""
        is AuditEvent.DayRolled ->
            """{"previousDay":"${previousDay.value}","newDay":"${newDay.value}"}"""
        is AuditEvent.UnlockRejected ->
            """{"reason":"${reason.name}"}"""
        is AuditEvent.ConfigChanged ->
            """{"kind":"${kind.name}"}"""
        is AuditEvent.TimeJumpIgnored ->
            """{"direction":"${direction.name}","deltaMs":$deltaMs}"""
        is AuditEvent.AnomalyLongSession ->
            """{"durationMs":$durationMs}"""
        is AuditEvent.EngineFault ->
            """{"kind":"${kind.name}"}"""
        else -> "{}"
    }
}
