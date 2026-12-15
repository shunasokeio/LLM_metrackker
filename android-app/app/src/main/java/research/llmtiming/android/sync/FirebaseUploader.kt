package research.llmtiming.android.sync

import android.content.Context
import research.llmtiming.android.EventRecord
import research.llmtiming.android.Prefs
import research.llmtiming.android.TimingApp
import research.llmtiming.android.local.EventEntity
import research.llmtiming.android.study.AuthSession

class FirebaseUploader(context: Context) {
    private val app = context.applicationContext as TimingApp

    suspend fun uploadPending(batchSize: Int = EventBatch.MAX_EVENTS): Int {
        val now = System.currentTimeMillis()
        if (!Prefs.isLoggingEnabled(app) && Prefs.loggingDisabledAt(app) == 0L) {
            Prefs.setLoggingDisabledAt(app, now)
        }
        val quietDay = !Prefs.isLoggingEnabled(app) &&
            now - Prefs.loggingDisabledAt(app) >= QUIET_AFTER_MS
        val studyId = Prefs.ensureStudyId(app)
        val profileSynced = Prefs.syncedStudyId(app) == studyId
        val dao = app.database.eventDao()
        if (!quietDay) {
            try {
                val tokensForProgress = AuthSession.validTokens(app)
                if (tokensForProgress != null) {
                    FirebaseRest.from(app).patchProfile(
                        tokensForProgress,
                        research.llmtiming.android.study.StudySync.profileFields(app)
                    )
                }
            } catch (_: Exception) {
                // Progress fields need the updated Firestore rules. Events still upload.
            }
        }
        if (dao.pendingCount() == 0 && (profileSynced || quietDay)) return 0

        val tokens = AuthSession.validTokens(app)
            ?: throw FirebaseRestException("UNAUTHENTICATED", "Sign in before uploading")
        Prefs.bindSignedInUser(app, tokens.uid)
        val rest = FirebaseRest.from(app)
        if (!profileSynced && !quietDay) {
            rest.upsertProfile(tokens = tokens, studyId = studyId, createdAt = now)
            Prefs.setSyncedStudyId(app, studyId)
        }

        var uploaded = 0
        while (uploaded < MAX_UPLOAD_PER_RUN) {
            val pending = dao.pendingForUser(tokens.uid, batchSize)
            if (pending.isEmpty()) break
            val events = pending.mapNotNull { EventBatch.sanitize(it.toFirestoreMap(tokens.uid, studyId)) }
            if (events.size != pending.size) break
            var offset = 0
            for (chunk in EventBatch.chunks(events)) {
                rest.uploadBatch(
                    tokens.idToken,
                    tokens.uid,
                    EventBatch.document(
                        participantId = tokens.uid,
                        studyId = studyId,
                        platform = EventRecord.PLATFORM,
                        uploadedAt = now,
                        events = chunk
                    )
                )
                val ids = pending.subList(offset, offset + chunk.size).map { it.id }
                dao.markUploaded(ids)
                offset += chunk.size
                uploaded += chunk.size
            }
        }
        if (uploaded > 0) {
            val weekAgo = now - 7L * 24 * 60 * 60 * 1000
            dao.deleteUploadedOlderThan(weekAgo)
        }
        return uploaded
    }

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

    companion object {
        const val QUIET_AFTER_MS = 24L * 60L * 60L * 1000L
        const val MAX_UPLOAD_PER_RUN = 8_000
    }
}
