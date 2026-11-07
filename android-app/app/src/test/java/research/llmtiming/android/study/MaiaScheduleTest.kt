package research.llmtiming.android.study

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.concurrent.TimeUnit
import kotlin.random.Random

class MaiaScheduleTest {
    @Test
    fun threeTimesSitInWindowsWithThreeHourGaps() {
        val midnight = Calendar.getInstance().apply {
            set(2026, Calendar.OCTOBER, 27, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        repeat(40) { seed ->
            val times = MaiaSchedule.pickTimes(midnight, Random(seed.toLong()))
            assertEquals(3, times.size)
            for (i in times.indices) {
                val hour = ((times[i] - midnight) / TimeUnit.HOURS.toMillis(1)).toInt()
                assertTrue("seed $seed slot $i hour $hour", hour in MaiaSchedule.WINDOW_HOURS[i])
            }
            assertTrue(times[1] - times[0] >= MaiaSchedule.MIN_GAP_MS)
            assertTrue(times[2] - times[1] >= MaiaSchedule.MIN_GAP_MS)
        }
    }

    @Test
    fun firstSlotIsFullForm() {
        assertTrue(MaiaSchedule.isFullForm(0))
        assertTrue(!MaiaSchedule.isFullForm(1))
        assertTrue(!MaiaSchedule.isFullForm(2))
    }
}
