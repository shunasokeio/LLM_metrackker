package research.llmtiming.android.sync

import android.content.Context
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.tasks.await
import research.llmtiming.android.EventRecord
import research.llmtiming.android.TimingApp
import research.llmtiming.android.local.EventEntity

class FirebaseUploader(context: Context) {
    private val app = context.applicationContext as TimingApp
    private val auth = FirebaseAuth.getInstance()
    private val db = FirebaseFirestore.getInstance()

    suspend fun uploadPending(batchSize: Int = 40): Int {
        ensureSignedIn()
        val dao = app.database.eventDao()
        val pending = dao.pending(batchSize)
        if (pending.isEmpty()) return 0

        val batch = db.batch()
        for (row in pending) {
            val record = row.toRecord()
            val ref = db.collection("participants")
                .document(record.participantId)
                .collection("events")
                .document()
            batch.set(ref, record.toFirestoreMap(), SetOptions.merge())
        }
        batch.commit().await()
        dao.markUploaded(pending.map { it.id })
        val weekAgo = System.currentTimeMillis() - 7L * 24 * 60 * 60 * 1000
        dao.deleteUploadedOlderThan(weekAgo)
        return pending.size
    }

    private suspend fun ensureSignedIn() {
        if (auth.currentUser != null) return
        auth.signInAnonymously().await()
    }

    private fun EventEntity.toRecord(): EventRecord = EventRecord(
        timestamp = timestamp,
        eventType = eventType,
        participantId = participantId,
        platform = platform,
        appPackage = appPackage
    )
}
