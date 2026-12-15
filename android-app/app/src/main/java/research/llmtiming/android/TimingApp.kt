package research.llmtiming.android

import android.app.Application
import research.llmtiming.android.local.AppDatabase
import research.llmtiming.android.study.MaiaScheduler
import research.llmtiming.android.study.TrackingNotifier
import research.llmtiming.android.study.PhoneUsageReceiver
import research.llmtiming.android.study.UsagePollWorker
import research.llmtiming.android.study.UsageRecorder
import research.llmtiming.android.sync.UploadScheduler

class TimingApp : Application() {
    lateinit var database: AppDatabase
        private set

    override fun onCreate() {
        super.onCreate()
        database = AppDatabase.create(this)
        PhoneUsageReceiver.register(this)
        UsagePollWorker.schedule(this)
        Thread { UsageRecorder.ingest(this) }.start()
        UploadScheduler.ensurePeriodic(this)
        MaiaScheduler.ensure(this)
        TrackingNotifier.update(this)
    }
}
