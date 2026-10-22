package research.llmtiming.android

import android.app.Application
import research.llmtiming.android.local.AppDatabase
import research.llmtiming.android.study.HeartbeatNotifications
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
        HeartbeatNotifications.ensureChannel(this)
        if (Prefs.hasConsented(this) && Prefs.remindersEnabled(this)) {
            HeartbeatNotifications.schedule(this)
        }
        UploadScheduler.ensurePeriodic(this)
    }
}
