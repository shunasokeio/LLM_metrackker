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
}
