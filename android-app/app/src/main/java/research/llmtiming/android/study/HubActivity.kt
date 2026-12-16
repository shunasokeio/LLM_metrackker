package research.llmtiming.android.study

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import research.llmtiming.android.CollectItem
import research.llmtiming.android.DeviceStatus
import research.llmtiming.android.Prefs
import research.llmtiming.android.R
import research.llmtiming.android.TimingAccessibilityService
import research.llmtiming.android.TimingApp
import research.llmtiming.android.databinding.ActivityHubBinding
import research.llmtiming.android.databinding.ItemCollectRowBinding
import research.llmtiming.android.local.EventEntity
import research.llmtiming.android.local.EventLive
import research.llmtiming.android.sync.FirebaseUploader

class HubActivity : AppCompatActivity() {
    private lateinit var binding: ActivityHubBinding
    private val refreshLock = Mutex()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!AuthSession.requireUserOrLogin(this)) return
        binding = ActivityHubBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.buttonLanguage.setOnClickListener { LanguagePicker.show(this) }
        binding.buttonUsageAccess.setOnClickListener {
            startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
        }
        binding.buttonOpenAccessibility.setOnClickListener {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
        binding.buttonPayPay.setOnClickListener {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
        binding.buttonBattery.setOnClickListener { requestBatteryExclusion() }
        binding.buttonMaia.setOnClickListener {
            val prompt = MaiaPrompts.state(this).nextIncomplete()
            if (prompt != null) {
                startActivity(
                    Intent(this, Maia2Activity::class.java)
                        .putExtra(MaiaNotifier.EXTRA_SLOT, prompt.slot)
                        .putExtra(MaiaNotifier.EXTRA_EXTENSIVE, prompt.extensive)
                )
            }
        }
        binding.buttonUploadNow.setOnClickListener { uploadNow() }
        binding.buttonResetData.setOnClickListener { confirmResetData() }
        binding.buttonLogOut.setOnClickListener { AuthSession.signOut(this) }
        binding.switchLogging.setOnCheckedChangeListener { _, checked -> onLoggingToggled(checked) }
        bindCollectRows()
        PhoneUsageReceiver.register(this)
        requestNotifyPermission()
        MaiaScheduler.ensure(this)
        lifecycleScope.launch {
            while (isActive) {
                refreshNow()
                delay(1_000)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        TimingAccessibilityService.onCollectorUiShown()
        if (::binding.isInitialized) {
            MaiaScheduler.ensure(this)
            TrackingNotifier.update(this)
            lifecycleScope.launch {
                refresh()
                StudySync.showAnnouncements(this@HubActivity)
            }
        }
    }

    private fun requestNotifyPermission() {
        if (Build.VERSION.SDK_INT < 33) return
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        ActivityCompat.requestPermissions(
            this,
            arrayOf(Manifest.permission.POST_NOTIFICATIONS),
            71
        )
    }

    private fun bindMaiaProgress() {
        val state = MaiaPrompts.state(this)
        val now = System.currentTimeMillis()
        binding.labelMaiaCount.text = getString(R.string.maia_today_count, state.hourlyRemaining(now))
        binding.viewMaiaHours.bind(state, MaiaSchedule.hourOf(now))
        binding.labelMaiaLegend.text = hourLegend()
        val next = state.nextIncomplete(now)
        binding.buttonMaia.isEnabled = next != null
        binding.buttonMaia.text = when {
            next == null -> getString(R.string.maia_today_done)
            state.opensTrait(next) -> getString(R.string.maia_take)
            else -> getString(R.string.maia_take_brief)
        }
        binding.labelMaiaStatus.text = when {
            next != null && state.opensTrait(next) -> getString(R.string.maia_hub_todo)
            next != null -> getString(R.string.maia_hub_brief)
            state.nextSlotToPrompt(now) == null -> getString(R.string.maia_hub_finished)
            MaiaSchedule.hourOf(now) < MaiaSchedule.TRAIT_HOUR -> getString(R.string.maia_hub_wait)
            else -> getString(R.string.maia_hub_done)
        }
    }

    /** "● Morning form  ● Hourly form  ● After extensive use  ● None", dots in the circle colours. */
    private fun hourLegend(): CharSequence {
        val out = android.text.SpannableStringBuilder()
        val items = listOf(
            R.color.hour_morning to R.string.maia_legend_morning,
            R.color.hour_hourly to R.string.maia_legend_hourly,
            R.color.hour_extensive to R.string.maia_legend_extensive,
            R.color.hour_none to R.string.maia_legend_none
        )
        for ((color, name) in items) {
            if (out.isNotEmpty()) out.append("   ")
            val start = out.length
            out.append("\u25CF")
            out.setSpan(
                android.text.style.ForegroundColorSpan(ContextCompat.getColor(this, color)),
                start,
                out.length,
                android.text.Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
            )
            out.append(' ').append(getString(name))
        }
        return out
    }

    private fun uploadNow() {
        lifecycleScope.launch {
            try {
                var total = 0
                while (total < 8_000) {
                    val n = withContext(Dispatchers.IO) {
                        FirebaseUploader(this@HubActivity).uploadPending()
                    }
                    if (n == 0) break
                    total += n
                }
                Toast.makeText(
                    this@HubActivity,
                    getString(R.string.upload_done, total),
                    Toast.LENGTH_LONG
                ).show()
                refreshNow()
            } catch (e: Exception) {
                Toast.makeText(
                    this@HubActivity,
                    e.localizedMessage ?: getString(R.string.upload_failed),
                    Toast.LENGTH_LONG
                ).show()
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
            if (!AuthSession.isSignedIn(this)) {
                binding.switchLogging.isChecked = false
                Toast.makeText(this, R.string.login_required, Toast.LENGTH_LONG).show()
                return
            }
            Prefs.setLoggingEnabled(this, true)
        } else {
            Prefs.setLoggingEnabled(this, false)
            sendBroadcast(
                Intent(TimingAccessibilityService.ACTION_PAUSE_LOGGING).setPackage(packageName)
            )
        }
        TrackingNotifier.update(this)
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
        binding.rowAppOpen to CollectItem.APP_OPEN,
        binding.rowScreen to CollectItem.SCREEN,
        binding.rowText to CollectItem.TEXT,
        binding.rowCopyPaste to CollectItem.COPY_PASTE,
        binding.rowClicks to CollectItem.CLICKS,
        binding.rowScrolls to CollectItem.SCROLLS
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

    private fun refresh() {
        lifecycleScope.launch { refreshNow() }
    }

    private suspend fun refreshNow() {
        if (!refreshLock.tryLock()) return
        try {
            val db = (application as TimingApp).database
            val a11y = DeviceStatus.isAccessibilityEnabled(this)
            val usage = UsageSampler.hasUsageAccess(this)
            val batteryOk = DeviceStatus.isIgnoringBatteryOptimizations(this)
            val logging = Prefs.isLoggingEnabled(this) && a11y
            binding.labelParticipant.text = getString(R.string.hub_account, AuthSession.accountLabel(this))
            bindMaiaProgress()
            binding.labelSetupStatus.text = getString(
                R.string.hub_setup_status,
                if (a11y) getString(R.string.hub_on) else getString(R.string.hub_off),
                if (usage) getString(R.string.hub_on) else getString(R.string.hub_off),
                if (batteryOk) getString(R.string.hub_battery_ok) else getString(R.string.hub_battery_restricted)
            )

            binding.labelLlmStatus.text = when {
                logging -> getString(R.string.logging_active)
                Prefs.isLoggingEnabled(this) && !a11y -> getString(R.string.logging_service_lost)
                else -> getString(R.string.logging_not_enabled)
            }
            binding.labelLlmStatus.setTextColor(
                ContextCompat.getColor(
                    this,
                    if (logging) R.color.ok else R.color.primary_dark
                )
            )
            binding.switchLogging.setOnCheckedChangeListener(null)
            binding.switchLogging.isChecked = Prefs.isLoggingEnabled(this)
            binding.switchLogging.setOnCheckedChangeListener { _, checked -> onLoggingToggled(checked) }

            val now = System.currentTimeMillis()
            val since = maxOf(now - 30 * 60_000L, Prefs.resetAfterMs(this))
            if (usage) {
                withContext(Dispatchers.IO) { UsageRecorder.ingest(this@HubActivity) }
            }
            val persisted = withContext(Dispatchers.IO) { db.eventDao().since(since) }
            val pending = withContext(Dispatchers.IO) {
                db.eventDao().pendingCountForUser(Prefs.authUid(this@HubActivity))
            }
            binding.labelLlmUpload.text = getString(
                R.string.hub_window_summary,
                persisted.size,
                pending,
                android.text.format.DateFormat.format("HH:mm:ss", now)
            )
            val log = formatEventLog(persisted, now)
            if (binding.labelEventLog.text.toString() != log) {
                val y = binding.scrollEventLog.scrollY
                binding.labelEventLog.text = log
                binding.scrollEventLog.post { binding.scrollEventLog.scrollTo(0, y) }
            }
        } finally {
            refreshLock.unlock()
        }
    }

    private fun formatEventLog(persisted: List<EventEntity>, now: Long): String {
        val live = EventLive.since(maxOf(now - 30 * 60_000L, Prefs.resetAfterMs(this)), now)
        val seen = HashSet<String>()
        val rows = ArrayList<EventEntity>()
        fun consider(ts: Long, module: String, type: String, pkg: String) {
            val key = "$ts|$module|$type|$pkg"
            if (!seen.add(key)) return
            rows += EventEntity(
                timestamp = ts,
                module = module,
                eventType = type,
                participantId = "",
                appPackage = pkg
            )
        }
        for (row in persisted) {
            consider(row.timestamp, row.module, row.eventType, row.appPackage)
        }
        for (event in live) {
            val module = EventEntity.MODULE_PHONE
            consider(event.timestamp, module, event.eventType, event.appPackage)
        }
        if (rows.isEmpty()) return getString(R.string.hub_event_log_empty)
        return rows.sortedByDescending { it.timestamp }.take(300).joinToString("\n") { row ->
            val app = row.appPackage.substringAfterLast('.').ifBlank { "—" }
            getString(
                R.string.hub_event_log_line,
                android.text.format.DateFormat.format("HH:mm:ss", row.timestamp),
                row.module,
                row.eventType,
                app
            )
        }
    }

    private fun confirmResetData() {
        AlertDialog.Builder(this)
            .setMessage(R.string.hub_reset_confirm)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.hub_reset_data) { _, _ -> resetLocalData() }
            .show()
    }

    private fun resetLocalData() {
        lifecycleScope.launch {
            EventLive.reset()
            PhoneUsageLive.reset()
            InteractionLive.reset()
            SessionLive.reset()
            val now = System.currentTimeMillis()
            Prefs.setResetAfterMs(this@HubActivity, now)
            Prefs.setLastUsageEventMs(this@HubActivity, now)
            Prefs.setLastUsageIngestAt(this@HubActivity, 0L)
            withContext(Dispatchers.IO) {
                (application as TimingApp).database.eventDao().deleteAll()
            }
            Toast.makeText(this@HubActivity, R.string.hub_reset_done, Toast.LENGTH_SHORT).show()
            refreshNow()
        }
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
