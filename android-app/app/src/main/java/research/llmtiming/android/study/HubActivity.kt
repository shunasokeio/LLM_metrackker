package research.llmtiming.android.study

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.LinearLayout
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import research.llmtiming.android.DeviceStatus
import research.llmtiming.android.EventDisplay
import research.llmtiming.android.EventLog
import research.llmtiming.android.EventRecord
import research.llmtiming.android.Prefs
import research.llmtiming.android.R
import research.llmtiming.android.TimingAccessibilityService
import research.llmtiming.android.TimingApp
import research.llmtiming.android.databinding.ActivityHubBinding
import research.llmtiming.android.local.EventEntity
import research.llmtiming.android.sync.UploadScheduler

class HubActivity : AppCompatActivity() {
    private lateinit var binding: ActivityHubBinding

    private val notificationPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityHubBinding.inflate(layoutInflater)
        setContentView(binding.root)
        if (Build.VERSION.SDK_INT >= 33) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        HeartbeatNotifications.schedule(this)
        binding.labelStudyTitle.text = ExperimentConfig.STUDY_TITLE
        binding.buttonHeartbeat.setOnClickListener {
            startActivity(Intent(this, HeartbeatActivity::class.java))
        }
        binding.buttonUsageAccess.setOnClickListener {
            startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
        }
        binding.buttonOpenAccessibility.setOnClickListener {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
        binding.buttonBattery.setOnClickListener { requestBatteryExclusion() }
        binding.buttonNotifyNow.setOnClickListener {
            HeartbeatNotifications.notify(this)
            Toast.makeText(this, R.string.hub_notify_sent, Toast.LENGTH_SHORT).show()
        }
        binding.buttonSeedDemo.setOnClickListener { seedDemo() }
        binding.buttonUploadNow.setOnClickListener {
            UploadScheduler.enqueueNow(this)
            Toast.makeText(this, R.string.upload_queued, Toast.LENGTH_SHORT).show()
        }
        binding.switchReminders.isChecked = Prefs.remindersEnabled(this)
        binding.switchReminders.setOnCheckedChangeListener { _, checked ->
            Prefs.setRemindersEnabled(this, checked)
            if (checked) HeartbeatNotifications.schedule(this)
        }
        binding.switchLogging.setOnCheckedChangeListener { _, checked -> onLoggingToggled(checked) }
        PhoneUsageReceiver.register(this)
        lifecycleScope.launch {
            while (isActive) {
                refresh()
                delay(2_000)
            }
        }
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
        refresh()
    }

