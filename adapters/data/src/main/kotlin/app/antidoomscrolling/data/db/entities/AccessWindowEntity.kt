package app.antidoomscrolling.data.db.entities

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "access_window")
data class AccessWindowEntity(
    @PrimaryKey
    val id: Int = SINGLETON_ID,
    @ColumnInfo(name = "status")
    val status: String,
    @ColumnInfo(name = "remaining_ms")
    val remainingMs: Long,
    @ColumnInfo(name = "source")
    val source: String?,
    @ColumnInfo(name = "last_uptime_ms")
    val lastUptimeMs: Long,
    @ColumnInfo(name = "boot_count")
    val bootCount: Int,
) {
    companion object {
        const val SINGLETON_ID: Int = 1
        const val STATUS_CLOSED = "CLOSED"
        const val STATUS_OPEN = "OPEN"
    }
}
