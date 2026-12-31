package app.antidoomscrolling.data.db.entities

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "usage_cursor")
data class UsageCursorEntity(
    @PrimaryKey
    val id: Int = SINGLETON_ID,
    @ColumnInfo(name = "last_processed_wall_ms")
    val lastProcessedWallMs: Long,
    @ColumnInfo(name = "safe_replay_from_wall_ms")
    val safeReplayFromWallMs: Long,
) {
    companion object {
        const val SINGLETON_ID: Int = 1
    }
}
