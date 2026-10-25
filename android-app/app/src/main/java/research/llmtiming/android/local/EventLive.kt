package research.llmtiming.android.local

import research.llmtiming.android.EventLog
import research.llmtiming.android.EventRecord

/**
 * Last-30-min LLM events for the hub, filled when Room insert is still in flight.
 */
object EventLive {
    private const val WINDOW_MS = 30L * 60_000L
    private val events = ArrayDeque<EventLog.TimingEvent>()

    fun record(record: EventRecord) {
        synchronized(this) {
            events.addLast(
                EventLog.TimingEvent(
                    timestamp = record.timestamp,
                    eventType = record.eventType,
                    participantId = record.participantId,
                    platform = record.platform,
                    appPackage = record.appPackage,
                    uploaded = false
                )
            )
            pruneLocked(System.currentTimeMillis())
        }
    }

    fun since(since: Long, now: Long = System.currentTimeMillis()): List<EventLog.TimingEvent> {
        synchronized(this) {
            pruneLocked(now)
            return events.filter { it.timestamp >= since }
        }
    }

    fun merge(
        persisted: List<EventLog.TimingEvent>,
        since: Long,
        now: Long = System.currentTimeMillis()
    ): List<EventLog.TimingEvent> {
        val seen = HashSet<String>()
        val out = ArrayList<EventLog.TimingEvent>()
        for (event in persisted + since(since, now)) {
            val key = "${event.timestamp}|${event.eventType}|${event.appPackage}"
            if (seen.add(key)) out.add(event)
        }
        return out
    }

    fun reset() {
        synchronized(this) { events.clear() }
    }

    private fun pruneLocked(now: Long) {
        val cutoff = now - WINDOW_MS
        while (events.isNotEmpty() && events.first().timestamp < cutoff) {
            events.removeFirst()
        }
    }
}