    private fun refresh() {
        lifecycleScope.launch {
            val db = (application as TimingApp).database
            val a11y = DeviceStatus.isAccessibilityEnabled(this@HubActivity)
            val usage = UsageSampler.hasUsageAccess(this@HubActivity)
            val batteryOk = DeviceStatus.isIgnoringBatteryOptimizations(this@HubActivity)
            val logging = Prefs.isLoggingEnabled(this@HubActivity) && a11y
            val pid = Prefs.participantId(this@HubActivity).ifBlank { "—" }

            binding.labelParticipant.text = getString(R.string.hub_participant, pid)
            binding.labelSetupStatus.text = getString(
                R.string.hub_setup_status,
                if (a11y) getString(R.string.hub_on) else getString(R.string.hub_off),
                if (usage) getString(R.string.hub_on) else getString(R.string.hub_off),
                if (batteryOk) getString(R.string.hub_battery_ok) else getString(R.string.hub_battery_restricted)
            )

            binding.labelLlmStatus.text = when {
                logging -> getString(R.string.logging_active)
                Prefs.isLoggingEnabled(this@HubActivity) && !a11y -> getString(R.string.logging_service_lost)
                else -> getString(R.string.logging_not_enabled)
            }
            binding.labelLlmStatus.setTextColor(
                ContextCompat.getColor(
                    this@HubActivity,
                    if (logging) R.color.ok else R.color.primary_dark
                )
            )
            binding.switchLogging.setOnCheckedChangeListener(null)
            binding.switchLogging.isChecked = Prefs.isLoggingEnabled(this@HubActivity)
            binding.switchLogging.setOnCheckedChangeListener { _, checked -> onLoggingToggled(checked) }

            val opened = db.eventDao().countType(EventRecord.SESSION_START)
            val left = db.eventDao().countType(EventRecord.SESSION_END)
            val typing = db.eventDao().countType(EventRecord.TEXT_CHANGE)
            val pending = db.eventDao().pendingCount()
            val counts = EventLog.Counts(opened, left, typing)
            binding.labelCountOpened.text = getString(R.string.count_opened, opened)
            binding.labelCountLeft.text = getString(R.string.count_left, left)
            binding.labelCountTyping.text = getString(R.string.count_typing, typing)
            updateMixBar(counts)
            binding.labelLlmUpload.text = getString(R.string.log_summary, counts.total, pending)

            val recent = db.eventDao().recent(80).map { it.toTimingEvent() }
            val lastSession = EventLog.sessionsNewestFirst(recent).firstOrNull()
            binding.labelLlmLast.text = if (lastSession == null) {
                getString(R.string.hub_llm_empty)
            } else {
                val app = AppLabels.of(lastSession.appPackage)
                val start = lastSession.startMs?.let { EventDisplay.formatTime(it) } ?: "—"
                if (lastSession.endMs != null) {
                    getString(
                        R.string.hub_llm_last_closed,
                        app,
                        start,
                        lastSession.typingCount,
                        EventLog.formatDuration(lastSession.durationMs ?: 0)
                    )
                } else {
                    getString(R.string.hub_llm_last_open, app, start, lastSession.typingCount)
                }
            }

            val now = System.currentTimeMillis()
            val since = now - 30 * 60_000L
            val liveOn = PhoneUsageLive.count(PhoneUsageLive.SCREEN_ON, since, now)
            val liveUnlock = PhoneUsageLive.count(PhoneUsageLive.UNLOCK, since, now)
            val dbOn = db.studyDao().countSince("phone", PhoneUsageLive.SCREEN_ON, since)
            val dbUnlock = db.studyDao().countSince("phone", PhoneUsageLive.UNLOCK, since)
            val snap = if (usage) {
                withContext(Dispatchers.IO) {
                    UsageRecorder.ingest(this@HubActivity)
                    UsageSampler.snapshot(this@HubActivity, since, now)
                }
            } else {
                null
            }
            val screenOn = maxOf(snap?.screenOnCount ?: 0, dbOn, liveOn)
            val unlock = maxOf(snap?.unlockCount ?: 0, dbUnlock, liveUnlock)
            val durationMs = maxOf(snap?.screenDurationMs ?: 0L, PhoneUsageLive.screenDurationMs(since, now))
            val screenMin = durationMs / 60_000L
            val screenSec = (durationMs / 1000L) % 60L
            val screenTime = if (screenMin > 0) "${screenMin}m ${screenSec}s" else "${screenSec}s"
            val dbShort = db.studyDao().countShortSessions(since, ExperimentConfig.MICRO_USAGE_MAX_MS)
            val liveBrief = PhoneUsageLive.briefScreenCount(since, now)
            val screenMicro = maxOf(snap?.screenMicroCount ?: 0, liveBrief)
            val appMicro = maxOf(snap?.microUsageCount ?: 0, dbShort)
            val micro = appMicro + screenMicro
            val top = snap?.topPackage.orEmpty()
            binding.labelPhoneSummary.text = getString(
                R.string.hub_phone_summary,
                screenOn,
                unlock,
                screenTime,
                micro,
                if (top.isBlank()) getString(R.string.hub_phone_top_unknown) else AppLabels.of(top)
            )
            if (usage) {
                binding.labelSnsSummary.text = if ((snap?.snsLaunches ?: 0) == 0) {
                    getString(R.string.hub_sns_empty)
                } else {
                    getString(R.string.hub_sns_summary, snap!!.snsLaunches, snap.snsMicroCount)
                }
            } else {
                binding.labelSnsSummary.text = getString(R.string.hub_usage_need_access)
            }

            val lastHeart = db.studyDao().latestOf("heartbeat", "trial_result")
            binding.labelHeartbeatSummary.text = if (lastHeart == null) {
                getString(R.string.hub_heart_empty)
            } else {
                val report = lastHeart.nReport ?: 0
                val real = lastHeart.nReal ?: 0
                val err = HeartbeatMath.interoceptiveError(real, report)
                val pct = if (err.isNaN()) 0.0 else err * 100.0
                val camera = lastHeart.note.contains("source=camera_ppg")
                if (camera) {
                    getString(R.string.hub_heart_last_ppg, report, real, pct)
                } else {
                    getString(R.string.hub_heart_last_sim, report, real, pct)
                }
            }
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
    }

    private fun EventEntity.toTimingEvent(): EventLog.TimingEvent = EventLog.TimingEvent(
        timestamp = timestamp,
        eventType = eventType,
        participantId = participantId,
        platform = platform,
        appPackage = appPackage,
        uploaded = uploaded
    )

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

    private fun seedDemo() {
        val ctx = this
        StudyLog.record(ctx, "phone", "screen_on", note = "demo")
        StudyLog.record(ctx, "phone", "unlock", note = "demo")
        StudyLog.record(ctx, "sns", "session_start", packageName = "com.instagram.android", note = "demo")
        StudyLog.record(ctx, "sns", "session_end", packageName = "com.instagram.android", durationMs = 4_200, note = "demo")
        val nReal = HeartbeatMath.simulatedBeats(ExperimentConfig.HEARTBEAT_TRIAL_MS)
        StudyLog.record(
            ctx,
            "heartbeat",
            "trial_result",
            nReal = nReal,
            nReport = nReal - 2,
            durationMs = ExperimentConfig.HEARTBEAT_TRIAL_MS,
            note = "source=simulated_fallback demo"
        )
        Toast.makeText(this, R.string.hub_demo_seeded, Toast.LENGTH_SHORT).show()
    }
}
