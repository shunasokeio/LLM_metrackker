package research.llmtiming.android.study

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.CountDownTimer
import android.os.SystemClock
import android.view.View
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import research.llmtiming.android.R
import research.llmtiming.android.databinding.ActivityHeartbeatBinding

class HeartbeatActivity : AppCompatActivity() {
    private lateinit var binding: ActivityHeartbeatBinding
    private val processor = PpgProcessor()
    private var camera: CameraPpgController? = null
    private var timer: CountDownTimer? = null
    private var running = false
    private var trialStartMs = 0L
    private var cameraReady = false
    private var lastMean = 0.0

    private val cameraPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) bindCamera()
        else binding.labelPpgStatus.text = getString(R.string.ppg_camera_denied)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityHeartbeatBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.labelIntro.text = getString(
            R.string.heartbeat_intro,
            ExperimentConfig.HEARTBEAT_TRIAL_MS / 1000
        )
        binding.buttonStart.setOnClickListener { startTrial() }
        binding.buttonSubmit.setOnClickListener { submit() }
        binding.buttonSubmit.isEnabled = false
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        ) {
            bindCamera()
        } else {
            cameraPermission.launch(Manifest.permission.CAMERA)
        }
    }

    private fun bindCamera() {
        val controller = CameraPpgController(processor) { mean, _ ->
            lastMean = mean
            runOnUiThread { updatePpgStatus(mean) }
        }
        camera = controller
        controller.start(this, this, binding.previewPpg) { ok ->
            if (isDestroyed) {
                controller.shutdown()
                return@start
            }
            cameraReady = ok
            if (!ok) {
                binding.labelPpgStatus.text = getString(R.string.ppg_camera_failed)
            }
        }
    }

    private fun updatePpgStatus(mean: Double) {
        if (isDestroyed) return
        val covering = processor.fingerLikelyCovering(mean)
        val now = SystemClock.elapsedRealtime()
        val peaks = if (trialStartMs > 0L) {
            val end = if (running) now else trialStartMs + ExperimentConfig.HEARTBEAT_TRIAL_MS
            processor.peaksBetween(trialStartMs, end)
        } else {
            processor.peakCount()
        }
        binding.labelPpgStatus.text = getString(
            R.string.ppg_status,
            mean.toInt(),
            if (covering) getString(R.string.ppg_finger_ok) else getString(R.string.ppg_finger_adjust),
            peaks
        )
    }

    private fun startTrial() {
        if (running) return
        running = true
        timer?.cancel()
        trialStartMs = SystemClock.elapsedRealtime()
        camera?.setCapturing(true)
        camera?.setTorch(true)
        binding.inputCount.text = null
        binding.labelResult.visibility = View.GONE
        binding.buttonStart.isEnabled = false
        binding.buttonSubmit.isEnabled = false
        StudyLog.record(
            this,
            "heartbeat",
            "trial_start",
            durationMs = ExperimentConfig.HEARTBEAT_TRIAL_MS,
            note = if (cameraReady) "ppg" else "no_camera"
        )
        val total = ExperimentConfig.HEARTBEAT_TRIAL_MS
        timer = object : CountDownTimer(total, 200) {
            override fun onTick(ms: Long) {
                binding.labelCountdown.text = getString(R.string.heartbeat_counting_secs, ms / 1000)
            }

            override fun onFinish() {
                running = false
                camera?.setCapturing(false)
                camera?.setTorch(false)
                binding.labelCountdown.text = getString(R.string.heartbeat_done)
                binding.buttonSubmit.isEnabled = true
                binding.buttonStart.isEnabled = true
            }
        }.start()
    }

    private fun submit() {
        val report = binding.inputCount.text?.toString()?.trim()?.toLongOrNull()
        if (report == null || report < 0) {
            Toast.makeText(this, R.string.heartbeat_need_count, Toast.LENGTH_SHORT).show()
            return
        }
        val end = trialStartMs + ExperimentConfig.HEARTBEAT_TRIAL_MS
        val ppgBeats = processor.peaksBetween(trialStartMs, end).toLong()
        val simulated = HeartbeatMath.simulatedBeats(ExperimentConfig.HEARTBEAT_TRIAL_MS)
        val usedPpg = cameraReady && ppgBeats >= 8
        val nReal = if (usedPpg) ppgBeats else simulated
        val source = if (usedPpg) "camera_ppg" else "simulated_fallback"
        val err = HeartbeatMath.interoceptiveError(nReal, report)
        StudyLog.record(
            this,
            "heartbeat",
            "trial_result",
            nReal = nReal,
            nReport = report,
            durationMs = ExperimentConfig.HEARTBEAT_TRIAL_MS,
            note = "source=$source ppg_peaks=$ppgBeats error=$err mean=${lastMean.toInt()}"
        )
        binding.labelResult.text = getString(
            R.string.heartbeat_result_ppg,
            nReal,
            report,
            err,
            source,
            ppgBeats
        )
        binding.labelResult.visibility = View.VISIBLE
    }

    override fun onDestroy() {
        timer?.cancel()
        camera?.shutdown()
        super.onDestroy()
    }
}
