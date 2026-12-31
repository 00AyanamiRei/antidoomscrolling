package app.antidoomscrolling.data.db.entities

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "used_nonce")
data class UsedNonceEntity(
    @PrimaryKey
    @ColumnInfo(name = "nonce_hex")
    val nonceHex: String,
    @ColumnInfo(name = "used_at_trusted_ms")
    val usedAtTrustedMs: Long,
)
