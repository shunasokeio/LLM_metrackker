package research.llmtiming.android

import android.view.accessibility.AccessibilityEvent

/**
 * Copy/paste proxies that never read clipboard text or view text.
 *
 * Android 12+ does not deliver ClipboardManager callbacks to a background
 * service. Copy is inferred from a select/long-press plus the system copy UI,
 * or recorded just before a detected paste.
 */
object CopySignals {
    const val ACTION_COPY = 16384
    const val ACTION_PASTE = 32768
    const val GESTURE_WINDOW_MS = 4_000L

    fun isClipboardUi(pkg: String, className: String): Boolean {
        val p = pkg.lowercase()
        val c = className.lowercase()
        return p.contains("clipboard") || c.contains("clipboard")
    }

    fun isCopyAction(action: Int): Boolean = action and ACTION_COPY != 0

    fun isPasteAction(action: Int): Boolean = action and ACTION_PASTE != 0

    fun isCopyGesture(eventType: Int): Boolean =
        eventType == AccessibilityEvent.TYPE_VIEW_LONG_CLICKED ||
            eventType == AccessibilityEvent.TYPE_VIEW_TEXT_SELECTION_CHANGED

    fun isCopyControl(className: String, pkg: String = ""): Boolean {
        val c = className.lowercase()
        if (c.contains("floatingtoolbar") ||
            c.contains("actionmode") ||
            c.contains("actionmenu") ||
            c.contains("popupmenu") ||
            c.contains("iconmenuitem")
        ) {
            return true
        }
        val p = pkg.lowercase()
        return p.contains("systemui") && (c.contains("button") || c.contains("imageview"))
    }

    fun isCopyFollowUp(
        pkg: String,
        className: String,
        eventType: Int,
        gestureRecently: Boolean
    ): Boolean {
        if (isClipboardUi(pkg, className)) return true
        if (!gestureRecently) return false
        if (eventType == AccessibilityEvent.TYPE_NOTIFICATION_STATE_CHANGED) return true
        return eventType == AccessibilityEvent.TYPE_VIEW_CLICKED && isCopyControl(className, pkg)
    }

    fun gestureRecently(now: Long, lastGestureAt: Long): Boolean {
        if (lastGestureAt <= 0L) return false
        val dt = now - lastGestureAt
        return dt in 0 until GESTURE_WINDOW_MS
    }
}
