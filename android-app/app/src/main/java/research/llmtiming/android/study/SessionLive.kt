package research.llmtiming.android.study

/**
 * Open LLM / SNS visit plus closed visits in the last 30 minutes.
 */
object SessionLive {
    data class Open(val packageName: String, val startMs: Long)

    private const val WINDOW_MS = 30L * 60_000L

    @Volatile
    var llm: Open? = null
        private set

    @Volatile
    var sns: Open? = null
        private set

    private val closedLlm = ArrayDeque<Closed>()
    private val closedSns = ArrayDeque<Closed>()

    private data class Closed(val endMs: Long, val durationMs: Long)

    fun startLlm(packageName: String, at: Long = System.currentTimeMillis()) {
        if (llm?.packageName == packageName) return
        endLlm(at)
        endSns(at)
        llm = Open(packageName, at)
    }

    fun endLlm(at: Long = System.currentTimeMillis()) {
        closeInto(closedLlm, llm, at)
        llm = null
    }

    fun startSns(packageName: String, at: Long = System.currentTimeMillis()) {
        if (sns?.packageName == packageName) return
        endSns(at)
        endLlm(at)
        sns = Open(packageName, at)
    }

    fun endSns(at: Long = System.currentTimeMillis()) {
        closeInto(closedSns, sns, at)
        sns = null
    }

    fun durationMs(open: Open?, now: Long = System.currentTimeMillis()): Long {
        if (open == null) return 0L
        return (now - open.startMs).coerceAtLeast(0L)
    }

    fun llmDurationMs(since: Long, now: Long = System.currentTimeMillis()): Long =
        summed(closedLlm, llm, since, now)

    fun snsDurationMs(since: Long, now: Long = System.currentTimeMillis()): Long =
        summed(closedSns, sns, since, now)

    fun llmSessionCount(since: Long, now: Long = System.currentTimeMillis()): Int =
        counted(closedLlm, llm, since, now)

    fun snsSessionCount(since: Long, now: Long = System.currentTimeMillis()): Int =
        counted(closedSns, sns, since, now)

    fun reset() {
        llm = null
        sns = null
        synchronized(this) {
            closedLlm.clear()
            closedSns.clear()
        }
    }

    private fun closeInto(into: ArrayDeque<Closed>, open: Open?, at: Long) {
        val start = open ?: return
        val dur = (at - start.startMs).coerceAtLeast(0L)
        if (dur <= 0L) return
        synchronized(this) {
            into.addLast(Closed(at, dur))
            pruneLocked(into, at)
        }
    }

    private fun summed(
        closed: ArrayDeque<Closed>,
        open: Open?,
        since: Long,
        now: Long
    ): Long {
        synchronized(this) {
            pruneLocked(closed, now)
            var total = closed.filter { it.endMs >= since }.sumOf { it.durationMs }
            val current = open
            if (current != null) {
                total += (now - current.startMs.coerceAtLeast(since)).coerceAtLeast(0L)
            }
            return total
        }
    }

    private fun counted(
        closed: ArrayDeque<Closed>,
        open: Open?,
        since: Long,
        now: Long
    ): Int {
        synchronized(this) {
            pruneLocked(closed, now)
            var n = closed.count { it.endMs >= since }
            if (open != null) n += 1
            return n
        }
    }

    private fun pruneLocked(closed: ArrayDeque<Closed>, now: Long) {
        val cutoff = now - WINDOW_MS
        while (closed.isNotEmpty() && closed.first().endMs < cutoff) {
            closed.removeFirst()
        }
    }
}
