package research.llmtiming.android.study

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query

@Dao
interface StudyDao {
    @Insert
    suspend fun insert(event: StudyEventEntity): Long

    @Query("SELECT * FROM study_events ORDER BY timestamp DESC, id DESC LIMIT :limit")
    suspend fun recent(limit: Int): List<StudyEventEntity>

    @Query("SELECT COUNT(*) FROM study_events")
    suspend fun count(): Int

    @Query("SELECT COUNT(*) FROM study_events WHERE module = :module")
    suspend fun countModule(module: String): Int

    @Query("SELECT COUNT(*) FROM study_events WHERE module = :module AND eventType = :eventType AND timestamp >= :since")
    suspend fun countSince(module: String, eventType: String, since: Long): Int

    @Query("SELECT COUNT(*) FROM study_events WHERE timestamp >= :since AND durationMs > 0 AND durationMs < :maxMs AND eventType IN ('app_close', 'session_end', 'llm_close')")
    suspend fun countShortSessions(since: Long, maxMs: Long): Int

    @Query("SELECT COALESCE(SUM(durationMs), 0) FROM study_events WHERE module = :module AND eventType = :eventType AND timestamp >= :since AND durationMs IS NOT NULL")
    suspend fun sumDurationSince(module: String, eventType: String, since: Long): Long
}
