package research.llmtiming.android.study

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.concurrent.TimeUnit

class MaiaScheduleTest {
    @Test
    fun traitIsAtNinePmAndStateIsHourlyFromNineToEight() {
        val midnight = Calendar.getInstance().apply {
            set(2026, Calendar.OCTOBER, 27, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val times = MaiaSchedule.pickTimes(midnight)
        assertEquals(13, times.size)
        val traitHour = ((times[0] - midnight) / TimeUnit.HOURS.toMillis(1)).toInt()
        assertEquals(9, traitHour)
        for (slot in 1 until times.size) {
            val hour = ((times[slot] - midnight) / TimeUnit.HOURS.toMillis(1)).toInt()
            assertEquals(9 + slot, hour)
        }
    }

    @Test
    fun firstSlotIsTheTraitForm() {
        assertTrue(MaiaSchedule.isTrait(0))
        assertTrue(MaiaSchedule.isFullForm(0))
        assertTrue(!MaiaSchedule.isTrait(1))
        assertEquals(null, MaiaSchedule.stateSlotForHour(9))
        assertEquals(1, MaiaSchedule.stateSlotForHour(10))
        assertEquals(12, MaiaSchedule.stateSlotForHour(21))
    }
}
