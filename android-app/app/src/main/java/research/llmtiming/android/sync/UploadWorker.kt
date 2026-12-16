package research.llmtiming.android.sync

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import research.llmtiming.android.study.StudyMessages
import research.llmtiming.android.study.TrackingNotifier

class UploadWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        // Keeps "hourly questionnaires left" current, including after midnight.
        TrackingNotifier.update(applicationContext)
        // Messages first and on their own: a participant who turned recording
        // off (no uploads) is the one who most needs to see them.
        try {
            StudyMessages.checkAndNotify(applicationContext)
        } catch (_: Exception) {
            // Offline or not signed in; try again next run.
        }
        return try {
            FirebaseUploader(applicationContext).uploadPending()
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }
}
