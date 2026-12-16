package research.llmtiming.android

import android.view.accessibility.AccessibilityEvent
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CopySignalsTest {
    @Test
    fun clipboardOverlayClassIsCopyUi() {
        assertTrue(
            CopySignals.isClipboardUi(
                "com.android.systemui",
                "com.android.systemui.clipboardoverlay.ClipboardOverlayView"
            )
        )
        assertTrue(CopySignals.isClipboardUi("com.samsung.android.app.clipboardedge", ""))
        assertFalse(CopySignals.isClipboardUi("com.android.systemui", "android.widget.FrameLayout"))
        assertFalse(CopySignals.isClipboardUi("com.android.chrome", "android.widget.EditText"))
    }

    @Test
    fun copyAndPasteActionsDoNotNeedViewText() {
        assertTrue(CopySignals.isCopyAction(CopySignals.ACTION_COPY))
        assertTrue(CopySignals.isPasteAction(CopySignals.ACTION_PASTE))
        assertFalse(CopySignals.isCopyAction(0))
        assertFalse(CopySignals.isPasteAction(CopySignals.ACTION_COPY))
    }

    @Test
    fun selectThenSystemUiIsCopyWithoutReadingText() {
        assertTrue(CopySignals.isCopyGesture(AccessibilityEvent.TYPE_VIEW_LONG_CLICKED))
        assertTrue(
            CopySignals.isCopyFollowUp(
                "com.android.systemui",
                "android.widget.Toast",
                AccessibilityEvent.TYPE_NOTIFICATION_STATE_CHANGED,
                gestureRecently = true
            )
        )
        assertFalse(
            CopySignals.isCopyFollowUp(
                "com.android.systemui",
                "android.widget.FrameLayout",
                AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED,
                gestureRecently = true
            )
        )
        assertTrue(
            CopySignals.isCopyFollowUp(
                "com.android.chrome",
                "com.android.internal.widget.floatingtoolbar.FloatingToolbarPopup",
                AccessibilityEvent.TYPE_VIEW_CLICKED,
                gestureRecently = true
            )
        )
    }

    @Test
    fun newNotificationAfterSelectionIsNotACopy() {
        assertFalse(
            CopySignals.isCopyFollowUp(
                "com.android.systemui",
                "android.app.Notification",
                AccessibilityEvent.TYPE_NOTIFICATION_STATE_CHANGED,
                gestureRecently = true
            )
        )
    }

    @Test
    fun copiedAnnouncementAfterCopyIconTapIsACopy() {
        // Tap on a reply's copy icon, then Android 13+ announces the copy.
        val tapAt = 1_000L
        val gesture = CopySignals.armed(tapAt + 600L, lastGestureAt = 0L, lastClickAt = tapAt)
        assertTrue(gesture)
        assertTrue(
            CopySignals.isCopyFollowUp(
                "com.android.systemui",
                "android.widget.FrameLayout",
                AccessibilityEvent.TYPE_ANNOUNCEMENT,
                gesture
            )
        )
        assertFalse(
            CopySignals.isCopyFollowUp(
                "com.android.systemui",
                "android.widget.FrameLayout",
                AccessibilityEvent.TYPE_ANNOUNCEMENT,
                gestureRecently = false
            )
        )
    }

    @Test
    fun aTapLongAgoDoesNotArmCopy() {
        assertFalse(CopySignals.armed(5_000L, lastGestureAt = 0L, lastClickAt = 1_000L))
        assertTrue(CopySignals.armed(4_000L, lastGestureAt = 1_000L, lastClickAt = 0L))
    }
}
