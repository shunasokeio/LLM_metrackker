package research.llmtiming.android.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import research.llmtiming.android.EventRecord

@Entity(tableName = "events")
data class EventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long,
    val module: String = MODULE_LLM,
    val eventType: String,
    val participantId: String,
    val studyId: String = "",
    val platform: String = EventRecord.PLATFORM,
    val appPackage: String = "",
    val nReal: Long? = null,
    val nReport: Long? = null,
    val durationMs: Long? = null,
    val note: String = "",
    val uploaded: Boolean = false
) {
    companion object {
        const val MODULE_LLM = "llm"
        const val MODULE_PHONE = "phone"
        const val MODULE_SNS = "sns"
        const val MODULE_MAIA = "maia2"
        const val MODULE_SYSTEM = "system"
    }
}
