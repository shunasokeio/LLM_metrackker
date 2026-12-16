package research.llmtiming.android.study

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import research.llmtiming.android.R

/**
 * One questionnaire notification at a time: a new prompt replaces the last,
 * and each disappears when its answer window ends. No snooze.
 */
object MaiaNotifier {
    const val CHANNEL_ID = "maia_prompts"
    const val EXTRA_SLOT = "maia_slot"
    const val EXTRA_EXTENSIVE = "maia_extensive"
    private const val NOTIFICATION_ID = 1000

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.maia_notify_channel),
            NotificationManager.IMPORTANCE_DEFAULT
        )
        manager.createNotificationChannel(channel)
    }

    fun show(context: Context, prompt: MaiaPrompt, full: Boolean) {
        ensureChannel(context)
        val extensive = prompt.extensive
        val launch = Intent(context, Maia2Activity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_SLOT, prompt.slot)
            putExtra(EXTRA_EXTENSIVE, extensive)
        }
        val pending = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID + prompt.slot + (if (extensive) 100 else 0),
            launch,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher)
            .setContentTitle(context.getString(R.string.maia_notify_title))
            .setContentText(
                context.getString(
                    when {
                        full -> R.string.maia_notify_full
                        extensive -> R.string.maia_notify_extensive
                        else -> R.string.maia_notify_brief
                    }
                )
            )
            .setContentIntent(pending)
            .setAutoCancel(true)
            .setTimeoutAfter(MaiaSchedule.ANSWER_WINDOW_MS)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
        } catch (_: SecurityException) {
            // POST_NOTIFICATIONS not granted
        }
    }

    fun cancel(context: Context) {
        NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
    }
}
