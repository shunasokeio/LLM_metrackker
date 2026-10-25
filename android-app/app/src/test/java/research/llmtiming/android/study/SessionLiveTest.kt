package research.llmtiming.android.study

import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class SessionLiveTest {
    @Before
    fun reset() {
        SessionLive.reset()
    }

    @Test
    fun sameAppDoesNotCountTwiceWhileOpen() {
        SessionLive.startLlm("com.openai.chatgpt", 1_000)
        SessionLive.startLlm("com.openai.chatgpt", 1_100)
        assertEquals(1, SessionLive.llmSessionCount(0, 2_000))
    }

    @Test
    fun closedSessionStopsGrowing() {
        SessionLive.startLlm("com.openai.chatgpt", 1_000)
        SessionLive.endLlm(4_000)
        assertEquals(3_000L, SessionLive.llmDurationMs(0, 4_000))
        assertEquals(3_000L, SessionLive.llmDurationMs(0, 20_000))
        assertEquals(1, SessionLive.llmSessionCount(0, 20_000))
    }
}
