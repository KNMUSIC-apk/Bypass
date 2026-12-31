package com.knmusic.bypass.data.database

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

/** Lịch sử phân tích. Không lưu cookie, token hay header xác thực. */
@Entity(tableName = "history")
data class HistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val originalUrl: String,
    val resolvedUrl: String?,
    val status: String,
    val method: String,
    val timestamp: Long,
    val durationMs: Long,
    val message: String?
)

@Dao
interface HistoryDao {
    @Insert
    suspend fun insert(entity: HistoryEntity): Long

    @Query("SELECT * FROM history ORDER BY timestamp DESC")
    fun observeAll(): Flow<List<HistoryEntity>>

    @Query("SELECT * FROM history ORDER BY timestamp DESC LIMIT :limit")
    suspend fun recent(limit: Int): List<HistoryEntity>

    @Query(
        "SELECT * FROM history WHERE originalUrl LIKE '%' || :q || '%' " +
            "OR resolvedUrl LIKE '%' || :q || '%' ORDER BY timestamp DESC"
    )
    fun search(q: String): Flow<List<HistoryEntity>>

    @Query("DELETE FROM history WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM history")
    suspend fun clearAll()

    @Query("SELECT COUNT(*) FROM history")
    suspend fun count(): Int
}

@Database(entities = [HistoryEntity::class], version = 1, exportSchema = false)
abstract class BypassDatabase : RoomDatabase() {
    abstract fun historyDao(): HistoryDao
}
