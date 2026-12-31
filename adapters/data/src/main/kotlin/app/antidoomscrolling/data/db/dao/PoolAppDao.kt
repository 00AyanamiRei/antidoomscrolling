package app.antidoomscrolling.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import app.antidoomscrolling.data.db.entities.PoolAppEntity

@Dao
interface PoolAppDao {
    @Query("SELECT * FROM pool_app ORDER BY package_name ASC")
    suspend fun getAll(): List<PoolAppEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(apps: List<PoolAppEntity>)

    @Query("DELETE FROM pool_app WHERE package_name = :packageName")
    suspend fun delete(packageName: String)
}
