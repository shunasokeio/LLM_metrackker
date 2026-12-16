package research.llmtiming.android.sync

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import research.llmtiming.android.study.StudyMessages

class UploadWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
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
