package research.llmtiming.android.study

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import research.llmtiming.android.CollectFlags
import research.llmtiming.android.CollectItem

class PhoneUsageReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val type = when (intent.action) {
            Intent.ACTION_SCREEN_ON -> PhoneUsageLive.SCREEN_ON
            Intent.ACTION_SCREEN_OFF -> PhoneUsageLive.SCREEN_OFF
            Intent.ACTION_USER_PRESENT -> PhoneUsageLive.UNLOCK
            else -> return
        }
        if (!CollectFlags.active(context, CollectItem.PHONE_SCREEN) &&
            !CollectFlags.active(context, CollectItem.PHONE_MICRO)
        ) {
            return
        }
        if (!PhoneUsageLive.record(type)) return
        StudyLog.record(context, module = "phone", eventType = type, note = "broadcast")
    }

    companion object {
        private val instance = PhoneUsageReceiver()

        @Volatile
        private var registered = false

        fun register(context: Context) {
            synchronized(this) {
                if (registered) return
                val app = context.applicationContext
                val filter = IntentFilter().apply {
                    addAction(Intent.ACTION_SCREEN_ON)
                    addAction(Intent.ACTION_SCREEN_OFF)
                    addAction(Intent.ACTION_USER_PRESENT)
                    priority = IntentFilter.SYSTEM_HIGH_PRIORITY
                }
                ContextCompat.registerReceiver(
                    app,
                    instance,
                    filter,
                    ContextCompat.RECEIVER_EXPORTED
                )
                registered = true
            }
        }
    }
}
