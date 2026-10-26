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

    @Query("SELECT * FROM events WHERE uploaded = 0 AND (participantId = :uid OR participantId = '' OR participantId = 'UNSET') ORDER BY id ASC LIMIT :limit")
    suspend fun pendingForUser(uid: String, limit: Int): List<EventEntity>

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

    @Query("SELECT COALESCE(MAX(id), 0) FROM events")
    suspend fun latestId(): Long

    @Query("SELECT * FROM events WHERE id > :afterId AND id <= :maxId ORDER BY id ASC LIMIT :limit")
    suspend fun exportPage(afterId: Long, maxId: Long, limit: Int): List<EventEntity>

    @Query("SELECT COUNT(*) FROM events WHERE module = :module AND eventType = :eventType AND timestamp >= :since")
    suspend fun countSince(module: String, eventType: String, since: Long): Int

    @Query("SELECT COUNT(*) FROM events WHERE timestamp >= :since AND durationMs > 0 AND durationMs < :maxMs AND eventType IN ('app_close', 'session_end', 'llm_close')")
    suspend fun countShortSessions(since: Long, maxMs: Long): Int

    @Query("SELECT COALESCE(SUM(durationMs), 0) FROM events WHERE module = :module AND eventType = :eventType AND timestamp >= :since AND durationMs IS NOT NULL")
    suspend fun sumDurationSince(module: String, eventType: String, since: Long): Long

    @Query("DELETE FROM events WHERE uploaded = 1 AND timestamp < :olderThan")
    suspend fun deleteUploadedOlderThan(olderThan: Long)

    @Query("DELETE FROM events")
    suspend fun deleteAll()
}
