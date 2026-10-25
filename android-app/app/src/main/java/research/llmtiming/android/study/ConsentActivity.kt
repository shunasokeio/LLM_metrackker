package research.llmtiming.android.study

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import research.llmtiming.android.Prefs
import research.llmtiming.android.databinding.ActivityConsentBinding

class ConsentActivity : AppCompatActivity() {
    private lateinit var binding: ActivityConsentBinding
    private var page = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!AuthSession.requireUserOrLogin(this)) return
        if (Prefs.hasConsented(this) && Prefs.participantId(this).isNotBlank()) {
            startActivity(Intent(this, HubActivity::class.java))
            finish()
            return
        }
        binding = ActivityConsentBinding.inflate(layoutInflater)
        setContentView(binding.root)
        showPage()
        binding.buttonNext.setOnClickListener {
            if (page < 2) {
                page += 1
                showPage()
            } else {
                val id = binding.inputParticipant.text?.toString()?.trim().orEmpty()
                    .ifBlank { "TEST01" }
                Prefs.setStudyCode(this, id)
                Prefs.setConsented(this, true)
                StudyLog.record(this, module = "system", eventType = "consent_accepted", note = ExperimentConfig.STUDY_ID)
                lifecycleScope.launch {
                    try {
                        AuthSession.validTokens(this@ConsentActivity)?.let {
                            AuthSession.saveSession(this@ConsentActivity, it)
                        }
                    } catch (_: Exception) {
                    }
                    startActivity(Intent(this@ConsentActivity, HubActivity::class.java))
                    finish()
                }
            }
        }
    }

    private fun showPage() {
        val titles = listOf(
            getString(research.llmtiming.android.R.string.consent_title_1),
            getString(research.llmtiming.android.R.string.consent_title_2),
            getString(research.llmtiming.android.R.string.consent_title_3)
        )
        val bodies = listOf(
            getString(research.llmtiming.android.R.string.consent_body_1),
            getString(research.llmtiming.android.R.string.consent_body_2),
            getString(research.llmtiming.android.R.string.consent_body_3)
        )
        binding.labelTitle.text = titles[page]
        binding.labelBody.text = bodies[page]
        binding.buttonNext.text = if (page < 2) {
            getString(research.llmtiming.android.R.string.consent_next)
        } else {
            getString(research.llmtiming.android.R.string.consent_accept)
        }
        binding.inputParticipant.visibility = if (page == 2) android.view.View.VISIBLE else android.view.View.GONE
        if (Prefs.studyCode(this).isNotBlank()) {
            binding.inputParticipant.setText(Prefs.studyCode(this))
        }
    }
}
