package app.antidoomscrolling.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import app.antidoomscrolling.data.db.entities.UsageCursorEntity

@Dao
interface UsageCursorDao {
    @Query("SELECT * FROM usage_cursor WHERE id = 1 LIMIT 1")
    suspend fun get(): UsageCursorEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: UsageCursorEntity)
}
