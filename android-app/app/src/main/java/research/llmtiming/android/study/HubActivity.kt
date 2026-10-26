package research.llmtiming.android.study

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.util.JsonWriter
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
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
import java.io.OutputStreamWriter

class HubActivity : AppCompatActivity() {
    private lateinit var binding: ActivityHubBinding
    private val refreshLock = Mutex()
    private val exportRows = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        lifecycleScope.launch {
            try {
                val count = withContext(Dispatchers.IO) {
                    val stream = contentResolver.openOutputStream(uri)
                        ?: error("Cannot open selected file")
                    stream.use { output ->
                        JsonWriter(OutputStreamWriter(output, Charsets.UTF_8)).use { writer ->
                            writeRows(writer)
                        }
                    }
                }
                Toast.makeText(this@HubActivity, getString(R.string.hub_export_done, count), Toast.LENGTH_LONG).show()
            } catch (e: Exception) {
                Toast.makeText(
                    this@HubActivity,
                    e.localizedMessage ?: getString(R.string.hub_export_failed),
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!AuthSession.requireUserOrLogin(this)) return
        binding = ActivityHubBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.buttonUsageAccess.setOnClickListener {
            startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
        }
        binding.buttonOpenAccessibility.setOnClickListener {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
        binding.buttonBattery.setOnClickListener { requestBatteryExclusion() }
        binding.buttonMaia.setOnClickListener {
            startActivity(Intent(this, Maia2Activity::class.java))
        }
        binding.buttonUploadNow.setOnClickListener { uploadNow() }
        binding.buttonExportRows.setOnClickListener {
            val date = android.text.format.DateFormat.format("yyyy-MM-dd_HH-mm", System.currentTimeMillis())
            exportRows.launch("timing-events-$date.json")
        }
        if (Prefs.isOfflineTestMode(this)) {
            binding.buttonUploadNow.isEnabled = false
            binding.buttonUploadNow.setText(R.string.upload_offline_test)
        }
        binding.buttonResetData.setOnClickListener { confirmResetData() }
        binding.buttonLogOut.setOnClickListener { AuthSession.signOut(this) }
        binding.switchLogging.setOnCheckedChangeListener { _, checked -> onLoggingToggled(checked) }
        bindCollectRows()
        PhoneUsageReceiver.register(this)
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
        if (::binding.isInitialized) lifecycleScope.launch { refresh() }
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
            val maiaDone = Prefs.hasMaiaCompleted(this)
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
            val updatedAt = android.text.format.DateFormat.format("HH:mm:ss", now)
            binding.labelLlmUpload.text = if (Prefs.isOfflineTestMode(this)) {
                getString(R.string.hub_window_summary_local, persisted.size, updatedAt)
            } else {
                val pending = withContext(Dispatchers.IO) { db.eventDao().pendingCount() }
                getString(R.string.hub_window_summary, persisted.size, pending, updatedAt)
            }
            val log = formatEventLog(persisted, now)
            if (binding.labelEventLog.text.toString() != log) {
                binding.labelEventLog.text = log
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

    private suspend fun writeRows(writer: JsonWriter): Int {
        val dao = (application as TimingApp).database.eventDao()
        val maxId = dao.latestId()
        var afterId = 0L
        var count = 0
        writer.beginArray()
        while (afterId < maxId) {
            val rows = dao.exportPage(afterId, maxId, 500)
            if (rows.isEmpty()) break
            for (row in rows) {
                writer.beginObject()
                writer.name("id").value(row.id)
                writer.name("timestamp").value(row.timestamp)
                writer.name("module").value(row.module)
                writer.name("event_type").value(row.eventType)
                writer.name("participant_id").value(row.participantId)
                writer.name("study_id").value(row.studyId)
                writer.name("platform").value(row.platform)
                writer.name("app_package").value(row.appPackage)
                row.nReal?.let { writer.name("n_real").value(it) }
                row.nReport?.let { writer.name("n_report").value(it) }
                row.durationMs?.let { writer.name("duration_ms").value(it) }
                writer.name("note").value(row.note)
                writer.name("uploaded").value(row.uploaded)
                writer.endObject()
                afterId = row.id
                count += 1
            }
        }
        writer.endArray()
        return count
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
