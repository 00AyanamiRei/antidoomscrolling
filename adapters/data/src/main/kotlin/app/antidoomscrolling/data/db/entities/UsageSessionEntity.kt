package app.antidoomscrolling.data.db.entities

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "usage_session",
    indices = [
        Index(value = ["package_name", "start_trusted_ms"], unique = true),
        Index(value = ["day_id"], name = "idx_usage_session_day_id"),
    ],
)
data class UsageSessionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    @ColumnInfo(name = "day_id")
    val dayId: String,
    @ColumnInfo(name = "package_name")
    val packageName: String,
    @ColumnInfo(name = "start_trusted_ms")
    val startTrustedMs: Long,
    @ColumnInfo(name = "duration_ms")
    val durationMs: Long,
    @ColumnInfo(name = "is_browser_fallback")
    val isBrowserFallback: Int,
    @ColumnInfo(name = "is_anomaly")
    val isAnomaly: Int,
)
