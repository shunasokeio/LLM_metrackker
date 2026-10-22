package research.llmtiming.android.study

import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class PpgProcessorTest {
    @Test
    fun countsPeaksOnA72BpmSine() {
        val proc = PpgProcessor()
        val bpm = 72.0
        val hz = bpm / 60.0
        var t = 0L
        while (t <= 20_000L) {
            val value = 80.0 + 8.0 * sin(2.0 * PI * hz * (t / 1000.0))
            proc.add(t, value)
            t += 33L
        }
        val peaks = proc.peaksBetween(500, 20_000)
        assertTrue("expected ~24 peaks, got $peaks", peaks in 18..28)
    }
}
