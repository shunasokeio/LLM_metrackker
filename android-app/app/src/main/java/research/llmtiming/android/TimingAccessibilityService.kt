package research.llmtiming.android

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.inputmethod.InputMethodManager
import research.llmtiming.android.local.EventEntity
import research.llmtiming.android.local.EventLive
import research.llmtiming.android.study.AppOpenTracker
import research.llmtiming.android.study.ExtensiveUse
import research.llmtiming.android.study.ForegroundApps
import research.llmtiming.android.study.MaiaFollowup
import research.llmtiming.android.study.MaiaSchedule
import research.llmtiming.android.study.InteractionLive
import research.llmtiming.android.study.PhoneForeground
import research.llmtiming.android.study.PhoneNoise
import research.llmtiming.android.study.StudyLog
import research.llmtiming.android.study.TrackingNotifier
import research.llmtiming.android.study.WindowStateFilter

/**
 * OS-level observer for phone-wide timing events.
 *
 * Never reads view text, clipboard text, screenshots, coordinates, or window
 * content. The metadata XML sets canRetrieveWindowContent=false.
 *
 * A 1×1 invisible overlay reports that a finger went down somewhere (see
 * ScreenTouch). Its MotionEvent coordinates are never read.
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
    private var lastAppClickAt: Long = 0

    // Raw event times (before flags/debounce) that explain a touch-down.
    private var lastClickEventAt: Long = 0
    private var lastScrollEventAt: Long = 0
    private var lastTextEventAt: Long = 0
    private var lastWindowEventAt: Long = 0
    private var pendingTouchAt: Long = 0
    private var touchSeq: Long = 0
    private var screenTapSeq: Long = -1
    private var touchView: View? = null
    private var lastActiveAppWindowId: Int? = null
    private var pendingSwitchAt: Long = 0
    private val handler = Handler(Looper.getMainLooper())
    private val touchCheck = Runnable { settleTouch() }
    private val switchCheck = Runnable { checkQuickSwitch(final = false) }
    private val switchRecheck = Runnable { checkQuickSwitch(final = true) }
    private val extensiveCheck = Runnable { maybeExtensive(System.currentTimeMillis()) }
    private var imePackages: Set<String> = emptySet()
    private var lastAppPkg: String? = null
    /** Start of the current run of LLM / social apps in the foreground; 0 = none. */
    private var extensiveRunStart: Long = 0L
    private var suppressCopyUntil: Long = 0L
    private val appOpens = AppOpenTracker()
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
        imePackages = installedImePackages()
        serviceInfo = serviceInfo.apply {
            eventTypes = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED or
                AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED or
                AccessibilityEvent.TYPE_NOTIFICATION_STATE_CHANGED or
                AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED or
                AccessibilityEvent.TYPE_VIEW_TEXT_SELECTION_CHANGED or
                AccessibilityEvent.TYPE_VIEW_CLICKED or
                AccessibilityEvent.TYPE_VIEW_LONG_CLICKED or
                AccessibilityEvent.TYPE_VIEW_CONTEXT_CLICKED or
                AccessibilityEvent.TYPE_VIEW_SCROLLED or
                AccessibilityEvent.TYPE_ANNOUNCEMENT or
                AccessibilityEvent.TYPE_WINDOWS_CHANGED
            flags = flags or
                AccessibilityServiceInfo.FLAG_INCLUDE_NOT_IMPORTANT_VIEWS or
                AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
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
        attachTouchWatcher()
        instance = this
        TrackingNotifier.update(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        if (!Prefs.isLoggingEnabled(this)) return
        if (Prefs.participantId(this).isBlank()) return

        if (event.eventType == AccessibilityEvent.TYPE_WINDOWS_CHANGED) {
            onWindowsChanged(wallClock(event))
            return
        }

        val rawPkg = event.packageName?.toString() ?: return
        val className = event.className?.toString().orEmpty()
        val at = wallClock(event)
        val pkg = resolvePackage(rawPkg, className, event.eventType, at)
        markTouchExplanation(event.eventType, at)
        // Follow-up first: the toolbar "Copy" tap must not count as its own gesture.
        val gestureRecently = CopySignals.armed(at, lastCopyGestureAt, lastAppClickAt)
        if (CopySignals.isCopyFollowUp(pkg, className, event.eventType, gestureRecently) ||
            CopySignals.isCopyAction(event.action)
        ) {
            recordCopy()
            lastCopyGestureAt = 0L
            lastAppClickAt = 0L
        } else if (recordedApp(pkg) != null) {
            // Only gestures in a real app; taps in system UI or home are not copies.
            if (CopySignals.isCopyGesture(event.eventType)) lastCopyGestureAt = at
            if (event.eventType == AccessibilityEvent.TYPE_VIEW_CLICKED) lastAppClickAt = at
        }
        if (event.eventType == AccessibilityEvent.TYPE_ANNOUNCEMENT) {
            maybeExtensive(at)
            return
        }
        if (CopySignals.isPasteAction(event.action)) {
            recordPaste()
        }
        val next = PhoneForeground.next(pkg, lastAppPkg, packageName, imePackages)
        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
            !CopySignals.isClipboardUi(pkg, className)
        ) {
            if (WindowStateFilter.shouldRecord(event.windowId, windowSnapshots())) {
                applyForeground(next, at)
            }
        } else if (next != null) {
            lastAppPkg = next
        }

        // Soft keyboards often emit TEXT_CHANGED with the IME package.
        // Attribute copy/paste/delete to the last real app. Never read text.
        if (isTypingSignal(event.eventType)) {
            recordTextSignal(event)
            maybeExtensive(at)
            return
        }

        if (OverlayPackages.isOverlay(pkg, imePackages)) {
            maybeExtensive(at)
            return
        }

        if (isTapSignal(event.eventType)) {
            recordTap(pkg, event)
            maybeExtensive(at)
            return
        }
        if (event.eventType == AccessibilityEvent.TYPE_VIEW_SCROLLED) {
            recordScroll(pkg, event)
            maybeExtensive(at)
            return
        }
        maybeExtensive(at)
    }

    private fun isTypingSignal(eventType: Int): Boolean {
        return eventType == AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED ||
            eventType == AccessibilityEvent.TYPE_VIEW_TEXT_SELECTION_CHANGED
    }

    private fun isTapSignal(eventType: Int): Boolean {
        return eventType == AccessibilityEvent.TYPE_VIEW_CLICKED ||
            eventType == AccessibilityEvent.TYPE_VIEW_LONG_CLICKED ||
            eventType == AccessibilityEvent.TYPE_VIEW_CONTEXT_CLICKED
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
        val pkg = recordedApp(eventPkg) ?: return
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
                if (!CollectFlags.active(this, CollectItem.TEXT)) return
                if (timestamp - lastDeleteTimestamp < 40) return
                lastDeleteTimestamp = timestamp
                persistPhone(EventRecord.TEXT_DELETE, pkg, timestamp)
            }
            EventRecord.CLIPBOARD_PASTE -> {
                recordPaste(pkg, timestamp)
            }
            else -> {
                if (!CollectFlags.active(this, CollectItem.TEXT)) return
                if (timestamp - lastTypingTimestamp < 40) return
                lastTypingTimestamp = timestamp
                persistPhone(recordedType, pkg, timestamp)
            }
        }
    }

    private fun recordTap(pkg: String, event: AccessibilityEvent) {
        // PRIVACY: do not read coordinates, view ids, class name, or
        // labeled controls. Package name and event time only.
        val timestamp = wallClock(event)
        if (!CollectFlags.active(this, CollectItem.CLICKS)) return
        val app = recordedApp(pkg) ?: return
        // This touch already became a plain screen tap; do not count it twice.
        if (screenTapSeq == touchSeq) return
        if (timestamp - lastTapTimestamp < TAP_DEBOUNCE_MS) return
        lastTapTimestamp = timestamp
        val type = if (event.eventType == AccessibilityEvent.TYPE_VIEW_LONG_CLICKED ||
            event.eventType == AccessibilityEvent.TYPE_VIEW_CONTEXT_CLICKED
        ) {
            EventRecord.LONG_PRESS
        } else {
            EventRecord.TAP
        }
        persistPhone(type, app, timestamp)
        if (SocialAllowlist.contains(app)) {
            InteractionLive.record("sns", InteractionLive.TAP, timestamp)
        }
    }

    private fun recordScroll(pkg: String, event: AccessibilityEvent) {
        // PRIVACY: do not read scroll offsets or any view text.
        val timestamp = wallClock(event)
        if (!CollectFlags.active(this, CollectItem.SCROLLS)) return
        val app = recordedApp(pkg) ?: return
        if (timestamp - lastScrollTimestamp < SCROLL_DEBOUNCE_MS) return
        lastScrollTimestamp = timestamp
        persistPhone(EventRecord.SCROLL, app, timestamp)
        if (SocialAllowlist.contains(app)) {
            InteractionLive.record("sns", InteractionLive.SCROLL, timestamp)
        }
    }

    private fun markTouchExplanation(eventType: Int, at: Long) {
        when (eventType) {
            AccessibilityEvent.TYPE_VIEW_CLICKED,
            AccessibilityEvent.TYPE_VIEW_LONG_CLICKED,
            AccessibilityEvent.TYPE_VIEW_CONTEXT_CLICKED -> lastClickEventAt = at
            AccessibilityEvent.TYPE_VIEW_SCROLLED -> lastScrollEventAt = at
            AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED,
            AccessibilityEvent.TYPE_VIEW_TEXT_SELECTION_CHANGED -> lastTextEventAt = at
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> lastWindowEventAt = at
        }
    }

    /** Invisible 1×1 overlay; only ACTION_OUTSIDE is used, never its coordinates. */
    @SuppressLint("ClickableViewAccessibility") // not a control; nothing to click
    private fun attachTouchWatcher() {
        if (touchView != null) return
        val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val view = View(this)
        view.setOnTouchListener { _, motion ->
            // PRIVACY: do not read motion.x / motion.y / raw coordinates.
            if (motion.actionMasked == MotionEvent.ACTION_OUTSIDE) onScreenTouch()
            false
        }
        val params = WindowManager.LayoutParams(
            1,
            1,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.START }
        try {
            wm.addView(view, params)
            touchView = view
        } catch (_: Exception) {
            // Without the overlay, only taps on buttons are recorded.
        }
    }

    private fun detachTouchWatcher() {
        val view = touchView ?: return
        touchView = null
        try {
            (getSystemService(Context.WINDOW_SERVICE) as WindowManager).removeView(view)
        } catch (_: Exception) {
            // already removed
        }
    }

    private fun onScreenTouch() {
        touchSeq++
        if (!Prefs.isLoggingEnabled(this)) return
        if (!CollectFlags.active(this, CollectItem.CLICKS)) return
        pendingTouchAt = System.currentTimeMillis()
        handler.removeCallbacks(touchCheck)
        handler.postDelayed(touchCheck, ScreenTouch.SETTLE_MS)
    }

    private fun settleTouch() {
        val touchAt = pendingTouchAt
        pendingTouchAt = 0L
        if (!ScreenTouch.isPlainTap(
                touchAt,
                lastClickEventAt,
                lastScrollEventAt,
                lastTextEventAt,
                lastWindowEventAt
            )
        ) {
            return
        }
        if (Prefs.participantId(this).isBlank()) return
        if (!CollectFlags.active(this, CollectItem.CLICKS)) return
        val app = lastAppPkg ?: return
        if (app == packageName) return
        if (touchAt - lastTapTimestamp < TAP_DEBOUNCE_MS) return
        lastTapTimestamp = touchAt
        screenTapSeq = touchSeq
        persistPhone(EventRecord.TAP, app, touchAt)
        if (SocialAllowlist.contains(app)) {
            InteractionLive.record("sns", InteractionLive.TAP, touchAt)
        }
    }

    /**
     * Quick switch (swipe along the bottom bar) often changes the active
     * window without a WINDOW_STATE_CHANGED event. Ask usage stats which app
     * resumed; the package name never comes from window content.
     */
    private fun onWindowsChanged(at: Long) {
        val active = WindowStateFilter.activeApplicationId(windowSnapshots()) ?: return
        if (active == lastActiveAppWindowId) return
        lastActiveAppWindowId = active
        lastWindowEventAt = at
        pendingSwitchAt = at
        handler.removeCallbacks(switchCheck)
        handler.removeCallbacks(switchRecheck)
        handler.postDelayed(switchCheck, SWITCH_CHECK_MS)
        handler.postDelayed(switchRecheck, SWITCH_RECHECK_MS)
    }

    private fun checkQuickSwitch(final: Boolean) {
        val at = pendingSwitchAt
        if (at <= 0L) return
        if (!Prefs.isLoggingEnabled(this)) return
        val now = System.currentTimeMillis()
        val pkg = ForegroundApps.latest(this, now) ?: return
        val next = PhoneForeground.next(pkg, lastAppPkg, packageName, imePackages) ?: return
        if (final) pendingSwitchAt = 0L
        if (next == appOpens.openPkg) return
        applyForeground(next, at)
    }

    private fun onClipboardChanged() {
        // PRIVACY: never read clipboard contents or coerce them to text.
        val now = System.currentTimeMillis()
        lastClipboardChangeAt = now
        if (now < suppressCopyUntil) return
        recordCopy()
    }

    private fun recordCopy(
        pkg: String? = lastAppPkg,
        timestamp: Long = System.currentTimeMillis()
    ) {
        if (!CollectFlags.active(this, CollectItem.COPY_PASTE)) return
        val app = pkg ?: return
        if (app == packageName) return
        lastClipboardChangeAt = timestamp
        // One copy can show several signs (overlay window + announcement).
        if (lastCopyTimestamp > 0L && timestamp - lastCopyTimestamp < COPY_DEBOUNCE_MS) return
        lastCopyTimestamp = timestamp
        persistPhone(EventRecord.CLIPBOARD_COPY, app, timestamp)
        if (SocialAllowlist.contains(app)) {
            InteractionLive.record("sns", InteractionLive.COPY, timestamp)
        }
    }

    private fun recordPaste(pkg: String? = lastAppPkg, timestamp: Long = System.currentTimeMillis()) {
        if (!CollectFlags.active(this, CollectItem.COPY_PASTE)) return
        val app = pkg ?: return
        if (app == packageName) return
        if (timestamp - lastPasteTimestamp < CLIP_DEBOUNCE_MS) return
        lastPasteTimestamp = timestamp
        suppressCopyUntil = timestamp + 1_500L
        persistPhone(EventRecord.CLIPBOARD_PASTE, app, timestamp)
        if (SocialAllowlist.contains(app)) {
            InteractionLive.record("sns", InteractionLive.PASTE, timestamp)
        }
    }

    private fun applyForeground(next: String?, at: Long) {
        if (next == null) {
            appOpens.onHome()
            lastAppPkg = appOpens.openPkg
            endExtensiveRun()
            return
        }
        val opened = appOpens.onResumed(next, at) ?: return
        lastAppPkg = appOpens.openPkg
        onExtensiveForeground(opened.packageName, at)
        if (!CollectFlags.active(this, CollectItem.APP_OPEN)) return
        persistAppSwitch("app_open", opened.packageName, opened.at)
    }

    private fun resolvePackage(pkg: String, className: String, eventType: Int, at: Long): String {
        if (eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return pkg
        if (CopySignals.isClipboardUi(pkg, className)) return pkg
        if (!PhoneNoise.ignore(pkg)) return pkg
        return ForegroundApps.latest(this, at) ?: pkg
    }

    /** A qualifying app keeps (or starts) the run; any other app ends it. */
    private fun onExtensiveForeground(pkg: String, at: Long) {
        if (!ExtensiveUse.qualifies(pkg)) {
            endExtensiveRun()
            return
        }
        if (extensiveRunStart <= 0L) extensiveRunStart = at
        scheduleExtensiveCheck()
    }

    private fun endExtensiveRun() {
        extensiveRunStart = 0L
        handler.removeCallbacks(extensiveCheck)
    }

    /** A timer, so the prompt fires on time even when no accessibility event arrives. */
    private fun scheduleExtensiveCheck() {
        handler.removeCallbacks(extensiveCheck)
        val now = System.currentTimeMillis()
        val at = ExtensiveUse.nextCheckAt(
            extensiveRunStart,
            MaiaFollowup.hourAvailable(this, now),
            MaiaSchedule.nextHourStart(now)
        ) ?: return
        val delay = (at - now).coerceAtLeast(0L) + EXTENSIVE_TIMER_SLACK_MS
        handler.postDelayed(extensiveCheck, delay)
    }

    private fun maybeExtensive(now: Long) {
        val start = extensiveRunStart
        if (start <= 0L) return
        val pkg = lastAppPkg
        if (!ExtensiveUse.qualifies(pkg)) {
            endExtensiveRun()
            return
        }
        if (!Prefs.isLoggingEnabled(this)) return
        if (!ExtensiveUse.isDue(now, start)) return
        if (MaiaFollowup.onExtensiveUse(this, pkg!!, now - start, now)) {
            extensiveRunStart = now // a later hour needs a new 5-minute run
        }
        scheduleExtensiveCheck()
    }

    private fun leaveForeground() {
        appOpens.onHome()
        lastAppPkg = appOpens.openPkg
        endExtensiveRun()
    }

    @Suppress("DEPRECATION")
    private fun windowSnapshots(): List<WindowStateFilter.Snapshot> {
        val windows = windows ?: return emptyList()
        return try {
            windows.map { WindowStateFilter.Snapshot(it.id, it.type, it.isActive, it.layer) }
        } finally {
            if (Build.VERSION.SDK_INT < 33) {
                for (window in windows) {
                    try {
                        window.recycle()
                    } catch (_: Exception) {
                        // already recycled
                    }
                }
            }
        }
    }

    private fun recordedApp(pkg: String): String? {
        if (pkg == packageName) return null
        if (PhoneForeground.next(pkg, lastAppPkg, packageName, imePackages) == null) return null
        val app = PhoneForeground.attribute(pkg, lastAppPkg, imePackages) ?: return null
        if (app == packageName) return null
        return app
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
        handler.removeCallbacksAndMessages(null)
        detachTouchWatcher()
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
        private const val COPY_DEBOUNCE_MS = 1_500L
        private const val SWITCH_CHECK_MS = 400L
        private const val SWITCH_RECHECK_MS = 1_500L
        private const val EXTENSIVE_TIMER_SLACK_MS = 1_000L

        @Volatile
        private var instance: TimingAccessibilityService? = null

        fun isRunning(): Boolean = instance != null

        fun onCollectorUiShown() = Unit
    }
}
