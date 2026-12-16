package research.llmtiming.android.study

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import research.llmtiming.android.Prefs
import research.llmtiming.android.R
import research.llmtiming.android.sync.FirebaseRest

/**
 * Lab messages from users/{uid}/announcements, shown as phone notifications.
 *
 * Runs with the hourly upload, so a participant who never opens the app still
 * sees a message within about an hour. Each message id is shown once, here or
 * in the hub dialog, whichever sees it first. If notifications are blocked the
 * message stays unseen, so the hub dialog still shows it.
 */
object StudyMessages {
    const val CHANNEL_ID = "study_messages"
    private const val ID_BASE = 5000

    fun unseen(notes: List<Pair<String, String>>, seen: Set<String>): List<Pair<String, String>> =
        notes.filter { (id, message) -> id !in seen && message.isNotBlank() }

    fun notificationId(messageId: String): Int = ID_BASE + (messageId.hashCode() and 0xfff)

    /** Returns how many new messages were posted. Network errors propagate to the caller. */
    suspend fun checkAndNotify(context: Context): Int {
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return 0
        val tokens = AuthSession.validTokens(context) ?: return 0
        val notes = FirebaseRest.from(context).listAnnouncements(tokens)
        val fresh = unseen(notes, Prefs.seenAnnouncements(context))
        var shown = 0
        for ((id, message) in fresh) {
            if (!show(context, id, message)) break
            Prefs.markAnnouncementSeen(context, id)
            shown++
        }
        return shown
    }

    private fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.announcement_channel),
                NotificationManager.IMPORTANCE_HIGH
            )
        )
    }

    private fun show(context: Context, id: String, message: String): Boolean {
        ensureChannel(context)
        val nid = notificationId(id)
        val open = PendingIntent.getActivity(
            context,
            nid,
            Intent(context, HubActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher)
            .setContentTitle(context.getString(R.string.announcement_title))
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        return try {
            NotificationManagerCompat.from(context).notify(nid, notification)
            true
        } catch (_: SecurityException) {
            false // POST_NOTIFICATIONS not granted; leave it for the hub dialog.
        }
    }
}
