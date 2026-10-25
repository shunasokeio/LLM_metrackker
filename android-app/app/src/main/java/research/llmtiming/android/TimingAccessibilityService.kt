package research.llmtiming.android

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.BroadcastReceiver
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.view.inputmethod.InputMethodManager
import research.llmtiming.android.local.EventEntity
import research.llmtiming.android.local.EventLive
import research.llmtiming.android.local.EventStore
import research.llmtiming.android.study.AppOpenTracker
import research.llmtiming.android.study.InteractionLive
import research.llmtiming.android.study.PhoneForeground
import research.llmtiming.android.study.StudyLog

/**
 * OS-level observer for allowlisted AI apps and social apps.
 *
 * Never reads view text, clipboard text, screenshots, coordinates, or window
 * content. The metadata XML sets canRetrieveWindowContent=false.
 */
class TimingAccessibilityService : AccessibilityService() {

    private var lastTypingTimestamp: Long = 0
    private var lastDeleteTimestamp: Long = 0
    private var lastPasteTimestamp: Long = 0
    private var lastTapTimestamp: Long = 0
    private var lastScrollTimestamp: Long = 0
    private var lastClipboardChangeAt: Long = 0
    private var lastCopyTimestamp: Long = 0
    private var lastCopyGestureAt: Long = 0
    private var imePackages: Set<String> = emptySet()
    private var lastAppPkg: String? = null
    private val appOpens = AppOpenTracker()
    private lateinit var store: EventStore
    private var clipboardManager: ClipboardManager? = null

