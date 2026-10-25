package research.llmtiming.android.study

import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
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
        binding.buttonSignIn.setOnClickListener { submit(create = false) }
        binding.buttonCreate.setOnClickListener { submit(create = true) }
    }

    private fun submit(create: Boolean) {
        val email = binding.inputEmail.text?.toString()?.trim().orEmpty()
        val password = binding.inputPassword.text?.toString().orEmpty()
        if (email.isEmpty() || password.length < 6) {
            showError(getString(R.string.login_need_fields))
            return
        }
        setBusy(true)
        lifecycleScope.launch {
            try {
                val rest = FirebaseRest.from(this@LoginActivity)
                val tokens = if (create) rest.signUp(email, password) else rest.signIn(email, password)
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
        binding.buttonCreate.isEnabled = !busy
    }

    private fun showError(message: String) {
        binding.labelLoginError.visibility = View.VISIBLE
        binding.labelLoginError.text = message
    }

    private fun authMessage(error: Exception): String {
        val code = (error as? FirebaseRestException)?.code ?: ""
        return when {
            code == "EMAIL_EXISTS" -> getString(R.string.login_email_in_use)
            code == "EMAIL_NOT_FOUND" || code == "INVALID_PASSWORD" ||
                code == "INVALID_LOGIN_CREDENTIALS" -> getString(R.string.login_bad_credentials)
            code == "INVALID_EMAIL" -> getString(R.string.login_bad_email)
            code.startsWith("WEAK_PASSWORD") -> getString(R.string.login_need_fields)
            code == "OPERATION_NOT_ALLOWED" -> getString(R.string.login_email_off)
            code == "NETWORK" -> getString(R.string.login_network)
            else -> error.localizedMessage ?: getString(R.string.login_failed)
        }
    }
}
