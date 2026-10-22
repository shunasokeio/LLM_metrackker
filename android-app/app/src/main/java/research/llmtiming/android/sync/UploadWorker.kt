package research.llmtiming.android.sync

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters

class UploadWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        return try {
            FirebaseUploader(applicationContext).uploadPending()
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }
}
