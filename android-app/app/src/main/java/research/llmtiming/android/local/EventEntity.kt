package research.llmtiming.android.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "events")
data class EventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long,
    val eventType: String,
    val participantId: String,
    val platform: String,
    val appPackage: String,
    val uploaded: Boolean = false
)
