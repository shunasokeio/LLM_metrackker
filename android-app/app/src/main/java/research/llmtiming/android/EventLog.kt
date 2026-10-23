package research.llmtiming.android

/**
 * Presentation helpers for the five stored timing fields. No content fields.
 */
object EventLog {
    data class TimingEvent(
        val timestamp: Long,
        val eventType: String,
        val participantId: String,
        val platform: String,
        val appPackage: String,
        val uploaded: Boolean = false
    )

    data class Counts(
        val sessionStart: Int,
        val sessionEnd: Int,
        val textChange: Int,
        val textDelete: Int = 0,
        val clipboardCopy: Int = 0,
        val clipboardPaste: Int = 0,
        val tap: Int = 0,
        val scroll: Int = 0
    ) {
        val total: Int
            get() = sessionStart + sessionEnd + textChange + textDelete +
                clipboardCopy + clipboardPaste + tap + scroll
    }

    data class SessionBlock(
        val appPackage: String,
        val startMs: Long?,
        val endMs: Long?,
        val events: List<TimingEvent>
    ) {
        val typingCount: Int get() = events.count { it.eventType == EventRecord.TEXT_CHANGE }
        val deleteCount: Int get() = events.count { it.eventType == EventRecord.TEXT_DELETE }
        val durationMs: Long?
            get() {
                val start = startMs ?: return null
                val end = endMs ?: return null
                return end - start
            }
    }

    fun toStoredJson(event: TimingEvent): String {
        return buildString {
            append("{\n")
            append("  \"timestamp\": ").append(event.timestamp).append(",\n")
            append("  \"event_type\": \"").append(escape(event.eventType)).append("\",\n")
            append("  \"participant_id\": \"").append(escape(event.participantId)).append("\",\n")
            append("  \"platform\": \"").append(escape(event.platform)).append("\",\n")
            append("  \"app_package\": \"").append(escape(event.appPackage)).append("\"\n")
            append("}")
        }
    }

    fun counts(events: List<TimingEvent>): Counts {
        var start = 0
        var end = 0
        var typing = 0
        var deletes = 0
        var copies = 0
        var pastes = 0
        var taps = 0
        var scrolls = 0
        for (event in events) {
            when (event.eventType) {
                EventRecord.SESSION_START -> start += 1
                EventRecord.SESSION_END -> end += 1
                EventRecord.TEXT_CHANGE -> typing += 1
                EventRecord.TEXT_DELETE -> deletes += 1
                EventRecord.CLIPBOARD_COPY -> copies += 1
                EventRecord.CLIPBOARD_PASTE -> pastes += 1
                EventRecord.TAP -> taps += 1
                EventRecord.SCROLL -> scrolls += 1
            }
        }
        return Counts(start, end, typing, deletes, copies, pastes, taps, scrolls)
    }

    fun sessionsNewestFirst(events: List<TimingEvent>): List<SessionBlock> {
        val chronological = events.sortedWith(compareBy({ it.timestamp }, { it.eventType }))
        val blocks = mutableListOf<SessionBlock>()
        var open: MutableList<TimingEvent>? = null
        var openPkg: String? = null
        var startMs: Long? = null

        fun flush(endMs: Long?) {
            val current = open ?: return
            blocks.add(
                SessionBlock(
                    appPackage = openPkg ?: current.first().appPackage,
                    startMs = startMs,
                    endMs = endMs,
                    events = current.toList()
                )
            )
            open = null
            openPkg = null
            startMs = null
        }

        for (event in chronological) {
            when (event.eventType) {
                EventRecord.SESSION_START -> {
                    if (open != null) flush(event.timestamp)
                    open = mutableListOf(event)
                    openPkg = event.appPackage
                    startMs = event.timestamp
                }
                EventRecord.SESSION_END -> {
                    if (open == null) {
                        open = mutableListOf()
                        openPkg = event.appPackage
                    }
                    open!!.add(event)
                    flush(event.timestamp)
                }
                else -> {
                    if (open == null) {
                        open = mutableListOf()
                        openPkg = event.appPackage
                        startMs = event.timestamp
                    }
                    open!!.add(event)
                }
            }
        }
        if (open != null) flush(null)
        return blocks.asReversed()
    }

    fun meanBurstLength(timestamps: List<Long>, gapMs: Long = 2_000L): Double? {
        val sorted = timestamps.sorted()
        if (sorted.isEmpty()) return null
        val lengths = mutableListOf(1)
        for (i in 1 until sorted.size) {
            if (sorted[i] - sorted[i - 1] < gapMs) {
                lengths[lengths.lastIndex] = lengths.last() + 1
            } else {
                lengths += 1
            }
        }
        return lengths.sum().toDouble() / lengths.size
    }

    fun formatDuration(durationMs: Long): String {
        val totalSec = (durationMs / 1000).coerceAtLeast(0)
        val min = totalSec / 60
        val sec = totalSec % 60
        return if (min > 0) "${min}m ${sec}s" else "${sec}s"
    }

    private fun escape(value: String): String =
        value.replace("\\", "\\\\").replace("\"", "\\\"")
}
