package research.llmtiming.android.study

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import kotlin.random.Random

class MaiaScheduleTest {
    private val min = 60_000L
    private val hour = 60 * min

    private fun at(h: Int, m: Int): Long = Calendar.getInstance().apply {
        set(2026, Calendar.DECEMBER, 16, h, m, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    private val midnight get() = MaiaSchedule.midnightMs(at(12, 0))

    @Test
    fun slotsAreTheHoursNineToTwentyOne() {
        assertEquals(13, MaiaSchedule.SLOT_COUNT)
        assertTrue(MaiaSchedule.isTrait(0))
        assertEquals(at(9, 0), MaiaSchedule.hourStart(midnight, 0))
        assertEquals(at(21, 0), MaiaSchedule.hourStart(midnight, 12))
        assertNull(MaiaSchedule.stateSlotForHour(9))
        assertEquals(1, MaiaSchedule.stateSlotForHour(10))
        assertEquals(12, MaiaSchedule.stateSlotForHour(21))
        assertNull(MaiaSchedule.stateSlotForHour(22))
    }

    @Test
    fun randomTimeStaysInItsHourAndThirtyMinutesAfterTheLastPrompt() {
        val start = at(11, 0)
        val rnd = Random(7)
        repeat(500) {
            val free = MaiaSchedule.randomTime(start, lastPromptAt = 0L, random = rnd)
            assertTrue(free in start until start + hour)
            // Last prompt at 10:58: the 11:00 hour's prompt is no earlier than 11:28.
            val late = MaiaSchedule.randomTime(start, lastPromptAt = at(10, 58), random = rnd)
            assertTrue(late in at(11, 28) until start + hour)
        }
    }

    @Test
    fun randomTimesAreSpreadOverTheHour() {
        val start = at(14, 0)
        val rnd = Random(3)
        val minutes = (1..400).map { ((MaiaSchedule.randomTime(start, 0L, rnd) - start) / min).toInt() }.toSet()
        assertTrue(minutes.size > 50)
    }

    private fun day(
        done: Int = 0,
        notified: Int = 0,
        times: LongArray = LongArray(13),
        extTimes: LongArray = LongArray(13),
        extDone: Int = 0,
        morning: Int = 0,
        hourly: Int = 0
    ) = MaiaDayState(0, times, done, notified, 0, extTimes, extDone, morning, hourly)

    private fun bit(vararg slots: Int) = slots.fold(0) { m, s -> m or (1 shl s) }
    private fun regular(slot: Int) = MaiaPrompt(slot, extensive = false)
    private fun ext(slot: Int) = MaiaPrompt(slot, extensive = true)

    @Test
    fun aPromptIsOpenForThirtyMinutesThenExpires() {
        val times = LongArray(13).also { it[5] = at(14, 10) }
        val d = day(notified = bit(0, 5), done = bit(0), times = times)
        assertTrue(d.isOpen(regular(5), at(14, 39)))
        assertFalse(d.isOpen(regular(5), at(14, 40)))
        assertEquals(regular(5), d.nextIncomplete(at(14, 20)))
        assertNull(d.nextIncomplete(at(14, 45))) // expired: nothing opens, no fallback form
    }

    @Test
    fun regularPromptOpensTheMorningFormUntilItIsDoneButExtensiveAlwaysOpensEightItems() {
        val before = day(notified = bit(0, 5))
        assertTrue(before.opensTrait(regular(5)))
        assertFalse(before.opensTrait(ext(5)))
        val after = day(done = bit(0), notified = bit(0, 5))
        assertFalse(after.opensTrait(regular(5)))
        assertTrue(after.opensTrait(regular(0)))
    }

    @Test
    fun ignoredMorningPromptDoesNotStopLaterHours() {
        val d = day(notified = bit(0))
        assertEquals(1, d.nextSlotToPrompt(at(10, 5)))
        assertEquals(regular(0), d.nextIncomplete(at(10, 5))) // morning form still in the hub
    }

    @Test
    fun hoursThatEndedAreSkippedNotCaughtUpLater() {
        val d = day(done = bit(0))
        assertEquals(5, d.nextSlotToPrompt(at(14, 50)))
        assertNull(d.nextSlotToPrompt(at(22, 1)))
    }

    @Test
    fun extensiveFirstReplacesTheRegularPrompt() {
        val ext = LongArray(13).also { it[5] = at(14, 3) }
        val d = day(done = bit(0), notified = bit(0), extTimes = ext)
        // 14:00 hour already had its extensive prompt: the next regular prompt is 15:00.
        assertEquals(6, d.nextSlotToPrompt(at(14, 10)))
        assertFalse(d.extensiveAvailable(5))
    }

    @Test
    fun extensiveIsStillAllowedOnceAfterTheRegularPrompt() {
        val times = LongArray(13).also { it[5] = at(14, 5) }
        val d = day(done = bit(0, 5), notified = bit(0, 5), times = times, hourly = bit(5))
        assertTrue(d.extensiveAvailable(5))
        val after = d.copy(extTimes = LongArray(13).also { it[5] = at(14, 40) })
        assertFalse(after.extensiveAvailable(5))
        assertEquals(ext(5), after.nextIncomplete(at(14, 50)))
        assertFalse(d.extensiveAvailable(0)) // never in the morning hour
    }

    @Test
    fun counterCountsHoursStillToComeOrOpen() {
        val times = LongArray(13).also { it[5] = at(14, 10); it[4] = at(13, 20) }
        val d = day(done = bit(0), notified = bit(0, 4, 5), times = times)
        assertEquals(8, d.hourlyRemaining(at(14, 30))) // 14 open + 15..21
        assertEquals(7, d.hourlyRemaining(at(14, 41))) // 14 expired unanswered
        assertEquals(7, d.copy(done = bit(0, 5)).hourlyRemaining(at(14, 30)))
        // Extensive answered also completes the hour.
        val e = d.copy(extTimes = LongArray(13).also { it[6] = at(15, 2) }, extDone = bit(6))
        assertEquals(7, e.hourlyRemaining(at(14, 30)))
        assertEquals(0, d.hourlyRemaining(at(22, 0)))
    }

    @Test
    fun circlesShowEveryFormAnsweredInTheHour() {
        val d = day(morning = bit(2), hourly = bit(3, 5), extDone = bit(5))
        assertEquals(listOf(MaiaHourForm.MORNING), d.formsInHour(2))
        assertEquals(listOf(MaiaHourForm.HOURLY), d.formsInHour(3))
        assertEquals(listOf(MaiaHourForm.HOURLY, MaiaHourForm.EXTENSIVE), d.formsInHour(5))
        assertEquals(emptyList<MaiaHourForm>(), d.formsInHour(4))
    }
}
