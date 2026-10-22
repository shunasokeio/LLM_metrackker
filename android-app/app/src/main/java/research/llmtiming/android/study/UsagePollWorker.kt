package research.llmtiming.android.study

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit

class UsagePollWorker(
    context: Context,
    params: WorkerParameters
) : Worker(context, params) {
    override fun doWork(): Result {
        UsageRecorder.ingest(applicationContext)
        return Result.success()
    }

    companion object {
        private const val WORK = "usage_event_poll"

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<UsagePollWorker>(15, TimeUnit.MINUTES).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }
    }
}
