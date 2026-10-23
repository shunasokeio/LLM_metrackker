package research.llmtiming.android.study

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import research.llmtiming.android.CollectFlags
import research.llmtiming.android.CollectItem
import research.llmtiming.android.DeviceStatus
import research.llmtiming.android.EventLog
import research.llmtiming.android.EventRecord
import research.llmtiming.android.LatencyMath
import research.llmtiming.android.Prefs
import research.llmtiming.android.R
import research.llmtiming.android.TimingAccessibilityService
import research.llmtiming.android.TimingApp
import research.llmtiming.android.databinding.ActivityHubBinding
import research.llmtiming.android.databinding.ItemCollectRowBinding
import research.llmtiming.android.local.EventEntity
import research.llmtiming.android.sync.UploadScheduler

class HubActivity : AppCompatActivity() {
    private lateinit var binding: ActivityHubBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityHubBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.labelStudyTitle.text = ExperimentConfig.STUDY_TITLE
        binding.buttonUsageAccess.setOnClickListener {
            startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
        }
        binding.buttonOpenAccessibility.setOnClickListener {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
        binding.buttonBattery.setOnClickListener { requestBatteryExclusion() }
        binding.buttonSeedDemo.setOnClickListener { seedDemo() }
        binding.buttonMaia.setOnClickListener {
            startActivity(Intent(this, Maia2Activity::class.java))
        }
        binding.buttonUploadNow.setOnClickListener {
            UploadScheduler.enqueueNow(this)
            Toast.makeText(this, R.string.upload_queued, Toast.LENGTH_SHORT).show()
        }
        binding.switchLogging.setOnCheckedChangeListener { _, checked -> onLoggingToggled(checked) }
        bindCollectRows()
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

    private fun bindCollectRows() {
        val rows = collectRows()
        for ((row, item) in rows) {
            row.labelCollectTitle.setText(item.titleRes)
            row.labelCollectDetail.setText(item.detailRes)
            row.switchCollect.isChecked = Prefs.isCollectEnabled(this, item)
            row.switchCollect.setOnCheckedChangeListener { _, checked ->
                onCollectToggled(item, checked, row)
            }
        }
    }

    private fun collectRows(): List<Pair<ItemCollectRowBinding, CollectItem>> = listOf(
        binding.rowPhoneScreen to CollectItem.PHONE_SCREEN,
        binding.rowPhoneMicro to CollectItem.PHONE_MICRO,
        binding.rowPhoneTopApp to CollectItem.PHONE_TOP_APP,
        binding.rowPhoneTypo to CollectItem.PHONE_TYPO,
        binding.rowPhoneCopy to CollectItem.PHONE_COPY_PASTE,
        binding.rowAiSession to CollectItem.AI_SESSION,
        binding.rowAiFreq to CollectItem.AI_PROMPT_FREQ,
        binding.rowAiLength to CollectItem.AI_PROMPT_LEN,
        binding.rowAiLatency to CollectItem.AI_LATENCY,
        binding.rowSnsSession to CollectItem.SNS_SESSION,
        binding.rowSnsTaps to CollectItem.SNS_TAPS,
        binding.rowSnsScrolls to CollectItem.SNS_SCROLLS
    )

    private fun onCollectToggled(item: CollectItem, checked: Boolean, row: ItemCollectRowBinding) {
        if (checked) {
            if (item.needsAccessibility && !DeviceStatus.isAccessibilityEnabled(this)) {
                row.switchCollect.isChecked = false
                Toast.makeText(this, R.string.enable_accessibility_first, Toast.LENGTH_LONG).show()
                return
            }
            if (item.needsUsageAccess && !UsageSampler.hasUsageAccess(this)) {
                Toast.makeText(this, R.string.hub_usage_need_access, Toast.LENGTH_LONG).show()
            }
        }
        Prefs.setCollectEnabled(this, item, checked)
        refresh()
    }

    private fun setCollectValue(row: ItemCollectRowBinding, item: CollectItem, value: String) {
        row.labelCollectValue.text = when {
            !Prefs.isLoggingEnabled(this) -> getString(R.string.collect_paused)
            !Prefs.isCollectEnabled(this, item) -> getString(R.string.collect_off)
            else -> value
        }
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
            val maiaDone = Prefs.hasMaiaCompleted(this@HubActivity)
            binding.buttonMaia.text = getString(if (maiaDone) R.string.maia_retake else R.string.maia_take)
            binding.labelMaiaStatus.text = if (maiaDone) {
                getString(R.string.maia_hub_done)
            } else {
                getString(R.string.maia_hub_todo)
            }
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

            val now = System.currentTimeMillis()
            val since = now - 30 * 60_000L
            val windowCap = now - since
            val windowEvents = db.eventDao().since(since).map { it.toTimingEvent() }
            fun windowCount(type: String) = windowEvents.count { it.eventType == type }
            val typing = windowCount(EventRecord.TEXT_CHANGE)
            val deletes = windowCount(EventRecord.TEXT_DELETE)
            val copies = windowCount(EventRecord.CLIPBOARD_COPY)
            val pastes = windowCount(EventRecord.CLIPBOARD_PASTE)
            binding.labelLlmUpload.text = getString(
                R.string.hub_window_summary,
                windowEvents.size,
                db.eventDao().pendingCount()
            )

            val llmSessions = EventLog.sessionsNewestFirst(windowEvents)
            val llmClosed = llmSessions.mapNotNull { it.durationMs }
            val llmOpen = llmSessions.filter { it.endMs == null }.sumOf { block ->
                val start = block.startMs ?: return@sumOf 0L
                (now - start).coerceAtLeast(0).coerceAtMost(windowCap)
            }
            val latency = LatencyMath.samples(windowEvents)
            val medianWait = LatencyMath.medianMs(latency)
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
            val screenTime = durLabel(durationMs)
            val dbShort = db.studyDao().countShortSessions(since, ExperimentConfig.MICRO_USAGE_MAX_MS)
            val liveBrief = PhoneUsageLive.briefScreenCount(since, now)
            val screenMicro = maxOf(snap?.screenMicroCount ?: 0, liveBrief)
            val appMicro = maxOf(snap?.microUsageCount ?: 0, dbShort)
            val micro = appMicro + screenMicro
            val top = snap?.topPackage.orEmpty()
            val llmTotal = maxOf(
                snap?.llmForegroundMs ?: 0L,
                llmClosed.sum() + maxOf(
                    llmOpen,
                    SessionLive.durationMs(SessionLive.llm, now).coerceAtMost(windowCap)
                )
            )
            val llmSessionN = maxOf(snap?.llmSessionCount ?: 0, llmSessions.size)
            val snsTaps = maxOf(
                db.studyDao().countSince("sns", InteractionLive.TAP, since),
                InteractionLive.count("sns", InteractionLive.TAP, since, now)
            )
            val snsScrolls = maxOf(
                db.studyDao().countSince("sns", InteractionLive.SCROLL, since),
                InteractionLive.count("sns", InteractionLive.SCROLL, since, now)
            )
            val snsCopies = maxOf(
                db.studyDao().countSince("sns", InteractionLive.COPY, since),
                InteractionLive.count("sns", InteractionLive.COPY, since, now)
            )
            val snsPastes = maxOf(
                db.studyDao().countSince("sns", InteractionLive.PASTE, since),
                InteractionLive.count("sns", InteractionLive.PASTE, since, now)
            )
            val snsDur = maxOf(
                snap?.snsForegroundMs ?: 0L,
                db.studyDao().sumDurationSince("sns", "session_end", since),
                SessionLive.durationMs(SessionLive.sns, now).coerceAtMost(windowCap)
            )
            val snsSessionN = maxOf(
                snap?.snsSessionCount ?: 0,
                db.studyDao().countSince("sns", "session_end", since)
            )
            val burstMean = EventLog.meanBurstLength(
                windowEvents.filter { it.eventType == EventRecord.TEXT_CHANGE }.map { it.timestamp }
            )
            setCollectValue(
                binding.rowPhoneScreen,
                CollectItem.PHONE_SCREEN,
                getString(R.string.collect_value_phone_screen, screenOn, unlock, screenTime)
            )
            setCollectValue(
                binding.rowPhoneMicro,
                CollectItem.PHONE_MICRO,
                getString(R.string.collect_value_count, micro)
            )
            setCollectValue(
                binding.rowPhoneTopApp,
                CollectItem.PHONE_TOP_APP,
                if (top.isBlank()) getString(R.string.hub_phone_top_unknown) else AppLabels.of(top)
            )
            setCollectValue(
                binding.rowPhoneTypo,
                CollectItem.PHONE_TYPO,
                getString(R.string.collect_value_count, deletes)
            )
            setCollectValue(
                binding.rowPhoneCopy,
                CollectItem.PHONE_COPY_PASTE,
                getString(R.string.collect_value_copy_paste, copies + snsCopies, pastes + snsPastes)
            )
            setCollectValue(
                binding.rowAiSession,
                CollectItem.AI_SESSION,
                getString(R.string.collect_value_session, durLabel(llmTotal), llmSessionN)
            )
            setCollectValue(
                binding.rowAiFreq,
                CollectItem.AI_PROMPT_FREQ,
                getString(R.string.collect_value_count, typing)
            )
            setCollectValue(
                binding.rowAiLength,
                CollectItem.AI_PROMPT_LEN,
                if (burstMean == null) getString(R.string.hub_duration_none)
                else getString(R.string.collect_value_burst, String.format(java.util.Locale.US, "%.1f", burstMean))
            )
            setCollectValue(
                binding.rowAiLatency,
                CollectItem.AI_LATENCY,
                getString(
                    R.string.collect_value_latency,
                    medianWait?.let { EventLog.formatDuration(it) } ?: getString(R.string.hub_latency_none),
                    latency.size
                )
            )
            setCollectValue(
                binding.rowSnsSession,
                CollectItem.SNS_SESSION,
                getString(R.string.collect_value_session, durLabel(snsDur), snsSessionN)
            )
            setCollectValue(
                binding.rowSnsTaps,
                CollectItem.SNS_TAPS,
                getString(R.string.collect_value_count, snsTaps)
            )
            setCollectValue(
                binding.rowSnsScrolls,
                CollectItem.SNS_SCROLLS,
                getString(R.string.collect_value_count, snsScrolls)
            )
        }
    }

    private fun durLabel(ms: Long): String =
        if (ms <= 0L) getString(R.string.hub_duration_none) else EventLog.formatDuration(ms)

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
        StudyLog.record(ctx, "sns", InteractionLive.TAP, packageName = "com.instagram.android", note = "demo")
        StudyLog.record(ctx, "sns", InteractionLive.SCROLL, packageName = "com.instagram.android", note = "demo")
        InteractionLive.record("sns", InteractionLive.TAP)
        InteractionLive.record("sns", InteractionLive.SCROLL)
        Toast.makeText(this, R.string.hub_demo_seeded, Toast.LENGTH_SHORT).show()
    }
}
