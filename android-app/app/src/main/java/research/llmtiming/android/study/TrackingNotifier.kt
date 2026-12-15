package research.llmtiming.android.study

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import research.llmtiming.android.Prefs
import research.llmtiming.android.R

/** Ongoing status: recording on or off, and how many scheduled questionnaires are left today. */
object TrackingNotifier {
    private const val CHANNEL_ID = "study_tracking"
    private const val NOTIFICATION_ID = 42

    fun update(context: Context) {
        if (!Prefs.hasConsented(context)) return
        ensureChannel(context)
        val remaining = MaiaPrompts.state(context).scheduledRemaining()
        val recording = Prefs.isLoggingEnabled(context)
        val open = PendingIntent.getActivity(
            context,
            0,
            Intent(context, HubActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher)
            .setContentTitle(
                context.getString(if (recording) R.string.tracking_title else R.string.tracking_paused_title)
            )
            .setContentText(context.getString(R.string.tracking_body, remaining))
            .setContentIntent(open)
            .setOngoing(recording)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
        } catch (_: SecurityException) {
            // POST_NOTIFICATIONS not granted
        }
    }

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < 26) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.tracking_channel),
            NotificationManager.IMPORTANCE_LOW
        )
        manager.createNotificationChannel(channel)
    }
}
