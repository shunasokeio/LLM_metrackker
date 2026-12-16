package research.llmtiming.android

import android.view.accessibility.AccessibilityEvent

/**
 * Copy/paste proxies that never read clipboard text or view text.
 *
 * Android 10+ does not deliver ClipboardManager callbacks to a background
 * service. Copy is inferred from a gesture in a real app followed by a sign
 * of the copy: the system clipboard overlay or its "Copied" announcement
 * (Android 13+), a toast (Android 12 and older), or a tap on the text
 * selection toolbar.
 *
 * Gestures: a long press or text selection (window GESTURE_WINDOW_MS), or a
 * plain tap such as a reply's copy icon in an LLM app (CLICK_WINDOW_MS,
 * shorter because taps are frequent).
 */
object CopySignals {
    const val ACTION_COPY = 16384
    const val ACTION_PASTE = 32768
    const val GESTURE_WINDOW_MS = 4_000L
    const val CLICK_WINDOW_MS = 1_500L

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

    /** Toasts only. A new notification arriving is not a copy. */
    fun isToast(className: String): Boolean = className.contains("toast", ignoreCase = true)

    fun isCopyFollowUp(
        pkg: String,
        className: String,
        eventType: Int,
        gestureRecently: Boolean
    ): Boolean {
        if (isClipboardUi(pkg, className)) return true
        if (!gestureRecently) return false
        return when (eventType) {
            AccessibilityEvent.TYPE_NOTIFICATION_STATE_CHANGED -> isToast(className)
            // Android 13+ system UI announces the copy. Never read its text.
            AccessibilityEvent.TYPE_ANNOUNCEMENT -> true
            AccessibilityEvent.TYPE_VIEW_CLICKED -> isCopyControl(className, pkg)
            else -> false
        }
    }

    fun gestureRecently(now: Long, lastGestureAt: Long, windowMs: Long = GESTURE_WINDOW_MS): Boolean {
        if (lastGestureAt <= 0L) return false
        val dt = now - lastGestureAt
        return dt in 0 until windowMs
    }

    fun armed(now: Long, lastGestureAt: Long, lastClickAt: Long): Boolean =
        gestureRecently(now, lastGestureAt) || gestureRecently(now, lastClickAt, CLICK_WINDOW_MS)
}
