package research.llmtiming.android.study

import java.util.Calendar
import java.util.concurrent.TimeUnit
import kotlin.random.Random

/**
 * One questionnaire prompt per hour, at a random minute in that hour.
 *
 * Slot 0 is the 09:00–09:59 hour: the morning form (full MAIA-2, 37 items).
 * Slots 1–12 are the hours 10:00–21:59: the 8-item right-now form, or the
 * morning form while that is still not done today.
 *
 * In slots 1–12 the hour's single prompt is either the random-time prompt or,
 * if 5 minutes of continuous LLM / social-app use happen first, the
 * extensive-use prompt (see ExtensiveUse). Never both.
 *
 * Any two prompts are at least MIN_GAP_MS apart. Each prompt can be answered
 * for ANSWER_WINDOW_MS; then it expires, so it never overlaps the next one.
 */
object MaiaSchedule {
    const val TRAIT_SLOT = 0
    const val TRAIT_HOUR = 9
    const val STATE_START_HOUR = 10
    const val STATE_HOUR_COUNT = 12
    const val SLOT_COUNT = 1 + STATE_HOUR_COUNT
    const val EXTENSIVE_USE_MS = 5L * 60L * 1000L
    const val MIN_GAP_MS = 30L * 60L * 1000L
    const val ANSWER_WINDOW_MS = MIN_GAP_MS
    val HOUR_MS: Long = TimeUnit.HOURS.toMillis(1)

    fun isTrait(slot: Int): Boolean = slot == TRAIT_SLOT

    fun isFullForm(slot: Int): Boolean = isTrait(slot)

    fun hourOfSlot(slot: Int): Int = TRAIT_HOUR + slot

    fun slotForHour(hour: Int): Int? {
        val slot = hour - TRAIT_HOUR
        return slot.takeIf { it in 0 until SLOT_COUNT }
    }

    /** Hours that can take an 8-item or extensive-use prompt (10:00–21:59). */
    fun stateSlotForHour(hour: Int): Int? = slotForHour(hour)?.takeIf { it != TRAIT_SLOT }

    fun hourStart(midnightMs: Long, slot: Int): Long = midnightMs + hourOfSlot(slot) * HOUR_MS

    /**
     * Random prompt time in the slot's hour, no earlier than MIN_GAP_MS after
     * the last prompt. The last prompt is at most in the previous hour, so at
     * least half the hour is always left to pick from.
     */
    fun randomTime(hourStart: Long, lastPromptAt: Long, random: Random = Random.Default): Long {
        val earliest = maxOf(hourStart, if (lastPromptAt > 0L) lastPromptAt + MIN_GAP_MS else 0L)
        val latest = hourStart + HOUR_MS - 1
        if (earliest >= latest) return latest
        return earliest + random.nextLong(latest - earliest + 1)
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

    fun nextHourStart(now: Long): Long {
        val cal = Calendar.getInstance()
        cal.timeInMillis = now
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis + HOUR_MS
    }
}
