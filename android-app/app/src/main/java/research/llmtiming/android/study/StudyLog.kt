package research.llmtiming.android.study

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import research.llmtiming.android.Prefs
import research.llmtiming.android.TimingApp

object StudyLog {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun record(
        context: Context,
        module: String,
        eventType: String,
        packageName: String = "",
        nReal: Long? = null,
        nReport: Long? = null,
        durationMs: Long? = null,
        note: String = "",
        timestamp: Long = System.currentTimeMillis()
    ) {
        val pid = Prefs.participantId(context).ifBlank { "UNSET" }
        val ts = timestamp
        scope.launch {
            (context.applicationContext as TimingApp).database.studyDao().insert(
                StudyEventEntity(
                    timestamp = ts,
                    module = module,
                    eventType = eventType,
                    participantId = pid,
                    packageName = packageName,
                    nReal = nReal,
                    nReport = nReport,
                    durationMs = durationMs,
                    note = note
                )
            )
        }
    }
}
