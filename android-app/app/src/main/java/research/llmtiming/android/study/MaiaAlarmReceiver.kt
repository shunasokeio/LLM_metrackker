package research.llmtiming.android.study

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class MaiaAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val slot = intent.getIntExtra(MaiaNotifier.EXTRA_SLOT, -1)
        if (slot !in 0 until MaiaSchedule.SLOT_COUNT) return
        val state = MaiaPrompts.state(context)
        if (state.isDone(slot) || state.isNotified(slot) || state.hasFollowup(slot)) return
        MaiaPrompts.markNotified(context, slot)
        MaiaNotifier.show(context, slot)
        MaiaScheduler.ensure(context)
    }
}
