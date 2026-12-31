package app.antidoomscrolling.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import app.antidoomscrolling.data.db.entities.PartnerChallengeEntity

@Dao
interface PartnerChallengeDao {
    @Query("SELECT * FROM partner_challenge WHERE id = 1 LIMIT 1")
    suspend fun get(): PartnerChallengeEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: PartnerChallengeEntity)

    @Query("DELETE FROM partner_challenge")
    suspend fun clear()
}
