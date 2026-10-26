package research.llmtiming.android.study

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import research.llmtiming.android.Allowlist

class AppOpenTrackerTest {
    @Test
    fun extraActivitiesInTheSameAppAreOneOpen() {
        val tracker = AppOpenTracker()
        assertEquals(AppOpenTracker.Opened(Allowlist.CHATGPT, 1_000), tracker.onResumed(Allowlist.CHATGPT, 1_000))
        assertNull(tracker.onResumed(Allowlist.CHATGPT, 1_400))
    }

    @Test
    fun switchingAppsIsOneOpenPerPackage() {
        val tracker = AppOpenTracker()
        tracker.onResumed("com.android.chrome", 1_000)
        assertEquals(
            AppOpenTracker.Opened(Allowlist.CHATGPT, 2_000),
            tracker.onResumed(Allowlist.CHATGPT, 2_000)
        )
        assertNull(tracker.onResumed(Allowlist.CHATGPT, 2_100))
        assertEquals(Allowlist.CHATGPT, tracker.openPkg)
    }

    @Test
    fun reopenAfterHomeIsANewOpen() {
        val tracker = AppOpenTracker()
        tracker.onResumed(Allowlist.CHATGPT, 1_000)
        tracker.onHome()
        assertNull(tracker.openPkg)
        assertEquals(
            AppOpenTracker.Opened(Allowlist.CHATGPT, 2_000),
            tracker.onResumed(Allowlist.CHATGPT, 2_000)
        )
    }
}
