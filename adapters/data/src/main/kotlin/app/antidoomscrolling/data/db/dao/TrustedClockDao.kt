package app.antidoomscrolling.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import app.antidoomscrolling.data.db.entities.TrustedClockEntity

@Dao
interface TrustedClockDao {
    @Query("SELECT * FROM trusted_clock WHERE id = 1 LIMIT 1")
    suspend fun get(): TrustedClockEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: TrustedClockEntity)
}
