package research.llmtiming.android.study

import android.view.accessibility.AccessibilityWindowInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WindowStateFilterTest {
    private val app = AccessibilityWindowInfo.TYPE_APPLICATION
    private val ime = AccessibilityWindowInfo.TYPE_INPUT_METHOD
    private val system = AccessibilityWindowInfo.TYPE_SYSTEM

    @Test
    fun keepsWhenWindowListIsUnknown() {
        assertTrue(WindowStateFilter.shouldRecord(1, emptyList()))
        assertTrue(
            WindowStateFilter.shouldRecord(
                -1,
                listOf(WindowStateFilter.Snapshot(id = 2, type = app, isActive = true, layer = 1))
            )
        )
        assertTrue(
            WindowStateFilter.shouldRecord(
                9,
                listOf(WindowStateFilter.Snapshot(id = 2, type = app, isActive = true, layer = 1))
            )
        )
    }

    @Test
    fun dropsOutgoingAppBehindTheTopWindow() {
        val windows = listOf(
            WindowStateFilter.Snapshot(id = 2, type = app, isActive = true, layer = 3),
            WindowStateFilter.Snapshot(id = 1, type = app, isActive = false, layer = 1)
        )
        assertTrue(WindowStateFilter.shouldRecord(2, windows))
        assertFalse(WindowStateFilter.shouldRecord(1, windows))
    }

    @Test
    fun dropsImeAndSystemWindows() {
        val windows = listOf(
            WindowStateFilter.Snapshot(id = 2, type = app, isActive = true, layer = 2),
            WindowStateFilter.Snapshot(id = 3, type = ime, isActive = false, layer = 4),
            WindowStateFilter.Snapshot(id = 4, type = system, isActive = true, layer = 5)
        )
        assertFalse(WindowStateFilter.shouldRecord(3, windows))
        assertFalse(WindowStateFilter.shouldRecord(4, windows))
        assertTrue(WindowStateFilter.shouldRecord(2, windows))
    }

    @Test
    fun activeApplicationIdFollowsAQuickSwitch() {
        val before = listOf(
            WindowStateFilter.Snapshot(id = 2, type = app, isActive = true, layer = 2),
            WindowStateFilter.Snapshot(id = 3, type = ime, isActive = false, layer = 4)
        )
        val after = listOf(
            WindowStateFilter.Snapshot(id = 2, type = app, isActive = false, layer = 1),
            WindowStateFilter.Snapshot(id = 7, type = app, isActive = true, layer = 2),
            WindowStateFilter.Snapshot(id = 4, type = system, isActive = false, layer = 5)
        )
        assertEquals(2, WindowStateFilter.activeApplicationId(before))
        assertEquals(7, WindowStateFilter.activeApplicationId(after))
        assertEquals(null, WindowStateFilter.activeApplicationId(emptyList()))
    }
}
