package research.llmtiming.android

import android.view.accessibility.AccessibilityEvent

/**
 * Classify a text-field accessibility event from integer counts only.
 *
 * Never reads getText()/getBeforeText(), never inspects key codes.
 * Key filtering stays off so other keys are not delivered to this process.
 *
 * A backspace/delete on a software keyboard typically arrives as
 * TYPE_VIEW_TEXT_CHANGED with removedCount > 0 and addedCount == 0.
 * Paste is a recent copy proxy or a multi-character insert that did not
 * come from the IME package. Clip text is never read.
 * Other insertions stay typing timestamps.
 */
object TypingSignals {
    const val PASTE_WINDOW_MS = 20_000L

    fun recordedEventType(
        eventType: Int,
        removedCount: Int,
        addedCount: Int,
        clipboardChangedRecently: Boolean = false,
        fromKeyboard: Boolean = false
    ): String {
        return when {
            isDeletion(eventType, removedCount, addedCount) -> EventRecord.TEXT_DELETE
            isPaste(
                eventType,
                addedCount,
                clipboardChangedRecently,
                removedCount,
                fromKeyboard
            ) -> EventRecord.CLIPBOARD_PASTE
            else -> EventRecord.TEXT_CHANGE
        }
    }

    fun isDeletion(eventType: Int, removedCount: Int, addedCount: Int): Boolean {
        return eventType == AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED &&
            removedCount > 0 &&
            addedCount == 0
    }

    fun isPaste(
        eventType: Int,
        addedCount: Int,
        clipboardChangedRecently: Boolean,
        removedCount: Int = 0,
        fromKeyboard: Boolean = false
    ): Boolean {
        if (eventType != AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED || addedCount <= 0) return false
        if (clipboardChangedRecently) return true
        if (fromKeyboard) return false
        if (addedCount >= 2 && removedCount == 0) return true
        return addedCount >= 8 && addedCount > removedCount
    }

    fun clipboardChangedRecently(now: Long, lastClipboardChangeAt: Long): Boolean {
        if (lastClipboardChangeAt <= 0L) return false
        val dt = now - lastClipboardChangeAt
        return dt in 0 until PASTE_WINDOW_MS
    }
}
