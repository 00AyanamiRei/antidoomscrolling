package app.antidoomscrolling.data

import app.antidoomscrolling.common.time.UptimeMs
import app.antidoomscrolling.data.db.entities.AccessWindowEntity
import app.antidoomscrolling.data.db.entities.UnlockRequestEntity
import app.antidoomscrolling.unlock.AccessWindow
import app.antidoomscrolling.unlock.UnlockRequest
import app.antidoomscrolling.unlock.WindowSource

internal fun UnlockRequest.toEntity(): UnlockRequestEntity = when (this) {
    UnlockRequest.Idle -> UnlockRequestEntity(
        status = UnlockRequestEntity.STATUS_IDLE,
        requestId = null,
        remainingMs = 0L,
        readyWindowDurationMs = 0L,
        lastUptimeMs = 0L,
        bootCount = 0,
    )
    is UnlockRequest.Pending -> UnlockRequestEntity(
        status = UnlockRequestEntity.STATUS_PENDING,
        requestId = id,
        remainingMs = remainingMs,
        readyWindowDurationMs = readyWindowDurationMs,
        lastUptimeMs = lastUptimeMs.value,
        bootCount = bootCount,
    )
    is UnlockRequest.Ready -> UnlockRequestEntity(
        status = UnlockRequestEntity.STATUS_READY,
        requestId = id,
        remainingMs = expiresInMs,
        readyWindowDurationMs = 0L,
        lastUptimeMs = lastUptimeMs.value,
        bootCount = bootCount,
    )
    is UnlockRequest.Consumed -> UnlockRequestEntity(
        status = UnlockRequestEntity.STATUS_CONSUMED,
        requestId = id,
        remainingMs = 0L,
        readyWindowDurationMs = 0L,
        lastUptimeMs = 0L,
        bootCount = 0,
    )
    is UnlockRequest.Expired -> UnlockRequestEntity(
        status = UnlockRequestEntity.STATUS_EXPIRED,
        requestId = id,
        remainingMs = 0L,
        readyWindowDurationMs = 0L,
        lastUptimeMs = 0L,
        bootCount = 0,
    )
    is UnlockRequest.Cancelled -> UnlockRequestEntity(
        status = UnlockRequestEntity.STATUS_CANCELLED,
        requestId = id,
        remainingMs = 0L,
        readyWindowDurationMs = 0L,
        lastUptimeMs = 0L,
        bootCount = 0,
    )
}

internal fun UnlockRequestEntity.toDomain(): UnlockRequest {
    val reqId = requestId
    return when (status) {
        UnlockRequestEntity.STATUS_PENDING -> if (reqId != null) {
            UnlockRequest.Pending(
                id = reqId,
                remainingMs = remainingMs,
                readyWindowDurationMs = readyWindowDurationMs,
                lastUptimeMs = UptimeMs(lastUptimeMs),
                bootCount = bootCount,
            )
        } else {
            UnlockRequest.Idle
        }
        UnlockRequestEntity.STATUS_READY -> if (reqId != null) {
            UnlockRequest.Ready(
                id = reqId,
                expiresInMs = remainingMs,
                lastUptimeMs = UptimeMs(lastUptimeMs),
                bootCount = bootCount,
            )
        } else {
            UnlockRequest.Idle
        }
        UnlockRequestEntity.STATUS_CONSUMED -> if (reqId != null) UnlockRequest.Consumed(reqId) else UnlockRequest.Idle
        UnlockRequestEntity.STATUS_EXPIRED -> if (reqId != null) UnlockRequest.Expired(reqId) else UnlockRequest.Idle
        UnlockRequestEntity.STATUS_CANCELLED -> if (reqId != null) UnlockRequest.Cancelled(reqId) else UnlockRequest.Idle
        else -> UnlockRequest.Idle
    }
}

internal fun AccessWindow.toEntity(): AccessWindowEntity = when (this) {
    AccessWindow.Closed -> AccessWindowEntity(
        status = AccessWindowEntity.STATUS_CLOSED,
        remainingMs = 0L,
        source = null,
        lastUptimeMs = 0L,
        bootCount = 0,
    )
    is AccessWindow.Open -> AccessWindowEntity(
        status = AccessWindowEntity.STATUS_OPEN,
        remainingMs = remainingMs,
        source = source.name,
        lastUptimeMs = lastUptimeMs.value,
        bootCount = bootCount,
    )
}

internal fun AccessWindowEntity.toDomain(): AccessWindow {
    if (status != AccessWindowEntity.STATUS_OPEN || remainingMs <= 0L) {
        return AccessWindow.Closed
    }
    val windowSource = source?.let { raw -> WindowSource.entries.firstOrNull { it.name == raw } }
        ?: WindowSource.TIMER
    return AccessWindow.Open(
        remainingMs = remainingMs,
        source = windowSource,
        lastUptimeMs = UptimeMs(lastUptimeMs),
        bootCount = bootCount,
    )
}
