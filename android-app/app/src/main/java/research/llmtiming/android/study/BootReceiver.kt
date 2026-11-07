package research.llmtiming.android.study

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Starts the process after reboot so screen/unlock recording can register. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        PhoneUsageReceiver.register(context)
        UsageRecorder.ingest(context)
        MaiaScheduler.ensure(context)
    }
}
