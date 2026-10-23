package research.llmtiming.android.study

/**
 * Currently open LLM / SNS foreground sessions for live duration on the hub.
 */
object SessionLive {
    data class Open(val packageName: String, val startMs: Long)

    @Volatile
    var llm: Open? = null
        private set

    @Volatile
    var sns: Open? = null
        private set

    fun startLlm(packageName: String, at: Long = System.currentTimeMillis()) {
        llm = Open(packageName, at)
        sns = null
    }

    fun endLlm() {
        llm = null
    }

    fun startSns(packageName: String, at: Long = System.currentTimeMillis()) {
        sns = Open(packageName, at)
        llm = null
    }

    fun endSns() {
        sns = null
    }

    fun durationMs(open: Open?, now: Long = System.currentTimeMillis()): Long {
        if (open == null) return 0L
        return (now - open.startMs).coerceAtLeast(0L)
    }

    fun reset() {
        llm = null
        sns = null
    }
}
