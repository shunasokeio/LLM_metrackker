package research.llmtiming.android.study

/**
 * In-memory lock/unlock counts for the hub. UsageStats often omits
 * SCREEN_INTERACTIVE / KEYGUARD_HIDDEN on OEM builds.
 */
object PhoneUsageLive {
    const val SCREEN_ON = "screen_on"
    const val SCREEN_OFF = "screen_off"
    const val UNLOCK = "unlock"

    private const val DEBOUNCE_MS = 800L
    private const val WINDOW_MS = 30L * 60_000L

    private val times = mutableMapOf<String, ArrayDeque<Long>>()
    private val lastAt = mutableMapOf<String, Long>()

    fun record(type: String, at: Long = System.currentTimeMillis()): Boolean {
        synchronized(this) {
            val last = lastAt[type] ?: 0L
            if (at - last in 0 until DEBOUNCE_MS) return false
            lastAt[type] = at
            times.getOrPut(type) { ArrayDeque() }.addLast(at)
            pruneLocked(at)
            return true
        }
    }

    fun count(type: String, since: Long, now: Long = System.currentTimeMillis()): Int {
        synchronized(this) {
            pruneLocked(now)
            return times[type]?.count { it >= since } ?: 0
        }
    }

    fun screenDurationMs(since: Long, now: Long = System.currentTimeMillis()): Long {
        return screenSessions(since, now).sumOf { it }
    }

    fun briefScreenCount(since: Long, now: Long = System.currentTimeMillis()): Int =
        screenSessions(since, now).count { it in 1 until ExperimentConfig.MICRO_USAGE_MAX_MS }

    private fun screenSessions(since: Long, now: Long): List<Long> {
        synchronized(this) {
            pruneLocked(now)
            val ons = times[SCREEN_ON]?.filter { it >= since } ?: emptyList()
            val offs = times[SCREEN_OFF]?.filter { it >= since } ?: emptyList()
            val durs = mutableListOf<Long>()
            var i = 0
            var j = 0
            var open: Long? = null
            while (i < ons.size || j < offs.size) {
                val onT = ons.getOrNull(i)
                val offT = offs.getOrNull(j)
                when {
                    onT != null && (offT == null || onT <= offT) -> {
                        if (open == null) open = onT
                        i += 1
                    }
                    offT != null -> {
                        val start = open
                        if (start != null && offT > start) durs.add(offT - start)
                        open = null
                        j += 1
                    }
                }
            }
            val stillOpen = open
            if (stillOpen != null) durs.add((now - stillOpen).coerceAtLeast(0))
            return durs
        }
    }

    fun screenSessionCount(since: Long, now: Long = System.currentTimeMillis()): Int =
        screenSessions(since, now).size

    fun meanScreenSessionMs(since: Long, now: Long = System.currentTimeMillis()): Long {
        val sessions = screenSessions(since, now)
        if (sessions.isEmpty()) return 0L
        return sessions.sum() / sessions.size
    }

    fun reset() {
        synchronized(this) {
            times.clear()
            lastAt.clear()
        }
    }

    private fun pruneLocked(now: Long) {
        val cutoff = now - WINDOW_MS
        times.values.forEach { q ->
            while (q.isNotEmpty() && q.first() < cutoff) q.removeFirst()
        }
    }
}
