package app.antidoomscrolling.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import app.antidoomscrolling.data.db.entities.UsedNonceEntity

@Dao
interface UsedNonceDao {
    @Query("SELECT nonce_hex FROM used_nonce")
    suspend fun getAllHex(): List<String>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(entity: UsedNonceEntity)
}
