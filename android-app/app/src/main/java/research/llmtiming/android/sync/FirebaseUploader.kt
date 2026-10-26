package research.llmtiming.android.sync

import android.content.Context
import research.llmtiming.android.Prefs
import research.llmtiming.android.TimingApp
import research.llmtiming.android.local.EventEntity
import research.llmtiming.android.study.AuthSession

class FirebaseUploader(context: Context) {
    private val app = context.applicationContext as TimingApp

    suspend fun uploadPending(batchSize: Int = 40): Int {
        if (Prefs.isOfflineTestMode(app)) return 0
        val tokens = AuthSession.validTokens(app)
            ?: throw FirebaseRestException("UNAUTHENTICATED", "Sign in before uploading")
        Prefs.bindSignedInUser(app, tokens.uid)
        val studyId = Prefs.ensureStudyId(app)
        FirebaseRest.from(app).upsertProfile(
            tokens = tokens,
            studyId = studyId,
            createdAt = System.currentTimeMillis()
        )
        val dao = app.database.eventDao()
        val pending = dao.pendingForUser(tokens.uid, batchSize).filter { ownedBy(it, tokens.uid) }
        if (pending.isEmpty()) return 0
        FirebaseRest.from(app).uploadEvents(
            tokens.idToken,
            tokens.uid,
            pending.map { it.toFirestoreMap(tokens.uid, studyId) }
        )
        dao.markUploaded(pending.map { it.id })
        val weekAgo = System.currentTimeMillis() - 7L * 24 * 60 * 60 * 1000
        dao.deleteUploadedOlderThan(weekAgo)
        return pending.size
    }

    private fun ownedBy(row: EventEntity, uid: String): Boolean =
        row.participantId == uid ||
            row.participantId.isBlank() ||
            row.participantId == "UNSET"

    private fun EventEntity.toFirestoreMap(uid: String, studyId: String): Map<String, Any> {
        val map = mutableMapOf<String, Any>(
            "timestamp" to timestamp,
            "module" to module,
            "event_type" to eventType,
            "participant_id" to uid,
            "study_id" to studyId.ifBlank { this.studyId }.ifBlank {
                research.llmtiming.android.study.ExperimentConfig.STUDY_ID
            },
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
