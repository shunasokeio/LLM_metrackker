package research.llmtiming.android.study

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Process
import research.llmtiming.android.Allowlist

data class PhoneSnapshot(
    val windowStartMs: Long,
    val windowEndMs: Long,
    val screenOnCount: Int,
    val unlockCount: Int,
    val screenDurationMs: Long,
    val microUsageCount: Int,
    val screenMicroCount: Int,
    val llmLaunches: Int,
    val snsLaunches: Int,
    val snsMicroCount: Int,
    val topPackage: String,
    val rawEventCount: Int,
    val appForegroundMs: Long,
    val llmForegroundMs: Long,
    val snsForegroundMs: Long,
    val llmSessionCount: Int,
    val snsSessionCount: Int,
    val meanLlmSessionMs: Long,
    val meanSnsSessionMs: Long
)

object UsageSampler {
    fun hasUsageAccess(context: Context): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = appOps.checkOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            Process.myUid(),
            context.packageName
        )
        return mode == AppOpsManager.MODE_ALLOWED ||
            mode == AppOpsManager.MODE_FOREGROUND
    }

    fun snapshot(context: Context, windowStartMs: Long, windowEndMs: Long): PhoneSnapshot {
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        // Some OEMs return an empty event stream unless stats are queried first.
        usm.queryUsageStats(UsageStatsManager.INTERVAL_BEST, windowStartMs, windowEndMs)
        val events = usm.queryEvents(windowStartMs, windowEndMs)
        val event = UsageEvents.Event()
        var screenOn = 0
        var unlock = 0
        var screenDuration = 0L
        var lastInteractive: Long? = null
        val resumeAt = mutableMapOf<String, Long>()
        val depth = mutableMapOf<String, Int>()
        var micro = 0
        var screenMicro = 0
        var llm = 0
        var sns = 0
        var snsMicro = 0
        var raw = 0
        val launchCounts = mutableMapOf<String, Int>()
        val llmDurs = mutableListOf<Long>()
        val snsDurs = mutableListOf<Long>()

        fun closePackage(pkg: String, at: Long) {
            val start = resumeAt.remove(pkg) ?: return
            depth.remove(pkg)
            val dur = at - start
            if (dur > 0) {
                if (Allowlist.contains(pkg)) llmDurs.add(dur)
                if (ExperimentConfig.snsPackages.contains(pkg)) snsDurs.add(dur)
            }
            if (dur in 1 until ExperimentConfig.MICRO_USAGE_MAX_MS) {
                micro += 1
                if (ExperimentConfig.snsPackages.contains(pkg)) snsMicro += 1
            }
        }

        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            raw += 1
            when {
                UsageEventKind.isScreenOn(event.eventType) -> {
                    screenOn += 1
                    lastInteractive = event.timeStamp
                }
                UsageEventKind.isScreenOff(event.eventType) -> {
                    val start = lastInteractive
                    if (start != null) {
                        val dur = event.timeStamp - start
                        screenDuration += dur
                        if (dur in 1 until ExperimentConfig.MICRO_USAGE_MAX_MS) screenMicro += 1
                    }
                    lastInteractive = null
                }
                UsageEventKind.isUnlock(event.eventType) -> unlock += 1
                UsageEventKind.isResume(event.eventType) -> {
                    val pkg = event.packageName ?: continue
                    val next = (depth[pkg] ?: 0) + 1
                    depth[pkg] = next
                    if (next == 1) {
                        resumeAt[pkg] = event.timeStamp
                        launchCounts[pkg] = (launchCounts[pkg] ?: 0) + 1
                        if (Allowlist.contains(pkg)) llm += 1
                        if (ExperimentConfig.snsPackages.contains(pkg)) sns += 1
                    }
                }
                UsageEventKind.isPause(event.eventType) -> {
                    val pkg = event.packageName ?: continue
                    val next = (depth[pkg] ?: 0) - 1
                    if (next <= 0) closePackage(pkg, event.timeStamp) else depth[pkg] = next
                }
            }
        }

        val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_BEST, windowStartMs, windowEndMs)
            ?: emptyList()
        val appForegroundMs = stats.sumOf { it.totalTimeInForeground }
        val topFromLaunches = launchCounts.maxByOrNull { it.value }?.key.orEmpty()
        val topFromStats = stats.maxByOrNull { it.totalTimeInForeground }?.packageName.orEmpty()
        return PhoneSnapshot(
            windowStartMs = windowStartMs,
            windowEndMs = windowEndMs,
            screenOnCount = screenOn,
            unlockCount = unlock,
            screenDurationMs = screenDuration,
            microUsageCount = micro,
            screenMicroCount = screenMicro,
            llmLaunches = llm,
            snsLaunches = sns,
            snsMicroCount = snsMicro,
            topPackage = topFromLaunches.ifBlank { topFromStats },
            rawEventCount = raw,
            appForegroundMs = appForegroundMs,
            llmForegroundMs = llmDurs.sum(),
            snsForegroundMs = snsDurs.sum(),
            llmSessionCount = llmDurs.size,
            snsSessionCount = snsDurs.size,
            meanLlmSessionMs = mean(llmDurs),
            meanSnsSessionMs = mean(snsDurs)
        )
    }

    /**
     * true = package currently has a resumed activity, false = last event was
     * pause, null = usage access missing or no events in the lookback.
     */
    fun isPackageForeground(context: Context, packageName: String, lookbackMs: Long = 60_000L): Boolean? {
        if (!hasUsageAccess(context)) return null
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val now = System.currentTimeMillis()
        val from = now - lookbackMs
        usm.queryUsageStats(UsageStatsManager.INTERVAL_BEST, from, now)
        val events = usm.queryEvents(from, now)
        val event = UsageEvents.Event()
        var depth = 0
        var saw = false
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            if (event.packageName != packageName) continue
            when {
                UsageEventKind.isResume(event.eventType) -> {
                    saw = true
                    depth += 1
                }
                UsageEventKind.isPause(event.eventType) -> {
                    saw = true
                    if (depth > 0) depth -= 1
                }
            }
        }
        if (!saw) return null
        return depth > 0
    }

    private fun mean(values: List<Long>): Long {
        if (values.isEmpty()) return 0L
        return values.sum() / values.size
    }
}

object UsageEventKind {
    const val SCREEN_INTERACTIVE = 15
    const val SCREEN_NON_INTERACTIVE = 16
    const val KEYGUARD_SHOWN = 17
    const val KEYGUARD_HIDDEN = 18
    const val MOVE_TO_FOREGROUND = 1
    const val MOVE_TO_BACKGROUND = 2
    const val ACTIVITY_RESUMED = 23
    const val ACTIVITY_PAUSED = 24

    fun isScreenOn(type: Int): Boolean = type == SCREEN_INTERACTIVE
    fun isScreenOff(type: Int): Boolean = type == SCREEN_NON_INTERACTIVE
    fun isUnlock(type: Int): Boolean = type == KEYGUARD_HIDDEN

    fun isResume(type: Int): Boolean =
        type == ACTIVITY_RESUMED || type == MOVE_TO_FOREGROUND

    fun isPause(type: Int): Boolean =
        type == ACTIVITY_PAUSED || type == MOVE_TO_BACKGROUND
}
