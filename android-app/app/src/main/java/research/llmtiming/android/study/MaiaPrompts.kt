package research.llmtiming.android.study

import android.content.Context
import research.llmtiming.android.Prefs

data class MaiaDayState(
    val day: Int,
    val times: LongArray,
    val done: Int,
    val notified: Int,
    val followup: Int
) {
    fun isDone(slot: Int): Boolean = done and (1 shl slot) != 0
    fun isNotified(slot: Int): Boolean = notified and (1 shl slot) != 0
    fun hasFollowup(slot: Int): Boolean = followup and (1 shl slot) != 0
    fun doneCount(): Int = (0 until MaiaSchedule.SLOT_COUNT).count { isDone(it) }
    fun stateDoneCount(): Int = (1 until MaiaSchedule.SLOT_COUNT).count { isDone(it) }
    fun traitDone(): Boolean = isDone(MaiaSchedule.TRAIT_SLOT)

    /**
     * Hourly state check, unless an extensive-use form was already shown this hour.
     * The 09:00 trait form stays available until it is submitted.
     */
    fun nextIncomplete(now: Long = System.currentTimeMillis()): Int {
        val hour = MaiaSchedule.hourOf(now)
        val stateSlot = MaiaSchedule.stateSlotForHour(hour)
        if (stateSlot != null && !isDone(stateSlot) && !hasFollowup(stateSlot)) return stateSlot
        if (hour >= MaiaSchedule.TRAIT_HOUR && !traitDone()) return MaiaSchedule.TRAIT_SLOT
        return -1
    }
}

object MaiaPrompts {
    fun state(context: Context, now: Long = System.currentTimeMillis()): MaiaDayState {
        val today = MaiaSchedule.localDayKey(now)
        val storedTimes = Prefs.maiaTimes(context)
        if (Prefs.maiaDay(context) != today || storedTimes.size != MaiaSchedule.SLOT_COUNT) {
            val times = MaiaSchedule.pickTimes(MaiaSchedule.midnightMs(now))
            Prefs.setMaiaDay(context, today)
            Prefs.setMaiaTimes(context, times)
            Prefs.setMaiaDoneSlots(context, 0)
            Prefs.setMaiaNotifiedSlots(context, 0)
            Prefs.setMaiaFollowupSlots(context, 0)
            return MaiaDayState(today, times, 0, 0, 0)
        }
        return MaiaDayState(
            today,
            storedTimes,
            Prefs.maiaDoneSlots(context),
            Prefs.maiaNotifiedSlots(context),
            Prefs.maiaFollowupSlots(context)
        )
    }

    fun markDone(context: Context, slot: Int) {
        val mask = Prefs.maiaDoneSlots(context) or (1 shl slot)
        Prefs.setMaiaDoneSlots(context, mask)
        val all = (1 shl MaiaSchedule.SLOT_COUNT) - 1
        Prefs.setMaiaCompleted(context, mask and all == all)
    }

    fun markNotified(context: Context, slot: Int) {
        if (slot !in 0 until MaiaSchedule.SLOT_COUNT) return
        Prefs.setMaiaNotifiedSlots(context, Prefs.maiaNotifiedSlots(context) or (1 shl slot))
    }

    fun markFollowup(context: Context, slot: Int) {
        if (slot !in 1 until MaiaSchedule.SLOT_COUNT) return
        Prefs.setMaiaFollowupSlots(context, Prefs.maiaFollowupSlots(context) or (1 shl slot))
        markNotified(context, slot)
    }
}
