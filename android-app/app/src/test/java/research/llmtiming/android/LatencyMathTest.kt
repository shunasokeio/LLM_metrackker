package research.llmtiming.android

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LatencyMathTest {
    @Test
    fun replyWaitUsesLastScrollAfterSendTap() {
        val samples = LatencyMath.samples(
            listOf(
                ev(0, EventRecord.SESSION_START),
                ev(100, EventRecord.TEXT_CHANGE),
                ev(200, EventRecord.TEXT_CHANGE),
                ev(800, EventRecord.TAP),
                ev(1_200, EventRecord.SCROLL),
                ev(1_500, EventRecord.SCROLL),
                ev(4_000, EventRecord.TEXT_CHANGE),
                ev(5_000, EventRecord.SESSION_END)
            )
        )
        assertEquals(1, samples.size)
        assertEquals(2_500L, samples[0].waitMs)
        assertEquals("scroll", samples[0].via)
    }

    @Test
    fun replyWaitFallsBackToTapWhenThereIsNoScroll() {
        val samples = LatencyMath.samples(
            listOf(
                ev(0, EventRecord.SESSION_START),
                ev(100, EventRecord.TEXT_CHANGE),
                ev(400, EventRecord.TAP),
                ev(3_000, EventRecord.TEXT_CHANGE),
                ev(4_000, EventRecord.SESSION_END)
            )
        )
        assertEquals(1, samples.size)
        assertEquals(2_600L, samples[0].waitMs)
        assertEquals("tap", samples[0].via)
    }

    @Test
    fun composingPauseWithoutTapOrScrollIsNotLatency() {
        val samples = LatencyMath.samples(
            listOf(
                ev(0, EventRecord.SESSION_START),
                ev(100, EventRecord.TEXT_CHANGE),
                ev(5_000, EventRecord.TEXT_CHANGE),
                ev(6_000, EventRecord.SESSION_END)
            )
        )
        assertTrue(samples.isEmpty())
    }

    private fun ev(timestamp: Long, type: String) = EventLog.TimingEvent(
        timestamp = timestamp,
        eventType = type,
        participantId = "P",
        platform = "android",
        appPackage = Allowlist.CHATGPT
    )
}
