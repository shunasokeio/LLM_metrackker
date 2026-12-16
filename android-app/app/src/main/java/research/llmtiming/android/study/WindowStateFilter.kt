package research.llmtiming.android.study

import android.view.accessibility.AccessibilityWindowInfo

/**
 * Drop WINDOW_STATE_CHANGED events we can prove are not the foreground app.
 *
 * If the window list is empty, the event has no id, or the window is not in
 * the list yet, keep the event — those cases are the actual app open, and
 * requiring isActive dropped every launch.
 */
object WindowStateFilter {
    data class Snapshot(
        val id: Int,
        val type: Int,
        val isActive: Boolean,
        val layer: Int = 0
    )

    fun shouldRecord(eventWindowId: Int, windows: List<Snapshot>): Boolean {
        if (windows.isEmpty() || eventWindowId < 0) return true
        val snapshot = windows.firstOrNull { it.id == eventWindowId } ?: return true
        if (isNoiseType(snapshot.type)) return false
        if (snapshot.type != AccessibilityWindowInfo.TYPE_APPLICATION) return false
        if (snapshot.isActive) return true
        val topApp = windows
            .filter { it.type == AccessibilityWindowInfo.TYPE_APPLICATION }
            .maxByOrNull { it.layer }
        return topApp == null || snapshot.id == topApp.id
    }

    /**
     * Id of the active application window, or null. A change in this id
     * without a WINDOW_STATE_CHANGED event is how a quick switch (swipe
     * along the bottom bar) shows up.
     */
    fun activeApplicationId(windows: List<Snapshot>): Int? =
        windows.firstOrNull { it.isActive && it.type == AccessibilityWindowInfo.TYPE_APPLICATION }?.id

    private fun isNoiseType(type: Int): Boolean =
        type == AccessibilityWindowInfo.TYPE_INPUT_METHOD ||
            type == AccessibilityWindowInfo.TYPE_SYSTEM ||
            type == AccessibilityWindowInfo.TYPE_ACCESSIBILITY_OVERLAY ||
            type == AccessibilityWindowInfo.TYPE_SPLIT_SCREEN_DIVIDER ||
            type == AccessibilityWindowInfo.TYPE_MAGNIFICATION_OVERLAY
}
