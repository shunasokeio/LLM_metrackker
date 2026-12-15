package research.llmtiming.android.study

import java.util.Calendar
import java.util.concurrent.TimeUnit

/**
 * Slot 0 is the daily trait form (12 items) at 09:00.
 * Slots 1–12 are the 3-item state form, on the hour from 10:00 through 21:00.
 * A long LLM or social-app visit also opens the state form, including more than once in the same hour.
 */
object MaiaSchedule {
    const val TRAIT_SLOT = 0
    const val STATE_START_HOUR = 10
    const val STATE_HOUR_COUNT = 12
    const val SLOT_COUNT = 1 + STATE_HOUR_COUNT
    const val TRAIT_HOUR = 9
    const val EXTENSIVE_USE_MS = 10L * 60L * 1000L
    const val TRAIT_CATCHUP_MS = 60L * 60L * 1000L
    const val STATE_CATCHUP_MS = 20L * 60L * 1000L

    fun isTrait(slot: Int): Boolean = slot == TRAIT_SLOT

    fun isFullForm(slot: Int): Boolean = isTrait(slot)

    fun stateSlotForHour(hour: Int): Int? {
        if (hour !in STATE_START_HOUR until STATE_START_HOUR + STATE_HOUR_COUNT) return null
        return 1 + (hour - STATE_START_HOUR)
    }

    fun localDayKey(now: Long = System.currentTimeMillis()): Int {
        val cal = Calendar.getInstance()
        cal.timeInMillis = now
        return cal.get(Calendar.YEAR) * 10_000 +
            (cal.get(Calendar.MONTH) + 1) * 100 +
            cal.get(Calendar.DAY_OF_MONTH)
    }

    fun hourOf(now: Long): Int {
        val cal = Calendar.getInstance()
        cal.timeInMillis = now
        return cal.get(Calendar.HOUR_OF_DAY)
    }

    fun midnightMs(now: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance()
        cal.timeInMillis = now
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    fun pickTimes(midnightMs: Long): LongArray {
        val times = LongArray(SLOT_COUNT)
        times[TRAIT_SLOT] = midnightMs + TRAIT_HOUR * TimeUnit.HOURS.toMillis(1)
        for (i in 0 until STATE_HOUR_COUNT) {
            times[1 + i] = midnightMs + (STATE_START_HOUR + i) * TimeUnit.HOURS.toMillis(1)
        }
        return times
    }
}
