package research.llmtiming.android.study

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExtensiveUseTest {
    private val min = 60_000L

    @Test
    fun requestedLlmAndSocialAppsQualify() {
        val requested = listOf(
            "com.openai.chatgpt", "com.anthropic.claude", "com.google.android.apps.bard",
            "com.instagram.android", "com.twitter.android", "jp.naver.line.android",
            "com.facebook.katana", "com.facebook.orca", "com.zhiliaoapp.musically",
            "com.snapchat.android", "com.whatsapp", "com.Slack"
        )
        for (pkg in requested) assertTrue(pkg, ExtensiveUse.qualifies(pkg))
        assertTrue(ExtensiveUse.qualifies("com.tencent.mm"))
        assertTrue(ExtensiveUse.qualifies("com.microsoft.copilot"))
    }

    @Test
    fun otherAppsHomeAndNothingDoNotQualify() {
        assertFalse(ExtensiveUse.qualifies("com.android.chrome"))
        assertFalse(ExtensiveUse.qualifies("com.google.android.youtube"))
        assertFalse(ExtensiveUse.qualifies("com.miui.home"))
        assertFalse(ExtensiveUse.qualifies(null))
        assertFalse(ExtensiveUse.qualifies(""))
    }

    @Test
    fun fiveMinutesOfContinuousUseIsDue() {
        assertEquals(5 * min, MaiaSchedule.EXTENSIVE_USE_MS)
        val start = 1_000_000L
        assertFalse(ExtensiveUse.isDue(start + 5 * min - 1, start))
        assertTrue(ExtensiveUse.isDue(start + 5 * min, start))
        assertFalse(ExtensiveUse.isDue(start + 60 * min, runStartedAt = 0L))
        assertNull(ExtensiveUse.nextCheckAt(0L, true, 0L))
    }

    @Test
    fun noWaitAfterEarlierPromptsButOncePerHour() {
        val run = 10_000_000L
        // Due at 5 minutes, even right after a regular prompt.
        assertEquals(run + 5 * min, ExtensiveUse.nextCheckAt(run, hourAvailable = true, nextHourStart = 0L))
        // This hour already had its extensive-use prompt: wait for the next hour.
        val nextHour = run + 45 * min
        assertEquals(nextHour, ExtensiveUse.nextCheckAt(run, hourAvailable = false, nextHourStart = nextHour))
        // A run that began just before the hour still needs its full 5 minutes.
        val lateRun = nextHour - 2 * min
        assertEquals(lateRun + 5 * min, ExtensiveUse.nextCheckAt(lateRun, false, nextHour))
    }
}
