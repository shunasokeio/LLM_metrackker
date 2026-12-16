package research.llmtiming.android.study

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** The next hour's random time arrived; MaiaScheduler sends it if still due. */
class MaiaAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        MaiaScheduler.ensure(context)
        TrackingNotifier.update(context)
    }
}
