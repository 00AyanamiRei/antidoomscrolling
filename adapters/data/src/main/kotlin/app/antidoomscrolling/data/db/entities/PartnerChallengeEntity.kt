package app.antidoomscrolling.data.db.entities

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "partner_challenge")
data class PartnerChallengeEntity(
    @PrimaryKey
    val id: Int = SINGLETON_ID,
    @ColumnInfo(name = "request_id")
    val requestId: String,
    @ColumnInfo(name = "nonce", typeAffinity = ColumnInfo.BLOB)
    val nonce: ByteArray,
    @ColumnInfo(name = "expires_at_trusted_ms")
    val expiresAtTrustedMs: Long,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is PartnerChallengeEntity) return false
        return id == other.id &&
            requestId == other.requestId &&
            nonce.contentEquals(other.nonce) &&
            expiresAtTrustedMs == other.expiresAtTrustedMs
    }

    override fun hashCode(): Int {
        var result = id
        result = 31 * result + requestId.hashCode()
        result = 31 * result + nonce.contentHashCode()
        result = 31 * result + expiresAtTrustedMs.hashCode()
        return result
    }

    companion object {
        const val SINGLETON_ID = 1
    }
}
