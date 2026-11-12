package research.llmtiming.android.study

import android.content.Context
import research.llmtiming.android.Prefs

data class MaiaDayState(
    val day: Int,
    val times: LongArray,
    val done: Int,
    val notified: Int
) {
    fun isDone(slot: Int): Boolean = done and (1 shl slot) != 0
    fun isNotified(slot: Int): Boolean = notified and (1 shl slot) != 0
    fun doneCount(): Int = (0 until MaiaSchedule.SLOT_COUNT).count { isDone(it) }
    fun nextIncomplete(): Int =
        (0 until MaiaSchedule.SLOT_COUNT).firstOrNull { !isDone(it) } ?: -1
}

object MaiaPrompts {
    fun state(context: Context, now: Long = System.currentTimeMillis()): MaiaDayState {
        val today = MaiaSchedule.localDayKey(now)
        if (Prefs.maiaDay(context) != today) {
            val times = MaiaSchedule.pickTimes(MaiaSchedule.midnightMs(now))
            Prefs.setMaiaDay(context, today)
            Prefs.setMaiaTimes(context, times)
            Prefs.setMaiaDoneSlots(context, 0)
            Prefs.setMaiaNotifiedSlots(context, 0)
            return MaiaDayState(today, times, 0, 0)
        }
        return MaiaDayState(
            today,
            Prefs.maiaTimes(context),
            Prefs.maiaDoneSlots(context),
            Prefs.maiaNotifiedSlots(context)
        )
    }

    fun markDone(context: Context, slot: Int) {
        val mask = Prefs.maiaDoneSlots(context) or (1 shl slot)
        Prefs.setMaiaDoneSlots(context, mask)
        Prefs.setMaiaCompleted(context, mask == 0b111)
    }

    fun markNotified(context: Context, slot: Int) {
        Prefs.setMaiaNotifiedSlots(context, Prefs.maiaNotifiedSlots(context) or (1 shl slot))
    }
}
