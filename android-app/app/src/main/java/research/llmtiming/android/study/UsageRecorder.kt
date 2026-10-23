package research.llmtiming.android.study

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import research.llmtiming.android.Allowlist
import research.llmtiming.android.CollectFlags
import research.llmtiming.android.CollectItem
import research.llmtiming.android.Prefs

/**
 * Writes UsageEvents into the study log. Usage access is required.
 * Screen/unlock broadcasts are a separate live path.
 */
object UsageRecorder {
    private const val BACKFILL_MS = 30L * 60_000L
    private const val MAX_LOOKBACK_MS = 6L * 60 * 60_000L
    private const val MIN_INTERVAL_MS = 4_000L

    fun ingest(context: Context) {
        if (!UsageSampler.hasUsageAccess(context)) return
        val app = context.applicationContext
        val now = System.currentTimeMillis()
        synchronized(this) {
            if (now - Prefs.lastUsageIngestAt(app) < MIN_INTERVAL_MS) return
            Prefs.setLastUsageIngestAt(app, now)
        }
        val usm = app.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val cursor = Prefs.lastUsageEventMs(app)
        val from = when {
            cursor <= 0L -> now - BACKFILL_MS
            else -> cursor + 1
        }.coerceAtLeast(now - MAX_LOOKBACK_MS)
        if (from >= now) return

        val events = usm.queryEvents(from, now)
        val event = UsageEvents.Event()
        var lastTs = cursor
        val resumeAt = mutableMapOf<String, Long>()

        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            if (event.timeStamp > lastTs) lastTs = event.timeStamp
            val pkg = event.packageName.orEmpty()
            if (pkg == app.packageName) continue
            when {
                UsageEventKind.isScreenOn(event.eventType) -> {
                    if (CollectFlags.active(app, CollectItem.PHONE_SCREEN) ||
                        CollectFlags.active(app, CollectItem.PHONE_MICRO)
                    ) {
                        StudyLog.record(app, "phone", "screen_on", timestamp = event.timeStamp, note = "usage_stats")
                    }
                }
                UsageEventKind.isScreenOff(event.eventType) -> {
                    if (CollectFlags.active(app, CollectItem.PHONE_SCREEN) ||
                        CollectFlags.active(app, CollectItem.PHONE_MICRO)
                    ) {
                        StudyLog.record(app, "phone", "screen_off", timestamp = event.timeStamp, note = "usage_stats")
                    }
                }
                UsageEventKind.isUnlock(event.eventType) -> {
                    if (CollectFlags.active(app, CollectItem.PHONE_SCREEN)) {
                        StudyLog.record(app, "phone", "unlock", timestamp = event.timeStamp, note = "usage_stats")
                    }
                }
                UsageEventKind.isResume(event.eventType) -> {
                    if (pkg.isBlank() || isNoisePackage(pkg)) continue
                    resumeAt[pkg] = event.timeStamp
                    when {
                        Allowlist.contains(pkg) ->
                            if (CollectFlags.active(app, CollectItem.AI_SESSION)) {
                                StudyLog.record(app, "phone", "llm_launch", packageName = pkg, timestamp = event.timeStamp)
                            }
                        ExperimentConfig.snsPackages.contains(pkg) ->
                            if (CollectFlags.active(app, CollectItem.SNS_SESSION)) {
                                StudyLog.record(app, "sns", "session_start", packageName = pkg, timestamp = event.timeStamp)
                            }
                        else ->
                            if (CollectFlags.active(app, CollectItem.PHONE_MICRO) ||
                                CollectFlags.active(app, CollectItem.PHONE_TOP_APP)
                            ) {
                                StudyLog.record(app, "phone", "app_open", packageName = pkg, timestamp = event.timeStamp)
                            }
                    }
                }
                UsageEventKind.isPause(event.eventType) -> {
                    if (pkg.isBlank() || isNoisePackage(pkg)) continue
                    val start = resumeAt.remove(pkg)
                    val dur = if (start != null) event.timeStamp - start else null
                    val type = when {
                        ExperimentConfig.snsPackages.contains(pkg) -> "sns" to "session_end"
                        Allowlist.contains(pkg) -> "phone" to "llm_close"
                        else -> "phone" to "app_close"
                    }
                    val allowed = when (type.first) {
                        "sns" -> CollectFlags.active(app, CollectItem.SNS_SESSION)
                        else -> CollectFlags.active(app, CollectItem.AI_SESSION) ||
                            CollectFlags.active(app, CollectItem.PHONE_MICRO) ||
                            CollectFlags.active(app, CollectItem.PHONE_TOP_APP)
                    }
                    if (!allowed) continue
                    StudyLog.record(
                        app,
                        type.first,
                        type.second,
                        packageName = pkg,
                        durationMs = dur,
                        timestamp = event.timeStamp
                    )
                }
            }
        }
        if (lastTs > cursor) Prefs.setLastUsageEventMs(app, lastTs)
    }

    private fun isNoisePackage(pkg: String): Boolean =
        pkg == "android" ||
            pkg == "com.android.systemui" ||
            pkg == "com.android.launcher3" ||
            pkg.startsWith("com.google.android.permissioncontroller")
}
