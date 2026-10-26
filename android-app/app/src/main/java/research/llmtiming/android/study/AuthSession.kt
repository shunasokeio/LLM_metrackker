package research.llmtiming.android.study

import android.content.Context
import android.content.Intent
import research.llmtiming.android.Prefs
import research.llmtiming.android.TimingAccessibilityService
import research.llmtiming.android.sync.AuthTokens
import research.llmtiming.android.sync.FirebaseRest

object AuthSession {
    fun isSignedIn(context: Context): Boolean =
        Prefs.isOfflineTestMode(context) ||
            (Prefs.authUid(context).isNotBlank() && Prefs.authRefreshToken(context).isNotBlank())

    fun accountLabel(context: Context): String {
        if (Prefs.isOfflineTestMode(context)) return "Local test"
        val uid = Prefs.authUid(context)
        if (uid.isBlank()) return "—"
        return "anonymous ${uid.take(8)}"
    }

    fun persistTokens(context: Context, tokens: AuthTokens): AuthTokens {
        val email = tokens.email.ifBlank { Prefs.authEmail(context) }
        val stored = tokens.copy(email = email)
        Prefs.saveAuth(
            context = context,
            uid = stored.uid,
            email = stored.email,
            idToken = stored.idToken,
            refreshToken = stored.refreshToken,
            expiryMs = System.currentTimeMillis() + stored.expiresInSec * 1000L
        )
        return stored
    }

    suspend fun saveSession(context: Context, tokens: AuthTokens) {
        val stored = persistTokens(context, tokens)
        FirebaseRest.from(context).upsertProfile(
            tokens = stored,
            studyId = Prefs.ensureStudyId(context),
            createdAt = System.currentTimeMillis()
        )
    }

    suspend fun validTokens(context: Context): AuthTokens? {
        val uid = Prefs.authUid(context)
        val refresh = Prefs.authRefreshToken(context)
        if (uid.isBlank() || refresh.isBlank()) return null
        val idToken = Prefs.authIdToken(context)
        val expiry = Prefs.authExpiryMs(context)
        if (idToken.isNotBlank() && expiry - 60_000L > System.currentTimeMillis()) {
            return AuthTokens(uid, Prefs.authEmail(context), idToken, refresh, 3600)
        }
        return try {
            persistTokens(context, FirebaseRest.from(context).refresh(refresh))
        } catch (_: Exception) {
            null
        }
    }

    fun nextActivity(context: Context): Class<*> =
        if (Prefs.hasConsented(context)) HubActivity::class.java else ConsentActivity::class.java

    fun requireUserOrLogin(activity: android.app.Activity): Boolean {
        if (Prefs.isOfflineTestMode(activity)) return true
        if (isSignedIn(activity)) {
            Prefs.bindSignedInUser(activity, Prefs.authUid(activity))
            return true
        }
        activity.startActivity(
            Intent(activity, LoginActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        )
        activity.finish()
        return false
    }

    fun signOut(context: Context) {
        Prefs.setLoggingEnabled(context, false)
        Prefs.stopOfflineTest(context)
        Prefs.clearAuth(context)
        context.sendBroadcast(
            Intent(TimingAccessibilityService.ACTION_PAUSE_LOGGING).setPackage(context.packageName)
        )
        context.startActivity(
            Intent(context, LoginActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        )
    }
}
