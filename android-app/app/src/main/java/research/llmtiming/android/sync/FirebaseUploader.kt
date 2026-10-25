package research.llmtiming.android.sync

import android.content.Context
import research.llmtiming.android.TimingApp
import research.llmtiming.android.local.EventEntity
import research.llmtiming.android.study.AuthSession

class FirebaseUploader(context: Context) {
    private val app = context.applicationContext as TimingApp

    suspend fun uploadPending(batchSize: Int = 40): Int {
        val tokens = AuthSession.validTokens(app) ?: return 0
        val dao = app.database.eventDao()
        val pending = dao.pending(batchSize).filter { it.participantId == tokens.uid }
        if (pending.isEmpty()) return 0
        FirebaseRest.from(app).uploadEvents(tokens.idToken, tokens.uid, pending.map { it.toFirestoreMap() })
        dao.markUploaded(pending.map { it.id })
        val weekAgo = System.currentTimeMillis() - 7L * 24 * 60 * 60 * 1000
        dao.deleteUploadedOlderThan(weekAgo)
        return pending.size
    }

    private fun EventEntity.toFirestoreMap(): Map<String, Any> {
        val map = mutableMapOf<String, Any>(
            "timestamp" to timestamp,
            "module" to module,
            "event_type" to eventType,
            "participant_id" to participantId,
            "platform" to platform,
            "app_package" to appPackage
        )
        if (note.isNotEmpty()) map["note"] = note
        nReal?.let { map["n_real"] = it }
        nReport?.let { map["n_report"] = it }
        durationMs?.let { map["duration_ms"] = it }
        return map
    }
}
