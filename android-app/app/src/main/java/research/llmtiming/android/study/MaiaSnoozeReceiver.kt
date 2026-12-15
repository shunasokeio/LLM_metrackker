package research.llmtiming.android.study

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationManagerCompat

class MaiaSnoozeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val slot = intent.getIntExtra(MaiaNotifier.EXTRA_SLOT, -1)
        val extensive = intent.getBooleanExtra(MaiaNotifier.EXTRA_EXTENSIVE, false)
        val notificationId = intent.getIntExtra(MaiaNotifier.EXTRA_NOTIFICATION_ID, -1)
        if (notificationId >= 0) {
            NotificationManagerCompat.from(context).cancel(notificationId)
        }
        val fire = Intent(context, MaiaAlarmReceiver::class.java)
            .putExtra(MaiaNotifier.EXTRA_SLOT, slot)
            .putExtra(MaiaNotifier.EXTRA_EXTENSIVE, extensive)
            .putExtra(MaiaNotifier.EXTRA_SNOOZE, true)
        val pending = PendingIntent.getBroadcast(
            context,
            50_000 + notificationId,
            fire,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val at = System.currentTimeMillis() + MaiaNotifier.SNOOZE_MS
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
}
