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
import research.llmtiming.android.local.EventStore
import research.llmtiming.android.study.InteractionLive
import research.llmtiming.android.study.SessionLive
import research.llmtiming.android.study.StudyLog
import research.llmtiming.android.sync.UploadScheduler

/**
 * OS-level observer for allowlisted AI apps and social apps.
 *
 * Never reads view text, clipboard text, screenshots, coordinates, or window
 * content. The metadata XML sets canRetrieveWindowContent=false.
 */
class TimingAccessibilityService : AccessibilityService() {

    private var activePackage: String? = null
    private var snsPackage: String? = null
    private var lastTypingTimestamp: Long = 0
    private var lastDeleteTimestamp: Long = 0
    private var lastPasteTimestamp: Long = 0
    private var lastTapTimestamp: Long = 0
    private var lastScrollTimestamp: Long = 0
    private var lastClipboardChangeAt: Long = 0
    private var llmSessionPersisted: Boolean = false
    private var imePackages: Set<String> = emptySet()
    private lateinit var store: EventStore
    private var clipboardManager: ClipboardManager? = null

    private val screenOffReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    endSessionIfNeeded("screen_off")
                    endSnsForeground()
                }
                ACTION_PAUSE_LOGGING -> {
                    endSessionIfNeeded("user_pause")
                    endSnsForeground()
                }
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
            val llmPkg = activePackage
            val socialPkg = snsPackage
            when {
                llmPkg != null -> recordTypingTimestamp(llmPkg, event)
                socialPkg != null -> recordSnsPasteOnly(socialPkg, event)
            }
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

        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return

        when {
            Allowlist.contains(pkg) -> {
                endSnsForeground()
                onWindowStateChanged(pkg, event)
            }
            SocialAllowlist.contains(pkg) -> {
                endSessionIfNeeded("left_allowlist")
                onSnsWindow(pkg, event)
            }
            else -> {
                endSessionIfNeeded("left_allowlist")
                endSnsForeground()
            }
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

    private fun onWindowStateChanged(pkg: String, event: AccessibilityEvent) {
        if (pkg == activePackage) return
        endSessionIfNeeded("package_changed")
        startSession(pkg, wallClock(event))
    }

    private fun onSnsWindow(pkg: String, event: AccessibilityEvent) {
        if (pkg == snsPackage) return
        endSnsForeground()
        snsPackage = pkg
        SessionLive.startSns(pkg, wallClock(event))
    }

    private fun recordTypingTimestamp(sessionPkg: String, event: AccessibilityEvent) {
        // PRIVACY: AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED includes typed
        // characters in getText()/getBeforeText(). Do not call those methods,
        // do not stringify the event, and do not log CharSequence fields.
        // Only the event time is used, plus integer removedCount/addedCount
        // to tell a backspace from other text-field changes. Never read a
        // key code. Accidental content capture in a future edit of this
        // line is the highest-risk bug in this codebase.
        val timestamp = wallClock(event)
        val recordedType = TypingSignals.recordedEventType(
            event.eventType,
            event.removedCount,
            event.addedCount,
            TypingSignals.clipboardChangedRecently(timestamp, lastClipboardChangeAt)
        )
        when (recordedType) {
            EventRecord.TEXT_DELETE -> {
                if (!CollectFlags.active(this, CollectItem.PHONE_TYPO)) return
                if (timestamp - lastDeleteTimestamp < 40) return
                lastDeleteTimestamp = timestamp
            }
            EventRecord.CLIPBOARD_PASTE -> {
                if (!CollectFlags.active(this, CollectItem.PHONE_COPY_PASTE)) return
                if (timestamp - lastPasteTimestamp < 40) return
                lastPasteTimestamp = timestamp
            }
            else -> {
                if (!CollectFlags.llmTyping(this)) return
                if (timestamp - lastTypingTimestamp < 40) return
                lastTypingTimestamp = timestamp
            }
        }

        enqueue(
            EventRecord(
                timestamp = timestamp,
                eventType = recordedType,
                participantId = Prefs.participantId(this),
                appPackage = sessionPkg
            )
        )
    }

    private fun recordSnsPasteOnly(sessionPkg: String, event: AccessibilityEvent) {
        val timestamp = wallClock(event)
        if (!TypingSignals.isPaste(
                event.eventType,
                event.addedCount,
                TypingSignals.clipboardChangedRecently(timestamp, lastClipboardChangeAt)
            )
        ) {
            return
        }
        if (!CollectFlags.active(this, CollectItem.PHONE_COPY_PASTE)) return
        if (timestamp - lastPasteTimestamp < 40) return
        lastPasteTimestamp = timestamp
        InteractionLive.record("sns", InteractionLive.PASTE, timestamp)
        StudyLog.record(
            this,
            "sns",
            InteractionLive.PASTE,
            packageName = sessionPkg,
            timestamp = timestamp
        )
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
        // The listener only tells us that the clipboard changed.
        if (!Prefs.isLoggingEnabled(this)) return
        if (Prefs.participantId(this).isBlank()) return
        val timestamp = System.currentTimeMillis()
        lastClipboardChangeAt = timestamp
        if (!CollectFlags.active(this, CollectItem.PHONE_COPY_PASTE)) return
        val llmPkg = activePackage
        val socialPkg = snsPackage
        when {
            llmPkg != null -> enqueueTyped(timestamp, EventRecord.CLIPBOARD_COPY, llmPkg)
            socialPkg != null -> {
                InteractionLive.record("sns", InteractionLive.COPY, timestamp)
                StudyLog.record(
                    this,
                    "sns",
                    InteractionLive.COPY,
                    packageName = socialPkg,
                    timestamp = timestamp
                )
            }
        }
    }

    private fun startSession(pkg: String, timestamp: Long) {
        activePackage = pkg
        SessionLive.startLlm(pkg, timestamp)
        if (!CollectFlags.active(this, CollectItem.AI_SESSION)) {
            llmSessionPersisted = false
            return
        }
        llmSessionPersisted = true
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
        SessionLive.endLlm()
        val persist = llmSessionPersisted
        llmSessionPersisted = false
        if (!persist) return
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

    private fun endSnsForeground() {
        snsPackage = null
        SessionLive.endSns()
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
        endSessionIfNeeded("interrupt")
        endSnsForeground()
    }

    override fun onDestroy() {
        try {
            unregisterReceiver(screenOffReceiver)
        } catch (_: Exception) {
            // already unregistered
        }
        clipboardManager?.removePrimaryClipChangedListener(clipboardListener)
        clipboardManager = null
        endSessionIfNeeded("destroy")
        endSnsForeground()
        super.onDestroy()
    }

    companion object {
        const val ACTION_PAUSE_LOGGING = "research.llmtiming.android.PAUSE_LOGGING"
        private const val TAP_DEBOUNCE_MS = 50L
        private const val SCROLL_DEBOUNCE_MS = 250L
    }
}
