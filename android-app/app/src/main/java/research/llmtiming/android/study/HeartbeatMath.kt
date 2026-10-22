package research.llmtiming.android.study

object HeartbeatMath {
    fun simulatedBeats(durationMs: Long, bpm: Int = ExperimentConfig.HEARTBEAT_BPM_SIMULATED): Long {
        return kotlin.math.round(bpm * (durationMs / 60_000.0)).toLong().coerceAtLeast(1)
    }

    fun interoceptiveError(nReal: Long, nReport: Long): Double {
        if (nReal == 0L) return Double.NaN
        return kotlin.math.abs(nReal - nReport).toDouble() / nReal.toDouble()
    }
}
