package research.llmtiming.android

/**
 * Plain taps on areas that are not buttons.
 *
 * A 1×1 accessibility overlay watches for touches outside itself. Android
 * reports only that a finger went down, with coordinates zeroed for other
 * apps' windows, and the service never reads them anyway. After SETTLE_MS the
 * touch counts as a plain tap only if nothing else explains it: a click
 * (already recorded as a tap or long press), a scroll, typing, or a window
 * change (app switch, home, recents).
 */
object ScreenTouch {
    const val SETTLE_MS = 500L
    const val LEAD_MS = 50L

    fun isPlainTap(touchAt: Long, vararg otherEventsAt: Long): Boolean {
        if (touchAt <= 0L) return false
        return otherEventsAt.none { it > 0L && it >= touchAt - LEAD_MS }
    }
}
