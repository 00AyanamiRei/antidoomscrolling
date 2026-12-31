package app.antidoomscrolling.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import app.antidoomscrolling.data.db.entities.AccessWindowEntity

@Dao
interface AccessWindowDao {
    @Query("SELECT * FROM access_window WHERE id = 1")
    suspend fun get(): AccessWindowEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: AccessWindowEntity)
}
