package app.antidoomscrolling.data.db.entities

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "pool_app")
data class PoolAppEntity(
    @PrimaryKey
    @ColumnInfo(name = "package_name")
    val packageName: String,
    @ColumnInfo(name = "added_at_trusted_ms")
    val addedAtTrustedMs: Long,
    @ColumnInfo(name = "added_source")
    val addedSource: String = SOURCE_USER,
) {
    companion object {
        const val SOURCE_USER: String = "USER"
        const val SOURCE_PRESET: String = "PRESET"
        const val SOURCE_AUTO_ALIAS: String = "AUTO_ALIAS"
    }
}
