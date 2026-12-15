package research.llmtiming.android.study

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Build

/** Latest real app from usage stats. Used when a gesture reports only the system package. */
object ForegroundApps {
    fun latest(context: Context, now: Long = System.currentTimeMillis()): String? {
        val manager = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            ?: return null
        val events = try {
            manager.queryEvents(now - 3_000L, now)
        } catch (_: SecurityException) {
            return null
        } ?: return null
        val event = UsageEvents.Event()
        var pkg: String? = null
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            val resumed = event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND ||
                (Build.VERSION.SDK_INT >= 29 && event.eventType == UsageEvents.Event.ACTIVITY_RESUMED)
            if (!resumed) continue
            val name = event.packageName ?: continue
            if (!PhoneNoise.ignore(name)) pkg = name
        }
        return pkg
    }
}
