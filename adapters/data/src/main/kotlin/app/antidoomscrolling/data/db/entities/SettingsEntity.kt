package app.antidoomscrolling.data.db.entities

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "settings")
data class SettingsEntity(
    @PrimaryKey
    val id: Int = SINGLETON_ID,
    @ColumnInfo(name = "daily_limit_minutes")
    val dailyLimitMinutes: Int = 60,
    @ColumnInfo(name = "partner_public_key_spki")
    val partnerPublicKeySpki: ByteArray? = null,
    @ColumnInfo(name = "is_onboarding_completed")
    val isOnboardingCompleted: Int = 0,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is SettingsEntity) return false
        return id == other.id &&
            dailyLimitMinutes == other.dailyLimitMinutes &&
            partnerPublicKeySpki.contentEquals(other.partnerPublicKeySpki) &&
            isOnboardingCompleted == other.isOnboardingCompleted
    }

    override fun hashCode(): Int {
        var result = id
        result = 31 * result + dailyLimitMinutes
        result = 31 * result + (partnerPublicKeySpki?.contentHashCode() ?: 0)
        result = 31 * result + isOnboardingCompleted
        return result
    }

    companion object {
        const val SINGLETON_ID: Int = 1
    }
}
