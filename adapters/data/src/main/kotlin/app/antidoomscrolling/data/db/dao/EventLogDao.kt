package app.antidoomscrolling.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import app.antidoomscrolling.data.db.entities.EventLogEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface EventLogDao {
    @Insert
    suspend fun insertAll(events: List<EventLogEntity>)

    @Query("SELECT * FROM event_log ORDER BY id DESC LIMIT :limit")
    suspend fun recent(limit: Int): List<EventLogEntity>

    @Query("SELECT * FROM event_log ORDER BY id DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<EventLogEntity>>

    @Query("DELETE FROM event_log WHERE ts_trusted_ms < :cutoffTrustedMs")
    suspend fun deleteOlderThan(cutoffTrustedMs: Long)
}
