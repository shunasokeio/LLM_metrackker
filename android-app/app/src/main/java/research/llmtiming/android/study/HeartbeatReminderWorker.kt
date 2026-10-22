package research.llmtiming.android.study

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import research.llmtiming.android.Prefs
import research.llmtiming.android.R
import java.util.concurrent.TimeUnit

class HeartbeatReminderWorker(
    context: Context,
    params: WorkerParameters
) : Worker(context, params) {
    override fun doWork(): Result {
        if (!Prefs.remindersEnabled(applicationContext)) return Result.success()
        HeartbeatNotifications.notify(applicationContext)
        StudyLog.record(applicationContext, module = "heartbeat", eventType = "reminder_fired")
        return Result.success()
    }
}

object HeartbeatNotifications {
    private const val CHANNEL = "heartbeat_task"
    private const val WORK = "heartbeat_reminder"
    const val NOTIFICATION_ID = 42

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < 26) return
        val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        mgr.createNotificationChannel(
            NotificationChannel(
                CHANNEL,
                "Heartbeat counting reminders",
                NotificationManager.IMPORTANCE_DEFAULT
            )
        )
    }

    fun schedule(context: Context) {
        ensureChannel(context)
        val request = PeriodicWorkRequestBuilder<HeartbeatReminderWorker>(
            ExperimentConfig.HEARTBEAT_REMINDER_MINUTES,
            TimeUnit.MINUTES
        ).build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            WORK,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }

    fun notify(context: Context) {
        ensureChannel(context)
        val launch = Intent(context, HeartbeatActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pending = PendingIntent.getActivity(
            context,
            0,
            launch,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("TEST: heartbeat counting")
            .setContentText("Tap to run one 20-second counting trial. Cover the rear camera and flash.")
            .setContentIntent(pending)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
    }
}