    private val screenOffReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_OFF, ACTION_PAUSE_LOGGING -> leaveForeground()
            }
        }
    }

    private val clipboardListener = ClipboardManager.OnPrimaryClipChangedListener {
        onClipboardChanged()
    }

    override fun onServiceConnected() {
        store = EventStore.get(this)
        imePackages = installedImePackages()
        serviceInfo = serviceInfo.apply {
            eventTypes = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED or
                AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED or
                AccessibilityEvent.TYPE_NOTIFICATION_STATE_CHANGED or
                AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED or
                AccessibilityEvent.TYPE_VIEW_TEXT_SELECTION_CHANGED or
                AccessibilityEvent.TYPE_VIEW_CLICKED or
                AccessibilityEvent.TYPE_VIEW_LONG_CLICKED or
                AccessibilityEvent.TYPE_VIEW_SCROLLED
            flags = flags or AccessibilityServiceInfo.FLAG_INCLUDE_NOT_IMPORTANT_VIEWS
            notificationTimeout = 0
        }
        clipboardManager = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboardManager?.addPrimaryClipChangedListener(clipboardListener)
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
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        if (!Prefs.isLoggingEnabled(this)) return
        if (Prefs.participantId(this).isBlank()) return

        val pkg = event.packageName?.toString() ?: return
        val className = event.className?.toString().orEmpty()
        val at = wallClock(event)
        if (CopySignals.isCopyGesture(event.eventType)) {
            lastCopyGestureAt = at
        }
        val gestureRecently = CopySignals.gestureRecently(at, lastCopyGestureAt)
        if (CopySignals.isCopyFollowUp(pkg, className, event.eventType, gestureRecently) ||
            CopySignals.isCopyAction(event.action)
        ) {
            recordCopy()
        }
        if (CopySignals.isPasteAction(event.action)) {
            recordPaste()
        }
        if (!CopySignals.isClipboardUi(pkg, className)) {
            applyForeground(PhoneForeground.next(pkg, lastAppPkg, packageName, imePackages), at)
        }

        // Soft keyboards often emit TEXT_CHANGED with the IME package.
        // Attribute copy/paste/delete to the last real app. Never read text.
        if (isTypingSignal(event.eventType)) {
            recordTextSignal(event)
            return
        }

        if (OverlayPackages.isOverlay(pkg, imePackages)) return

        if (isTapSignal(event.eventType)) {
            recordTap(pkg, event)
            return
        }
        if (event.eventType == AccessibilityEvent.TYPE_VIEW_SCROLLED) {
            recordScroll(pkg, event)
            return
        }
    }

    private fun isTypingSignal(eventType: Int): Boolean {
        return eventType == AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED ||
            eventType == AccessibilityEvent.TYPE_VIEW_TEXT_SELECTION_CHANGED
    }

    private fun isTapSignal(eventType: Int): Boolean {
        return eventType == AccessibilityEvent.TYPE_VIEW_CLICKED ||
            eventType == AccessibilityEvent.TYPE_VIEW_LONG_CLICKED
    }

    private fun recordTextSignal(event: AccessibilityEvent) {
        // PRIVACY: AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED includes typed
        // characters in getText()/getBeforeText(). Do not call those methods,
        // do not stringify the event, and do not log CharSequence fields.
        // Only the event time is used, plus integer removedCount/addedCount
        // to tell a backspace from other text-field changes. Never read a
        // key code. Accidental content capture in a future edit of this
        // line is the highest-risk bug in this codebase.
        val eventPkg = event.packageName?.toString().orEmpty()
        val pkg = PhoneForeground.attribute(eventPkg, lastAppPkg, imePackages) ?: return
        if (pkg == packageName) return
        val timestamp = wallClock(event)
        val fromKeyboard = OverlayPackages.isKeyboard(eventPkg, imePackages)
        val recordedType = TypingSignals.recordedEventType(
            event.eventType,
            event.removedCount,
            event.addedCount,
            TypingSignals.clipboardChangedRecently(timestamp, lastClipboardChangeAt),
            fromKeyboard
        )
        when (recordedType) {
            EventRecord.TEXT_DELETE -> {
                if (!CollectFlags.active(this, CollectItem.PHONE_TYPO)) return
                if (timestamp - lastDeleteTimestamp < 40) return
                lastDeleteTimestamp = timestamp
                persistPhone(EventRecord.TEXT_DELETE, pkg, timestamp)
            }
            EventRecord.CLIPBOARD_PASTE -> {
                recordPaste(pkg, timestamp)
            }
            else -> {
                if (!Allowlist.contains(pkg) || !CollectFlags.llmTyping(this)) return
                if (timestamp - lastTypingTimestamp < 40) return
                lastTypingTimestamp = timestamp
                enqueue(
                    EventRecord(
                        timestamp = timestamp,
                        eventType = recordedType,
                        participantId = Prefs.participantId(this),
                        appPackage = pkg
                    )
                )
            }
        }
    }

    private fun recordTap(pkg: String, event: AccessibilityEvent) {
        // PRIVACY: do not read coordinates, view ids, class name, or
        // labeled controls. Package name and event time only.
        val timestamp = wallClock(event)
        if (timestamp - lastTapTimestamp < TAP_DEBOUNCE_MS) return
        lastTapTimestamp = timestamp
        when {
            Allowlist.contains(pkg) && CollectFlags.active(this, CollectItem.AI_LATENCY) ->
                enqueueTyped(timestamp, EventRecord.TAP, pkg)
            SocialAllowlist.contains(pkg) && CollectFlags.active(this, CollectItem.SNS_TAPS) -> {
                InteractionLive.record("sns", InteractionLive.TAP, timestamp)
                StudyLog.record(this, "sns", InteractionLive.TAP, packageName = pkg, timestamp = timestamp)
            }
        }
    }

    private fun recordScroll(pkg: String, event: AccessibilityEvent) {
        // PRIVACY: do not read scroll offsets or any view text.
        val timestamp = wallClock(event)
        if (timestamp - lastScrollTimestamp < SCROLL_DEBOUNCE_MS) return
        lastScrollTimestamp = timestamp
        when {
            Allowlist.contains(pkg) && CollectFlags.active(this, CollectItem.AI_LATENCY) ->
                enqueueTyped(timestamp, EventRecord.SCROLL, pkg)
            SocialAllowlist.contains(pkg) && CollectFlags.active(this, CollectItem.SNS_SCROLLS) -> {
                InteractionLive.record("sns", InteractionLive.SCROLL, timestamp)
                StudyLog.record(this, "sns", InteractionLive.SCROLL, packageName = pkg, timestamp = timestamp)
            }
        }
    }

    private fun onClipboardChanged() {
        // PRIVACY: never read clipboard contents or coerce them to text.
        lastClipboardChangeAt = System.currentTimeMillis()
        recordCopy()
    }

    private fun recordCopy(
        pkg: String? = lastAppPkg,
        timestamp: Long = System.currentTimeMillis()
    ) {
        if (!CollectFlags.active(this, CollectItem.PHONE_COPY_PASTE)) return
        val app = pkg ?: return
        if (app == packageName) return
        lastClipboardChangeAt = timestamp
        if (lastCopyTimestamp > 0L && timestamp - lastCopyTimestamp < CLIP_DEBOUNCE_MS) return
        lastCopyTimestamp = timestamp
        persistPhone(EventRecord.CLIPBOARD_COPY, app, timestamp)
        if (SocialAllowlist.contains(app)) {
            InteractionLive.record("sns", InteractionLive.COPY, timestamp)
        }
    }

    private fun recordPaste(pkg: String? = lastAppPkg, timestamp: Long = System.currentTimeMillis()) {
        if (!CollectFlags.active(this, CollectItem.PHONE_COPY_PASTE)) return
        val app = pkg ?: return
        if (app == packageName) return
        if (timestamp - lastPasteTimestamp < CLIP_DEBOUNCE_MS) return
        if (!TypingSignals.clipboardChangedRecently(timestamp, lastCopyTimestamp)) {
            val copyAt = lastCopyGestureAt.takeIf { CopySignals.gestureRecently(timestamp, it) }
                ?: (timestamp - 1)
            recordCopy(app, copyAt)
        }
        lastPasteTimestamp = timestamp
        persistPhone(EventRecord.CLIPBOARD_PASTE, app, timestamp)
        if (SocialAllowlist.contains(app)) {
            InteractionLive.record("sns", InteractionLive.PASTE, timestamp)
        }
    }

    private fun applyForeground(next: String?, at: Long) {
        val changes = if (next == null) appOpens.onLeft(at) else appOpens.onResumed(next, at)
        lastAppPkg = appOpens.openPkg
        for (change in changes) {
            when (change) {
                is AppOpenTracker.Change.Opened ->
                    persistAppSwitch("app_open", change.packageName, change.at)
                is AppOpenTracker.Change.Closed ->
                    persistAppSwitch("app_close", change.packageName, change.at)
            }
        }
    }

    private fun leaveForeground() {
        applyForeground(null, System.currentTimeMillis())
    }

    private fun persistAppSwitch(eventType: String, pkg: String, timestamp: Long) {
        StudyLog.record(
            this,
            EventEntity.MODULE_PHONE,
            eventType,
            packageName = pkg,
            timestamp = timestamp
        )
    }

    private fun persistPhone(eventType: String, pkg: String, timestamp: Long) {
        val pid = Prefs.participantId(this)
        if (pid.isNotBlank() && eventType in EventRecord.ALLOWED_TYPES) {
            EventLive.record(
                EventRecord(
                    timestamp = timestamp,
                    eventType = eventType,
                    participantId = pid,
                    appPackage = pkg
                )
            )
        }
        StudyLog.record(
            this,
            EventEntity.MODULE_PHONE,
            eventType,
            packageName = pkg,
            timestamp = timestamp
        )
    }

    private fun enqueueTyped(timestamp: Long, eventType: String, pkg: String) {
        enqueue(
            EventRecord(
                timestamp = timestamp,
                eventType = eventType,
                participantId = Prefs.participantId(this),
                appPackage = pkg
            )
        )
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
        leaveForeground()
    }

    override fun onDestroy() {
        try {
            unregisterReceiver(screenOffReceiver)
        } catch (_: Exception) {
            // already unregistered
        }
        clipboardManager?.removePrimaryClipChangedListener(clipboardListener)
        clipboardManager = null
        leaveForeground()
        if (instance === this) instance = null
        super.onDestroy()
    }

    companion object {
        const val ACTION_PAUSE_LOGGING = "research.llmtiming.android.PAUSE_LOGGING"
        private const val TAP_DEBOUNCE_MS = 50L
        private const val SCROLL_DEBOUNCE_MS = 250L
        private const val CLIP_DEBOUNCE_MS = 400L

        @Volatile
        private var instance: TimingAccessibilityService? = null

        fun onCollectorUiShown() {
            instance?.leaveForeground()
        }
    }
}
