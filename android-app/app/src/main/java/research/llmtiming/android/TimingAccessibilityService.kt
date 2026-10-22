package research.llmtiming.android

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.view.inputmethod.InputMethodManager
import research.llmtiming.android.local.EventStore
import research.llmtiming.android.sync.UploadScheduler

/**
 * OS-level observer for allowlisted AI apps only.
 *
 * Never reads view text, screenshots, or window content. The metadata XML
 * sets canRetrieveWindowContent=false.
 */
class TimingAccessibilityService : AccessibilityService() {

    private var activePackage: String? = null
    private var lastTypingTimestamp: Long = 0
    private var imePackages: Set<String> = emptySet()
    private lateinit var store: EventStore

    private val screenOffReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_OFF -> endSessionIfNeeded("screen_off")
                ACTION_PAUSE_LOGGING -> endSessionIfNeeded("user_pause")
            }
        }
    }

    override fun onServiceConnected() {
        store = EventStore.get(this)
        imePackages = installedImePackages()
        serviceInfo = serviceInfo.apply {
            eventTypes = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED or
                AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED or
                AccessibilityEvent.TYPE_VIEW_TEXT_SELECTION_CHANGED
            flags = flags or AccessibilityServiceInfo.FLAG_INCLUDE_NOT_IMPORTANT_VIEWS
            notificationTimeout = 0
        }
        val screenOff = IntentFilter(Intent.ACTION_SCREEN_OFF)
        val pause = IntentFilter(ACTION_PAUSE_LOGGING)
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(screenOffReceiver, screenOff, Context.RECEIVER_EXPORTED)
            registerReceiver(screenOffReceiver, pause, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            registerReceiver(screenOffReceiver, screenOff)
            @Suppress("UnspecifiedRegisterReceiverFlag")
            registerReceiver(screenOffReceiver, pause)
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        if (!Prefs.isLoggingEnabled(this)) return
        if (Prefs.participantId(this).isBlank()) return

        val pkg = event.packageName?.toString() ?: return

        // Soft keyboards often emit TEXT_CHANGED with the IME package, not ChatGPT.
        // If a study app is already the session, keep the timestamp and attribute
        // it to activePackage. Never read getText()/CharSequence fields.
        if (isTypingSignal(event.eventType)) {
            val sessionPkg = activePackage ?: return
            recordTypingTimestamp(sessionPkg, event)
            return
        }

        if (OverlayPackages.isOverlay(pkg, imePackages)) return

        // Earliest filter for everything else: ignore non-study apps.
        if (!Allowlist.contains(pkg)) {
            if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
                endSessionIfNeeded("left_allowlist")
            }
            return
        }

        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            onWindowStateChanged(pkg, event)
        }
    }

    private fun isTypingSignal(eventType: Int): Boolean {
        return eventType == AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED ||
            eventType == AccessibilityEvent.TYPE_VIEW_TEXT_SELECTION_CHANGED
    }

    private fun onWindowStateChanged(pkg: String, event: AccessibilityEvent) {
        if (pkg == activePackage) return
        endSessionIfNeeded("package_changed")
        startSession(pkg, wallClock(event))
    }

    private fun recordTypingTimestamp(sessionPkg: String, event: AccessibilityEvent) {
        // PRIVACY: AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED includes typed
        // characters in getText()/getBeforeText(). Do not call those methods,
        // do not stringify the event, and do not log CharSequence fields.
        // Only the event time is used. Accidental content capture in a future
        // edit of this line is the highest-risk bug in this codebase.
        val timestamp = wallClock(event)
        if (timestamp - lastTypingTimestamp < 40) return
        lastTypingTimestamp = timestamp

        enqueue(
            EventRecord(
                timestamp = timestamp,
                eventType = EventRecord.TEXT_CHANGE,
                participantId = Prefs.participantId(this),
                appPackage = sessionPkg
            )
        )
    }

    private fun startSession(pkg: String, timestamp: Long) {
        activePackage = pkg
        enqueue(
            EventRecord(
                timestamp = timestamp,
                eventType = EventRecord.SESSION_START,
                participantId = Prefs.participantId(this),
                appPackage = pkg
            )
        )
        UploadScheduler.enqueueNow(this)
    }

    private fun endSessionIfNeeded(@Suppress("UNUSED_PARAMETER") reason: String) {
        val pkg = activePackage ?: return
        activePackage = null
        enqueue(
            EventRecord(
                timestamp = System.currentTimeMillis(),
                eventType = EventRecord.SESSION_END,
                participantId = Prefs.participantId(this),
                appPackage = pkg
            )
        )
        UploadScheduler.enqueueNow(this)
    }

    private fun enqueue(record: EventRecord) {
        store.enqueue(record)
    }

    private fun installedImePackages(): Set<String> {
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        return (imm.inputMethodList + imm.enabledInputMethodList)
            .map { it.packageName }
            .toSet()
    }

    /**
     * Convert AccessibilityEvent.getEventTime() (uptime millis) to wall clock.
     */
    private fun wallClock(event: AccessibilityEvent): Long {
        return System.currentTimeMillis() - SystemClock.uptimeMillis() + event.eventTime
    }

    override fun onInterrupt() {
        endSessionIfNeeded("interrupt")
    }

    override fun onDestroy() {
        try {
            unregisterReceiver(screenOffReceiver)
        } catch (_: Exception) {
            // already unregistered
        }
        endSessionIfNeeded("destroy")
        super.onDestroy()
    }

    companion object {
        const val ACTION_PAUSE_LOGGING = "research.llmtiming.android.PAUSE_LOGGING"
    }
}
