package research.llmtiming.android.study

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import research.llmtiming.android.Prefs

object MaiaScheduler {
    fun ensure(context: Context, now: Long = System.currentTimeMillis()) {
        val app = context.applicationContext
        if (!Prefs.hasConsented(app)) return
        MaiaNotifier.ensureChannel(app)
        val state = MaiaPrompts.state(app, now)
        val alarm = app.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        for (slot in 0 until MaiaSchedule.SLOT_COUNT) {
            cancel(alarm, app, slot)
            if (state.isDone(slot)) continue
            if (!MaiaSchedule.isTrait(slot) && (state.hasFollowup(slot) || !state.traitDone())) {
                val at = state.times.getOrElse(slot) { 0L }
                if (at > now) setAlarm(alarm, app, slot, at)
                continue
            }
            val at = state.times.getOrElse(slot) { 0L }
            if (at <= 0L) continue
            val due = at <= now && !state.isNotified(slot) &&
                (MaiaSchedule.isTrait(slot) || now - at <= MaiaSchedule.STATE_CATCHUP_MS)
            if (at > now) {
                setAlarm(alarm, app, slot, at)
            } else if (due) {
                MaiaPrompts.markNotified(app, slot)
                MaiaNotifier.show(app, slot)
            }
        }
    }

    private fun setAlarm(alarm: AlarmManager, context: Context, slot: Int, at: Long) {
        val pending = pending(context, slot)
        try {
            if (Build.VERSION.SDK_INT >= 31 && !alarm.canScheduleExactAlarms()) {
                alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
            } else if (Build.VERSION.SDK_INT >= 23) {
                alarm.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
            } else {
                alarm.setExact(AlarmManager.RTC_WAKEUP, at, pending)
            }
        } catch (_: SecurityException) {
            alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
        }
    }

    private fun cancel(alarm: AlarmManager, context: Context, slot: Int) {
        alarm.cancel(pending(context, slot))
    }

    private fun pending(context: Context, slot: Int): PendingIntent {
        val intent = Intent(context, MaiaAlarmReceiver::class.java)
            .putExtra(MaiaNotifier.EXTRA_SLOT, slot)
        return PendingIntent.getBroadcast(
            context,
            slot,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
