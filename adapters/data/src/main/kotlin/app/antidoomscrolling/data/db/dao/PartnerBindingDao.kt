package app.antidoomscrolling.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import app.antidoomscrolling.data.db.entities.PartnerBindingEntity

@Dao
interface PartnerBindingDao {
    @Query("SELECT * FROM partner_binding WHERE id = 1 LIMIT 1")
    suspend fun get(): PartnerBindingEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: PartnerBindingEntity)

    @Query("DELETE FROM partner_binding")
    suspend fun clear()
}
