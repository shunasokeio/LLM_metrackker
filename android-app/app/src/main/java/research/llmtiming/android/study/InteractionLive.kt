package research.llmtiming.android.study

/**
 * In-memory tap/scroll/copy/paste counts for the hub.
 * No coordinates, view ids, or clipboard text.
 */
object InteractionLive {
    const val TAP = "tap"
    const val SCROLL = "scroll"
    const val COPY = "clipboard_copy"
    const val PASTE = "clipboard_paste"

    private const val WINDOW_MS = 30L * 60_000L

    private val times = mutableMapOf<String, ArrayDeque<Long>>()

    fun record(module: String, type: String, at: Long = System.currentTimeMillis()) {
        synchronized(this) {
            times.getOrPut(key(module, type)) { ArrayDeque() }.addLast(at)
            pruneLocked(at)
        }
    }

    fun count(module: String, type: String, since: Long, now: Long = System.currentTimeMillis()): Int {
        synchronized(this) {
            pruneLocked(now)
            return times[key(module, type)]?.count { it >= since } ?: 0
        }
    }

    fun reset() {
        synchronized(this) {
            times.clear()
        }
    }

    private fun key(module: String, type: String): String = "$module|$type"

    private fun pruneLocked(now: Long) {
        val cutoff = now - WINDOW_MS
        times.values.forEach { q ->
            while (q.isNotEmpty() && q.first() < cutoff) q.removeFirst()
        }
    }
}
