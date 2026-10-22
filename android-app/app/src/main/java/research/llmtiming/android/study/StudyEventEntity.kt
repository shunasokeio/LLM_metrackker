package research.llmtiming.android.study

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "study_events")
data class StudyEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long,
    val module: String,
    val eventType: String,
    val participantId: String,
    val packageName: String = "",
    val nReal: Long? = null,
    val nReport: Long? = null,
    val durationMs: Long? = null,
    val note: String = ""
)
