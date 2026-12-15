package research.llmtiming.android.study

import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import research.llmtiming.android.Prefs
import research.llmtiming.android.R
import research.llmtiming.android.databinding.ActivityLoginBinding
import research.llmtiming.android.sync.FirebaseRest
import research.llmtiming.android.sync.FirebaseRestException

class LoginActivity : AppCompatActivity() {
    private lateinit var binding: ActivityLoginBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (AuthSession.isSignedIn(this)) {
            goNext()
            return
        }
        binding = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.buttonLanguage.setOnClickListener { LanguagePicker.show(this) }
        binding.buttonSignIn.setOnClickListener { startAnonymous() }
    }

    private fun startAnonymous() {
        setBusy(true)
        lifecycleScope.launch {
            try {
                val typed = binding.inputStudyId.text?.toString()?.trim().orEmpty()
                Prefs.setStudyCode(
                    this@LoginActivity,
                    typed.ifBlank { ExperimentConfig.STUDY_ID }.take(79)
                )
                val tokens = FirebaseRest.from(this@LoginActivity).signInAnonymous()
                AuthSession.saveSession(this@LoginActivity, tokens)
                goNext()
            } catch (e: Exception) {
                showError(authMessage(e))
            } finally {
                setBusy(false)
            }
        }
    }

    private fun goNext() {
        startActivity(Intent(this, AuthSession.nextActivity(this)))
        finish()
    }

    private fun setBusy(busy: Boolean) {
        if (!::binding.isInitialized) return
        binding.buttonSignIn.isEnabled = !busy
    }

    private fun showError(message: String) {
        binding.labelLoginError.visibility = View.VISIBLE
        binding.labelLoginError.text = message
    }

    private fun authMessage(error: Exception): String {
        val code = (error as? FirebaseRestException)?.code ?: ""
        return when {
            code == "OPERATION_NOT_ALLOWED" -> getString(R.string.login_anonymous_off)
            code == "NETWORK" -> getString(R.string.login_network)
            else -> error.localizedMessage ?: getString(R.string.login_failed)
        }
    }
}
