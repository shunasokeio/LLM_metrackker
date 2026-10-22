package research.llmtiming.android.study

import org.junit.Assert.assertEquals
import org.junit.Test

class HeartbeatMathTest {
    @Test
    fun simulatedBeatsAndErrorMatchSchandryFormula() {
        assertEquals(24L, HeartbeatMath.simulatedBeats(20_000L, 72))
        assertEquals(0.0, HeartbeatMath.interoceptiveError(24, 24), 0.0)
        assertEquals(2.0 / 24.0, HeartbeatMath.interoceptiveError(24, 22), 1e-9)
    }
}
