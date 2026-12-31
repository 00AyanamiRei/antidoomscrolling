package app.antidoomscrolling.data.db.entities

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "unlock_request")
data class UnlockRequestEntity(
    @PrimaryKey
    val id: Int = SINGLETON_ID,
    @ColumnInfo(name = "status")
    val status: String,
    @ColumnInfo(name = "request_id")
    val requestId: String?,
    @ColumnInfo(name = "remaining_ms")
    val remainingMs: Long,
    @ColumnInfo(name = "ready_window_duration_ms")
    val readyWindowDurationMs: Long,
    @ColumnInfo(name = "last_uptime_ms")
    val lastUptimeMs: Long,
    @ColumnInfo(name = "boot_count")
    val bootCount: Int,
) {
    companion object {
        const val SINGLETON_ID: Int = 1
        const val STATUS_IDLE = "IDLE"
        const val STATUS_PENDING = "PENDING"
        const val STATUS_READY = "READY"
        const val STATUS_CONSUMED = "CONSUMED"
        const val STATUS_EXPIRED = "EXPIRED"
        const val STATUS_CANCELLED = "CANCELLED"
    }
}
