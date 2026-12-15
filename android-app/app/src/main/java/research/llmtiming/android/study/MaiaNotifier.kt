package research.llmtiming.android.study

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import research.llmtiming.android.R

object MaiaNotifier {
    const val CHANNEL_ID = "maia_prompts"
    const val EXTRA_SLOT = "maia_slot"
    const val EXTRA_EXTENSIVE = "maia_extensive"
    const val EXTRA_SNOOZE = "maia_snooze"
    const val EXTRA_NOTIFICATION_ID = "maia_notification_id"
    const val SNOOZE_MS = 15L * 60L * 1000L

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < 26) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.maia_notify_channel),
            NotificationManager.IMPORTANCE_DEFAULT
        )
        manager.createNotificationChannel(channel)
    }

    fun show(context: Context, slot: Int, extensive: Boolean = false, now: Long = System.currentTimeMillis()) {
        ensureChannel(context)
        val full = !extensive && MaiaSchedule.isFullForm(slot)
        val request = if (extensive) (now and 0x7fffffff).toInt() else slot
        val launch = Intent(context, Maia2Activity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_SLOT, slot)
            putExtra(EXTRA_EXTENSIVE, extensive)
        }
        val pending = PendingIntent.getActivity(
            context,
            request,
            launch,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val id = if (extensive) 2000 + (request and 0xfff) else 1000 + slot
        val snooze = PendingIntent.getBroadcast(
            context,
            40_000 + id,
            Intent(context, MaiaSnoozeReceiver::class.java)
                .putExtra(EXTRA_SLOT, slot)
                .putExtra(EXTRA_EXTENSIVE, extensive)
                .putExtra(EXTRA_NOTIFICATION_ID, id),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher)
            .setContentTitle(context.getString(R.string.maia_notify_title))
            .setContentText(
                context.getString(
                    when {
                        extensive -> R.string.maia_notify_extensive
                        full -> R.string.maia_notify_full
                        else -> R.string.maia_notify_brief
                    }
                )
            )
            .setContentIntent(pending)
            .setAutoCancel(true)
            .addAction(0, context.getString(R.string.maia_snooze), snooze)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(id, notification)
        } catch (_: SecurityException) {
            // POST_NOTIFICATIONS not granted
        }
    }
}
