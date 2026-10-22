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
        else -> eventType
    }

    fun eventDetail(eventType: String): String = when (eventType) {
        EventRecord.SESSION_START -> "Session start — ChatGPT, Claude, or Gemini came to the foreground"
        EventRecord.SESSION_END -> "Session end — that app went to the background or logging paused"
        EventRecord.TEXT_CHANGE -> "A text field changed. Only the time is kept, never the characters."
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
        else -> R.color.muted
    }
}
