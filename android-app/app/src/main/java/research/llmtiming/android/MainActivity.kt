package research.llmtiming.android

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import research.llmtiming.android.databinding.ActivityMainBinding
import research.llmtiming.android.local.EventEntity
import research.llmtiming.android.study.LanguagePicker
import research.llmtiming.android.sync.UploadScheduler

class MainActivity : AppCompatActivity() {
    private lateinit var binding: ActivityMainBinding
    private var pollJob: Job? = null
    private var lastFingerprint: String? = null

    private val notificationPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { refreshStatus() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.buttonLanguage.setOnClickListener { LanguagePicker.show(this) }

        if (Build.VERSION.SDK_INT >= 33) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        bindParticipant()
        binding.buttonSaveParticipant.setOnClickListener { saveParticipant() }
        binding.buttonOpenAccessibility.setOnClickListener { openAccessibilitySettings() }
        binding.buttonBattery.setOnClickListener { requestBatteryExclusion() }
        binding.switchLogging.setOnCheckedChangeListener { _, checked -> onLoggingToggled(checked) }
        binding.buttonRefreshLog.setOnClickListener { refreshLog() }
        binding.buttonUploadNow.setOnClickListener {
            UploadScheduler.enqueueNow(this)
            Toast.makeText(this, R.string.upload_queued, Toast.LENGTH_SHORT).show()
            refreshLog()
        }
    }

    override fun onStart() {
        super.onStart()
        pollJob = lifecycleScope.launch {
            while (isActive) {
                refreshStatus()
                refreshLog()
                delay(2_000)
            }
        }
    }

    override fun onStop() {
        pollJob?.cancel()
        pollJob = null
        super.onStop()
    }

    private fun bindParticipant() {
        val id = Prefs.participantId(this)
        binding.inputParticipant.setText(id)
        val locked = Prefs.isParticipantLocked(this)
        binding.inputParticipant.isEnabled = !locked
        binding.buttonSaveParticipant.isEnabled = !locked
        binding.labelParticipantLock.text = if (locked) {
            getString(R.string.participant_locked)
        } else {
            getString(R.string.participant_unlocked)
        }
    }

    private fun saveParticipant() {
        val id = binding.inputParticipant.text?.toString()?.trim().orEmpty()
        if (id.isEmpty()) {
            Toast.makeText(this, R.string.participant_required, Toast.LENGTH_SHORT).show()
            return
        }
        Prefs.setParticipantId(this, id)
        bindParticipant()
        Toast.makeText(this, R.string.participant_saved, Toast.LENGTH_SHORT).show()
    }

    private fun onLoggingToggled(checked: Boolean) {
        if (checked) {
            if (!DeviceStatus.isAccessibilityEnabled(this)) {
                binding.switchLogging.isChecked = false
                Toast.makeText(this, R.string.enable_accessibility_first, Toast.LENGTH_LONG).show()
                return
            }
            if (Prefs.participantId(this).isBlank()) {
                binding.switchLogging.isChecked = false
                Toast.makeText(this, R.string.participant_required, Toast.LENGTH_LONG).show()
                return
            }
            Prefs.setLoggingEnabled(this, true)
        } else {
            Prefs.setLoggingEnabled(this, false)
            sendBroadcast(
                Intent(TimingAccessibilityService.ACTION_PAUSE_LOGGING).setPackage(packageName)
            )
        }
        refreshStatus()
        refreshLog()
    }

    private fun refreshStatus() {
        val a11y = DeviceStatus.isAccessibilityEnabled(this)
        val logging = Prefs.isLoggingEnabled(this) && a11y
        val batteryOk = DeviceStatus.isIgnoringBatteryOptimizations(this)

        binding.labelLoggingStatus.text = if (logging) {
            getString(R.string.logging_active)
        } else {
            getString(R.string.logging_not_enabled)
        }
        binding.labelLoggingStatus.setTextColor(
            ContextCompat.getColor(this, if (logging) R.color.ok else R.color.primary_dark)
        )
        binding.labelAccessibilityStatus.text = if (a11y) {
            getString(R.string.accessibility_on)
        } else {
            getString(R.string.accessibility_off)
        }
        binding.labelBatteryStatus.text = if (batteryOk) {
            getString(R.string.battery_ok)
        } else {
            getString(R.string.battery_warn)
        }
        binding.labelBatteryStatus.setTextColor(
            ContextCompat.getColor(this, if (batteryOk) R.color.ok else R.color.warning)
        )
        binding.switchLogging.setOnCheckedChangeListener(null)
        binding.switchLogging.isChecked = Prefs.isLoggingEnabled(this)
        binding.switchLogging.setOnCheckedChangeListener { _, checked -> onLoggingToggled(checked) }

        if (Prefs.isLoggingEnabled(this) && !a11y) {
            binding.labelLoggingStatus.text = getString(R.string.logging_service_lost)
            binding.labelLoggingStatus.setTextColor(ContextCompat.getColor(this, R.color.warning))
        }
    }

