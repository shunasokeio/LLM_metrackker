package research.llmtiming.android.study

import java.util.Calendar
import java.util.concurrent.TimeUnit
import kotlin.random.Random

/**
 * Three daily MAIA prompts: 09–14, 14–19, 19–24 local time,
 * at least three hours apart. Slot 0 is the full 37-item form.
 */
object MaiaSchedule {
    const val SLOT_COUNT = 3
    const val MIN_GAP_MS = 3L * 60L * 60L * 1000L
    val WINDOW_HOURS: List<IntRange> = listOf(9 until 14, 14 until 19, 19 until 24)

    fun isFullForm(slot: Int): Boolean = slot == 0

    fun localDayKey(now: Long = System.currentTimeMillis()): Int {
        val cal = Calendar.getInstance()
        cal.timeInMillis = now
        return cal.get(Calendar.YEAR) * 10_000 +
            (cal.get(Calendar.MONTH) + 1) * 100 +
            cal.get(Calendar.DAY_OF_MONTH)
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

    fun pickTimes(
        midnightMs: Long,
        random: Random = Random.Default
    ): LongArray {
        val times = LongArray(SLOT_COUNT)
        var earliest = midnightMs
        for (i in 0 until SLOT_COUNT) {
            val hours = WINDOW_HOURS[i]
            val winStart = midnightMs + hours.first * TimeUnit.HOURS.toMillis(1)
            val winEnd = midnightMs + (hours.last + 1) * TimeUnit.HOURS.toMillis(1)
            val lo = maxOf(winStart, earliest)
            val hi = winEnd
            times[i] = if (hi - lo <= 60_000L) {
                hi - 60_000L
            } else {
                lo + random.nextLong(hi - lo)
            }
            earliest = times[i] + MIN_GAP_MS
        }
        return times
    }
}
