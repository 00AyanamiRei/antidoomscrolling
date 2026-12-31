package app.antidoomscrolling.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import app.antidoomscrolling.data.db.entities.UsageSessionEntity

@Dao
interface UsageSessionDao {
    @Query("SELECT * FROM usage_session WHERE day_id = :dayId ORDER BY start_trusted_ms ASC")
    suspend fun getByDay(dayId: String): List<UsageSessionEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(sessions: List<UsageSessionEntity>)

    @Query("DELETE FROM usage_session WHERE day_id < :cutoffDayId")
    suspend fun deleteOlderThan(cutoffDayId: String)
}