    private fun refreshLog() {
        lifecycleScope.launch {
            val dao = (application as TimingApp).database.eventDao()
            val pending = dao.pendingCount()
            val total = dao.totalCount()
            val events = dao.recent(80).filter { it.module == EventEntity.MODULE_LLM }
            val fingerprint = events.joinToString { "${it.id}:${it.uploaded}" }
            binding.labelLogSummary.text = getString(R.string.log_summary, total, pending)
            val rows = events.map { it.toTimingEvent() }
            val counts = EventLog.counts(rows)
            binding.labelCountOpened.text = getString(R.string.count_opened, counts.sessionStart)
            binding.labelCountLeft.text = getString(R.string.count_left, counts.sessionEnd)
            binding.labelCountTyping.text = getString(R.string.count_typing, counts.textChange)
            binding.labelCountDeletes.text = getString(R.string.count_deletes, counts.textDelete)
            updateMixBar(counts)
            if (fingerprint == lastFingerprint) return@launch
            lastFingerprint = fingerprint
            renderEvents(rows)
        }
    }

    private fun updateMixBar(counts: EventLog.Counts) {
        val total = counts.total
        if (total == 0) {
            binding.barMix.visibility = View.GONE
            return
        }
        binding.barMix.visibility = View.VISIBLE
        fun weight(view: View, n: Int) {
            val params = view.layoutParams as LinearLayout.LayoutParams
            params.weight = n.toFloat()
            params.width = 0
            view.layoutParams = params
            view.visibility = if (n > 0) View.VISIBLE else View.GONE
        }
        weight(binding.barOpened, counts.sessionStart)
        weight(binding.barLeft, counts.sessionEnd)
        weight(binding.barTyping, counts.textChange)
        weight(binding.barDeletes, counts.textDelete)
    }

    private fun renderEvents(events: List<EventLog.TimingEvent>) {
        binding.containerEvents.removeAllViews()
        binding.labelEventsEmpty.visibility = if (events.isEmpty()) View.VISIBLE else View.GONE
        for (session in EventLog.sessionsNewestFirst(events)) {
            val header = layoutInflater.inflate(R.layout.item_session, binding.containerEvents, false)
            val headerView = header.findViewById<TextView>(R.id.labelSessionHeader)
            val app = Allowlist.displayName(session.appPackage)
            headerView.text = if (session.endMs != null && session.startMs != null) {
                getString(
                    R.string.session_closed,
                    app,
                    EventDisplay.formatTimeShort(session.startMs),
                    EventDisplay.formatTimeShort(session.endMs),
                    session.typingCount,
                    session.deleteCount,
                    formatSessionDuration(session.durationMs ?: 0)
                )
            } else {
                getString(
                    R.string.session_open,
                    app,
                    session.startMs?.let { EventDisplay.formatTimeShort(it) } ?: "—",
                    session.typingCount,
                    session.deleteCount
                )
            }
            binding.containerEvents.addView(header)
            for (event in session.events) {
                binding.containerEvents.addView(eventRow(event))
            }
        }
    }

    private fun eventRow(event: EventLog.TimingEvent): View {
        val row = layoutInflater.inflate(R.layout.item_event, binding.containerEvents, false)
        val json = EventLog.toStoredJson(event)
        row.findViewById<View>(R.id.stripeType).setBackgroundColor(
            ContextCompat.getColor(this, EventDisplay.accentColor(event.eventType))
        )
        row.findViewById<TextView>(R.id.labelEventTitle).text =
            EventDisplay.eventTitle(this, event.eventType)
        row.findViewById<TextView>(R.id.labelEventTime).text =
            EventDisplay.formatTime(event.timestamp)
        row.findViewById<TextView>(R.id.labelEventUpload).text =
            EventDisplay.uploadLabel(this, event.uploaded)
        row.findViewById<TextView>(R.id.labelEventJson).text = json
        row.setOnLongClickListener {
            val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText("timing_event", json))
            Toast.makeText(this, R.string.copied_json, Toast.LENGTH_SHORT).show()
            true
        }
        return row
    }

    private fun formatSessionDuration(durationMs: Long): String {
        val seconds = (durationMs / 1000).coerceAtLeast(0)
        val minutes = seconds / 60
        val remainder = seconds % 60
        return if (minutes > 0) {
            getString(R.string.duration_minutes_seconds, minutes, remainder)
        } else {
            getString(R.string.duration_seconds, seconds)
        }
    }

    private fun EventEntity.toTimingEvent(): EventLog.TimingEvent = EventLog.TimingEvent(
        timestamp = timestamp,
        eventType = eventType,
        participantId = participantId,
        platform = platform,
        appPackage = appPackage,
        uploaded = uploaded
    )

    private fun openAccessibilitySettings() {
        startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
    }

    private fun requestBatteryExclusion() {
        val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
            data = Uri.parse("package:$packageName")
        }
        try {
            startActivity(intent)
        } catch (_: Exception) {
            startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        }
    }
}
