package research.llmtiming.android.study

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import research.llmtiming.android.Prefs
import research.llmtiming.android.local.EventEntity

/**
 * Keeps exactly one alarm: the random time of the next hour whose regular
 * prompt has not gone out (hours already taken by an extensive-use prompt are
 * skipped). The time is picked only once the previous prompt has gone
 * out, so it can keep MIN_GAP_MS from it. Called on app start, boot, consent,
 * hub open, after each prompt and after each submission.
 */
object MaiaScheduler {
    private const val ALARM_REQUEST = 7_000

    fun ensure(context: Context, now: Long = System.currentTimeMillis()) {
        val app = context.applicationContext
        if (!Prefs.hasConsented(app)) return
        MaiaNotifier.ensureChannel(app)
        val alarm = app.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarm.cancel(pending(app))
        val state = MaiaPrompts.state(app, now)
        val slot = state.nextSlotToPrompt(now) ?: return
        val hourStart = MaiaSchedule.hourStart(MaiaSchedule.midnightMs(now), slot)
        val lastPrompt = Prefs.lastMaiaPromptAt(app)
        val earliest = maxOf(hourStart, lastPrompt + MaiaSchedule.MIN_GAP_MS)
        var at = state.times.getOrElse(slot) { 0L }
        if (at < earliest) {
            at = MaiaSchedule.randomTime(hourStart, lastPrompt)
            MaiaPrompts.setTime(app, slot, at)
        }
        if (at <= now) {
            // Planned time passed while the app was not running; still in the hour.
            send(app, MaiaPrompt(slot, extensive = false), now)
            ensure(app, now)
        } else {
            setAlarm(alarm, app, at)
        }
    }

    /** Sends a prompt and records it. */
    fun send(
        context: Context,
        prompt: MaiaPrompt,
        now: Long,
        packageName: String = "",
        runMs: Long? = null
    ) {
        val slot = prompt.slot
        val extensive = prompt.extensive
        MaiaPrompts.markSent(context, prompt, now)
        val state = MaiaPrompts.state(context, now)
        val trait = state.opensTrait(prompt)
        MaiaNotifier.show(context, prompt, full = trait)
        StudyLog.record(
            context,
            module = EventEntity.MODULE_MAIA,
            eventType = "prompt",
            packageName = packageName,
            durationMs = runMs,
            note = "slot=$slot source=" + (if (extensive) "extensive" else "hour") +
                " form=" + (if (trait) "trait" else "state"),
            timestamp = now
        )
        TrackingNotifier.update(context)
    }

    private fun setAlarm(alarm: AlarmManager, context: Context, at: Long) {
        val pending = pending(context)
        try {
            if (Build.VERSION.SDK_INT >= 31 && !alarm.canScheduleExactAlarms()) {
                alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
            } else {
                alarm.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
            }
        } catch (_: SecurityException) {
            alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
        }
    }

    private fun pending(context: Context): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            ALARM_REQUEST,
            Intent(context, MaiaAlarmReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
}
