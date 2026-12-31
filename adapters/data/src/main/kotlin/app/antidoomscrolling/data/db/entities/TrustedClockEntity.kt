package app.antidoomscrolling.data.db.entities

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "trusted_clock")
data class TrustedClockEntity(
    @PrimaryKey
    val id: Int = SINGLETON_ID,
    @ColumnInfo(name = "wall_anchor_ms")
    val wallAnchorMs: Long,
    @ColumnInfo(name = "uptime_anchor_ms")
    val uptimeAnchorMs: Long,
    @ColumnInfo(name = "boot_count")
    val bootCount: Int,
    @ColumnInfo(name = "last_trusted_ms")
    val lastTrustedMs: Long,
    @ColumnInfo(name = "last_accounted_uptime_ms")
    val lastAccountedUptimeMs: Long,
    @ColumnInfo(name = "untrusted_exit_trusted_ms")
    val untrustedExitTrustedMs: Long?,
    @ColumnInfo(name = "last_known_day_id")
    val lastKnownDayId: String,
    @ColumnInfo(name = "status_code")
    val statusCode: String,
    @ColumnInfo(name = "zone_id")
    val zoneId: String,
) {
    companion object {
        const val SINGLETON_ID: Int = 1
    }
}
