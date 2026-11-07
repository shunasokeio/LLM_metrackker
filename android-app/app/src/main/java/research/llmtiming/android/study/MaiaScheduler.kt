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
        var lastNotifyAt = Long.MIN_VALUE / 4
        var showedOverdue = false
        for (slot in 0 until MaiaSchedule.SLOT_COUNT) {
            cancel(alarm, app, slot)
            if (state.isDone(slot)) continue
            var at = state.times.getOrElse(slot) { 0L }
            if (at <= 0L) continue
            at = maxOf(at, lastNotifyAt + MaiaSchedule.MIN_GAP_MS)
            if (at <= now) {
                if (!showedOverdue && !state.isNotified(slot)) {
                    MaiaPrompts.markNotified(app, slot)
                    MaiaNotifier.show(app, slot)
                    showedOverdue = true
                    lastNotifyAt = now
                } else if (!state.isDone(slot)) {
                    at = now + MaiaSchedule.MIN_GAP_MS
                    if (showedOverdue) at = lastNotifyAt + MaiaSchedule.MIN_GAP_MS
                    setAlarm(alarm, app, slot, at)
                    lastNotifyAt = at
                }
            } else {
                setAlarm(alarm, app, slot, at)
                lastNotifyAt = at
            }
        }
    }

    private fun setAlarm(alarm: AlarmManager, context: Context, slot: Int, at: Long) {
        val pending = pending(context, slot)
        if (Build.VERSION.SDK_INT >= 31 && !alarm.canScheduleExactAlarms()) {
            alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
        } else if (Build.VERSION.SDK_INT >= 23) {
            alarm.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
        } else {
            alarm.setExact(AlarmManager.RTC_WAKEUP, at, pending)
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
