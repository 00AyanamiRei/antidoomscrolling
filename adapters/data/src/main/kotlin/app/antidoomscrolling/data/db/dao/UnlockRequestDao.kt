package app.antidoomscrolling.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import app.antidoomscrolling.data.db.entities.UnlockRequestEntity

@Dao
interface UnlockRequestDao {
    @Query("SELECT * FROM unlock_request WHERE id = 1")
    suspend fun get(): UnlockRequestEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: UnlockRequestEntity)
}
