package research.llmtiming.android.study

import kotlin.math.max
import kotlin.math.sqrt

/**
 * Fingertip PPG: detrend luma samples and count pulse peaks.
 * No images are stored.
 */
class PpgProcessor(
    private val minIntervalMs: Long = 350L,
    private val window: Int = 18
) {
    private val raw = ArrayDeque<Pair<Long, Double>>()
    private val detrended = ArrayDeque<Pair<Long, Double>>()
    private val peakTimesMs = mutableListOf<Long>()

    @Volatile
    var lastMean: Double = 0.0
        private set

    @Synchronized
    fun reset() {
        raw.clear()
        detrended.clear()
        peakTimesMs.clear()
        lastMean = 0.0
    }

    fun fingerLikelyCovering(mean: Double): Boolean = mean in 20.0..180.0

    @Synchronized
    fun add(timeMs: Long, intensity: Double): Boolean {
        lastMean = intensity
        if (!fingerLikelyCovering(intensity)) return false

        raw.addLast(timeMs to intensity)
        while (raw.size > 120) raw.removeFirst()
        val slice = raw.toList().takeLast(window)
        val baseline = slice.map { it.second }.average()
        lastMean = baseline
        val d = intensity - baseline
        detrended.addLast(timeMs to d)
        while (detrended.size > 120) detrended.removeFirst()
        if (detrended.size < 5) return false

        val list = detrended.toList()
        val a = list[list.size - 3]
        val b = list[list.size - 2]
        val c = list[list.size - 1]
        val recent = list.takeLast(30).map { it.second }
        val std = std(recent)
        val thresh = max(0.35 * std, 0.4)
        val isPeak = b.second > a.second && b.second >= c.second && b.second > thresh
        if (!isPeak) return false
        val last = peakTimesMs.lastOrNull()
        if (last != null && b.first - last < minIntervalMs) return false
        peakTimesMs.add(b.first)
        while (peakTimesMs.size > 200) peakTimesMs.removeAt(0)
        return true
    }

    @Synchronized
    fun peaksBetween(startMs: Long, endMs: Long): Int =
        peakTimesMs.count { it in startMs..endMs }

    @Synchronized
    fun peakCount(): Int = peakTimesMs.size

    private fun std(values: List<Double>): Double {
        if (values.size < 2) return 0.0
        val mean = values.average()
        val varSum = values.sumOf { (it - mean) * (it - mean) }
        return sqrt(varSum / values.size)
    }
}
