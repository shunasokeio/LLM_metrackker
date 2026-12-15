package research.llmtiming.android

import android.content.Context
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Human-readable labels for stored timing rows. Must never mention or accept
 * typed content — the log has no text field.
 */
object EventDisplay {
    fun eventTitle(context: Context, eventType: String): String {
        val title = eventTitleResource(eventType) ?: return eventType
        return context.getString(title)
    }

    fun eventTitleResource(eventType: String): Int? = when (eventType) {
            EventRecord.SESSION_START -> R.string.event_title_start
            EventRecord.SESSION_END -> R.string.event_title_end
            EventRecord.TEXT_CHANGE -> R.string.event_title_text
            EventRecord.TEXT_DELETE -> R.string.event_title_delete
            EventRecord.CLIPBOARD_COPY -> R.string.event_title_copy
            EventRecord.CLIPBOARD_PASTE -> R.string.event_title_paste
            EventRecord.TAP -> R.string.event_title_tap
            EventRecord.LONG_PRESS -> R.string.event_title_long_press
            EventRecord.SCROLL -> R.string.event_title_scroll
            else -> null
    }

    fun eventDetail(context: Context, eventType: String): String = context.getString(eventDetailResource(eventType))

    fun eventDetailResource(eventType: String): Int = when (eventType) {
        EventRecord.SESSION_START -> R.string.event_detail_start
        EventRecord.SESSION_END -> R.string.event_detail_end
        EventRecord.TEXT_CHANGE -> R.string.event_detail_text
        EventRecord.TEXT_DELETE -> R.string.event_detail_delete
        EventRecord.CLIPBOARD_COPY -> R.string.event_detail_copy
        EventRecord.CLIPBOARD_PASTE -> R.string.event_detail_paste
        EventRecord.TAP -> R.string.event_detail_tap
        EventRecord.LONG_PRESS -> R.string.event_detail_long_press
        EventRecord.SCROLL -> R.string.event_detail_scroll
        else -> R.string.event_detail_other
    }

    fun formatTime(timestamp: Long): String =
        SimpleDateFormat("MMM d, HH:mm:ss", Locale.getDefault()).format(Date(timestamp))

    fun formatTimeShort(timestamp: Long): String =
        SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(timestamp))

    fun uploadLabel(context: Context, uploaded: Boolean): String =
        context.getString(if (uploaded) R.string.event_uploaded else R.string.event_queued)

    fun accentColor(eventType: String): Int = when (eventType) {
        EventRecord.SESSION_START -> R.color.ok
        EventRecord.SESSION_END -> R.color.type_end
        EventRecord.TEXT_CHANGE -> R.color.primary
        EventRecord.TEXT_DELETE -> R.color.type_delete
        EventRecord.CLIPBOARD_COPY, EventRecord.CLIPBOARD_PASTE -> R.color.warning
        EventRecord.TAP, EventRecord.LONG_PRESS, EventRecord.SCROLL -> R.color.muted
        else -> R.color.muted
    }
}
