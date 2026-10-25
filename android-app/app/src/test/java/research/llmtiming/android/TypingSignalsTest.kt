package research.llmtiming.android

import android.view.accessibility.AccessibilityEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TypingSignalsTest {
    @Test
    fun backspaceIsADeleteWithoutReadingTextOrKeys() {
        assertTrue(
            TypingSignals.isDeletion(
                AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED,
                removedCount = 1,
                addedCount = 0
            )
        )
        assertEquals(
            EventRecord.TEXT_DELETE,
            TypingSignals.recordedEventType(
                AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED,
                removedCount = 3,
                addedCount = 0
            )
        )
    }

    @Test
    fun insertionsStayTypingTimestamps() {
        assertFalse(
            TypingSignals.isDeletion(
                AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED,
                removedCount = 0,
                addedCount = 1
            )
        )
        assertEquals(
            EventRecord.TEXT_CHANGE,
            TypingSignals.recordedEventType(
                AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED,
                removedCount = 0,
                addedCount = 1
            )
        )
    }

    @Test
    fun replacementsAndAutocorrectAreNotDeletes() {
        assertEquals(
            EventRecord.TEXT_CHANGE,
            TypingSignals.recordedEventType(
                AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED,
                removedCount = 4,
                addedCount = 5
            )
        )
    }

    @Test
    fun selectionChangesAreNotDeletes() {
        assertEquals(
            EventRecord.TEXT_CHANGE,
            TypingSignals.recordedEventType(
                AccessibilityEvent.TYPE_VIEW_TEXT_SELECTION_CHANGED,
                removedCount = 1,
                addedCount = 0
            )
        )
    }

    @Test
    fun pasteDoesNotNeedClipText() {
        assertEquals(
            EventRecord.CLIPBOARD_PASTE,
            TypingSignals.recordedEventType(
                AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED,
                removedCount = 0,
                addedCount = 8,
                clipboardChangedRecently = true
            )
        )
        assertEquals(
            EventRecord.CLIPBOARD_PASTE,
            TypingSignals.recordedEventType(
                AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED,
                removedCount = 0,
                addedCount = 4,
                clipboardChangedRecently = false
            )
        )
        assertEquals(
            EventRecord.TEXT_CHANGE,
            TypingSignals.recordedEventType(
                AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED,
                removedCount = 0,
                addedCount = 1,
                clipboardChangedRecently = false
            )
        )
        assertEquals(
            EventRecord.TEXT_CHANGE,
            TypingSignals.recordedEventType(
                AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED,
                removedCount = 0,
                addedCount = 4,
                clipboardChangedRecently = false,
                fromKeyboard = true
            )
        )
        assertTrue(TypingSignals.clipboardChangedRecently(20_000L, 1L))
        assertFalse(TypingSignals.clipboardChangedRecently(25_000L, 1L))
    }

    @Test
    fun backspaceWinsOverPaste() {
        assertEquals(
            EventRecord.TEXT_DELETE,
            TypingSignals.recordedEventType(
                AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED,
                removedCount = 1,
                addedCount = 0,
                clipboardChangedRecently = true
            )
        )
    }
}
