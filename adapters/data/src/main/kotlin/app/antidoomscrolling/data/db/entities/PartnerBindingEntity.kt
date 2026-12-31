package app.antidoomscrolling.data.db.entities

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "partner_binding")
data class PartnerBindingEntity(
    @PrimaryKey
    val id: Int = SINGLETON_ID,
    @ColumnInfo(name = "public_key_bytes", typeAffinity = ColumnInfo.BLOB)
    val publicKeyBytes: ByteArray,
    @ColumnInfo(name = "bound_at_trusted_ms")
    val boundAtTrustedMs: Long,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is PartnerBindingEntity) return false
        return id == other.id &&
            publicKeyBytes.contentEquals(other.publicKeyBytes) &&
            boundAtTrustedMs == other.boundAtTrustedMs
    }

    override fun hashCode(): Int {
        var result = id
        result = 31 * result + publicKeyBytes.contentHashCode()
        result = 31 * result + boundAtTrustedMs.hashCode()
        return result
    }

    companion object {
        const val SINGLETON_ID = 1
    }
}
