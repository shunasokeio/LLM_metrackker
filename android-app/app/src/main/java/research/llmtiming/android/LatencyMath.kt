package research.llmtiming.android

/**
 * User-response latency proxy for LLM sessions.
 *
 * After a typing burst, a tap (likely send) and/or scrolls (likely reading
 * a reply) mark a wait. Latency is next typing minus last scroll after that
 * tap, or minus the tap if there was no scroll. Gaps with no tap or scroll
 * are composing pauses, not reply waits.
 *
 * Not model API latency. Never uses message text.
 */
object LatencyMath {
    const val BURST_GAP_MS = 2_000L

    data class Sample(
        val waitMs: Long,
        val via: String
    )

    fun samples(events: List<EventLog.TimingEvent>): List<Sample> {
        val chronological = events.sortedWith(compareBy({ it.timestamp }, { it.eventType }))
        val out = mutableListOf<Sample>()
        var burstEnd: Long? = null
        val taps = mutableListOf<Long>()
        val scrolls = mutableListOf<Long>()

        fun isBurstEvent(type: String): Boolean =
            type == EventRecord.TEXT_CHANGE || type == EventRecord.CLIPBOARD_PASTE

        fun resetBurst() {
            burstEnd = null
            taps.clear()
            scrolls.clear()
        }

        fun closeIfNextTyping(nextTypingAt: Long) {
            val end = burstEnd ?: return
            val tap = taps.lastOrNull { it > end && it < nextTypingAt }
            val scroll = scrolls.lastOrNull { it > (tap ?: end) && it < nextTypingAt }
            val wait = when {
                scroll != null -> Sample(nextTypingAt - scroll, "scroll")
                tap != null -> Sample(nextTypingAt - tap, "tap")
                else -> null
            }
            if (wait != null && wait.waitMs > 0) out.add(wait)
        }

        for (event in chronological) {
            when {
                event.eventType == EventRecord.SESSION_START ||
                    event.eventType == EventRecord.SESSION_END -> resetBurst()
                isBurstEvent(event.eventType) -> {
                    val t = event.timestamp
                    val end = burstEnd
                    if (end != null && t - end >= BURST_GAP_MS) {
                        closeIfNextTyping(t)
                        taps.clear()
                        scrolls.clear()
                    }
                    burstEnd = t
                }
                event.eventType == EventRecord.TAP -> if (burstEnd != null) taps.add(event.timestamp)
                event.eventType == EventRecord.SCROLL -> if (burstEnd != null) scrolls.add(event.timestamp)
            }
        }
        return out
    }

    fun medianMs(values: List<Sample>): Long? {
        if (values.isEmpty()) return null
        val sorted = values.map { it.waitMs }.sorted()
        return sorted[sorted.size / 2]
    }
}
