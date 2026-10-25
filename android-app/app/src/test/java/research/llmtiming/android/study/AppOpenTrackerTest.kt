package research.llmtiming.android.study

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import research.llmtiming.android.Allowlist

class AppOpenTrackerTest {
    @Test
    fun extraActivitiesInTheSameAppAreOneOpen() {
        val tracker = AppOpenTracker()
        val first = tracker.onResumed(Allowlist.CHATGPT, 1_000)
        val second = tracker.onResumed(Allowlist.CHATGPT, 1_400)
        assertEquals(listOf(AppOpenTracker.Change.Opened(Allowlist.CHATGPT, 1_000)), first)
        assertEquals(emptyList<AppOpenTracker.Change>(), second)
        assertEquals(Allowlist.CHATGPT, tracker.openPkg)
    }

    @Test
    fun switchingAppsClosesThePreviousOpen() {
        val tracker = AppOpenTracker()
        tracker.onResumed(Allowlist.CHATGPT, 1_000)
        val changes = tracker.onResumed("com.android.chrome", 5_000)
        assertEquals(
            listOf(
                AppOpenTracker.Change.Closed(Allowlist.CHATGPT, 5_000),
                AppOpenTracker.Change.Opened("com.android.chrome", 5_000)
            ),
            changes
        )
    }

    @Test
    fun homeClosesWithoutOpening() {
        val tracker = AppOpenTracker()
        tracker.onResumed("com.android.chrome", 1_000)
        val changes = tracker.onLeft(4_000)
        assertEquals(listOf(AppOpenTracker.Change.Closed("com.android.chrome", 4_000)), changes)
        assertNull(tracker.openPkg)
    }
}