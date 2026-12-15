package research.llmtiming.android.study

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class MaiaAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val slot = intent.getIntExtra(MaiaNotifier.EXTRA_SLOT, -1)
        val extensive = intent.getBooleanExtra(MaiaNotifier.EXTRA_EXTENSIVE, false)
        if (intent.getBooleanExtra(MaiaNotifier.EXTRA_SNOOZE, false)) {
            if (!extensive && slot !in 0 until MaiaSchedule.SLOT_COUNT) return
            if (slot in 0 until MaiaSchedule.SLOT_COUNT && MaiaPrompts.state(context).isDone(slot)) return
            MaiaNotifier.show(context, slot, extensive)
            return
        }
        if (slot !in 0 until MaiaSchedule.SLOT_COUNT) return
        val state = MaiaPrompts.state(context)
        val offerFull = !state.traitDone()
        val showSlot = if (offerFull) MaiaSchedule.TRAIT_SLOT else slot
        if (state.isDone(showSlot) || state.isNotified(showSlot)) return
        if (!offerFull && state.hasFollowup(slot)) return
        MaiaPrompts.markNotified(context, showSlot)
        MaiaNotifier.show(context, showSlot)
        MaiaScheduler.ensure(context)
    }
}
