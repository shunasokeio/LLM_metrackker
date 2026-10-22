package research.llmtiming.android.local

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import research.llmtiming.android.EventRecord
import research.llmtiming.android.TimingApp

class EventStore(context: Context) {
    private val app = context.applicationContext as TimingApp
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun enqueue(record: EventRecord) {
        scope.launch {
            app.database.eventDao().insert(
                EventEntity(
                    timestamp = record.timestamp,
                    eventType = record.eventType,
                    participantId = record.participantId,
                    platform = record.platform,
                    appPackage = record.appPackage,
                    uploaded = false
                )
            )
        }
    }

    companion object {
        @Volatile private var instance: EventStore? = null

        fun get(context: Context): EventStore =
            instance ?: synchronized(this) {
                instance ?: EventStore(context).also { instance = it }
            }
    }
}
