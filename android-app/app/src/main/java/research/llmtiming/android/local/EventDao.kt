package research.llmtiming.android.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query

@Dao
interface EventDao {
    @Insert
    suspend fun insert(event: EventEntity): Long

    @Query("SELECT * FROM events WHERE uploaded = 0 ORDER BY id ASC LIMIT :limit")
    suspend fun pending(limit: Int): List<EventEntity>

    @Query("UPDATE events SET uploaded = 1 WHERE id IN (:ids)")
    suspend fun markUploaded(ids: List<Long>)

    @Query("SELECT COUNT(*) FROM events WHERE uploaded = 0")
    suspend fun pendingCount(): Int

    @Query("SELECT COUNT(*) FROM events")
    suspend fun totalCount(): Int

    @Query("SELECT COUNT(*) FROM events WHERE eventType = :eventType")
    suspend fun countType(eventType: String): Int

    @Query("SELECT * FROM events ORDER BY timestamp DESC, id DESC LIMIT :limit")
    suspend fun recent(limit: Int): List<EventEntity>

    @Query("SELECT * FROM events WHERE timestamp >= :since ORDER BY timestamp ASC, id ASC")
    suspend fun since(since: Long): List<EventEntity>

    @Query("DELETE FROM events WHERE uploaded = 1 AND timestamp < :olderThan")
    suspend fun deleteUploadedOlderThan(olderThan: Long)
}
