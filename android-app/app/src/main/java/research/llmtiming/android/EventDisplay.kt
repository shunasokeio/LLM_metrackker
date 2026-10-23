package research.llmtiming.android

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Human-readable labels for stored timing rows. Must never mention or accept
 * typed content — the log has no text field.
 */
object EventDisplay {
    fun eventTitle(eventType: String): String = when (eventType) {
        EventRecord.SESSION_START -> "Opened the app"
        EventRecord.SESSION_END -> "Left the app"
        EventRecord.TEXT_CHANGE -> "Typing timestamp"
        EventRecord.TEXT_DELETE -> "Delete / backspace"
        EventRecord.CLIPBOARD_COPY -> "Copy"
        EventRecord.CLIPBOARD_PASTE -> "Paste"
        EventRecord.TAP -> "Tap"
        EventRecord.SCROLL -> "Scroll"
        else -> eventType
    }

    fun eventDetail(eventType: String): String = when (eventType) {
        EventRecord.SESSION_START -> "Session start — ChatGPT, Claude, or Gemini came to the foreground"
        EventRecord.SESSION_END -> "Session end — that app went to the background or logging paused"
        EventRecord.TEXT_CHANGE -> "A text field changed. Only the time is kept, never the characters."
        EventRecord.TEXT_DELETE -> "Text was removed with nothing inserted (backspace/delete). No key identity or characters are stored."
        EventRecord.CLIPBOARD_COPY -> "Clipboard changed while this app was in front. The copied text is not stored."
        EventRecord.CLIPBOARD_PASTE -> "Text was inserted shortly after a clipboard change. The pasted text is not stored."
        EventRecord.TAP -> "A tap or long-press. Coordinates and the control label are not stored."
        EventRecord.SCROLL -> "A scroll. Distance and page content are not stored."
        else -> "Timing event"
    }

    fun formatTime(timestamp: Long): String =
        SimpleDateFormat("MMM d, HH:mm:ss", Locale.US).format(Date(timestamp))

    fun formatTimeShort(timestamp: Long): String =
        SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(timestamp))

    fun uploadLabel(uploaded: Boolean): String = if (uploaded) "Uploaded" else "Queued"

    fun accentColor(eventType: String): Int = when (eventType) {
        EventRecord.SESSION_START -> R.color.ok
        EventRecord.SESSION_END -> R.color.type_end
        EventRecord.TEXT_CHANGE -> R.color.primary
        EventRecord.TEXT_DELETE -> R.color.type_delete
        EventRecord.CLIPBOARD_COPY, EventRecord.CLIPBOARD_PASTE -> R.color.warning
        EventRecord.TAP, EventRecord.SCROLL -> R.color.muted
        else -> R.color.muted
    }
}
